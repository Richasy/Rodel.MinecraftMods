package dev.richasy.terravista.test;

import dev.richasy.terravista.terrain.landscape.CaveGallery;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import dev.richasy.terravista.worldgen.structure.HallPiece;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.slf4j.LoggerFactory;

public class UndergroundGameTests {
    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void surfaceToSurfaceAndUnequalCoveredHalls(GameTestHelper helper) {
        var level = helper.getLevel();
        var context = ((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var terrain = (CoupledLandscape)context.generator.getHeightmap().terrain();
        var galleries = terrain.mouthsNear(0, 0, 4096).stream().map(terrain::galleryAt)
                .distinct().filter(g -> g.outlet() != null).toList();
        for (boolean broad : List.of(false, true)) {
            var g = galleries.stream().filter(e -> broad ? e.main().scale() > 0.65f : e.main().scale() < 0.35f)
                    .findFirst().orElseThrow();
            int low = Integer.MAX_VALUE, high = 0, count = 0;
            BlockPos end = null;
            // Walk block-to-block on FULL terrain, not through the theoretical air volume.
            for (var leg : List.of(g.main(), g.outlet())) {
                var previous = new HashSet<BlockPos>();
                int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
                for (int step = -15; step <= Math.ceil(leg.length()); step++) {
                    float t = Math.min(step, leg.length());
                    int x = Math.round(leg.xAt(t)), z = Math.round(leg.zAt(t));
                    if (x == lastX && z == lastZ) continue;
                    lastX = x; lastZ = z;
                    var c = context.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                    int y = Math.round(leg.floor(t) + (context.levels.scale(c.height) - c.natural.rawHeight())
                            * Math.clamp(1 - t / 24, 0, 1));
                    var next = new HashSet<BlockPos>();
                    for (int ox = -2; ox <= 2; ox++) for (int oz = -2; oz <= 2; oz++) {
                        if (Math.abs(ox) + Math.abs(oz) > 2) continue;
                        for (int oy = -5; oy <= 5; oy++) {
                            var p = new BlockPos(x + ox, y + oy, z + oz);
                            if (stands(level, p) && (step == -15 || previous.stream().anyMatch(a -> connects(level, a, p)))) next.add(p);
                        }
                    }
                    helper.assertTrue(!next.isEmpty(), "Dry walk broke at " + new BlockPos(x,y,z) + " t=" + step
                            + " previous=" + previous + " leg=" + leg);
                    previous = next;
                    if (leg == g.main() && (Math.abs(t / leg.length() - 0.66) < 0.015 || Math.abs(t / leg.length() - 0.88) < 0.015)) {
                        var p = next.iterator().next();
                        int height = 0;
                        while (height < 40 && clear(level, p.above(height + 1))) height++;
                        low = Math.min(low, height); high = Math.max(high, height);
                    }
                    count++;
                }
                if (end == null) end = previous.iterator().next();
                else {
                    var joint = end;
                    helper.assertTrue(previous.stream().anyMatch(p -> p.distManhattan(joint) <= 3), "Both legs reach the same landing");
                }
            }
            helper.assertTrue(high >= low + 2 && high < 35, "Actual covered chambers should vary in height: " + low + ".." + high);
            LoggerFactory.getLogger("TerraVistaTests").info("Through cave broad={} checked={} height={}..{} main={} outlet={}",
                    broad, count, low, high, g.main(), g.outlet());
        }
        helper.succeed();
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void continentalCaveDescendsToDeepCavernAndPacesMobs(GameTestHelper helper) {
        var level = helper.getLevel();
        var context = ((FTFRandomState) (Object) level.getChunkSource().randomState()).generatorContext();
        var terrain = (CoupledLandscape) context.generator.getHeightmap().terrain();
        var gallery = terrain.mouthsNear(0, 0, 4096).stream()
                .map(terrain::galleryAt)
                .filter(g -> g != null && g.deep() != null)
                .findFirst()
                .orElseThrow();
        var deep = gallery.deep();
        helper.assertTrue(deep.hubY() <= -12, "Continental deep cavern hub must sit below Y=-12: " + deep.hubY());

        int rampSamples = 0, walkableRamp = 0;
        var failures = new java.util.ArrayList<String>();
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
            else failures.add(String.format("i=%d(u=%.2f)@(%d,%d,%d)", i, u, x, fy, z));
        }
        helper.assertTrue(walkableRamp >= rampSamples - 1,
                "Continental deep ramp must be dry and walkable on FULL chunks: " + walkableRamp + "/" + rampSamples + " " + failures);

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
        var leg = gallery.main();
        for (int step = 0; step <= Math.min(48, Math.round(leg.length())); step += 2) {
            int x = Math.round(leg.xAt(step)), z = Math.round(leg.zAt(step));
            int fy = Math.round(leg.floor(step));
            level.getChunk(x >> 4, z >> 4);
            for (int ox = -4; ox <= 4; ox++) for (int oz = -4; oz <= 4; oz++) for (int oy = 0; oy <= 6; oy++) {
                if (level.getBlockState(pos.set(x + ox, fy + oy, z + oz)).is(Blocks.GLOW_LICHEN)) upperLichen++;
            }
        }
        helper.assertTrue(deepAir >= 25000 && deepAir <= 360000,
                "Continental deep hub must open into a real walled underground mega-cavern: air=" + deepAir);
        helper.assertTrue(exposedOres >= 40 && deepValueOres >= 15,
                "Continental deep cavern must expose stratified ores: total=" + exposedOres + " deepValue=" + deepValueOres);
        helper.assertTrue(upperLichen >= 2,
                "Continental upper entrance gallery should carry sparse natural glow lichen: " + upperLichen);

        // Verify CaveMobPacing on continent: entrance cap=2, deep cavern cap=5, cobblestone & open-sky unaffected.
        var spawned = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        try {
            float entT = Math.min(leg.length() - 4, 24);
            int ex = Math.round(leg.xAt(entT)), ez = Math.round(leg.zAt(entT));
            int ey = Math.round(leg.floor(entT)) + 1;
            var entProbe = new BlockPos(ex, ey, ez);
            level.getChunk(entProbe);
            level.setBlock(entProbe.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(entProbe, Blocks.CAVE_AIR.defaultBlockState(), 2);
            level.setBlock(entProbe.above(), Blocks.CAVE_AIR.defaultBlockState(), 2);
            for (int i = 0; i < 2; i++) {
                var zmb = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                zmb.setPos(entProbe.getX() + 0.5, entProbe.getY(), entProbe.getZ() + 0.5);
                level.addFreshEntity(zmb);
                spawned.add(zmb);
            }
            if (level.getBrightness(net.minecraft.world.level.LightLayer.SKY, entProbe) == 0) {
                helper.assertTrue(!dev.richasy.terravista.worldgen.full.CaveMobPacing.allowsUndergroundMonsterSpawn(
                        level, net.minecraft.world.entity.MobCategory.MONSTER, entProbe),
                        "Entrance gallery cap must limit monsters to 2 near entrance");
            }
            spawned.forEach(net.minecraft.world.entity.Entity::discard);
            spawned.clear();

            var deepProbe = new BlockPos(hx, hy + 1, hz);
            while (deepProbe.getY() > level.getMinY() + 2 && level.getBlockState(deepProbe.below()).isAir()) deepProbe = deepProbe.below();
            level.setBlock(deepProbe.below(), Blocks.DEEPSLATE.defaultBlockState(), 2);
            level.setBlock(deepProbe, Blocks.CAVE_AIR.defaultBlockState(), 2);
            level.setBlock(deepProbe.above(), Blocks.CAVE_AIR.defaultBlockState(), 2);
            for (int i = 0; i < 4; i++) {
                var zmb = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                zmb.setPos(deepProbe.getX() + 0.5, deepProbe.getY(), deepProbe.getZ() + 0.5);
                level.addFreshEntity(zmb);
                spawned.add(zmb);
            }
            helper.assertTrue(dev.richasy.terravista.worldgen.full.CaveMobPacing.allowsUndergroundMonsterSpawn(
                    level, net.minecraft.world.entity.MobCategory.MONSTER, deepProbe),
                    "Continental deep cavern must still allow spawning below cap of 5");
            var fifth = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
            fifth.setPos(deepProbe.getX() + 0.5, deepProbe.getY(), deepProbe.getZ() + 0.5);
            level.addFreshEntity(fifth);
            spawned.add(fifth);
            helper.assertTrue(!dev.richasy.terravista.worldgen.full.CaveMobPacing.allowsUndergroundMonsterSpawn(
                    level, net.minecraft.world.entity.MobCategory.MONSTER, deepProbe),
                    "Continental deep cavern must cap local cave monsters at 5");
            level.setBlock(deepProbe.below(), Blocks.COBBLESTONE.defaultBlockState(), 2);
            helper.assertTrue(dev.richasy.terravista.worldgen.full.CaveMobPacing.allowsUndergroundMonsterSpawn(
                    level, net.minecraft.world.entity.MobCategory.MONSTER, deepProbe),
                    "Player-built cobblestone floors must remain unaffected on continent");

            int surfY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hx, hz);
            var skyProbe = new BlockPos(hx, surfY, hz);
            helper.assertTrue(dev.richasy.terravista.worldgen.full.CaveMobPacing.allowsUndergroundMonsterSpawn(
                    level, net.minecraft.world.entity.MobCategory.MONSTER, skyProbe),
                    "Open-sky surface spawning must remain unaffected");
        } finally {
            spawned.forEach(net.minecraft.world.entity.Entity::discard);
        }

        LoggerFactory.getLogger("TerraVistaTests").info(
                "CONTINENTAL DEEP CAVERN seed={} hub=({},{},{}) ramp={}/{} deepAir={} exposedOres={} deepValue={} upperLichen={}",
                level.getSeed(), hx, hy, hz, walkableRamp, rampSamples, deepAir, exposedOres, deepValueOres, upperLichen);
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
        for (var dir : Direction.values()) {
            if (level.getBlockState(pos.relative(dir)).isAir()) return true;
        }
        return false;
    }

    @GameTest(dimension = "terravista_test:perfect_world", maxTicks = 2400)
    public void navigableNativeFortresses(GameTestHelper helper) {
        var level = helper.getLevel();
        if (!level.structureManager().shouldGenerateStructures()) {
            helper.assertTrue(level.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, BlockPos.ZERO, 100, false) == null,
                    "Structures-off must not leave a fake navigable fortress");
            helper.succeed(); return;
        }
        for (boolean trial : List.of(false, true)) {
            var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            var holder = registry.getOrThrow(trial ? BuiltinStructures.TRIAL_CHAMBERS : BuiltinStructures.STRONGHOLD);
            var tag = trial ? StructureTags.ON_BURIED_TRIAL_CHAMBERS_MAPS : StructureTags.EYE_OF_ENDER_LOCATED;
            var where = level.findNearestMapStructure(tag, BlockPos.ZERO, 100, false);
            helper.assertTrue(where != null, "Native treasure map / eye lookup must find a start: " + tag);
            var start = level.getChunk(where).getStartForStructure(holder.value());
            helper.assertTrue(start != null && !start.getPieces().isEmpty(), "Navigation points to a real start " + where);
            var hall = start.getPieces().stream().filter(HallPiece.class::isInstance).map(HallPiece.class::cast).findFirst()
                    .orElseThrow(() -> new AssertionError("Native start missing reconstruction at " + where + " pieces=" + start.getPieces().size()));
            var gate = hall.gate(); int floor = hall.courtY();
            if (trial) helper.assertTrue(start.getPieces().stream().filter(HallPiece.class::isInstance)
                    .noneMatch(p -> p.getBoundingBox().isInside(gate.offset(28,-2,21))),
                    "The native piece-based mob exclusion must not extend to the surface above a battle wing");
            var first = hall.toe();
            if (!trial) {
                var target = net.minecraft.world.phys.Vec3.atLowerCornerOf(where);
                helper.assertTrue(dev.richasy.terravista.worldgen.structure.UndergroundArchitecture.eyeBearing(level, first.north(42), target)
                                .equals(net.minecraft.world.phys.Vec3.atCenterOf(first.above(2)))
                                && dev.richasy.terravista.worldgen.structure.UndergroundArchitecture.eyeBearing(level, first, target)
                                .equals(net.minecraft.world.phys.Vec3.atCenterOf(gate.offset(0,2,-7)))
                                && dev.richasy.terravista.worldgen.structure.UndergroundArchitecture.eyeBearing(level, first.north(220), target).equals(target),
                        "A nearby throw should signal the actual approach and then the arch; distant throws still use the native fix");
            }
            Predicate<BlockPos> bounds = p -> Math.abs(p.getX()-gate.getX()) <= 37 && p.getZ() >= gate.getZ()-28
                    && p.getZ() <= gate.getZ()+32 && p.getY() >= floor && p.getY() <= Math.max(first.getY(),gate.getY())+1;
            var reachable = walk(level, first, bounds);
            for (int[] point : trial ? new int[][]{{0,12},{-19,21},{19,21},{-31,20},{31,20}}
                    : new int[][]{{0,12},{14,21},{25,21},{27,21}}) {
                var goal = new BlockPos(gate.getX()+point[0], floor, gate.getZ()+point[1]);
                helper.assertTrue(reachable.contains(goal), "Unwalkable gate/court/wing " + goal + " from " + first
                        + ", reachable=" + reachable.size() + " minY=" + reachable.stream().mapToInt(BlockPos::getY).min());
            }
            var nativeCfg = StructurePieceSerializationContext.fromLevel(level);
            var copy = StructureStart.load(nativeCfg, start.createTag(nativeCfg, start.getChunkPos()), level.getSeed(), holder.value());
            helper.assertTrue(copy != null && copy.getReferences() == start.getReferences() && copy.getStructure() == holder.value()
                    && copy.getPieces().stream().anyMatch(p -> p instanceof HallPiece h && h.gate().equals(gate)
                    && h.courtY() == floor && h.trial() == trial), "Actual native start persistence lost the landmark");
            var gen = level.getChunkSource().getGenerator();
            var source = (FullBiomeSource)gen.getBiomeSource();
            var old = source.preset().value().copy(); old.structures().architectureVersion = 0;
            var vanilla = source.withPreset(Holder.direct(old));
            var state = level.getChunkSource().randomState();
            var sampler = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
            var baseline = holder.value().generate(holder, level.dimension(), level.registryAccess(), gen, vanilla, sampler, state,
                    level.getStructureTemplateManager(), level.getSeed(), start.getChunkPos(), level, b -> true);
            helper.assertTrue(baseline != null && !baseline.getPieces().isEmpty() && baseline.getPieces().stream().noneMatch(HallPiece.class::isInstance)
                    && inventory(baseline).equals(inventory(start)),
                    "Rehousing gameplay rooms may add masonry, not extra loot modules or legacy architecture");
            var invalid = holder.value().generate(holder, level.dimension(), level.registryAccess(), gen, source, sampler, state,
                    level.getStructureTemplateManager(), level.getSeed(), start.getChunkPos(), level, b -> false);
            helper.assertTrue(invalid == null || invalid.getPieces().isEmpty(), "A rejected placement must never acquire a marker or rooms");
            int spawners=0, vaults=0, frames=0, filled=0;
            for (int z=gate.getZ()+12; z<=gate.getZ()+30; z++) for (int x=gate.getX()-36; x<=gate.getX()+39; x++) {
                for (int y=floor; y<=floor+7; y++) {
                    var p=new BlockPos(x,y,z); var block=level.getBlockState(p);
                    if (block.is(Blocks.END_PORTAL_FRAME)) {
                        frames++;
                        if (block.getValue(net.minecraft.world.level.block.EndPortalFrameBlock.HAS_EYE)) filled++;
                    }
                    if (level.getBlockEntity(p) instanceof TrialSpawnerBlockEntity be) {
                        var s=be.getTrialSpawner();
                        helper.assertTrue(!s.normalConfig().spawnPotentialsDefinition().isEmpty()
                                && !s.ominousConfig().spawnPotentialsDefinition().isEmpty(), "Both native trial configs required");
                        spawners++;
                    }
                    if (level.getBlockEntity(p) instanceof VaultBlockEntity be) {
                        var cfg=be.getConfig();
                        helper.assertTrue(cfg.keyItem().is(x>gate.getX() ? Items.OMINOUS_TRIAL_KEY : Items.TRIAL_KEY)
                                && cfg.lootTable().identifier().getPath().startsWith("chests/trial_chambers/reward"), "Real keyed vault");
                        vaults++;
                    }
                }
            }
            helper.assertTrue(trial ? spawners >= 2 && vaults == 2 && frames == 0 : frames == 12 && spawners == 0,
                    "Real portal or battle modules: " + frames + "/" + spawners + "/" + vaults);
            LoggerFactory.getLogger("TerraVistaTests").info("Native fortress trial={} nav={} gate={} court={} reachable={} pieces={}->{} frames={} eyes={} spawners={} vaults={}",
                    trial,where,gate,floor,reachable.size(),baseline.getPieces().size(),start.getPieces().size(),frames,filled,spawners,vaults);
        }
        helper.succeed();
    }

    private static HashSet<BlockPos> walk(ServerLevel level, BlockPos start, Predicate<BlockPos> bounds) {
        var seen=new HashSet<BlockPos>(); var q=new ArrayDeque<BlockPos>();
        if (stands(level,start)) { seen.add(start); q.add(start); }
        while (!q.isEmpty()) {
            var p=q.remove();
            for (var dir:Direction.Plane.HORIZONTAL) for (int dy=-1; dy<=1; dy++) {
                var n=p.relative(dir).above(dy);
                if (bounds.test(n) && !seen.contains(n) && stands(level,n) && connects(level,p,n)) { seen.add(n);q.add(n); }
            }

        }
        return seen;
    }
    private static java.util.Map<String,Long> inventory(StructureStart start) {
        return start.getPieces().stream().filter(p -> !(p instanceof HallPiece)).collect(java.util.stream.Collectors.groupingBy(
                p -> p instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pool
                        && pool.getElement() instanceof net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement single
                        ? String.valueOf(single.getTemplateLocation()) : String.valueOf(net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_PIECE.getKey(p.getType())),
                java.util.stream.Collectors.counting()));
    }
    private static boolean connects(ServerLevel l, BlockPos a, BlockPos b) {
        int dx=Math.abs(a.getX()-b.getX()), dz=Math.abs(a.getZ()-b.getZ());
        if (dx>1 || dz>1 || Math.abs(a.getY()-b.getY())>1) return false;
        if (b.getY()>a.getY() && !clear(l,a.above(3)) || a.getY()>b.getY() && !clear(l,b.above(3))) return false;
        if (dx!=1 || dz!=1) return true;
        for (int y=Math.min(a.getY(),b.getY()); y<=Math.max(a.getY(),b.getY()); y++)
            if (stands(l,new BlockPos(a.getX(), y, b.getZ())) || stands(l,new BlockPos(b.getX(), y, a.getZ()))) return true;
        return false;
    }
    private static boolean stands(ServerLevel l, BlockPos p) {
        var b=l.getBlockState(p); var shape=b.getCollisionShape(l,p);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y)>=(b.is(Blocks.DIRT_PATH) ? 0.9375 : 0.99) && b.getFluidState().isEmpty()
                && clear(l,p.above()) && clear(l,p.above(2));
    }
    private static boolean clear(ServerLevel l, BlockPos p) {
        var b=l.getBlockState(p);
        return b.getFluidState().isEmpty() && (b.getCollisionShape(l,p).isEmpty()
                || b.is(Blocks.SNOW) && b.getCollisionShape(l,p).max(Direction.Axis.Y)<=0.5);
    }
}
