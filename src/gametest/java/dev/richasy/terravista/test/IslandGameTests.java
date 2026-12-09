package dev.richasy.terravista.test;

import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.worldgen.full.UpstreamSpawnFinder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.LoggerFactory;

public class IslandGameTests {
    @GameTest(dimension="terravista_test:large_island",maxTicks=2400)
    public void lowIslandCanHostANativeVillage(GameTestHelper helper) {
        var level=helper.getLevel();
        if(level.getSeed()!=60) {helper.succeed();return;}
        var chunks=level.getChunkSource();
        var context=((FTFRandomState)(Object)chunks.randomState()).generatorContext();
        helper.assertTrue(context.preset.world().properties.startingIslandSize==
                dev.richasy.terravista.terrain.landscape.SurvivalIsland.IslandSize.LARGE,"Must exercise the large preset");
        var island=context.startingIsland();
        var registry=level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var cp=chunks.getChunk(6,-53,net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS,true);
        var village=cp.getAllStarts().entrySet().stream()
                .filter(e->registry.wrapAsHolder(e.getKey()).is(net.minecraft.tags.StructureTags.VILLAGE) && !e.getValue().getPieces().isEmpty())
                .map(java.util.Map.Entry::getValue).findFirst();
        if(!level.structureManager().shouldGenerateStructures()) {
            helper.assertTrue(village.isEmpty(),"Disabled structures must leave the same island site unsettled");
            helper.succeed();return;
        }
        helper.assertTrue(village.isPresent(),"Expected a naturally rolled village on this large low island");
        var start=village.orElseThrow();
        var residents=dev.richasy.terravista.worldgen.full.LivingStart.residents(start);
        helper.assertTrue(!residents.isEmpty(),"Expected native resident templates, not an abandoned village");
        var people=TerrainGameTests.generatedVillagers(level,residents.getFirst());
        helper.assertTrue(people.stream().anyMatch(v->v.distSqr(residents.getFirst())<48*48),"Expected a healthy generated villager");
        var beds=new java.util.HashSet<BlockPos>();
        var paths=new java.util.HashSet<BlockPos>();
        for(var piece:start.getPieces()){
            var b=piece.getBoundingBox();
            var center=b.getCenter();
            helper.assertTrue(island.homeGround(center.getX(),center.getZ()).shore()>0,"Every village lot belongs to the main island");
            int y=context.levels.scale(context.climateCell(center.getX(),center.getZ()).height);
            for(var p:BlockPos.betweenClosed(b.minX(),y-4,b.minZ(),b.maxX(),y+8,b.maxZ())){
                var block=level.getBlockState(p);
                if(block.is(BlockTags.BEDS) && block.getValue(net.minecraft.world.level.block.BedBlock.PART)
                        ==net.minecraft.world.level.block.state.properties.BedPart.HEAD
                        && !level.getBlockState(p.below()).isAir()) beds.add(p.immutable());
                if(block.is(Blocks.DIRT_PATH) && level.getFluidState(p.above()).isEmpty()) paths.add(p.immutable());
            }
        }
        helper.assertTrue(beds.size()>=2 && paths.size()>=16,"Expected multiple beds and dry village roads in real blocks: "+beds.size()+"/"+paths.size());
        var spawn=UpstreamSpawnFinder.findNaturalStart(chunks.randomState(),context);
        LoggerFactory.getLogger("TerraVistaTests").info("ISLAND VILLAGE seed={} island={},{} bounds={} pieces={} villager={} beds={} pathBlocks={} naturalStart={}",
                level.getSeed(),island.centerX(),island.centerZ(),start.getBoundingBox(),start.getPieces().size(),people.getFirst(),beds.size(),paths.size(),spawn);
        helper.succeed();
    }

    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void homeCaveDescendsToDeepRichCavernAndPacesMobs(GameTestHelper helper) {
        var level = helper.getLevel();
        var context = ((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var terrain = (dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape)
                context.generator.getHeightmap().terrain();
        var mine = terrain.homeMine();
        helper.assertTrue(mine != null && mine.gallery().deep() != null, "v5 survival island must have a deep mine system");
        var deep = mine.gallery().deep();
        helper.assertTrue(deep.hubY() <= -15, "Deep cavern hub must sit below Y=-15: " + deep.hubY());

        // Verify continuous walkable deep ramp down to the deep hub on actual FULL blocks.
        int rampSamples = 0, walkableRamp = 0;
        var failures = new ArrayList<String>();
        for (int i = 0; i <= 40; i++) {
            float u = i / 40f;
            int x = Math.round(deep.rampXAt(u)), z = Math.round(deep.rampZAt(u));
            int fy = Math.round(deep.rampFloorAt(u));
            level.getChunk(x >> 4, z >> 4);
            rampSamples++;
            boolean found = false;
            for (int ox = -2; ox <= 2 && !found; ox++) for (int oz = -2; oz <= 2 && !found; oz++) {
                for (int dy = -3; dy <= 3 && !found; dy++) {
                    var p = new BlockPos(x + ox, fy + dy, z + oz);
                    var below = level.getBlockState(p);
                    if (below.getFluidState().isEmpty() && !below.getCollisionShape(level, p).isEmpty()
                            && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                            && level.getBlockState(p.above()).getFluidState().isEmpty()
                            && level.getBlockState(p.above(2)).getCollisionShape(level, p.above(2)).isEmpty()
                            && level.getBlockState(p.above(2)).getFluidState().isEmpty()) {
                        found = true;
                    }
                }
            }
            if (found) walkableRamp++;
            else {
                var c = context.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                failures.add(String.format("i=%d(u=%.2f)@(%d,%d,%d) surf=%d blk=[%s,%s,%s,%s]",
                        i, u, x, fy, z, context.levels.scale(c.height),
                        level.getBlockState(new BlockPos(x, fy, z)).getBlock(),
                        level.getBlockState(new BlockPos(x, fy + 1, z)).getBlock(),
                        level.getBlockState(new BlockPos(x, fy + 2, z)).getBlock(),
                        level.getBlockState(new BlockPos(x, fy + 3, z)).getBlock()));
            }
        }
        helper.assertTrue(walkableRamp >= rampSamples - 1,
                "Deep descending ramp must be dry and walkable on FULL chunks: " + walkableRamp + "/" + rampSamples + " " + failures);

        // Count deep underground cave-air volume and exposed minerals in the hub + radiating arms.
        int hx = Math.round(deep.hubX()), hy = Math.round(deep.hubY()), hz = Math.round(deep.hubZ());
        int deepAir = 0, exposedOres = 0, deepValueOres = 0, upperLichen = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int cz = (hz - 48) >> 4; cz <= (hz + 48) >> 4; cz++) {
            for (int cx = (hx - 48) >> 4; cx <= (hx + 48) >> 4; cx++) {
                var chunk = level.getChunk(cx, cz);
                int bx0 = cx << 4, bz0 = cz << 4;
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    for (int y = Math.max(level.getMinY() + 4, hy - 14); y <= Math.min(18, hy + 30); y++) {
                        pos.set(bx0 + x, y, bz0 + z);
                        var st = chunk.getBlockState(pos);
                        if (st.isAir()) {
                            deepAir++;
                        } else if (isMineralOre(st) && touchesAir(level, pos)) {
                            exposedOres++;
                            if (st.is(Blocks.DIAMOND_ORE) || st.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                                    || st.is(Blocks.GOLD_ORE) || st.is(Blocks.DEEPSLATE_GOLD_ORE)
                                    || st.is(Blocks.REDSTONE_ORE) || st.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                                    || st.is(Blocks.LAPIS_ORE) || st.is(Blocks.DEEPSLATE_LAPIS_ORE)) {
                                deepValueOres++;
                            }
                        }
                    }
                }
            }
        }
        // Also check upper gallery for natural glow lichen ambient light.
        var leg = mine.inward();
        for (int step = 0; step <= Math.min(48, Math.round(leg.length())); step += 2) {
            int x = Math.round(leg.xAt(step)), z = Math.round(leg.zAt(step));
            int fy = Math.round(leg.floor(step));
            level.getChunk(x >> 4, z >> 4);
            for (int ox = -4; ox <= 4; ox++) for (int oz = -4; oz <= 4; oz++) for (int oy = 0; oy <= 6; oy++) {
                if (level.getBlockState(pos.set(x + ox, fy + oy, z + oz)).is(Blocks.GLOW_LICHEN)) upperLichen++;
            }
        }
        helper.assertTrue(deepAir >= 25000 && deepAir <= 360000,
                "Deep hub must open into a real walled underground mega-cavern (not empty void): air=" + deepAir);
        helper.assertTrue(exposedOres >= 40 && deepValueOres >= 15,
                "Deep cavern must expose abundant stratified ores: total=" + exposedOres + " deepValue=" + deepValueOres);
        helper.assertTrue(upperLichen >= 2, "Upper entrance gallery should have sparse natural glow lichen: " + upperLichen);

        // Verify local anti-crowding mob pacing in the deep cavern while leaving cobblestone mob farms unrestricted.
        var probe = new BlockPos(hx, hy + 1, hz);
        while (probe.getY() > level.getMinY() + 2 && level.getBlockState(probe.below()).isAir()) probe = probe.below();
        level.setBlock(probe.below(), Blocks.DEEPSLATE.defaultBlockState(), 2);
        level.setBlock(probe, Blocks.CAVE_AIR.defaultBlockState(), 2);
        level.setBlock(probe.above(), Blocks.CAVE_AIR.defaultBlockState(), 2);
        var spawned = new ArrayList<net.minecraft.world.entity.Entity>();
        for (int i = 0; i < 4; i++) {
            var zmb = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
            zmb.setPos(probe.getX() + 0.5, probe.getY(), probe.getZ() + 0.5);
            level.addFreshEntity(zmb);
            spawned.add(zmb);
        }
        boolean allowedOnCaveFloor = dev.richasy.terravista.worldgen.full.CaveMobPacing.allowsUndergroundMonsterSpawn(
                level, net.minecraft.world.entity.MobCategory.MONSTER, probe);
        level.setBlock(probe.below(), Blocks.COBBLESTONE.defaultBlockState(), 2);
        boolean allowedOnCobble = dev.richasy.terravista.worldgen.full.CaveMobPacing.allowsUndergroundMonsterSpawn(
                level, net.minecraft.world.entity.MobCategory.MONSTER, probe);
        spawned.forEach(net.minecraft.world.entity.Entity::discard);
        helper.assertTrue(!allowedOnCaveFloor, "Local crowd cap must stop extra cave monsters once 4 are nearby on island");
        helper.assertTrue(allowedOnCobble, "Player-built cobblestone floors must remain unaffected by cave mob pacing");

        LoggerFactory.getLogger("TerraVistaTests").info(
                "DEEP ISLAND CAVERN seed={} kind={} hub=({},{},{}) ramp={}/{} deepAir={} exposedOres={} deepValue={} upperLichen={} seaCave={}",
                level.getSeed(), context.startingIsland().homeKind() + "/" + deep.archetype(), hx, hy, hz, walkableRamp, rampSamples,
                deepAir, exposedOres, deepValueOres, upperLichen, context.startingIsland().seaCave() != null);
        helper.succeed();
    }

    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void v6SeaArchAndOrganicCoastlineGenerateCleanly(GameTestHelper helper) {
        var level = helper.getLevel();
        var context = ((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var island = context.startingIsland();
        helper.assertTrue(context.preset.world().properties.islandLandformVersion >= 6, "Expected v6 island preset");
        var arch = island.seaArch();
        if (arch != null) {
            int ax = Math.round(arch.x()), az = Math.round(arch.z());
            int sea = context.levels.waterY;
            for (int cz = (az - 32) >> 4; cz <= (az + 32) >> 4; cz++) {
                for (int cx = (ax - 32) >> 4; cx <= (ax + 32) >> 4; cx++) {
                    level.getChunk(cx, cz);
                }
            }
            int waterClearCols = 0, bridgedCols = 0;
            var pos = new BlockPos.MutableBlockPos();
            for (float s = -arch.halfSpan() * 0.55f; s <= arch.halfSpan() * 0.55f; s += 1.5f) {
                int wx = Math.round(arch.x() + arch.dx() * s);
                int wz = Math.round(arch.z() + arch.dz() * s);
                boolean wetChannel = level.getFluidState(pos.set(wx, sea, wz)).is(FluidTags.WATER);
                int airHeadroom = 0;
                for (int y = sea + 1; y <= sea + 10; y++) {
                    if (level.getBlockState(pos.set(wx, y, wz)).isAir()) airHeadroom++;
                    else break;
                }
                int overheadRock = 0;
                for (int y = sea + 1 + airHeadroom; y <= sea + 26; y++) {
                    var st = level.getBlockState(pos.set(wx, y, wz));
                    if (!st.isAir() && st.getFluidState().isEmpty() && !st.is(BlockTags.LEAVES)) overheadRock++;
                }
                if (wetChannel && airHeadroom >= 3) waterClearCols++;
                if (wetChannel && airHeadroom >= 3 && overheadRock >= 2) bridgedCols++;
            }
            LoggerFactory.getLogger("TerraVistaTests").info(
                    "ISLAND SEA ARCH seed={} kind={} center=({},{}) halfSpan={} waterClearCols={} bridgedCols={}",
                    level.getSeed(), island.homeKind(), ax, az, arch.halfSpan(), waterClearCols, bridgedCols);
            helper.assertTrue(waterClearCols >= 4 && bridgedCols >= 2,
                    "Sea arch must form a real boat-navigable channel beneath a solid rock bridge: clear="
                            + waterClearCols + " bridged=" + bridgedCols);
        }
        helper.succeed();
    }

    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void v6IslandCoastlineHasNoDrySubSeaBasinsAndNaturalBeaches(GameTestHelper helper) {
        var level = helper.getLevel();
        var context = ((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var island = context.startingIsland();
        helper.assertTrue(context.preset.world().properties.islandLandformVersion >= 6, "Expected v6 island preset");
        int sea = context.levels.waterY;
        int cx0 = island.centerX(), cz0 = island.centerZ();
        int scan = Math.round(260 * island.homeScale());
        int minChunkX = (cx0 - scan) >> 4, maxChunkX = (cx0 + scan) >> 4;
        int minChunkZ = (cz0 - scan) >> 4, maxChunkZ = (cz0 + scan) >> 4;

        int coastalChunks = 0, drySubSeaOpenAir = 0, subSeaDryGrass = 0, offshoreDryOrWall = 0;
        int dryCoastSamples = 0, dryCoastAboveSea = 0, sandGround = 0, gravelGround = 0, rockGround = 0, grassGround = 0;
        var samples = new ArrayList<String>();
        var pos = new BlockPos.MutableBlockPos();
        var candidates = new ArrayList<long[]>();

        for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
            for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                // Collect chunks intersecting the island coastline & shallow offshore shelf ring.
                float minS = Float.POSITIVE_INFINITY, maxS = Float.NEGATIVE_INFINITY;
                for (int dz = 0; dz <= 16; dz += 8) for (int dx = 0; dx <= 16; dx += 8) {
                    float s = island.homeGround((cx << 4) + dx, (cz << 4) + dz).shore();
                    minS = Math.min(minS, s);
                    maxS = Math.max(maxS, s);
                }
                if (maxS < -20f || minS > 18f) continue;
                candidates.add(new long[]{cx, cz});
            }
        }
        // Sample up to 64 evenly distributed FULL chunks around the full 360-degree coastline ring so the
        // audit stays well within the shared 2G GameTest server heap alongside the other 32 tests.
        candidates.sort(java.util.Comparator.comparingDouble(
                c -> Math.atan2(((c[1] << 4) + 8) - cz0, ((c[0] << 4) + 8) - cx0)));
        int targetChunks = Math.min(candidates.size(), 64);
        for (int idx = 0; idx < targetChunks; idx++) {
            long[] c = candidates.get((idx * candidates.size()) / targetChunks);
            int cx = (int) c[0], cz = (int) c[1];
            var chunk = level.getChunk(cx, cz);
            var tile = context.cache.provideAtChunk(cx, cz);
            coastalChunks++;
            int bx0 = cx << 4, bz0 = cz << 4;
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                int bx = bx0 + x, bz = bz0 + z;
                var g = island.homeGround(bx, bz);
                var cell = tile.lookup(bx, bz);
                int surfNoLeaves = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                var atSea = chunk.getBlockState(pos.set(bx, sea, bz));
                if (g.shore() <= 16f && surfNoLeaves < sea && atSea.isAir()) {
                    drySubSeaOpenAir++;
                    if (samples.size() < 8) {
                        samples.add("dryAir@(" + bx + "," + surfNoLeaves + "," + bz + ")shore=" + String.format("%.1f", g.shore()));
                    }
                    if (chunk.getBlockState(pos.set(bx, surfNoLeaves, bz)).is(Blocks.GRASS_BLOCK)) {
                        subSeaDryGrass++;
                    }
                }
                if (g.shore() <= -4f && (cell.terrain.isShallowOcean() || cell.terrain.isDeepOcean())
                        && context.levels.scale(cell.height) <= sea
                        && !chunk.getFluidState(pos.set(bx, sea, bz)).is(FluidTags.WATER)) {
                    offshoreDryOrWall++;
                    if (samples.size() < 8) {
                        samples.add("offshoreWall@(" + bx + "," + sea + "," + bz + ")blk=" + atSea.getBlock());
                    }
                }
                if (g.shore() >= 4f && g.shore() <= 14f && !dev.richasy.terravista.worldgen.full.UpstreamHydrology.isWater(cell)) {
                    // Walk down past tree trunks or snow layers to the actual coastal terrain surface.
                    int gy = surfNoLeaves;
                    while (gy > sea - 6) {
                        var st = chunk.getBlockState(pos.set(bx, gy, bz));
                        if (st.isAir() || st.is(BlockTags.LOGS) || st.is(BlockTags.LEAVES)
                                || st.is(Blocks.SNOW) || st.is(Blocks.SHORT_GRASS) || st.is(Blocks.TALL_GRASS)
                                || !st.getFluidState().isEmpty()) {
                            gy--;
                        } else break;
                    }
                    var top = chunk.getBlockState(pos.set(bx, gy, bz));
                    dryCoastSamples++;
                    if (gy >= sea + 1) dryCoastAboveSea++;
                    if (top.is(Blocks.SAND) || top.is(Blocks.SANDSTONE)) sandGround++;
                    else if (top.is(Blocks.GRAVEL)) gravelGround++;
                    else if (top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.DIRT) || top.is(Blocks.COARSE_DIRT)
                            || top.is(Blocks.PODZOL) || top.is(Blocks.MUD)) grassGround++;
                    else rockGround++;
                }
            }
        }
        double aboveSeaRatio = dryCoastAboveSea / (double) Math.max(1, dryCoastSamples);
        int beachGround = sandGround + gravelGround;
        double nonRockBeachRatio = beachGround / (double) Math.max(1, beachGround + grassGround);
        double totalBeachRatio = beachGround / (double) Math.max(1, dryCoastSamples);
        double gravelShareOfBeach = gravelGround / (double) Math.max(1, beachGround);
        double sandShareOfBeach = sandGround / (double) Math.max(1, beachGround);
        LoggerFactory.getLogger("TerraVistaTests").info(
                "ISLAND COAST AUDIT seed={} kind={} chunks={} drySubSea={} subSeaGrass={} offshoreWall={} aboveSea={} ({}/{}) sand={} gravel={} rock={} grass={} nonRockBeach={} samples={}",
                level.getSeed(), island.homeKind(), coastalChunks, drySubSeaOpenAir, subSeaDryGrass, offshoreDryOrWall,
                String.format(java.util.Locale.ROOT, "%.1f%%", aboveSeaRatio * 100), dryCoastAboveSea, dryCoastSamples,
                String.format(java.util.Locale.ROOT, "%.1f%%", sandGround * 100.0 / Math.max(1, dryCoastSamples)),
                String.format(java.util.Locale.ROOT, "%.1f%%", gravelGround * 100.0 / Math.max(1, dryCoastSamples)),
                String.format(java.util.Locale.ROOT, "%.1f%%", rockGround * 100.0 / Math.max(1, dryCoastSamples)),
                String.format(java.util.Locale.ROOT, "%.1f%%", grassGround * 100.0 / Math.max(1, dryCoastSamples)),
                String.format(java.util.Locale.ROOT, "%.1f%%", nonRockBeachRatio * 100), samples);
        helper.assertTrue(coastalChunks >= 32, "Expected 360-degree coastal ring scan: chunks=" + coastalChunks);
        helper.assertTrue(drySubSeaOpenAir == 0,
                "No open sub-sea dry basins may appear along the island coast: " + drySubSeaOpenAir + " " + samples);
        helper.assertTrue(subSeaDryGrass == 0,
                "No dry grass below sea level may appear along the island coast: " + subSeaDryGrass);
        helper.assertTrue(offshoreDryOrWall == 0,
                "No offshore aquifer barrier walls or dry holes may appear at sea level: " + offshoreDryOrWall + " " + samples);
        helper.assertTrue(aboveSeaRatio >= 0.96,
                "Coastal dry zone (shore 4..14) must sit strictly above sea level (Y>=63): " + aboveSeaRatio);
        helper.assertTrue(nonRockBeachRatio >= 0.72,
                "Non-cliff coastal zone must be predominantly beach sediment (sand/gravel): " + nonRockBeachRatio);
        helper.assertTrue(gravelShareOfBeach >= 0.04 && gravelShareOfBeach <= 0.45 && sandShareOfBeach >= 0.55,
                "Island beaches should stay primarily sandy while naturally placing gravel on exposed/waterline zones: sand="
                        + sandShareOfBeach + " gravel=" + gravelShareOfBeach);
        if (island.homeKind() != dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.SEA_CLIFF) {
            helper.assertTrue(totalBeachRatio >= 0.65,
                    "Non-sea-cliff island coast should be mostly beach sediment: " + totalBeachRatio);
        }
        helper.succeed();
    }

    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void v6VolcanicIslandKeepsSulfurSpringsRareAndInVolcanicCore(GameTestHelper helper) {
        var level = helper.getLevel();
        var context = ((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var island = context.startingIsland();
        if (context.preset.world().properties.islandLandformVersion < 6
                || island.homeKind() != dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.RIFT_SHIELD) {
            helper.succeed();
            return;
        }
        var sulfurBiomeKey = net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.BIOME,
                net.minecraft.resources.Identifier.withDefaultNamespace("sulfur_caves"));
        int sea = context.levels.waterY;
        int cx0 = island.centerX(), cz0 = island.centerZ();
        int scan = Math.round(250 * island.homeScale());
        int minChunkX = (cx0 - scan) >> 4, maxChunkX = (cx0 + scan) >> 4;
        int minChunkZ = (cz0 - scan) >> 4, maxChunkZ = (cz0 + scan) >> 4;

        int landChunks = 0, undergroundSulfurChunks = 0, surfaceSulfurChunks = 0, nonVolcanicSprings = 0;
        var springSites = new ArrayList<BlockPos>();
        var pos = new BlockPos.MutableBlockPos();

        for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
            for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                var gCenter = island.homeGround((cx << 4) + 8, (cz << 4) + 8);
                if (gCenter.shore() <= 0) continue;
                landChunks++;
                var chunk = level.getChunk(cx, cz);
                boolean hasUgSulfur = false, hasSurfaceSpring = false;
                for (int qy = -12; qy <= 8 && !hasUgSulfur; qy += 4) {
                    for (int qz = 0; qz < 4 && !hasUgSulfur; qz += 2) {
                        for (int qx = 0; qx < 4 && !hasUgSulfur; qx += 2) {
                            if (chunk.getBiome((cx << 4) + (qx << 2), qy << 2, (cz << 4) + (qz << 2)).is(sulfurBiomeKey)) {
                                hasUgSulfur = true;
                            }
                        }
                    }
                }
                if (hasUgSulfur) undergroundSulfurChunks++;

                int bx0 = cx << 4, bz0 = cz << 4;
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    int bx = bx0 + x, bz = bz0 + z;
                    int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    for (int y = Math.max(sea, top - 10); y <= Math.min(top + 2, level.getMaxY() - 1); y++) {
                        if (chunk.getBlockState(pos.set(bx, y, bz)).is(Blocks.POTENT_SULFUR)) {
                            hasSurfaceSpring = true;
                            BlockPos hit = pos.immutable();
                            boolean merged = false;
                            for (var existing : springSites) {
                                int dx = existing.getX() - hit.getX(), dz = existing.getZ() - hit.getZ();
                                if (dx * dx + dz * dz <= 24 * 24) { merged = true; break; }
                            }
                            if (!merged) {
                                springSites.add(hit);
                                boolean nearVolcanic = false;
                                for (int oz = -12; oz <= 12 && !nearVolcanic; oz += 6) {
                                    for (int ox = -12; ox <= 12 && !nearVolcanic; ox += 6) {
                                        if (island.homeGround(bx + ox, bz + oz).skin()
                                                == dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.VOLCANIC_ROCK) {
                                            nearVolcanic = true;
                                        }
                                    }
                                }
                                if (!nearVolcanic) nonVolcanicSprings++;
                            }
                        }
                    }
                }
                if (hasSurfaceSpring) surfaceSulfurChunks++;
            }
        }
        BlockPos spawn = dev.richasy.terravista.worldgen.full.UpstreamSpawnFinder.findNaturalStart(
                level.getChunkSource().randomState(), context);
        double minSpawnDist = springSites.stream()
                .mapToDouble(p -> Math.hypot(p.getX() - spawn.getX(), p.getZ() - spawn.getZ()))
                .min().orElse(Double.POSITIVE_INFINITY);
        LoggerFactory.getLogger("TerraVistaTests").info(
                "VOLCANIC SULFUR AUDIT seed={} landChunks={} ugSulfurChunks={} ({}) surfaceSpringChunks={} distinctSprings={} nonVolcanic={} minSpawnDist={} spawn={} sites={}",
                level.getSeed(), landChunks, undergroundSulfurChunks,
                String.format(java.util.Locale.ROOT, "%.1f%%", undergroundSulfurChunks * 100.0 / Math.max(1, landChunks)),
                surfaceSulfurChunks, springSites.size(), nonVolcanicSprings,
                Double.isFinite(minSpawnDist) ? String.format(java.util.Locale.ROOT, "%.1f", minSpawnDist) : "n/a",
                spawn, springSites);
        helper.assertTrue(undergroundSulfurChunks >= 20,
                "Volcanic island must still host a genuine underground sulfur cave chamber: " + undergroundSulfurChunks);
        helper.assertTrue(undergroundSulfurChunks <= landChunks * 0.48,
                "Underground sulfur caves must stay concentrated in the volcanic core rather than blanketing the whole island: "
                        + undergroundSulfurChunks + "/" + landChunks);
        helper.assertTrue(nonVolcanicSprings == 0,
                "Surface sulfur springs must not erupt inside non-volcanic meadows/forests: " + nonVolcanicSprings + " " + springSites);
        helper.assertTrue(springSites.size() <= 8,
                "Surface sulfur springs on a volcanic island must remain rare geothermal accents: " + springSites.size() + " " + springSites);
        helper.assertTrue(springSites.isEmpty() || minSpawnDist >= 32.0,
                "Surface sulfur springs must stay clear of player spawn: minSpawnDist=" + minSpawnDist + " spawn=" + spawn + " sites=" + springSites);
        helper.succeed();
    }

    private static boolean isMineralOre(net.minecraft.world.level.block.state.BlockState s) {
        return s.is(Blocks.COAL_ORE) || s.is(Blocks.DEEPSLATE_COAL_ORE)
                || s.is(Blocks.COPPER_ORE) || s.is(Blocks.DEEPSLATE_COPPER_ORE)
                || s.is(Blocks.IRON_ORE) || s.is(Blocks.DEEPSLATE_IRON_ORE)
                || s.is(Blocks.GOLD_ORE) || s.is(Blocks.DEEPSLATE_GOLD_ORE)
                || s.is(Blocks.LAPIS_ORE) || s.is(Blocks.DEEPSLATE_LAPIS_ORE)
                || s.is(Blocks.REDSTONE_ORE) || s.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                || s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DEEPSLATE_DIAMOND_ORE);
    }

    private static boolean touchesAir(ServerLevel level, BlockPos pos) {
        for (var dir : net.minecraft.core.Direction.values()) {
            if (level.getBlockState(pos.relative(dir)).isAir()) return true;
        }
        return false;
    }
    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void homeCaveIsWalkableFromDaylight(GameTestHelper helper) {
        var evidence=dev.richasy.terravista.testsupport.HomeCaveWalk.inspect(helper.getLevel());
        LoggerFactory.getLogger("TerraVistaTests").info("HOME CAVE {} {}",helper.getLevel().getSeed(),evidence);
        var level=helper.getLevel();
        var island=((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext().startingIsland();
        var hollow=island.hollow();
        if(hollow!=null) {
            var walk=dev.richasy.terravista.testsupport.HomeCaveWalk.inspectHollow(level,hollow.gallery());
            LoggerFactory.getLogger("TerraVistaTests").info("KARST HOLLOW center={},{} radius={} walk={}",
                    hollow.x(),hollow.z(),hollow.radius(),walk);
        }
        helper.succeed();
    }

    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void rootedWoodBuildsABoatAndTheOpenSeaIsWet(GameTestHelper helper) {
        var l=helper.getLevel(); var state=l.getChunkSource().randomState();
        var c=((FTFRandomState)(Object)state).generatorContext(); var island=c.startingIsland();
        var start=UpstreamSpawnFinder.findNaturalStart(state,c);
        l.getChunk(start);
        var real=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,start);
        helper.assertTrue(l.getFluidState(real.below()).isEmpty() && real.getY()>c.levels.waterLevel+2,
                "The island spawn search must choose dry generated ground at "+real);
        List<ItemStack> lumber=new ArrayList<>(); BlockPos stump=null;
        outer: for(int r=0;r<=96;r++) for(int dz=-r;dz<=r;dz++) for(int dx=-r;dx<=r;dx++) {
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r) continue;
            int x=start.getX()+dx,z=start.getZ()+dz;
            int top=l.getChunk(x>>4,z>>4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
            for(int y=top-1;y>=top-18;y--) {
                var p=new BlockPos(x,y,z);
                if(!l.getBlockState(p).is(BlockTags.LOGS) || !l.getBlockState(p.below()).is(BlockTags.DIRT)) continue;
                var wood=l.getBlockState(p).getBlock();
                if(!l.getBlockState(p.above()).is(wood) || !l.getBlockState(p.above(2)).is(wood))continue;
                stump=p;
                for(int h=0;h<3;h++) lumber.addAll(Block.getDrops(l.getBlockState(p.above(h)),l,p.above(h),null,null,ItemStack.EMPTY));
                break outer;
            }
        }
        helper.assertTrue(stump!=null && lumber.size()==3,"A normally harvestable rooted tree must exist within 96 blocks of start");
        int stock=0; ItemStack plank=ItemStack.EMPTY;
        for(var item:lumber) {plank=craft(l,1,1,List.of(item));stock+=plank.getCount();}
        var table=craft(l,2,2,Collections.nCopies(4,plank.copyWithCount(1)));
        var slots=new ArrayList<>(Collections.nCopies(6,plank.copyWithCount(1))); slots.set(1,ItemStack.EMPTY);
        var boat=craft(l,3,2,slots);
        helper.assertTrue(stock>=9 && table.is(Items.CRAFTING_TABLE) && boat.is(ItemTags.BOATS),"The natural wood must pay for a table and a normal boat recipe");
        int bearings=0,minDepth=999;
        int ring=Math.round(380*island.homeScale()), coast=Math.round(300*island.homeScale());
        for(int deg=0;deg<360;deg+=30) {
            int x=island.centerX()+(int)(ring*Math.cos(Math.toRadians(deg))),z=island.centerZ()+(int)(ring*Math.sin(Math.toRadians(deg)));
            int d=0; for(int y=c.levels.waterY;y>c.levels.waterY-50;y--) {
                if(!l.getFluidState(new BlockPos(x,y,z)).is(FluidTags.WATER)) break;d++;
            }
            helper.assertTrue(d>=10,"Ring must be actual deep water on bearing "+deg+" depth="+d); minDepth=Math.min(minDepth,d);bearings++;
        }
        int perimeter=0;
        for(int t=-coast;t<coast;t++) for(int edge=0;edge<4;edge++){
            int dx=switch(edge){case 0->t;case 1->coast;case 2->-t;default->-coast;};
            int dz=switch(edge){case 0->-coast;case 1->t;case 2->coast;default->-t;};
            var p=new BlockPos(island.centerX()+dx,c.levels.waterY,island.centerZ()+dz);
            var chunk=l.getChunk(p);
            helper.assertTrue(chunk.getFluidState(p).is(FluidTags.WATER) && chunk.getFluidState(p.below(3)).is(FluidTags.WATER)
                            && chunk.getHeight(Heightmap.Types.WORLD_SURFACE,p.getX()&15,p.getZ()&15)<=c.levels.waterLevel,
                    "The entire circuit must be open water; possible land bridge or ice at "+p);
            perimeter++;
        }
        LoggerFactory.getLogger("TerraVistaTests").info("SURVIVAL ISLAND seed={} center={},{} spawn={} rooted={} stock={} boat={} oceanBearings={} minDepth={} continuousWaterColumns={}",
                l.getSeed(),island.centerX(),island.centerZ(),real,stump,stock,boat,bearings,minDepth,perimeter);
        helper.succeed();
    }

    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void scenicIslandKeepsDistinctHabitatsOnGeneratedGround(GameTestHelper helper) {
        var level=helper.getLevel();
        var context=((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var island=context.startingIsland();
        if(!island.scenic()) { helper.succeed(); return; }
        var candidates=new java.util.LinkedHashMap<String,BlockPos>();
        for(int dz=-240;dz<=240;dz+=16) for(int dx=-240;dx<=240;dx+=16) {
            int x=island.centerX()+Math.round(dx*island.homeScale());
            int z=island.centerZ()+Math.round(dz*island.homeScale());
            var cell=context.climateCell(x,z);
            if(cell.terrain.isRiver() || cell.terrain.isLake() || context.levels.scale(cell.height)<=context.levels.waterY+2) continue;
            var habitat=island.landBiome(x,z,cell.natural.rawHeight(),cell.temperature);
            if(habitat!=null) candidates.putIfAbsent(habitat,new BlockPos(x,0,z));
        }
        var actual=new java.util.HashSet<String>();
        for(var pos:candidates.values()) {
            // Level.getHeight returns minY for unloaded chunks; never survey a cave as the surface.
            var chunk=level.getChunk(pos);
            var ground=pos.atY(chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX()&15,pos.getZ()&15));
            if(ground.getY()<=context.levels.waterY || !chunk.getFluidState(ground).isEmpty()) continue;
            var biome=level.getBiome(ground.above()).unwrapKey().orElseThrow().identifier().toString();
            if(candidates.containsKey(biome)) actual.add(biome);
        }
        helper.assertTrue(actual.size()>=6,
                "A scenic island must resolve distinct native habitats, not merely preview colours: "+actual);
        LoggerFactory.getLogger("TerraVistaTests").info("SCENIC HABITATS seed={} actual={}",level.getSeed(),actual);
        helper.succeed();
    }

    @GameTest(dimension="terravista_test:survival_island",maxTicks=2400)
    public void seaDoesNotSproutGatehouses(GameTestHelper helper) {
        var l=helper.getLevel();
        if(l.getSeed()!=18421 || !l.structureManager().shouldGenerateStructures()) {helper.succeed();return;}
        var island=((FTFRandomState)(Object)l.getChunkSource().randomState()).generatorContext().startingIsland();
        var registry=l.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        for(boolean trial:new boolean[]{true,false}){
            var structure=registry.getOrThrow(trial?net.minecraft.world.level.levelgen.structure.BuiltinStructures.TRIAL_CHAMBERS
                    :net.minecraft.world.level.levelgen.structure.BuiltinStructures.STRONGHOLD).value();
            var start=l.getChunk(trial?54:53,trial?-94:-115).getStartForStructure(structure);
            helper.assertTrue(start!=null && !start.getPieces().isEmpty() && start.getPieces().stream().noneMatch(
                    dev.richasy.terravista.worldgen.structure.HallPiece.class::isInstance),"Leave the real underground structure intact under open water");
            var p=trial?new BlockPos(848,62,-1523):new BlockPos(846,62,-1863);
            if (!trial || island.ground(p.getX(), p.getZ()).shore() <= -4) {
                helper.assertTrue(l.getFluidState(p).is(FluidTags.WATER) && l.getBlockState(p.above(3)).isAir(),
                        "No unsupported gate towers or ramps in the island's sailing waters: "+p);
            }
        }
        LoggerFactory.getLogger("TerraVistaTests").info("Both offshore seed-18421 trial and stronghold starts retained underground; both former towers now open sea");
        helper.succeed();
    }

    private static ItemStack craft(ServerLevel l,int width,int height,List<ItemStack> slots) {
        var input=CraftingInput.of(width,height,slots);
        return l.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,l).orElseThrow().value().assemble(input);
    }

    @GameTest(dimension="terravista_test:perfect_world",maxTicks=2400)
    public void lakeDoesNotBuildSuspendedWalls(GameTestHelper helper) {
        var level=helper.getLevel();
        if(level.getSeed()!=-4625471208881288385L) {helper.succeed();return;}
        var state=level.getChunkSource().randomState();
        var c=((FTFRandomState)(Object)state).generatorContext();
        int wet=0, walls=0, floating=0, maxHead=0;
        for(int z=1064;z<=1232;z+=2) for(int x=1392;x<=1576;x+=2) {
            var cell=c.climateCell(x,z);
            if(!cell.terrain.isLake()) continue;
            int y=c.levels.scale(cell.riverWaterLevel);
            var p=new BlockPos(x,y,z);
            if(!level.getFluidState(p).is(FluidTags.WATER))continue;
            wet++;maxHead=Math.max(y,maxHead);
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                var bank=p.relative(dir);var grass=level.getBlockState(bank);
                if(!grass.is(Blocks.GRASS_BLOCK))continue;
                if(level.getBlockState(bank.below(3)).isAir()) floating++;
                var outside=bank.relative(dir);
                if(level.getBlockState(outside).isAir()&&level.getBlockState(outside.below()).isAir()
                        &&level.getBlockState(outside.below(2)).isAir())walls++;
            }
        }
        var oldWall=new BlockPos(1412,73,1191);
        helper.assertTrue(!level.getBlockState(oldWall).is(Blocks.GRASS_BLOCK) || !level.getBlockState(oldWall.below(3)).isAir(),
                "Exact alpha.14 floating grass/air/grass transect must not survive");
        helper.assertTrue(wet>50 && maxHead<73 && walls<10 && floating==0,
                "Keep an actual inland lake without propping it up: wet="+wet+" level="+maxHead+" dams="+walls+" hanging="+floating);
        LoggerFactory.getLogger("TerraVistaTests").info("REPORTED LAKE seed={} wetSamples={} maxHead={} abruptFaces={} suspended={}",
                level.getSeed(),wet,maxHead,walls,floating); helper.succeed();
    }
}
