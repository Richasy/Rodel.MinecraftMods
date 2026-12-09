package dev.richasy.terravista.terrain.landscape;

/** A whole passage is decided once, before any of its chunks generate. Both legs share a landing. */
public record CaveGallery(Leg main, Leg outlet, DeepSystem deep) {
    public CaveGallery(Leg main, Leg outlet) {
        this(main, outlet, null);
    }

    public CaveGallery withDeep(DeepSystem deep) {
        return new CaveGallery(main, outlet, deep);
    }

    public record Leg(float x, float y, float z, float dx, float dz, float length,
                      float endFloor, float mouthWidth, float scale, float bend, float approachY,float roofCap) {
        public Leg(float x,float y,float z,float dx,float dz,float length,float endFloor,float mouthWidth,float scale,float bend,float approachY){
            this(x,y,z,dx,dz,length,endFloor,mouthWidth,scale,bend,approachY,12);
        }
        public float offset(float t) {
            float u = unit((t - 9) / (length - 9));
            float sine = (float) Math.sin(Math.PI * u);
            return bend * sine * sine * (0.4f + 0.6f * (float) Math.sin(2 * Math.PI * u));
        }

        public float xAt(float t) { return x + dx * t - dz * offset(t); }
        public float zAt(float t) { return z + dz * t + dx * offset(t); }

        public float floor(float t) {
            if (t <= 0) return y - 2.5f - 0.08f * t;
            float end = y - 5.5f - length * 0.18f;
            return y - 2.5f - 0.18f * t - 3 * smooth(t / 24)
                    + (endFloor - end) * smooth((t - 12) / (length - 12));
        }

        private float hall(float t) {
            float u = t / length;
            return Math.max(bell((u - 0.44f) / 0.19f) * 0.7f, bell((u - 0.88f) / 0.22f));
        }

        public float width(float t) {
            float k = smooth((t - 7) / 18);
            return mouthWidth + k * (2.6f + 1.8f * scale + (3.4f + 10 * scale) * hall(t) - mouthWidth);
        }

        public float height(float t) {
            return 5.8f + smooth(t / 24) * (-1.6f + 2.8f * scale + (3 + 9 * scale) * hall(t));
        }

        public Section section(float bx, float bz) {
            float along = (bx - x) * dx + (bz - z) * dz;
            if (along < -10 - mouthWidth || along > length + 19) return null;
            float cross = -(bx - x) * dz + (bz - z) * dx;
            if (Math.abs(cross) > 20 + Math.abs(bend)) return null;
            float t = Math.clamp(along, -10, length);
            float s = cross - offset(t);
            float w = width(t);
            float fringe = smooth((Math.abs(s) - 2.2f) / 4) * smooth(t / 18);
            float joint = (float) Math.sin(t * 0.19f + s * 0.24f + bend);
            w *= 1 + 0.13f * fringe * joint;
            float lateral = (s * s + (along - t) * (along - t)) / (w * w);
            if (lateral >= 1) return null;
            float root = (float) Math.sqrt(1 - lateral);
            float h = height(t), bottom = floor(t) + h * 0.39f * (1 - root) + fringe * (0.6f + 0.6f * joint);
            float top = bottom + h * root + fringe * joint;
            if (scale > 0.50f && Math.abs(s) > 3) {
                float tt = (t / length - 0.88f) * length / (2.6f + scale);
                float ss = (s - Math.copySign(w * 0.53f, s)) / (1.7f + scale);
                float shoulder = smooth((tt * tt + ss * ss - 0.36f) / 2.5f);
                top = bottom + (top - bottom) * shoulder;
            }
            if (top < bottom + 0.5f) return null;
            return new Section(bottom, top, 1 - smooth(t / 24), t < 10 ? -12 : Math.min(roofCap, (t - 10) * 0.42f),
                    Math.abs(s) < 2.2f && along >= -9 && along <= length);
        }
    }

    public record Section(float floor, float ceiling, float lip, float roof, boolean spine) {
        public float top(float surface, float shift) { return Math.min(ceiling + lip * shift, surface - roof); }

        public float air(int y, int surface, float shift) {
            return Math.clamp(Math.max(floor + lip * shift - y, y - top(surface, shift)) / 3, -1, 1);
        }

        public float bench(int y, float shift) {
            if (!spine) return -1;
            float below = floor + lip * shift - y;
            return Math.clamp(Math.min(below + 0.1f, 3 - below), -1, 1);
        }
    }

    /** A carved deep section beneath the surface cap: ramp, vaulted hub or radial breakout arm. */
    public record DeepSection(float floor, float ceiling, float roof, boolean spine, boolean ramp, DeepSection other) {
        public DeepSection(float floor, float ceiling, float roof, boolean spine, boolean ramp) {
            this(floor, ceiling, roof, spine, ramp, null);
        }

        public float top(float surface) { return Math.min(ceiling, surface - roof); }

        public float air(int y, int surface) {
            float d = Math.clamp(Math.max(floor - y, y - top(surface)) / 3, -1, 1);
            return other == null ? d : Math.min(d, other.air(y, surface));
        }

        public float bench(int y) {
            float b = -1;
            if (spine) {
                float below = floor - y;
                b = Math.clamp(Math.min(below + 0.1f, 3.2f - below), -1, 1);
            }
            return other == null ? b : Math.max(b, other.bench(y));
        }

        public boolean hasRamp() {
            return ramp || (other != null && other.hasRamp());
        }

        public static DeepSection merge(DeepSection a, DeepSection b) {
            if (a == null) return b;
            if (b == null) return a;
            // Only coalesce sections that actually intersect vertically; vertically separated
            // levels (e.g. an upper spiral ramp passing above a deep hub or arm) must remain
            // independent rock-separated layers rather than fusing into a vertical chasm.
            if (a.other == null && b.other == null && a.ceiling >= b.floor - 2 && b.ceiling >= a.floor - 2) {
                return new DeepSection(Math.min(a.floor, b.floor), Math.max(a.ceiling, b.ceiling),
                        Math.min(a.roof, b.roof), a.spine || b.spine, a.ramp || b.ramp, null);
            }
            return new DeepSection(a.floor, a.ceiling, a.roof, a.spine, a.ramp, merge(a.other, b));
        }
    }

