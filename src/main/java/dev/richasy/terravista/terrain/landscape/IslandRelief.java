package dev.richasy.terravista.terrain.landscape;

import java.util.SplittableRandom;

/** Local coastal processes, in the island's wind-aligned frame. Neither the relief nor the surf is voxel noise. */
public final class IslandRelief {
    public enum Kind { LEGACY, SAND_KEY, RIFT_SHIELD, SEA_CLIFF, FOLDED_RIDGE }
    public enum Skin { ORDINARY, SAND, CLIFF, VOLCANIC_ROCK, KARST_WALL, HOLLOW_FLOOR }
    private final Kind kind;
    final int version;
    private final IslandRidge ridge;
    private final int salt;
    private final float p,q,kx,kz,hand,lip,caldera;

    public IslandRelief(long seed,Kind parent) {
        this(seed,parent,1);
    }

    IslandRelief(long seed,Kind parent,int version) {
        this(seed, parent, version, null);
    }

    IslandRelief(long seed,Kind parent,int version,Kind preferred) {
        var r=new SplittableRandom(seed ^ 0x5E912D7CAF123B9L);
        int pick=r.nextInt(100);
        Kind local=pick<34?Kind.SAND_KEY:pick<51?Kind.RIFT_SHIELD:pick<76?Kind.SEA_CLIFF:Kind.FOLDED_RIDGE;
        if (preferred != null) local = preferred;
        else if (parent != null && r.nextInt(3) == 0) local = parent;
        kind=local;salt=r.nextInt();p=(float)r.nextDouble(2*Math.PI);q=(float)r.nextDouble(2*Math.PI);
        kx=(float)r.nextDouble(-0.25,0.25);kz=(float)r.nextDouble(-0.10,0.15);
        hand=r.nextBoolean()?1:-1;lip=(float)r.nextDouble(0.7,1.15);caldera=(float)r.nextDouble(0.20,0.33);
        this.version=version;
        ridge=version==3 || version>=2 && kind==Kind.FOLDED_RIDGE ? new IslandRidge(r) : null;
    }

    Kind kind(){return kind;}

    SurvivalIsland.Ground sample(float u,float v,float wx,float wz,float minor,int sea,float peak,float depth) {
        float r=(float)Math.hypot(u,v);
        if(r>=2) return new SurvivalIsland.Ground(sea-depth+2.4f*n(wx/66,wz/66,9),
                (1-r)*minor,0,u,v,kind,Skin.ORDINARY);
        float warpA, warpB, a, b, angle, coast;
        float w1 = 0, w2 = 0;
        if (version >= 6) {
            // Two-stage domain warping breaks radial symmetry near the coastline while keeping the core coherent.
            float edgeW = smooth((r - 0.25f) / 0.55f);
            float q1 = fbm2(1.45f * u, 1.45f * v, 14);
            float q2 = fbm2(1.45f * u, 1.45f * v, 15);
            w1 = fbm2(2.35f * u + 0.45f * q1, 2.35f * v + 0.45f * q2, 16);
            w2 = fbm2(2.35f * u + 0.45f * q1, 2.35f * v + 0.45f * q2, 17);
            warpA = w1;
            warpB = w2;
            a = u + (0.115f + 0.125f * edgeW) * w1 + 0.048f * n(4.4f * u + 0.3f * q2, 4.4f * v - 0.3f * q1, 3);
            b = v + (0.115f + 0.125f * edgeW) * w2 + 0.048f * n(4.7f * u - 0.3f * q1, 4.7f * v + 0.3f * q2, 4);
            angle = (float) Math.atan2(b, a);
            coast = 0.96f + 0.045f * sin(3 * angle + p) + 0.032f * sin(5 * angle + q)
                    + 0.135f * fbm2(1.95f * a + 0.3f * hand, 1.95f * b - 0.2f, 18);
        } else {
            warpA=n(1.7f*u,1.7f*v,1); warpB=n(2*u,2*v,2);
            a=u+0.105f*warpA+0.035f*n(4*u,4*v,3); b=v+0.11f*warpB+0.032f*n(5*u,5*v,4);
            angle=(float)Math.atan2(b,a); float lobe=sin(3*angle+p),horn=sin(5*angle+q);
            coast=1+0.095f*lobe+0.06f*horn+0.043f*sin(8*angle+q+p);
        }
        float fetch=smooth((b+0.23f+0.27f*sin(3*a+p))/0.78f);
        float cut=band(a-0.3f*sin(2*b+p)-kx,0.20f)*smooth((b+0.03f)/0.42f);
        float signed=switch(kind) {
            case SAND_KEY -> coast-(float)Math.hypot(a/1.10f,(b-0.34f*hand*(a*a-0.20f))/0.70f)
                    -0.19f*band(a+kx,0.55f)*smooth((-b+0.08f)/0.48f);
            case RIFT_SHIELD -> coast-(float)Math.hypot(a/1.05f,b+0.14f*sin(3*a+q))
                    +0.09f*band(b-0.35f*a,0.27f)-0.12f*cut;
            case SEA_CLIFF -> coast-(float)Math.hypot(a,b/0.93f)-0.33f*cut
                    -0.17f*band(a+0.58f,0.17f)*smooth((b+0.15f)/0.4f);
            default -> coast-(float)Math.hypot(a,b+0.19f*sin(a*3+q))-0.21f*cut;
        };
        float promontoryArch = 0;
        if (version >= 6) {
            // Geomorphology-driven irregular shorelines: fjords, barrier spits, volcanic rift prows, and ridge spurs.
            switch (kind) {
                case SEA_CLIFF -> {
                    float fjord1 = band(a - 0.26f * hand - 0.16f * fbm2(2.7f * b, 2.7f * a, 20), 0.11f)
                            * smooth((b - 0.02f) / 0.34f);
                    float fjord2 = band(b + 0.20f * hand - 0.14f * fbm2(3.0f * a, 3.0f * b, 21), 0.095f)
                            * smooth((a * hand - 0.06f) / 0.34f);
                    float prom1 = band(a + 0.36f * hand + 0.06f * w1, 0.095f) * smooth((b + 0.16f) / 0.30f);
                    float prom2 = band(a - 0.56f * hand - 0.08f * w2, 0.15f) * smooth((b + 0.08f) / 0.36f);
                    signed += 0.36f * prom1 + 0.21f * prom2 - 0.44f * fjord1 - 0.34f * fjord2;
                    promontoryArch = prom1;
                }
                case SAND_KEY -> {
                    float ah = a * hand;
                    float spitV = -0.34f - 0.26f * (ah - 0.24f) * (ah - 0.24f) + 0.08f * w2;
                    float spitSpan = smooth((ah + 0.52f) / 0.34f) * smooth((1.04f - ah) / 0.26f);
                    float spit = band(b - spitV, 0.135f) * spitSpan;
                    float lagoonCut = band(a - 0.10f * hand + 0.09f * w1, 0.38f) * band(b + 0.22f, 0.22f);
                    signed += 0.31f * spit - 0.23f * lagoonCut;
                }
                case RIFT_SHIELD -> {
                    float riftProw = band(b - 0.30f * a - 0.06f * w2, 0.092f) * smooth((a * hand + 0.14f) / 0.30f);
                    float breachBay = band(b + 0.22f * a + 0.08f * w1, 0.16f) * smooth((-a * hand + 0.06f) / 0.36f);
                    float flankNotch = band(a - 0.15f * hand + 0.10f * w2, 0.12f) * smooth((-b + 0.05f) / 0.38f);
                    signed += 0.35f * riftProw - 0.29f * breachBay - 0.20f * flankNotch;
                    promontoryArch = riftProw;
                }
                default -> {
                    if (ridge != null) {
                        float ridgeSpur = ridge.height(a * 0.88f, b * 0.88f);
                        float headland = 0.27f * smooth((ridgeSpur - 0.07f) / 0.36f);
                        float drownedCove = 0.31f * smooth((0.18f - ridgeSpur) / 0.14f) * smooth((r - 0.48f) / 0.26f);
                        float fjordCut = 0.24f * band(a + 0.24f * hand - 0.14f * fbm2(2.6f * b, 2.6f * a, 20), 0.105f)
                                * smooth((b + 0.05f) / 0.36f);
                        float narrowCape = band(a - 0.42f * hand + 0.06f * w1, 0.092f) * smooth((b + 0.14f) / 0.30f);
                        signed += headland + 0.34f * narrowCape - drownedCove - fjordCut;
                        promontoryArch = narrowCape;
                    }
                }
            }
        } else if (version >= 5) {
            // Secondary sheltered crescent cove and an exposed rocky cape break up analytical symmetry
            // while keeping the core strictly within the budgeted island envelope.
            float leeBay = 0.14f * band(a + 0.36f * hand - 0.14f * sin(3 * b + q), 0.25f) * smooth((-b + 0.06f) / 0.44f);
            float cape = 0.11f * band(a - 0.42f * hand + 0.12f * sin(2 * b + p), 0.20f) * smooth((b + 0.10f) / 0.42f);
            signed += cape - leeBay;
        }
        // The size/archipelago planner budgets this hull. Embayments must not sever the inhabited core.
        signed=Math.clamp(signed,version>=6 ? 0.29f-r : 0.34f-r,version>=6 ? 1.23f-r : version>=5 ? 1.24f-r : 1.27f-r);
        float shore = version >= 6
                ? signed * minor + 3.5f * n(wx / 34, wz / 34, 5) + 1.55f * n(wx / 14, wz / 14, 6) + 0.72f * n(wx / 6, wz / 6, 23)
                : signed * minor + 3.4f * n(wx / 28, wz / 28, 5) + 1.2f * n(wx / 11, wz / 11, 6);
        float fine=n(wx/29,wz/29,7)+0.35f*n(wx/12,wz/12,8);
        if(shore<=0){
            float offshore=-shore;
            float shelf=depth*(1-(float)Math.exp(-offshore*(kind==Kind.SAND_KEY?0.014f:0.023f)));
            if(kind==Kind.SEA_CLIFF) shelf=lerp(shelf,1.8f+0.09f*offshore+0.62f*Math.max(0,offshore-16-5*fine),fetch);
            if (version >= 6) {
                // Sheltered leeward lagoons keep shallow wading shelves while windward fjords plunge steeply.
                float sheltered = smooth((0.44f - fetch) / 0.32f) * smooth((40 - offshore) / 26);
                if (sheltered > 0) {
                    float lagoon = 1.4f + 0.095f * offshore + 0.55f * fine;
                    shelf = lerp(shelf, Math.min(shelf, lagoon), sheltered * 0.78f);
                }
                // Broken reef skerry chain / offshore sandbars strictly inside the safe inner footprint.
                if (r < 1.21f && offshore > 7 && offshore < 36) {
                    if (kind == Kind.SAND_KEY) {
                        float barCurve = band(b + 0.62f + 0.14f * sin(2.6f * a + p) + 0.08f * w2, 0.085f)
                                * smooth((0.75f - Math.abs(a)) / 0.30f);
                        float barBreak = 0.5f + 0.5f * n(wx / 22, wz / 22, 24);
                        if (barCurve * barBreak > 0.34f) {
                            float lift = (barCurve * barBreak - 0.34f) / 0.66f;
                            float barH = sea - 1.2f + lift * (3.1f + 0.8f * fine);
                            if (barH > sea + 0.2f) {
                                return new SurvivalIsland.Ground(barH, (barH - sea) * 2.5f, fetch, u, v, kind, Skin.SAND);
                            }
                            shelf = Math.min(shelf, Math.max(0.6f, sea - barH));
                        }
                    } else if (fetch > 0.25f) {
                        // Elongated broken skerry chain aligned with a warped coastal fracture strike.
                        float strikeA = a - 0.42f * hand * b + 0.14f * w1;
                        float chainAxis = band(strikeA - 0.35f * hand, 0.13f) * band(offshore - 19, 12.5f);
                        float reefBreak = 0.5f + 0.5f * n(wx / 14 + 0.6f * w2, wz / 14 - 0.6f * w1, 22);
                        float sharpDetail = 0.5f + 0.5f * n(wx / 6.5f, wz / 6.5f, 25);
                        float skerry = chainAxis * (0.68f * reefBreak + 0.32f * sharpDetail);
                        if (skerry > 0.42f) {
                            float stackH = sea + (skerry - 0.42f) / 0.58f * (9.5f + 3.2f * fine);
                            Skin stackSkin = kind == Kind.RIFT_SHIELD ? Skin.VOLCANIC_ROCK : Skin.CLIFF;
                            return new SurvivalIsland.Ground(stackH, (skerry - 0.42f) * 9, fetch, u, v, kind, stackSkin);
                        } else if (skerry > 0.24f) {
                            // Submerged shallow rock reef ledges framing the sea stacks.
                            shelf = Math.min(shelf, 1.2f + (0.42f - skerry) * 14f);
                        }
                    }
                }
            } else if (version >= 5) {
                // Sheltered leeward bays keep a gentle sandy wading shelf instead of an abrupt drop.
                float sheltered = smooth((0.40f - fetch) / 0.32f) * smooth((34 - offshore) / 22);
                if (sheltered > 0) {
                    float lagoon = 1.6f + 0.11f * offshore + 0.6f * fine;
                    shelf = lerp(shelf, Math.min(shelf, lagoon), sheltered * 0.72f);
                }
                // Small sculpted offshore sea stacks / skerries near exposed rocky headlands, strictly inside the inner footprint.
                if (kind != Kind.SAND_KEY && r < 1.21f && offshore > 10 && offshore < 29 && fetch > 0.36f) {
                    float stackA = band(angle - (p * 0.45f + 0.7f * hand), 0.11f) * band(offshore - 18, 6.2f);
                    float stackB = band(angle - (q * 0.45f - 0.85f * hand), 0.09f) * band(offshore - 22, 5.5f);
                    float stack = Math.max(stackA, stackB);
                    if (stack > 0.36f) {
                        float stackH = sea + (stack - 0.36f) / 0.64f * (7.5f + 2.5f * fine);
                        Skin stackSkin = kind == Kind.RIFT_SHIELD ? Skin.VOLCANIC_ROCK : Skin.CLIFF;
                        return new SurvivalIsland.Ground(stackH, (stack - 0.36f) * 8, fetch, u, v, kind, stackSkin);
                    }
                }
            }
            float bed=sea-Math.max(0,Math.min(depth+2,shelf)*(1+0.05f*fine));
            if(r>1.43f)bed=lerp(bed,sea-depth+2.4f*n(wx/66,wz/66,9),smooth((r-1.43f)/0.57f));
            return new SurvivalIsland.Ground(bed,shore,fetch,u,v,kind,Skin.ORDINARY);
        }
        float h; Skin skin=Skin.ORDINARY;
        switch(kind){
            case SAND_KEY -> {
                float t=shore+3.4f*sin(a*4+p)+2.1f*warpA;
                float crest=band(t-17,12)+0.74f*band(t-38,17);
                float swale=band(a-kx,0.36f)*band(b+0.24f,0.22f);
                h=(3.9f+3.6f*crest)*smooth(shore/15)+smooth(shore/31)*(4.3f+2.1f*warpB+1.15f*fine-4.1f*swale);
                if(shore<16+6*fetch+4*warpA || t<29 && crest>0.80f && fetch>0.42f)skin=Skin.SAND;
                if (version >= 6) {
                    // Keep narrow barrier spits low, gently crested, and sandy.
                    float spitTip = smooth((r - 0.86f) / 0.24f);
                    if (spitTip > 0.15f) {
                        h = lerp(h, 2.2f + 2.6f * smooth(shore / 10) + 0.7f * fine, spitTip * 0.72f);
                        if (spitTip > 0.35f) skin = Skin.SAND;
                    }
                }
                if (version >= 5) {
                    // One modest windward rock cape gives low sand keys a scenic headland without adding a mountain.
                    float rockCape = smooth((fetch - 0.72f) / 0.22f) * band(a - 0.56f * hand, 0.25f) * smooth((28 - shore) / 14);
                    if (rockCape > 0.25f && shore > 2) {
                        h = Math.max(h, 4.5f + 5.8f * rockCape + 1.2f * fine);
                        if (rockCape > 0.42f) skin = Skin.CLIFF;
                    }
                }
            }
            case RIFT_SHIELD -> {
                float ex=(a-kx)*0.84f,ez=(b-kz-0.16f*sin(3*a+q))*1.16f;
                float radius=(float)Math.hypot(ex,ez);
                float rim=caldera*(1+0.18f*sin(3*(float)Math.atan2(ez,ex)+p)+0.13f*warpB);
                float flank=(float)Math.exp(-1.75f*Math.max(0,radius-rim));
                float collapse=0.56f*(1-smooth((radius-0.24f*rim)/(0.8f*rim)));
                float gap=smooth((hand*ex+0.02f)/0.19f)*band(ez-0.15f*ex,0.095f);
                float fissure=0.19f*band(ez-0.24f*ex-0.055f*sin(8*a+p),0.11f)*smooth((radius-rim)/0.23f);
                float lavaApron=0.10f*band(ez+0.26f*ex+0.08f,0.15f);
                float counterSpur = version >= 5 ? 0.13f * band(ex + 0.34f * ez + 0.05f * sin(6 * b + q), 0.12f) * smooth((radius - rim) / 0.22f) : 0;
                float calderaDeepen = version >= 5 ? 0.08f * (1 - smooth((radius - 0.18f * rim) / (0.65f * rim))) : 0;
                h=7*smooth(shore/23)+smooth(shore/36)*(peak*(flank-collapse-calderaDeepen-0.33f*gap+fissure+counterSpur+lavaApron)+2.6f*fine);
                if((Math.abs(radius-rim)<0.082f || radius<rim && gap<0.7f || fissure>0.11f || counterSpur>0.09f) && shore>12)skin=Skin.VOLCANIC_ROCK;
                else if (version >= 5 && shore < 11 && fetch > 0.62f && (fissure > 0.05f || lavaApron > 0.05f)) skin = Skin.VOLCANIC_ROCK;
                else if (version >= 6) {
                    if (shore < 12.0f + 5.0f * (1 - fetch) + 2.5f * fine && h < 14.0f) skin = Skin.SAND;
                } else if (shore < 7) skin = Skin.SAND;
                if (version >= 6 && promontoryArch > 0.35f && shore > 1.5f) {
                    h = Math.max(h, (13.5f + 5.5f * promontoryArch + 1.5f * fine) * smooth(shore / 5.5f));
                    skin = Skin.VOLCANIC_ROCK;
                }
            }
            case SEA_CLIFF -> {
                float slot=band(a-kx-0.21f*sin(2*b+p),0.19f);
                float face=fetch*(1-0.85f*slot)*(0.77f+0.23f*sin(4*a+q));
                float step=smooth((shore-2.8f-1.6f*fine)/(4f+3*(1-face)));
                float tilt=smooth((b+0.58f+warpB*0.18f)/1.05f);
                float bench=0.19f*smooth((b-0.05f-0.29f*a+0.14f*warpA)/0.12f);
                float upperBluff = version >= 5 ? 0.14f * smooth((shore - 26 - 4 * fine) / 10) * smooth((b + 0.12f - 0.18f * a) / 0.18f) * (1 - 0.7f * slot) : 0;
                h=4*smooth(shore/12)+peak*lip*(face*step*0.66f
                        +smooth(shore/28)*(0.40f*tilt+bench+upperBluff+0.075f*warpA-0.27f*slot*tilt))+2.7f*fine*smooth(shore/9);
                if (version >= 6 && promontoryArch > 0.35f && shore > 1.5f) {
                    // Give exposed coastal promontories enough rock head height to form dramatic sea-cliff bluffs and natural arches.
                    h = Math.max(h, (13.5f + 6.5f * promontoryArch + 1.8f * fine) * smooth(shore / 5.5f));
                    skin = Skin.CLIFF;
                }
                if((shore<19 && face>0.28f) || (version >= 5 && upperBluff > 0.06f && upperBluff < 0.115f && shore < 46))skin=Skin.CLIFF;
                else if (version >= 6) {
                    if (skin == Skin.ORDINARY && shore < 12.0f + 4.5f * Math.max(slot, 1 - fetch) + 2.2f * fine && h < 13.0f) skin = Skin.SAND;
                } else if (shore < 12 && (slot > 0.18f || fetch < 0.42f)) skin = Skin.SAND;
            }
            default -> {
                if (ridge != null) {
                    float crest = ridge.height(a + 0.08f * warpB + 0.038f * n(6*a, 4*b, 10),
                            b + 0.12f * warpA + 0.055f * n(5*a, 6*b, 11));
                    float inland = smooth(shore / (0.38f * minor));
                    float gully = 0;
                    if (version >= 5 && crest > 0.16f) {
                        // Slope-aligned erosion gullies and rocky outcrops give alpine flanks crisp relief.
                        float flankWeight = smooth((crest - 0.16f) / 0.30f) * (1 - 0.55f * smooth((crest - 0.78f) / 0.28f));
                        float ribNoise = Math.abs(n(wx / 22 + warpA * 1.4f, wz / 22 + warpB * 1.4f, 12));
                        gully = flankWeight * ((0.42f - ribNoise) * 5.2f + 1.4f * n(wx / 10, wz / 10, 13));
                    }
                    h = 5 * smooth(shore / 22) + inland * (5 + 3 * warpB + 1.8f * fine + peak * crest + gully);
                    if (version >= 6 && promontoryArch > 0.35f && shore > 1.5f) {
                        h = Math.max(h, (13.0f + 5.5f * promontoryArch + 1.5f * fine) * smooth(shore / 5.5f));
                        skin = Skin.CLIFF;
                    }
                    if (version >= 6) {
                        if ((shore < 16 && fetch > 0.68f && h > 13) || (h > 46 && gully > 0.75f)) {
                            skin = Skin.CLIFF;
                        } else if (skin == Skin.ORDINARY && shore < 12.0f + 5.0f * (1 - fetch) + 2.5f * fine && h < 13.5f) {
                            skin = Skin.SAND;
                        }
                    } else {
                        if (shore < 7) skin = Skin.SAND;
                        else if (version >= 5 && ((shore < 15 && fetch > 0.68f && h > 13) || (h > 46 && gully > 0.75f))) skin = Skin.CLIFF;
                    }
                    break;
                }
                float axis=0.16f+0.25f*sin(2.7f*a+p)+0.16f*warpB;
                float backbone=band(b-axis,0.40f)*(0.75f+0.20f*sin(a*5+q));
                float fork=band(b-axis+0.73f*(a-kx),0.25f)*smooth((a-kx+0.4f)/0.58f);
                float saddle=band(a-kx-0.19f*b,0.16f);
                h=7*smooth(shore/22)+smooth(shore/32)*(5+peak*(Math.max(backbone,0.66f*fork)*(1-0.53f*saddle)
                        +0.085f*warpA)+2.5f*fine);
                if(shore<7)skin=Skin.SAND;
            }
        }
        if (version >= 6) {
            // Keep the coastal foreshore rising cleanly out of sea level into a dry beach berm (Y>=63 by shore>=3)
            // while remaining continuous with the shoreline at shore=0 and below inland relief peaks.
            float berm = Math.min(shore * 1.05f,
                    3.45f * smooth(shore / 6.0f) + 1.05f * smooth(shore / 2.2f) + 0.30f * fine * smooth(shore / 5.0f));
            h = Math.max(h, berm);
        }
        if (version==3 && kind!=Kind.FOLDED_RIDGE) {
            // Concentrate the new divide at one end; leave room for the original dune coast,
            // crater or wave-cut bluff across the rest of the island.
            float crest = ridge.height((a-0.42f*hand)*1.75f, (b+0.12f+0.11f*warpA)*1.20f);
            float highland = smooth(shore/(0.40f*minor))*(6+peak*crest);
            if (highland>h) { h=highland; skin=Skin.ORDINARY; }
        }
        return new SurvivalIsland.Ground(sea+Math.max(shore*0.023f,h),shore,fetch,u,v,kind,skin);
    }

    private float fbm2(float x, float z, int lane) {
        return 0.67f * n(x, z, lane) + 0.33f * n(x * 2.08f + 1.7f, z * 2.08f - 1.3f, lane + 31);
    }

    private float n(float x,float z,int lane){
        int ix=(int)Math.floor(x),iz=(int)Math.floor(z);float fx=smooth(x-ix),fz=smooth(z-iz);
        return lerp(lerp(hash(ix,iz,lane),hash(ix+1,iz,lane),fx),lerp(hash(ix,iz+1,lane),hash(ix+1,iz+1,lane),fx),fz);
    }
    private float hash(int x,int z,int lane){
        int v=salt ^ x*0x7feb352d ^ z*0x846ca68b ^ lane*0x9e3779b9;
        v=(v ^ v>>>16)*0x7feb352d;v=(v ^ v>>>15)*0x846ca68b;
        return ((v ^ v>>>16)>>>8)/8388608f-1;
    }
    private static float band(float distance,float width){return smooth(1-Math.abs(distance)/width);}
    private static float sin(float v){return (float)Math.sin(v);}
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private static float smooth(float v){float k=Math.clamp(v,0,1);return k*k*(3-2*k);}
}