    /**
     * A walkable curving descent from an upper gallery landing all the way down into a vaulted
     * deep mega-cavern hub with natural pillars and radiating arms that breach deep noise caves.
     */
    public record DeepSystem(float startX, float startY, float startZ,
                             float startRoof,
                             float centerX, float centerZ,
                             float radius, float startAngle, float turn, float sweep,
                             float wobbleAmp, float phase,
                             float hubX, float hubY, float hubZ,
                             float hubRadius, float hubHeight,
                             float[] pillarX, float[] pillarZ, float[] pillarR,
                             Arm[] arms,
                             float minX, float maxX, float minZ, float maxZ,
                             Archetype archetype, int salt,
                             float axisX, float axisZ, float hubMinorRadius,
                             float lobeX, float lobeY, float lobeZ, float lobeRadius, float lobeHeight,
                             float[] spineX, float[] spineY, float[] spineZ, float[] spineW, float[] spineH) {
        public enum Archetype {
            LEGACY_HELIX, SWITCHBACK_RIFT, KARST_TIERED_GALLERY, COLLAPSED_SINK_VAULT, BASALT_LAVA_TUBE
        }

        public record Arm(float x, float y, float z, float dx, float dz, float length,
                          float endY, float width, float height, float bend, float phase, int salt) {
            public Arm(float x, float y, float z, float dx, float dz, float length,
                       float endY, float width, float height, float bend, float phase) {
                this(x, y, z, dx, dz, length, endY, width, height, bend, phase, 0);
            }

            public DeepSection section(float bx, float bz) {
                float along = (bx - x) * dx + (bz - z) * dz;
                if (along < -6 || along > length + 8) return null;
                float cross = -(bx - x) * dz + (bz - z) * dx;
                if (Math.abs(cross) > width + Math.abs(bend) + 7) return null;
                float t = Math.clamp(along, 0, length);
                float u = t / length;
                float offset = bend * (float) Math.sin(Math.PI * u) * (float) Math.sin(Math.PI * u + phase);
                float s = cross - offset;
                float rough = salt != 0 ? noise2(bx / 13f, bz / 13f, salt, 1) * 0.24f + noise2(bx / 5.5f, bz / 5.5f, salt, 2) * 0.10f : 0;
                float w = width * (0.85f + 0.35f * (float) Math.sin(u * 5.2f + phase) + rough);
                float endCap = along - t;
                float lateral = (s * s + endCap * endCap) / (w * w);
                if (lateral >= 1) return null;
                float root = (float) Math.sqrt(1 - lateral);
                float floor = y + (endY - y) * smooth(u) + 1.1f * (float) Math.sin(t * 0.14f + phase) * smooth(u);
                float h = height * (0.88f + 0.28f * (float) Math.sin(u * 4.1f + phase) + rough * 0.65f);
                float bottom = floor + h * 0.24f * (1 - root);
                float top = bottom + h * root;
                if (top < bottom + 1.0f) return null;
                return new DeepSection(bottom, top, 14, Math.abs(s) < 2.2f && along >= 0 && along <= length, false);
            }

            public float bias(float bx, float bz) {
                float along = (bx - x) * dx + (bz - z) * dz;
                if (along < -12 || along > length + 26) return 0;
                float t = Math.clamp(along, 0, length);
                float u = t / length;
                float offset = bend * (float) Math.sin(Math.PI * u) * (float) Math.sin(Math.PI * u + phase);
                float px = x + dx * t - dz * offset;
                float pz = z + dz * t + dx * offset;
                float dist = (float) Math.hypot(bx - px, bz - pz);
                if (dist >= 26) return 0;
                // Applied after squeeze(), where solid rock sits around +0.08..+0.20; a subtle
                // bias opens nearby noise tunnels naturally without dissolving solid rock walls.
                return 0.065f * smooth(1 - dist / 26f) * smooth(along / 18f);
            }
        }

        public static DeepSystem create(Leg main, float anchorX, float anchorZ, float preferredRadius, int seed, int minWorldY) {
            return create(main, anchorX, anchorZ, preferredRadius, seed, minWorldY, 5, 0.5f, false);
        }

        public static DeepSystem create(Leg main, float anchorX, float anchorZ, float preferredRadius,
                                        int seed, int minWorldY, int version, float carbonate, boolean volcanic) {
            if (version >= 6) {
                return createOrganic(main, anchorX, anchorZ, preferredRadius, seed, minWorldY, carbonate, volcanic);
            }
            float length = main.length();
            float startX = main.xAt(length);
            float startZ = main.zAt(length);
            float startY = main.endFloor();
            float tx = startX - main.xAt(Math.max(0, length - 2));
            float tz = startZ - main.zAt(Math.max(0, length - 2));
            float tLen = (float) Math.hypot(tx, tz);
            if (tLen < 0.01f) { tx = main.dx(); tz = main.dz(); }
            else { tx /= tLen; tz /= tLen; }
            // If the upper gallery ended heading away from the island/mountain core, pivot out of
            // the rear chamber toward the core so the ramp immediately descends beneath thicker ground.
            float toAnchorX = anchorX - startX, toAnchorZ = anchorZ - startZ;
            float toAnchorLen = (float) Math.hypot(toAnchorX, toAnchorZ);
            if (toAnchorLen > 12 && tx * toAnchorX + tz * toAnchorZ < 0) {
                float ax = toAnchorX / toAnchorLen, az = toAnchorZ / toAnchorLen;
                // Blend cleanly (~90..135 deg) from the rear chamber rather than doubling straight back over the gallery.
                float sideSign = (tx * az - tz * ax) >= 0 ? 1f : -1f;
                float px = -sideSign * tz, pz = sideSign * tx;
                float bx = ax * 0.65f + px * 0.35f, bz = az * 0.65f + pz * 0.35f;
                float bLen = (float) Math.hypot(bx, bz);
                if (bLen > 0.01f) { tx = bx / bLen; tz = bz / bLen; }
            }

            int floorLimit = Math.max(minWorldY + 26, -36);
            float targetHubY = Math.max(floorLimit, -20 - 14 * hash01(seed, 1));
            float neededDrop = Math.max(36, startY - targetHubY);
            float minRadiusForDepth = neededDrop / (5.25f * 0.46f);
            float radius = Math.clamp(Math.max(preferredRadius, minRadiusForDepth), 30, 76);
            // Choose spiral handedness so the helix center stays closer to the island/mountain anchor.
            float leftCx = startX - tz * radius, leftCz = startZ + tx * radius;
            float rightCx = startX + tz * radius, rightCz = startZ - tx * radius;
            float leftDist = square(leftCx - anchorX) + square(leftCz - anchorZ);
            float rightDist = square(rightCx - anchorX) + square(rightCz - anchorZ);
            float turn = leftDist <= rightDist ? 1f : -1f;
            float cx = turn > 0 ? leftCx : rightCx;
            float cz = turn > 0 ? leftCz : rightCz;
            float startAngle = (float) Math.atan2(startZ - cz, startX - cx);

            float maxDrop = radius * 5.25f * 0.48f;
            float hubY = Math.max(targetHubY, startY - maxDrop);
            float drop = Math.max(36, startY - hubY);
            float sweep = Math.clamp(drop / (radius * 0.41f), 3.2f, 5.25f);
            float wobbleAmp = 2.6f + 2.2f * hash01(seed, 2);
            float phase = (float) (hash01(seed, 3) * Math.PI * 2);

            float endAngle = startAngle + turn * sweep;
            float endX = cx + radius * (float) Math.cos(endAngle);
            float endZ = cz + radius * (float) Math.sin(endAngle);
            float endDx = -turn * (float) Math.sin(endAngle);
            float endDz = turn * (float) Math.cos(endAngle);

            float hubRadius = 24 + 10 * hash01(seed, 4);
            float hubHeight = 17 + 8 * hash01(seed, 5);
            float hubX = endX + endDx * (hubRadius * 0.62f);
            float hubZ = endZ + endDz * (hubRadius * 0.62f);

            float entryDir = (float) Math.atan2(endZ - hubZ, endX - hubX);
            float[] pillarX = new float[3], pillarZ = new float[3], pillarR = new float[3];
            for (int i = 0; i < 3; i++) {
                float pa = entryDir + 1.45f + i * 1.65f + (hash01(seed, 10 + i) - 0.5f) * 0.45f;
                float pr = hubRadius * (0.40f + 0.22f * hash01(seed, 14 + i));
                pillarX[i] = hubX + pr * (float) Math.cos(pa);
                pillarZ[i] = hubZ + pr * (float) Math.sin(pa);
                pillarR[i] = 2.5f + 1.7f * hash01(seed, 18 + i);
            }

            Arm[] arms = new Arm[3];
            float outward = entryDir + (float) Math.PI;
            float[] spread = {-0.95f, 0.0f, 0.95f};
            for (int i = 0; i < 3; i++) {
                float aa = outward + spread[i] + (hash01(seed, 22 + i) - 0.5f) * 0.34f;
                float adx = (float) Math.cos(aa), adz = (float) Math.sin(aa);
                float ax = hubX + adx * (hubRadius * 0.55f);
                float az = hubZ + adz * (hubRadius * 0.55f);
                float armLen = 58 + 20 * hash01(seed, 26 + i);
                float armEndY = Math.clamp(hubY + (hash01(seed, 30 + i) - 0.55f) * 20, Math.max(minWorldY + 20, -44), -12);
                float armW = 4.6f + 2.4f * hash01(seed, 34 + i);
                float armH = 6.5f + 3.8f * hash01(seed, 38 + i);
                float armBend = (hash01(seed, 42 + i) - 0.5f) * 18;
                arms[i] = new Arm(ax, hubY, az, adx, adz, armLen, armEndY, armW, armH, armBend, hash01(seed, 46 + i) * 6.28f);
            }

            float halo = hubRadius + 84;
            float minX = Math.min(cx - radius - wobbleAmp - 16, hubX - halo);
            float maxX = Math.max(cx + radius + wobbleAmp + 16, hubX + halo);
            float minZ = Math.min(cz - radius - wobbleAmp - 16, hubZ - halo);
            float maxZ = Math.max(cz + radius + wobbleAmp + 16, hubZ + halo);
            for (var arm : arms) {
                float ex = arm.x + arm.dx * arm.length, ez = arm.z + arm.dz * arm.length;
                float pad = arm.width + Math.abs(arm.bend) + 30;
                minX = Math.min(minX, Math.min(arm.x, ex) - pad);
                maxX = Math.max(maxX, Math.max(arm.x, ex) + pad);
                minZ = Math.min(minZ, Math.min(arm.z, ez) - pad);
                maxZ = Math.max(maxZ, Math.max(arm.z, ez) + pad);
            }
            float startRoof = Math.min(12, Math.max(4, main.roofCap()));
            return new DeepSystem(startX, startY, startZ, startRoof, cx, cz, radius, startAngle, turn, sweep,
                    wobbleAmp, phase, hubX, hubY, hubZ, hubRadius, hubHeight, pillarX, pillarZ, pillarR, arms,
                    minX, maxX, minZ, maxZ, Archetype.LEGACY_HELIX, 0, 1, 0, hubRadius,
                    hubX, hubY, hubZ, 0, 0, null, null, null, null, null);
        }

        private static DeepSystem createOrganic(Leg main, float anchorX, float anchorZ, float preferredRadius,
                                                int seed, int minWorldY, float carbonate, boolean volcanic) {
            float length = main.length();
            float startX = main.xAt(length);
            float startZ = main.zAt(length);
            float startY = main.endFloor();
            float tx = startX - main.xAt(Math.max(0, length - 2));
            float tz = startZ - main.zAt(Math.max(0, length - 2));
            float tLen = (float) Math.hypot(tx, tz);
            if (tLen < 0.01f) { tx = main.dx(); tz = main.dz(); }
            else { tx /= tLen; tz /= tLen; }
            float inDx = tx, inDz = tz;

            float toAnchorX = anchorX - startX, toAnchorZ = anchorZ - startZ;
            float toAnchorLen = (float) Math.hypot(toAnchorX, toAnchorZ);
            if (toAnchorLen > 12 && tx * toAnchorX + tz * toAnchorZ < 0) {
                float ax = toAnchorX / toAnchorLen, az = toAnchorZ / toAnchorLen;
                float sideSign = (tx * az - tz * ax) >= 0 ? 1f : -1f;
                float px = -sideSign * tz, pz = sideSign * tx;
                float bx = ax * 0.65f + px * 0.35f, bz = az * 0.65f + pz * 0.35f;
                float bLen = (float) Math.hypot(bx, bz);
                if (bLen > 0.01f) { tx = bx / bLen; tz = bz / bLen; }
            }

            float pick = hash01(seed, 71);
            Archetype archetype;
            if (volcanic) {
                archetype = pick < 0.68f ? Archetype.BASALT_LAVA_TUBE : Archetype.SWITCHBACK_RIFT;
            } else if (carbonate > 0.62f) {
                archetype = pick < 0.52f ? Archetype.KARST_TIERED_GALLERY
                        : pick < 0.78f ? Archetype.COLLAPSED_SINK_VAULT : Archetype.SWITCHBACK_RIFT;
            } else {
                archetype = pick < 0.28f ? Archetype.SWITCHBACK_RIFT
                        : pick < 0.56f ? Archetype.KARST_TIERED_GALLERY
                        : pick < 0.80f ? Archetype.COLLAPSED_SINK_VAULT : Archetype.BASALT_LAVA_TUBE;
            }

            int floorLimit = Math.max(minWorldY + 26, -38);
            float targetHubY = Math.max(floorLimit, -20 - 15 * hash01(seed, 1));
            float neededDrop = Math.max(36, startY - targetHubY);
            float minHoriz = neededDrop / 0.41f;
            float baseR = Math.clamp(Math.max(preferredRadius, minHoriz / 4.8f), 30, 76);
            float leftCx = startX - tz * baseR, leftCz = startZ + tx * baseR;
            float rightCx = startX + tz * baseR, rightCz = startZ - tx * baseR;
            float turn = (square(leftCx - anchorX) + square(leftCz - anchorZ))
                    <= (square(rightCx - anchorX) + square(rightCz - anchorZ)) ? 1f : -1f;
            float sideX = -turn * tz, sideZ = turn * tx; // unit vector pointing toward the anchor side
            float phase = (float) (hash01(seed, 3) * Math.PI * 2);
            float wobbleAmp = 2.5f + 2.5f * hash01(seed, 2);

            int stations = 33;
            float[] sx = new float[stations], sy = new float[stations], sz = new float[stations];
            float[] sw = new float[stations], sh = new float[stations];
            float cx = startX + sideX * baseR, cz = startZ + sideZ * baseR;
            float startAngle = (float) Math.atan2(startZ - cz, startX - cx);
            float sweep = Math.clamp(minHoriz / baseR, 2.8f, 5.15f);

            if (archetype == Archetype.SWITCHBACK_RIFT) {
                // Two or three geological fault switchback legs linked by wide hairpin overlook balconies.
                boolean threeLegs = minHoriz > 132f;
                float bendR = Math.clamp(12f + 4f * hash01(seed, 72), 11f, 16f);
                float skew = (hash01(seed, 73) - 0.5f) * 0.24f;
                if (!threeLegs) {
                    float legLen = Math.max(38f, (minHoriz - (float) Math.PI * bendR) * 0.54f);
                    float l1 = legLen * (0.90f + 0.14f * hash01(seed, 74));
                    float l2 = legLen * (1.02f + 0.16f * hash01(seed, 75));
                    float p1x = startX + tx * l1, p1z = startZ + tz * l1;
                    float arcCx = p1x + sideX * bendR, arcCz = p1z + sideZ * bendR;
                    float arcStart = (float) Math.atan2(p1z - arcCz, p1x - arcCx);
                    float arcTurn = turn * ((float) Math.PI * (0.88f + skew * 0.35f));
                    float p2x = arcCx + bendR * (float) Math.cos(arcStart + arcTurn);
                    float p2z = arcCz + bendR * (float) Math.sin(arcStart + arcTurn);
                    float t2x = -turn * (float) Math.sin(arcStart + arcTurn);
                    float t2z = turn * (float) Math.cos(arcStart + arcTurn);
                    for (int i = 0; i < stations; i++) {
                        float u = i / (float) (stations - 1);
                        float x, z, balcony = 0;
                        if (i <= 12) {
                            float f = i / 12f;
                            float drift = 2.4f * (float) Math.sin(Math.PI * f) * (float) Math.sin(f * 3.1f + phase);
                            x = startX + tx * (l1 * f) + sideX * drift;
                            z = startZ + tz * (l1 * f) + sideZ * drift;
                        } else if (i <= 20) {
                            float f = (i - 12) / 8f;
                            float ang = arcStart + arcTurn * f;
                            float rr = bendR + 1.5f * (float) Math.sin(Math.PI * f);
                            x = arcCx + rr * (float) Math.cos(ang);
                            z = arcCz + rr * (float) Math.sin(ang);
                            balcony = (float) Math.sin(Math.PI * f);
                        } else {
                            float f = (i - 20) / 12f;
                            float drift = 3.2f * (float) Math.sin(Math.PI * f) * (float) Math.cos(f * 2.8f + phase);
                            float s2x = -turn * t2z, s2z = turn * t2x;
                            x = p2x + t2x * (l2 * f) + s2x * drift;
                            z = p2z + t2z * (l2 * f) + s2z * drift;
                        }
                        sx[i] = x; sz[i] = z;
                        sw[i] = 4.0f + 2.9f * balcony + 0.8f * (float) Math.sin(u * 11f + phase);
                        sh[i] = 6.5f + 4.4f * balcony + 1.1f * (float) Math.cos(u * 9f + phase);
                    }
                } else {
                    float legLen = Math.max(40f, (minHoriz - 2f * (float) Math.PI * bendR) / 2.85f);
                    float l1 = legLen * 0.94f, l2 = legLen * 1.02f, l3 = legLen * 1.04f;
                    float p1x = startX + tx * l1, p1z = startZ + tz * l1;
                    float c1x = p1x + sideX * bendR, c1z = p1z + sideZ * bendR;
                    float a1s = (float) Math.atan2(p1z - c1z, p1x - c1x);
                    float a1t = turn * ((float) Math.PI * (0.92f + skew * 0.25f));
                    float p2x = c1x + bendR * (float) Math.cos(a1s + a1t);
                    float p2z = c1z + bendR * (float) Math.sin(a1s + a1t);
                    float t2x = -turn * (float) Math.sin(a1s + a1t), t2z = turn * (float) Math.cos(a1s + a1t);
                    float p3x = p2x + t2x * l2, p3z = p2z + t2z * l2;
                    float s2x = turn * t2z, s2z = -turn * t2x; // reverse hairpin turns back the opposite way
                    float c2x = p3x + s2x * bendR, c2z = p3z + s2z * bendR;
                    float a2s = (float) Math.atan2(p3z - c2z, p3x - c2x);
                    float a2t = -turn * ((float) Math.PI * (0.86f - skew * 0.25f));
                    float p4x = c2x + bendR * (float) Math.cos(a2s + a2t);
                    float p4z = c2z + bendR * (float) Math.sin(a2s + a2t);
                    float t3x = turn * (float) Math.sin(a2s + a2t), t3z = -turn * (float) Math.cos(a2s + a2t);
                    for (int i = 0; i < stations; i++) {
                        float u = i / (float) (stations - 1);
                        float x, z, balcony = 0;
                        if (i <= 7) {
                            float f = i / 7f;
                            x = startX + tx * (l1 * f) + sideX * (2.0f * (float) Math.sin(Math.PI * f));
                            z = startZ + tz * (l1 * f) + sideZ * (2.0f * (float) Math.sin(Math.PI * f));
                        } else if (i <= 12) {
                            float f = (i - 7) / 5f;
                            float ang = a1s + a1t * f;
                            x = c1x + bendR * (float) Math.cos(ang);
                            z = c1z + bendR * (float) Math.sin(ang);
                            balcony = (float) Math.sin(Math.PI * f);
                        } else if (i <= 20) {
                            float f = (i - 12) / 8f;
                            x = p2x + t2x * (l2 * f) + s2x * (2.2f * (float) Math.sin(Math.PI * f));
                            z = p2z + t2z * (l2 * f) + s2z * (2.2f * (float) Math.sin(Math.PI * f));
                        } else if (i <= 25) {
                            float f = (i - 20) / 5f;
                            float ang = a2s + a2t * f;
                            x = c2x + bendR * (float) Math.cos(ang);
                            z = c2z + bendR * (float) Math.sin(ang);
                            balcony = (float) Math.sin(Math.PI * f);
                        } else {
                            float f = (i - 25) / 7f;
                            x = p4x + t3x * (l3 * f);
                            z = p4z + t3z * (l3 * f);
                        }
                        sx[i] = x; sz[i] = z;
                        sw[i] = 4.0f + 2.8f * balcony + 0.7f * (float) Math.sin(u * 13f + phase);
                        sh[i] = 6.5f + 4.2f * balcony + 1.0f * (float) Math.cos(u * 11f + phase);
                    }
                }
            } else if (archetype == Archetype.KARST_TIERED_GALLERY) {
                // Subterranean karst river canyon: open S-meander on lowlands/islands, or two-tier
                // folded meander (upper stream canyon -> mid dissolution gallery -> lower return meander) under high peaks.
                if (minHoriz <= 245f) {
                    // Depart cleanly along (tx, tz) with only a slight lean toward anchor, and swing the first
                    // meander bend away from the incoming upper leg so the descending canyon never undercuts it.
                    float fx = tx * 0.94f + sideX * 0.34f, fz = tz * 0.94f + sideZ * 0.34f;
                    float fLen = (float) Math.hypot(fx, fz);
                    if (fLen > 0.01f) { fx /= fLen; fz /= fLen; } else { fx = tx; fz = tz; }
                    float px = -turn * fz, pz = turn * fx;
                    float awaySign = (px * inDx + pz * inDz) >= 0 ? 1f : -1f;
                    float chord = Math.clamp(minHoriz * 0.58f, 72f, 126f);
                    float waves = minHoriz > 185f ? 1.25f : 1.00f;
                    float targetSway = (float) Math.sqrt(Math.max(0f, minHoriz * minHoriz * 1.12f - chord * chord)) / (waves * 4f);
                    float amp = Math.clamp(Math.max(22f, targetSway) + 4f * hash01(seed, 76), 22f, 44f);
                    for (int i = 0; i < stations; i++) {
                        float u = i / (float) (stations - 1);
                        float leadIn = smooth(u / 0.24f);
                        float env = leadIn * (float) Math.sin(Math.PI * u);
                        float sway = awaySign * amp * env * (float) Math.sin(waves * 2f * Math.PI * u)
                                + 3.5f * leadIn * (float) Math.sin(Math.PI * u) * (float) Math.cos(u * 7.5f + phase);
                        float forward = chord * u + 4.5f * (float) Math.sin(Math.PI * u);
                        sx[i] = startX + fx * forward + px * sway;
                        sz[i] = startZ + fz * forward + pz * sway;
                        float grotto = Math.max(bell((u - 0.32f) / 0.10f), bell((u - 0.68f) / 0.11f));
                        sw[i] = 4.0f + 4.2f * grotto + 0.9f * (float) Math.sin(u * 14f + phase);
                        sh[i] = 6.2f + 4.4f * grotto + 1.0f * (float) Math.cos(u * 11f + phase);
                    }
                } else {
                    float turnR = 22f + 5f * hash01(seed, 76);
                    float reach = Math.clamp((minHoriz - (float) Math.PI * turnR) * 0.46f, 88f, 150f);
                    float amp = 14f + 5f * hash01(seed, 91);
                    float p1x = startX + tx * reach, p1z = startZ + tz * reach;
                    float ccX = p1x + sideX * turnR, ccZ = p1z + sideZ * turnR;
                    float cStart = (float) Math.atan2(p1z - ccZ, p1x - ccX);
                    float cAng = turn * (float) Math.PI;
                    float p2x = ccX + turnR * (float) Math.cos(cStart + cAng);
                    float p2z = ccZ + turnR * (float) Math.sin(cStart + cAng);
                    for (int i = 0; i < stations; i++) {
                        float u = i / (float) (stations - 1);
                        float x, z, grotto = 0;
                        if (i <= 12) {
                            float f = i / 12f;
                            float sway = amp * (float) Math.sin(Math.PI * f) * (float) Math.sin(2f * Math.PI * f);
                            x = startX + tx * (reach * f) + sideX * sway;
                            z = startZ + tz * (reach * f) + sideZ * sway;
                            grotto = bell((f - 0.52f) / 0.18f);
                        } else if (i <= 19) {
                            float f = (i - 12) / 7f;
                            float ang = cStart + cAng * f;
                            x = ccX + turnR * (float) Math.cos(ang);
                            z = ccZ + turnR * (float) Math.sin(ang);
                            grotto = (float) Math.sin(Math.PI * f);
                        } else {
                            float f = (i - 19) / 13f;
                            float sway = amp * (float) Math.sin(Math.PI * f) * (float) Math.sin(2f * Math.PI * f + 0.6f);
                            x = p2x - tx * (reach * 0.96f * f) + sideX * sway;
                            z = p2z - tz * (reach * 0.96f * f) + sideZ * sway;
                            grotto = bell((f - 0.50f) / 0.18f);
                        }
                        sx[i] = x; sz[i] = z;
                        sw[i] = 4.1f + 4.3f * grotto + 0.8f * (float) Math.sin(u * 14f + phase);
                        sh[i] = 6.3f + 4.5f * grotto + 0.9f * (float) Math.cos(u * 11f + phase);
                    }
                }
            } else if (archetype == Archetype.COLLAPSED_SINK_VAULT) {
                // Rectilinear joint-controlled 3-leg (or 4-leg under high mountains) fracture gallery.
                boolean fourLegs = minHoriz > 255f;
                float leg = Math.clamp(minHoriz / (fourLegs ? 3.55f : 2.55f), 46f, 128f);
                float l1 = leg * (0.94f + 0.12f * hash01(seed, 72));
                float l2 = leg * (0.98f + 0.14f * hash01(seed, 73));
                float l3 = leg * (0.94f + 0.12f * hash01(seed, 74));
                float l4 = leg * (0.86f + 0.12f * hash01(seed, 92));
                float a1 = turn * (1.50f + 0.28f * hash01(seed, 75)); // ~86..102 deg
                float a2 = turn * (1.38f + 0.34f * hash01(seed, 76)); // ~79..98 deg
                float a3 = turn * (1.42f + 0.24f * hash01(seed, 93));
                float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float d2x = tx * c1 - tz * s1, d2z = tx * s1 + tz * c1;
                float c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
                float d3x = d2x * c2 - d2z * s2, d3z = d2x * s2 + d2z * c2;
                float c3 = (float) Math.cos(a3), s3 = (float) Math.sin(a3);
                float d4x = d3x * c3 - d3z * s3, d4z = d3x * s3 + d3z * c3;
                float p1x = startX + tx * l1, p1z = startZ + tz * l1;
                float p2x = p1x + d2x * l2, p2z = p1z + d2z * l2;
                float p3x = p2x + d3x * l3, p3z = p2z + d3z * l3;
                float n2x = -turn * d2z, n2z = turn * d2x;
                float n3x = -turn * d3z, n3z = turn * d3x;
                float n4x = -turn * d4z, n4z = turn * d4x;
                for (int i = 0; i < stations; i++) {
                    float u = i / (float) (stations - 1);
                    float x, z;
                    if (!fourLegs) {
                        if (i <= 10) {
                            float f = i / 10f;
                            float drift = 2.6f * (float) Math.sin(Math.PI * f);
                            x = startX + tx * (l1 * f) + sideX * drift;
                            z = startZ + tz * (l1 * f) + sideZ * drift;
                        } else if (i <= 21) {
                            float f = (i - 10) / 11f;
                            float drift = 3.0f * (float) Math.sin(Math.PI * f) * (float) Math.cos(f * 3.0f + phase);
                            x = p1x + d2x * (l2 * f) + n2x * drift;
                            z = p1z + d2z * (l2 * f) + n2z * drift;
                        } else {
                            float f = (i - 21) / 11f;
                            float drift = 2.8f * (float) Math.sin(Math.PI * f);
                            x = p2x + d3x * (l3 * f) + n3x * drift;
                            z = p2z + d3z * (l3 * f) + n3z * drift;
                        }
                    } else if (i <= 8) {
                        float f = i / 8f;
                        x = startX + tx * (l1 * f) + sideX * (2.4f * (float) Math.sin(Math.PI * f));
                        z = startZ + tz * (l1 * f) + sideZ * (2.4f * (float) Math.sin(Math.PI * f));
                    } else if (i <= 16) {
                        float f = (i - 8) / 8f;
                        x = p1x + d2x * (l2 * f) + n2x * (2.6f * (float) Math.sin(Math.PI * f));
                        z = p1z + d2z * (l2 * f) + n2z * (2.6f * (float) Math.sin(Math.PI * f));
                    } else if (i <= 24) {
                        float f = (i - 16) / 8f;
                        x = p2x + d3x * (l3 * f) + n3x * (2.6f * (float) Math.sin(Math.PI * f));
                        z = p2z + d3z * (l3 * f) + n3z * (2.6f * (float) Math.sin(Math.PI * f));
                    } else {
                        float f = (i - 24) / 8f;
                        x = p3x + d4x * (l4 * f) + n4x * (2.2f * (float) Math.sin(Math.PI * f));
                        z = p3z + d4z * (l4 * f) + n4z * (2.2f * (float) Math.sin(Math.PI * f));
                    }
                    sx[i] = x; sz[i] = z;
                    float hall1 = bell((u - 0.31f) / 0.09f);
                    float hall2 = bell((u - 0.66f) / 0.09f);
                    float chamber = Math.max(hall1, hall2 * 0.85f);
                    sw[i] = 4.1f + 4.6f * chamber + 0.8f * (float) Math.sin(u * 12f + phase);
                    sh[i] = 6.3f + 5.0f * chamber + 1.0f * (float) Math.cos(u * 9f + phase);
                }
                int[] elbows = fourLegs ? new int[]{8, 16, 24} : new int[]{10, 21};
                for (int elbow : elbows) {
                    sx[elbow] = 0.25f * sx[elbow - 1] + 0.50f * sx[elbow] + 0.25f * sx[elbow + 1];
                    sz[elbow] = 0.25f * sz[elbow - 1] + 0.50f * sz[elbow] + 0.25f * sz[elbow + 1];
                }
            } else {
                // BASALT_LAVA_TUBE: two (or three under high peaks) long straight-ish stepped volcanic chutes flanking lava-blister bends.
                float bendR = 19f + 6f * hash01(seed, 72);
                boolean threeChutes = minHoriz > 265f;
                if (!threeChutes) {
                    float bendAng = turn * (2.32f + 0.42f * hash01(seed, 73));
                    float chute = Math.clamp((minHoriz - bendR * Math.abs(bendAng)) * 0.54f, 46f, 128f);
                    float l1 = chute * (0.92f + 0.14f * hash01(seed, 74));
                    float l2 = chute * (1.02f + 0.14f * hash01(seed, 75));
                    float p1x = startX + tx * l1, p1z = startZ + tz * l1;
                    float bcX = p1x + sideX * bendR, bcZ = p1z + sideZ * bendR;
                    float bStart = (float) Math.atan2(p1z - bcZ, p1x - bcX);
                    float p2x = bcX + bendR * (float) Math.cos(bStart + bendAng);
                    float p2z = bcZ + bendR * (float) Math.sin(bStart + bendAng);
                    float t2x = -turn * (float) Math.sin(bStart + bendAng), t2z = turn * (float) Math.cos(bStart + bendAng);
                    float n2x = -turn * t2z, n2z = turn * t2x;
                    for (int i = 0; i < stations; i++) {
                        float u = i / (float) (stations - 1);
                        float x, z, blister = 0;
                        if (i <= 11) {
                            float f = i / 11f;
                            float sway = 3.2f * (float) Math.sin(Math.PI * f) * (float) Math.sin(f * 3.1f + phase);
                            x = startX + tx * (l1 * f) + sideX * sway;
                            z = startZ + tz * (l1 * f) + sideZ * sway;
                        } else if (i <= 20) {
                            float f = (i - 11) / 9f;
                            float ang = bStart + bendAng * f;
                            float rr = bendR + 2.2f * (float) Math.sin(Math.PI * f);
                            x = bcX + rr * (float) Math.cos(ang);
                            z = bcZ + rr * (float) Math.sin(ang);
                            blister = (float) Math.sin(Math.PI * f);
                        } else {
                            float f = (i - 20) / 12f;
                            float sway = 3.5f * (float) Math.sin(Math.PI * f) * (float) Math.cos(f * 2.7f + phase);
                            x = p2x + t2x * (l2 * f) + n2x * sway;
                            z = p2z + t2z * (l2 * f) + n2z * sway;
                        }
                        sx[i] = x; sz[i] = z;
                        sw[i] = 4.6f + 4.4f * blister + 0.7f * (float) Math.sin(u * 13f + phase);
                        sh[i] = 6.8f + 3.6f * blister + 0.8f * (float) Math.cos(u * 10f + phase);
                    }
                } else {
                    float bendAng = turn * (2.75f + 0.25f * hash01(seed, 73));
                    float chute = Math.clamp((minHoriz - 2f * bendR * Math.abs(bendAng)) / 2.75f, 68f, 134f);
                    float p1x = startX + tx * chute, p1z = startZ + tz * chute;
                    float c1x = p1x + sideX * bendR, c1z = p1z + sideZ * bendR;
                    float a1s = (float) Math.atan2(p1z - c1z, p1x - c1x);
                    float p2x = c1x + bendR * (float) Math.cos(a1s + bendAng);
                    float p2z = c1z + bendR * (float) Math.sin(a1s + bendAng);
                    float t2x = -turn * (float) Math.sin(a1s + bendAng), t2z = turn * (float) Math.cos(a1s + bendAng);
                    float p3x = p2x + t2x * chute, p3z = p2z + t2z * chute;
                    float s2x = turn * t2z, s2z = -turn * t2x;
                    float c2x = p3x + s2x * bendR, c2z = p3z + s2z * bendR;
                    float a2s = (float) Math.atan2(p3z - c2z, p3x - c2x);
                    float a2t = -bendAng * 0.88f;
                    float p4x = c2x + bendR * (float) Math.cos(a2s + a2t);
                    float p4z = c2z + bendR * (float) Math.sin(a2s + a2t);
                    float t3x = turn * (float) Math.sin(a2s + a2t), t3z = -turn * (float) Math.cos(a2s + a2t);
                    for (int i = 0; i < stations; i++) {
                        float u = i / (float) (stations - 1);
                        float x, z, blister = 0;
                        if (i <= 7) {
                            float f = i / 7f;
                            x = startX + tx * (chute * f);
                            z = startZ + tz * (chute * f);
                        } else if (i <= 12) {
                            float f = (i - 7) / 5f;
                            float ang = a1s + bendAng * f;
                            x = c1x + bendR * (float) Math.cos(ang);
                            z = c1z + bendR * (float) Math.sin(ang);
                            blister = (float) Math.sin(Math.PI * f);
                        } else if (i <= 20) {
                            float f = (i - 12) / 8f;
                            x = p2x + t2x * (chute * f);
                            z = p2z + t2z * (chute * f);
                        } else if (i <= 25) {
                            float f = (i - 20) / 5f;
                            float ang = a2s + a2t * f;
                            x = c2x + bendR * (float) Math.cos(ang);
                            z = c2z + bendR * (float) Math.sin(ang);
                            blister = (float) Math.sin(Math.PI * f);
                        } else {
                            float f = (i - 25) / 7f;
                            x = p4x + t3x * (chute * f);
                            z = p4z + t3z * (chute * f);
                        }
                        sx[i] = x; sz[i] = z;
                        sw[i] = 4.6f + 4.2f * blister + 0.7f * (float) Math.sin(u * 13f + phase);
                        sh[i] = 6.8f + 3.4f * blister + 0.8f * (float) Math.cos(u * 10f + phase);
                    }
                }
            }

            // Parameterize floor elevation by cumulative horizontal arc length to guarantee gentle walkable grades everywhere.
            float[] cumDist = new float[stations];
            for (int i = 1; i < stations; i++) {
                cumDist[i] = cumDist[i - 1] + (float) Math.hypot(sx[i] - sx[i - 1], sz[i] - sz[i - 1]);
            }
            float totalHoriz = Math.max(40f, cumDist[stations - 1]);
            float requiredHoriz = neededDrop / 0.45f;
            if (totalHoriz < requiredHoriz) {
                float stretch = Math.min(1.45f, requiredHoriz / totalHoriz);
                for (int i = 1; i < stations; i++) {
                    sx[i] = startX + (sx[i] - startX) * stretch;
                    sz[i] = startZ + (sz[i] - startZ) * stretch;
                    cumDist[i] *= stretch;
                }
                totalHoriz *= stretch;
            }
            float maxSafeDrop = totalHoriz * 0.47f;
            float hubY = Math.max(targetHubY, startY - maxSafeDrop);
            float drop = startY - hubY;
            for (int i = 0; i < stations; i++) {
                float f = cumDist[i] / totalHoriz;
                float ease;
                if (archetype == Archetype.BASALT_LAVA_TUBE) {
                    // Subtle stepped lava terraces while keeping instantaneous slope comfortably below 0.55.
                    ease = f - 0.012f * (float) Math.sin(f * Math.PI * 6f) * (float) Math.sin(Math.PI * f);
                } else {
                    ease = f * 0.88f + smooth(f) * 0.12f;
                }
                sy[i] = startY - drop * Math.clamp(ease, 0, 1);
            }

            float endX = sx[stations - 1], endZ = sz[stations - 1];
            float endDx = sx[stations - 1] - sx[stations - 2];
            float endDz = sz[stations - 1] - sz[stations - 2];
            float endLen = (float) Math.hypot(endDx, endDz);
            if (endLen < 0.01f) { endDx = tx; endDz = tz; } else { endDx /= endLen; endDz /= endLen; }

            float hubRadius, hubMinorRadius, hubHeight, axisX, axisZ;
            float lobeX = 0, lobeY = hubY, lobeZ = 0, lobeRadius = 0, lobeHeight = 0;
            float axisAng = (float) Math.atan2(endDz, endDx) + (hash01(seed, 77) - 0.5f) * 0.7f;
            axisX = (float) Math.cos(axisAng);
            axisZ = (float) Math.sin(axisAng);
            switch (archetype) {
                case SWITCHBACK_RIFT -> {
                    hubRadius = 32 + 10 * hash01(seed, 4);
                    hubMinorRadius = 15 + 5 * hash01(seed, 78);
                    hubHeight = 23 + 9 * hash01(seed, 5);
                }
                case KARST_TIERED_GALLERY -> {
                    hubRadius = 25 + 8 * hash01(seed, 4);
                    hubMinorRadius = hubRadius * (0.78f + 0.16f * hash01(seed, 78));
                    hubHeight = 18 + 7 * hash01(seed, 5);
                }
                case COLLAPSED_SINK_VAULT -> {
                    hubRadius = 28 + 9 * hash01(seed, 4);
                    hubMinorRadius = hubRadius * (0.82f + 0.15f * hash01(seed, 78));
                    hubHeight = 20 + 8 * hash01(seed, 5);
                }
                default -> { // BASALT_LAVA_TUBE
                    hubRadius = 29 + 8 * hash01(seed, 4);
                    hubMinorRadius = hubRadius * (0.72f + 0.16f * hash01(seed, 78));
                    hubHeight = 18 + 6 * hash01(seed, 5);
                }
            }
            float hubX = endX + endDx * (hubMinorRadius * 0.68f);
            float hubZ = endZ + endDz * (hubMinorRadius * 0.68f);
            float entryDir = (float) Math.atan2(endZ - hubZ, endX - hubX);

            if (archetype == Archetype.KARST_TIERED_GALLERY) {
                // Offset secondary side-grotto lobe creates a natural asymmetric twin-chamber karst cavern.
                float lobeAng = entryDir + (float) Math.PI + (hash01(seed, 79) > 0.5f ? 0.75f : -0.75f);
                float lobeDist = hubRadius * (0.76f + 0.18f * hash01(seed, 80));
                lobeX = hubX + (float) Math.cos(lobeAng) * lobeDist;
                lobeZ = hubZ + (float) Math.sin(lobeAng) * lobeDist;
                lobeY = Math.clamp(hubY + (hash01(seed, 81) > 0.5f ? 3.5f : -3.0f), floorLimit, -14);
                lobeRadius = 16 + 6 * hash01(seed, 82);
                lobeHeight = 14 + 6 * hash01(seed, 83);
            }

            // Irregular organic pillar clusters (1..5 pillars depending on archetype; never evenly spaced).
            int pillarCount = switch (archetype) {
                case SWITCHBACK_RIFT -> 1 + (hash01(seed, 84) > 0.45f ? 1 : 0);
                case KARST_TIERED_GALLERY -> 2 + (int) (hash01(seed, 84) * 3.5f); // 2..5
                case COLLAPSED_SINK_VAULT -> 1 + (int) (hash01(seed, 84) * 3.2f); // 1..4
                default -> 2 + (hash01(seed, 84) > 0.5f ? 1 : 0); // 2..3
            };
            float[] pillarX = new float[pillarCount], pillarZ = new float[pillarCount], pillarR = new float[pillarCount];
            for (int i = 0; i < pillarCount; i++) {
                float pa = entryDir + 1.25f + hash01(seed, 90 + i) * 3.9f;
                float radialFrac = 0.38f + 0.34f * hash01(seed, 100 + i);
                float prX = hubRadius * radialFrac * (float) Math.cos(pa);
                float prZ = hubMinorRadius * radialFrac * (float) Math.sin(pa);
                pillarX[i] = hubX + axisX * prX - axisZ * prZ;
                pillarZ[i] = hubZ + axisZ * prX + axisX * prZ;
                // Ensure no pillar crowds the ramp arrival landing.
                if (Math.hypot(pillarX[i] - endX, pillarZ[i] - endZ) < 10) {
                    pillarX[i] = hubX - (endX - hubX) * 0.45f + (hash01(seed, 110 + i) - 0.5f) * 8;
                    pillarZ[i] = hubZ - (endZ - hubZ) * 0.45f + (hash01(seed, 120 + i) - 0.5f) * 8;
                }
                if (Math.hypot(pillarX[i] - hubX, pillarZ[i] - hubZ) < 8.5f) {
                    float ox = pillarX[i] - hubX, oz = pillarZ[i] - hubZ;
                    float olen = Math.max(0.1f, (float) Math.hypot(ox, oz));
                    pillarX[i] = hubX + (ox / olen) * 9.5f;
                    pillarZ[i] = hubZ + (oz / olen) * 9.5f;
                }
                pillarR[i] = archetype == Archetype.SWITCHBACK_RIFT
                        ? 2.2f + 1.5f * hash01(seed, 18 + i)
                        : 2.0f + 2.6f * hash01(seed, 18 + i);
            }

            // Asymmetric variable breakout arms (2..5) at staggered elevations and curvatures.
            int armCount = switch (archetype) {
                case SWITCHBACK_RIFT -> 2 + (int) (hash01(seed, 85) * 2.4f); // 2..4
                case KARST_TIERED_GALLERY -> 3 + (int) (hash01(seed, 85) * 2.4f); // 3..5
                default -> 2 + (int) (hash01(seed, 85) * 2.6f); // 2..4
            };
            Arm[] arms = new Arm[armCount];
            float outward = entryDir + (float) Math.PI;
            for (int i = 0; i < armCount; i++) {
                float frac = armCount == 1 ? 0 : (i / (float) (armCount - 1) - 0.5f) * 2.35f;
                float aa = outward + frac + (hash01(seed, 22 + i) - 0.5f) * 0.55f;
                float adx = (float) Math.cos(aa), adz = (float) Math.sin(aa);
                boolean fromLobe = lobeRadius > 0 && i == armCount - 1;
                float ox = fromLobe ? lobeX : hubX;
                float oz = fromLobe ? lobeZ : hubZ;
                float oy = fromLobe ? lobeY : Math.clamp(hubY + (hash01(seed, 130 + i) - 0.4f) * 7f, floorLimit, -12);
                float launchR = fromLobe ? lobeRadius * 0.52f : Math.min(hubRadius, hubMinorRadius) * 0.55f;
                float armLen = 50 + 36 * hash01(seed, 26 + i);
                float armEndY = Math.clamp(oy + (hash01(seed, 30 + i) - 0.55f) * 22, Math.max(minWorldY + 20, -45), -10);
                float armW = 3.9f + 3.4f * hash01(seed, 34 + i);
                float armH = (archetype == Archetype.SWITCHBACK_RIFT ? 7.5f : 5.8f) + 4.8f * hash01(seed, 38 + i);
                float armBend = (hash01(seed, 42 + i) - 0.5f) * 24;
                arms[i] = new Arm(ox + adx * launchR, oy, oz + adz * launchR, adx, adz, armLen, armEndY,
                        armW, armH, armBend, hash01(seed, 46 + i) * 6.28f, seed ^ (i * 0x51F15E5));
            }

            float halo = Math.max(hubRadius, hubMinorRadius) + 88;
            float minX = hubX - halo, maxX = hubX + halo, minZ = hubZ - halo, maxZ = hubZ + halo;
            for (int i = 0; i < stations; i++) {
                float pad = sw[i] + 10;
                minX = Math.min(minX, sx[i] - pad); maxX = Math.max(maxX, sx[i] + pad);
                minZ = Math.min(minZ, sz[i] - pad); maxZ = Math.max(maxZ, sz[i] + pad);
            }
            if (lobeRadius > 0) {
                minX = Math.min(minX, lobeX - lobeRadius - 12); maxX = Math.max(maxX, lobeX + lobeRadius + 12);
                minZ = Math.min(minZ, lobeZ - lobeRadius - 12); maxZ = Math.max(maxZ, lobeZ + lobeRadius + 12);
            }
            for (var arm : arms) {
                float ex = arm.x + arm.dx * arm.length, ez = arm.z + arm.dz * arm.length;
                float pad = arm.width + Math.abs(arm.bend) + 30;
                minX = Math.min(minX, Math.min(arm.x, ex) - pad); maxX = Math.max(maxX, Math.max(arm.x, ex) + pad);
                minZ = Math.min(minZ, Math.min(arm.z, ez) - pad); maxZ = Math.max(maxZ, Math.max(arm.z, ez) + pad);
            }
            float startRoof = Math.min(12, Math.max(4, main.roofCap()));
            return new DeepSystem(startX, startY, startZ, startRoof, cx, cz, baseR, startAngle, turn, sweep,
                    wobbleAmp, phase, hubX, hubY, hubZ, hubRadius, hubHeight, pillarX, pillarZ, pillarR, arms,
                    minX, maxX, minZ, maxZ, archetype, seed, axisX, axisZ, hubMinorRadius,
                    lobeX, lobeY, lobeZ, lobeRadius, lobeHeight, sx, sy, sz, sw, sh);
        }

        public boolean containsBounds(float bx, float bz) {
            return bx >= minX && bx <= maxX && bz >= minZ && bz <= maxZ;
        }

        public float rampXAt(float u) {
            if (spineX != null) return sampleSpine(spineX, u);
            float delta = u * sweep;
            float angle = startAngle + turn * delta;
            float r = radius + wobbleAmp * (float) Math.sin(3 * delta + phase) * (float) Math.sin(Math.PI * u);
            return centerX + r * (float) Math.cos(angle);
        }

        public float rampZAt(float u) {
            if (spineZ != null) return sampleSpine(spineZ, u);
            float delta = u * sweep;
            float angle = startAngle + turn * delta;
            float r = radius + wobbleAmp * (float) Math.sin(3 * delta + phase) * (float) Math.sin(Math.PI * u);
            return centerZ + r * (float) Math.sin(angle);
        }

        public float rampFloorAt(float u) {
            if (spineY != null) return sampleSpine(spineY, u);
            float k = unit(u);
            // Keep grade bounded and gentle at top and bottom landings so the entire helix is walkable.
            float ease = k * 0.80f + smooth(k) * 0.20f;
            return startY + (hubY - startY) * ease;
        }

        private static float sampleSpine(float[] arr, float u) {
            float pos = Math.clamp(u, 0, 1) * (arr.length - 1);
            int i = Math.min(arr.length - 2, (int) pos);
            float f = pos - i;
            return arr[i] + (arr[i + 1] - arr[i]) * f;
        }

        public DeepSection section(float bx, float bz) {
            if (!containsBounds(bx, bz)) return null;
            DeepSection result = rampSection(bx, bz);
            result = DeepSection.merge(result, hubSection(bx, bz));
            if (lobeRadius > 0) result = DeepSection.merge(result, lobeSection(bx, bz));
            for (var arm : arms) result = DeepSection.merge(result, arm.section(bx, bz));
            return result;
        }

        private DeepSection rampSection(float bx, float bz) {
            if (spineX != null) return polylineRampSection(bx, bz);
            float rx = bx - centerX, rz = bz - centerZ;
            float rad = (float) Math.hypot(rx, rz);
            if (Math.abs(rad - radius) > wobbleAmp + 11) return null;
            float rawDelta = turn * ((float) Math.atan2(rz, rx) - startAngle);
            float twoPi = (float) (Math.PI * 2);
            float delta = ((rawDelta % twoPi) + twoPi) % twoPi;
            if (delta > twoPi - 0.22f) delta -= twoPi;
            if (delta < -0.14f || delta > sweep + 0.16f) return null;
            float clampedDelta = Math.clamp(delta, 0, sweep);
            float u = clampedDelta / sweep;
            float localR = radius + wobbleAmp * (float) Math.sin(3 * clampedDelta + phase) * (float) Math.sin(Math.PI * u);
            float side = rad - localR;
            float arcOvershoot = (delta - clampedDelta) * radius;
            float alcove = Math.max(bell((u - 0.36f) / 0.10f), bell((u - 0.70f) / 0.11f));
            float width = 4.0f + 0.9f * (float) Math.sin(5 * clampedDelta + phase) + 3.4f * alcove;
            float lateral = (side * side + arcOvershoot * arcOvershoot) / (width * width);
            if (lateral >= 1) return null;
            float root = (float) Math.sqrt(1 - lateral);
            float floor = rampFloorAt(u);
            float height = 6.0f + 2.6f * alcove + 0.8f * (float) Math.sin(7 * clampedDelta + phase);
            float ripple = smooth((Math.abs(side) - 2.1f) / 3.5f) * (float) Math.sin(clampedDelta * 9 + side * 0.45f);
            float bottom = floor + height * 0.25f * (1 - root) + 0.45f * ripple;
            float top = bottom + height * root + 0.7f * ripple;
            if (top < bottom + 1.0f) return null;
            boolean spine = Math.abs(side) < 2.4f && delta >= -0.08f && delta <= sweep + 0.08f;
            float roof = startRoof + (12 - startRoof) * smooth(u / 0.25f);
            return new DeepSection(bottom, top, roof, spine, true);
        }

        private DeepSection polylineRampSection(float bx, float bz) {
            DeepSection result = null;
            int count = spineX.length - 1;
            float rough = noise2(bx / 11f, bz / 11f, salt, 3) * 0.85f + noise2(bx / 4.5f, bz / 4.5f, salt, 4) * 0.35f;
            for (int i = 0; i < count; i++) {
                float ax = spineX[i], az = spineZ[i];
                float segX = spineX[i + 1] - ax, segZ = spineZ[i + 1] - az;
                float maxW = Math.max(spineW[i], spineW[i + 1]) + 2.5f;
                if (bx < Math.min(ax, spineX[i + 1]) - maxW || bx > Math.max(ax, spineX[i + 1]) + maxW
                        || bz < Math.min(az, spineZ[i + 1]) - maxW || bz > Math.max(az, spineZ[i + 1]) + maxW) continue;
                float lenSq = segX * segX + segZ * segZ;
                float f = lenSq < 0.0001f ? 0 : Math.clamp(((bx - ax) * segX + (bz - az) * segZ) / lenSq, 0, 1);
                float px = ax + segX * f, pz = az + segZ * f;
                float distSq = square(bx - px) + square(bz - pz);
                float w = (spineW[i] + (spineW[i + 1] - spineW[i]) * f) * (1f + 0.14f * rough);
                if (distSq >= w * w) continue;
                float dist = (float) Math.sqrt(distSq);
                float lateral = distSq / (w * w);
                float root = (float) Math.sqrt(1 - lateral);
                float floor = spineY[i] + (spineY[i + 1] - spineY[i]) * f;
                float h = (spineH[i] + (spineH[i + 1] - spineH[i]) * f) * (1f + 0.12f * rough);
                float u = (i + f) / count;
                float wallRipple = smooth((dist - 2.1f) / 3.2f) * rough;
                float bottom = floor + h * (archetype == Archetype.BASALT_LAVA_TUBE ? 0.16f : 0.24f) * (1 - root) + 0.45f * wallRipple;
                float top = bottom + h * root + 0.85f * wallRipple;
                if (top < bottom + 1.0f) continue;
                boolean onSpine = dist < 2.5f;
                float roof = startRoof + (12 - startRoof) * smooth(u / 0.25f);
                result = DeepSection.merge(result, new DeepSection(bottom, top, roof, onSpine, true));
            }
            return result;
        }

        private DeepSection hubSection(float bx, float bz) {
            if (archetype != Archetype.LEGACY_HELIX) return organicHubSection(bx, bz);
            float dx = bx - hubX, dz = bz - hubZ;
            float distSq = dx * dx + dz * dz;
            float maxR = hubRadius * 1.24f;
            if (distSq >= maxR * maxR) return null;
            float angle = (float) Math.atan2(dz, dx);
            float lobe = 1 + 0.14f * (float) Math.sin(3 * angle + phase) + 0.08f * (float) Math.sin(5 * angle - phase);
            float r = hubRadius * lobe;
            float lateral = distSq / (r * r);
            if (lateral >= 1) return null;
            float root = (float) Math.sqrt(1 - lateral);
            float undulation = 1.6f * (float) Math.sin(dx * 0.13f + phase) * (float) Math.cos(dz * 0.13f - phase);
            // Keep the landing edge near the ramp arrival flat at hubY; allow gentle terraces deeper in the hall.
            float endAngle = startAngle + turn * sweep;
            float arrivalX = centerX + radius * (float) Math.cos(endAngle);
            float arrivalZ = centerZ + radius * (float) Math.sin(endAngle);
            float arrivalCalm = smooth((float) Math.hypot(bx - arrivalX, bz - arrivalZ) / 10f);
            float bottom = hubY - 2.5f * root * arrivalCalm + undulation * arrivalCalm + hubHeight * 0.14f * (1 - root);
            float top = hubY + hubHeight * (0.42f + 0.58f * root) + 1.4f * undulation;
            for (int i = 0; i < pillarX.length; i++) {
                float pd = (float) Math.hypot(bx - pillarX[i], bz - pillarZ[i]);
                if (pd < pillarR[i]) return null;
                if (pd < pillarR[i] + 2.4f) {
                    float flare = smooth((pd - pillarR[i]) / 2.4f);
                    top = bottom + (top - bottom) * flare;
                }
            }
            if (top < bottom + 1.5f) return null;
            boolean landingSpine = arrivalCalm < 0.9f;
            return new DeepSection(bottom, top, 14, landingSpine, landingSpine);
        }

        private DeepSection organicHubSection(float bx, float bz) {
            float dx = bx - hubX, dz = bz - hubZ;
            float maxR = Math.max(hubRadius, hubMinorRadius) * 1.32f;
            if (dx * dx + dz * dz >= maxR * maxR) return null;
            float along = dx * axisX + dz * axisZ;
            float across = -dx * axisZ + dz * axisX;
            float w1 = noise2(bx / 18f, bz / 18f, salt, 5);
            float w2 = noise2(bx / 7.5f, bz / 7.5f, salt, 6);
            float warp = 1f + 0.19f * w1 + 0.08f * w2;
            float rx = hubRadius * warp;
            float rz = hubMinorRadius * (1f + 0.16f * w1 - 0.07f * w2);
            float lateral = (along * along) / (rx * rx) + (across * across) / (rz * rz);
            if (lateral >= 1) return null;
            float root = (float) Math.sqrt(1 - lateral);

            float arrivalX = spineX[spineX.length - 1], arrivalZ = spineZ[spineZ.length - 1];
            float arrivalCalm = smooth((float) Math.hypot(bx - arrivalX, bz - arrivalZ) / 11f);
            float floorRelief = 1.9f * w1 + 0.7f * w2;
            float bottom;
            float top;
            switch (archetype) {
                case SWITCHBACK_RIFT -> {
                    // High narrow vaulted fault chasm with jagged overhanging ledges.
                    bottom = hubY - 3.2f * root * arrivalCalm + floorRelief * arrivalCalm + hubHeight * 0.12f * (1 - root);
                    float rib = 2.6f * w2 * (1 - 0.5f * root);
                    top = hubY + hubHeight * (0.36f + 0.64f * (float) Math.pow(root, 0.72)) + 1.8f * w1 + rib;
                }
                case COLLAPSED_SINK_VAULT -> {
                    // Central collapsed rock talus mound surrounded by a deeper peripheral ring trench.
                    float mound = 3.2f * smooth((0.55f - lateral) / 0.55f) * arrivalCalm;
                    bottom = hubY - 3.2f * root * arrivalCalm + mound + floorRelief * 0.65f * arrivalCalm + hubHeight * 0.14f * (1 - root);
                    top = hubY + hubHeight * (0.44f + 0.56f * root) + 2.0f * w1;
                }
                case BASALT_LAVA_TUBE -> {
                    // Flat cooled lava floor terraces beneath a ribbed arched volcanic ceiling.
                    float step = Math.round(floorRelief) * 0.85f * arrivalCalm;
                    bottom = hubY - 1.4f * root * arrivalCalm + step + hubHeight * 0.10f * (1 - root);
                    float ceilingRib = 1.8f * (float) Math.sin(along * 0.28f + phase) * (1 - 0.4f * root);
                    top = hubY + hubHeight * (0.45f + 0.55f * root) + ceilingRib + 1.2f * w1;
                }
                default -> { // KARST_TIERED_GALLERY
                    bottom = hubY - 2.6f * root * arrivalCalm + floorRelief * arrivalCalm + hubHeight * 0.14f * (1 - root);
                    top = hubY + hubHeight * (0.40f + 0.60f * root) + 2.1f * w1 + 0.9f * w2;
                }
            }
            for (int i = 0; i < pillarX.length; i++) {
                float pd = (float) Math.hypot(bx - pillarX[i], bz - pillarZ[i]);
                float pr = pillarR[i] * (1f + 0.22f * w2);
                if (pd < pr) return null;
                if (pd < pr + 2.6f) {
                    float flare = smooth((pd - pr) / 2.6f);
                    top = bottom + (top - bottom) * flare;
                }
            }
            if (top < bottom + 1.5f) return null;
            boolean landingSpine = arrivalCalm < 0.9f;
            return new DeepSection(bottom, top, 14, landingSpine, landingSpine);
        }

        private DeepSection lobeSection(float bx, float bz) {
            float dx = bx - lobeX, dz = bz - lobeZ;
            float maxR = lobeRadius * 1.28f;
            if (dx * dx + dz * dz >= maxR * maxR) return null;
            float w1 = noise2(bx / 15f, bz / 15f, salt, 7);
            float w2 = noise2(bx / 6.5f, bz / 6.5f, salt, 8);
            float r = lobeRadius * (1f + 0.18f * w1 + 0.08f * w2);
            float lateral = (dx * dx + dz * dz) / (r * r);
            if (lateral >= 1) return null;
            float root = (float) Math.sqrt(1 - lateral);
            float bottom = lobeY - 1.8f * root + 1.4f * w1 + lobeHeight * 0.14f * (1 - root);
            float top = lobeY + lobeHeight * (0.38f + 0.62f * root) + 1.6f * w1;
            if (top < bottom + 1.5f) return null;
            return new DeepSection(bottom, top, 14, false, false);
        }

        public float deepBias(float bx, float bz) {
            if (!containsBounds(bx, bz)) return 0;
            float dist = (float) Math.hypot(bx - hubX, bz - hubZ);
            float bias = dist < hubRadius + 64 ? 0.055f * smooth(1 - Math.max(0, dist - hubRadius * 0.70f) / 64f) : 0;
            if (lobeRadius > 0) {
                float ld = (float) Math.hypot(bx - lobeX, bz - lobeZ);
                if (ld < lobeRadius + 48) {
                    bias = Math.max(bias, 0.055f * smooth(1 - Math.max(0, ld - lobeRadius * 0.70f) / 48f));
                }
            }
            for (var arm : arms) bias = Math.max(bias, arm.bias(bx, bz));
            return bias;
        }

        public boolean crossesWalk(int x, int y, int z, int pad, int down, int up) {
            if (!containsBounds(x, z)) return false;
            if (spineX != null) {
                for (int i = 0; i < spineX.length - 1; i++) {
                    float ax = spineX[i], az = spineZ[i];
                    float segX = spineX[i + 1] - ax, segZ = spineZ[i + 1] - az;
                    float margin = pad + Math.max(spineW[i], spineW[i + 1]) + 3.5f;
                    if (x < Math.min(ax, spineX[i + 1]) - margin || x > Math.max(ax, spineX[i + 1]) + margin
                            || z < Math.min(az, spineZ[i + 1]) - margin || z > Math.max(az, spineZ[i + 1]) + margin) continue;
                    float lenSq = segX * segX + segZ * segZ;
                    float f = lenSq < 0.0001f ? 0 : Math.clamp(((x - ax) * segX + (z - az) * segZ) / lenSq, 0, 1);
                    float px = ax + segX * f, pz = az + segZ * f;
                    if (Math.hypot(x - px, z - pz) <= pad + 4.0f) {
                        float floor = spineY[i] + (spineY[i + 1] - spineY[i]) * f;
                        if (y + up >= floor - 3 && y - down <= floor + 6) return true;
                    }
                }
                float arrivalX = spineX[spineX.length - 1], arrivalZ = spineZ[spineZ.length - 1];
                if (Math.hypot(x - arrivalX, z - arrivalZ) <= pad + 10) {
                    return y + up >= hubY - 3 && y - down <= hubY + 7;
                }
                return false;
            }
            float rx = x - centerX, rz = z - centerZ;
            float rad = (float) Math.hypot(rx, rz);
            if (Math.abs(rad - radius) <= wobbleAmp + pad + 5) {
                float rawDelta = turn * ((float) Math.atan2(rz, rx) - startAngle);
                float twoPi = (float) (Math.PI * 2);
                float delta = ((rawDelta % twoPi) + twoPi) % twoPi;
                if (delta > twoPi - 0.25f) delta -= twoPi;
                if (delta >= -0.15f && delta <= sweep + 0.18f) {
                    float u = Math.clamp(delta / sweep, 0, 1);
                    float localR = radius + wobbleAmp * (float) Math.sin(3 * u * sweep + phase) * (float) Math.sin(Math.PI * u);
                    if (Math.abs(rad - localR) <= pad + 3.5f) {
                        float floor = rampFloorAt(u);
                        if (y + up >= floor - 3 && y - down <= floor + 6) return true;
                    }
                }
            }
            float endAngle = startAngle + turn * sweep;
            float arrivalX = centerX + radius * (float) Math.cos(endAngle);
            float arrivalZ = centerZ + radius * (float) Math.sin(endAngle);
            if (Math.hypot(x - arrivalX, z - arrivalZ) <= pad + 9) {
                return y + up >= hubY - 3 && y - down <= hubY + 7;
            }
            return false;
        }

        private static float square(float v) { return v * v; }
        private static float hash01(int seed, int salt) {
            int v = seed ^ salt * 0x9e3779b9 ^ 0x45d9f3b;
            v = (v ^ (v >>> 16)) * 0x7feb352d;
            v = (v ^ (v >>> 15)) * 0x846ca68b;
            return ((v ^ (v >>> 16)) >>> 8) / 16777216f;
        }

        private static float noise2(float x, float z, int seed, int lane) {
            int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
            float fx = smooth(x - ix), fz = smooth(z - iz);
            float a = hashSigned(ix, iz, seed, lane), b = hashSigned(ix + 1, iz, seed, lane);
            float c = hashSigned(ix, iz + 1, seed, lane), d = hashSigned(ix + 1, iz + 1, seed, lane);
            return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fz;
        }

        private static float hashSigned(int x, int z, int seed, int lane) {
            int v = seed ^ x * 0x7feb352d ^ z * 0x846ca68b ^ lane * 0x9e3779b9;
            v = (v ^ (v >>> 16)) * 0x7feb352d;
            v = (v ^ (v >>> 15)) * 0x846ca68b;
            return ((v ^ (v >>> 16)) >>> 8) / 8388608f - 1;
        }
    }

    private static float unit(float x) { return Math.clamp(x, 0, 1); }
    private static float smooth(float x) { float k = unit(x); return k * k * (3 - 2 * k); }
    private static float bell(float x) { return smooth(1 - Math.abs(x)); }
}
