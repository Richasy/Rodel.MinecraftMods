package dev.richasy.terravista.acceptance;

import com.google.gson.Gson;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.client.AcceptanceIslandDraft;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;

public final class BackgroundAcceptanceClient implements ClientModInitializer {
    private static final Gson GSON = new Gson();
    private static final boolean ENABLED = "1".equals(System.getenv("TERRAVISTA_ACCEPTANCE"));
    private static volatile String status = "{\"enabled\":false}";
    private static Capture capture;
    private static Creation creation;
    private static BlindFieldWalk walk;
    private static EyeApproach eyes;
    private static boolean walkSaved;
    private static Map<String, Object> rejection;
    private static long frames;
    private static int ticks;
    private static Long startupSeed;
    private static boolean startupConsumed;
    private static boolean experimentalBackupRequested;
    private static String startupError;

    @Override
    public void onInitializeClient() {
        if (!ENABLED) return;
        String initialSeed = System.getenv("TERRAVISTA_ACCEPTANCE_CREATE_SEED");
        if (initialSeed != null) {
            try {
                startupSeed = Long.parseLong(initialSeed);
            } catch (NumberFormatException exception) {
                startupError = "TERRAVISTA_ACCEPTANCE_CREATE_SEED must be a signed 64-bit integer";
            }
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                dispatcher.register(Commands.literal("terravista_acceptance")
                        .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) && owns(source))
                        .then(Commands.literal("status").executes(context -> {
                            context.getSource().sendSuccess(() -> Component.literal(status), false);
                            return 1;
                        }))
                        .then(Commands.literal("survey").executes(context -> survey(context.getSource())))
                        .then(Commands.literal("grovesurvey").executes(context -> IslandGroveSurvey.run(context.getSource())))
                        .then(Commands.literal("homecave").executes(context -> {
                            var source=context.getSource();
                            var l=source.getLevel();
                            var c=((FTFRandomState)(Object)l.getChunkSource().randomState()).generatorContext();
                            if(c==null || c.startingIsland()==null) return 0;
                            var result=new LinkedHashMap<String,Object>();
                            result.put("seed",l.getSeed());result.put("world",source.getServer().getWorldData().getLevelName());
                            result.put("center",List.of(c.startingIsland().centerX(),c.startingIsland().centerZ()));
                            result.put("size",c.preset.world().properties.startingIslandSize);
                            result.put("layout",c.preset.world().properties.islandLayout);
                            try {result.put("path",dev.richasy.terravista.testsupport.HomeCaveWalk.inspect(l));}
                            catch(RuntimeException problem){source.sendFailure(Component.literal(problem.toString()));return 0;}
                            source.sendSuccess(()->Component.literal(GSON.toJson(result)),false);return 1;
                        }))
                        .then(Commands.literal("island").executes(context -> {
                            var source=context.getSource();
                            var c=((FTFRandomState)(Object)source.getLevel().getChunkSource().randomState()).generatorContext();
                            if(c==null || c.startingIsland()==null) return 0;
                            var i=c.startingIsland();
                            source.sendSuccess(()->Component.literal(GSON.toJson(Map.of("center",List.of(i.centerX(),i.centerZ()),
                                    "sea",c.levels.waterY,"seed",source.getLevel().getSeed(),
                                    "world",source.getServer().getWorldData().getLevelName()))),false);
                            return 1;
                        }))
                        .then(Commands.literal("underground").executes(context -> underground(context.getSource())))
                        .then(Commands.literal("eyewalk").executes(context -> {
                            var mc = Minecraft.getInstance();
                            mc.execute(() -> {
                                if (!busy() && mc.player != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL
                                        && mc.player.getMainHandItem().is(net.minecraft.world.item.Items.ENDER_EYE))
                                    eyes = new EyeApproach(mc);
                            });
                            return 1;
                        }))
                        .then(Commands.literal("fieldwalk").executes(context -> {
                            var mc = Minecraft.getInstance();
                            mc.execute(() -> {
                                if (busy() || creation == null || !creation.state.equals("ready") || mc.player == null
                                        || mc.gui.screen() != null || mc.gameMode.getPlayerMode() != GameType.SURVIVAL) return;
                                walk = new BlindFieldWalk(mc);
                                walkSaved = false;
                            });
                            return 1;
                        }))
                        .then(Commands.literal("capture").then(Commands.argument("label", StringArgumentType.word())
                                .executes(context -> {
                                    String label = StringArgumentType.getString(context, "label");
                                    if (!label.matches("[A-Za-z0-9_-]{1,48}")) return 0;
                                    String id = UUID.randomUUID().toString();
                                    Minecraft.getInstance().execute(() -> queueCapture(id, label));
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            "{\"captureId\":\"" + id + "\",\"state\":\"queued\"}"), false);
                                    return 1;
                                })))
                        .then(Commands.literal("draftisland").then(Commands.argument("seed", LongArgumentType.longArg())
                                .then(Commands.argument("spec", StringArgumentType.word()).executes(context -> {
                                    long seed=LongArgumentType.getLong(context,"seed");
                                    var draft=AcceptanceIslandDraft.parse(StringArgumentType.getString(context,"spec"));
                                    String name="TV-Acceptance-Draft-"+seed+"-"+System.currentTimeMillis();
                                    Minecraft.getInstance().execute(()->queueCreation(seed,name,true,draft));
                                    context.getSource().sendSuccess(()->Component.literal(GSON.toJson(Map.of("world",name,"seed",seed,"state","queued"))),false);
                                    return 1;
                                }))))
                        .then(Commands.literal("createisland").then(Commands.argument("seed", LongArgumentType.longArg())
                                .executes(context -> {
                                    long seed = LongArgumentType.getLong(context, "seed");
                                    String name = "TV-Acceptance-Island-" + seed + "-" + System.currentTimeMillis();
                                    Minecraft.getInstance().execute(() -> queueCreation(seed, name, true));
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            GSON.toJson(Map.of("world", name, "seed", seed, "state", "queued"))), false);
                                    return 1;
                                })))
                        .then(Commands.literal("create").then(Commands.argument("seed", LongArgumentType.longArg())
                                .executes(context -> {
                                    long seed = LongArgumentType.getLong(context, "seed");
                                    String name = "TV-Acceptance-" + seed + "-" + System.currentTimeMillis();
                                    Minecraft.getInstance().execute(() -> queueCreation(seed, name, false));
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            GSON.toJson(Map.of("world", name, "seed", seed, "state", "queued"))), false);
                                    return 1;
                                })))));
        ClientTickEvents.END_CLIENT_TICK.register(BackgroundAcceptanceClient::tick);
    }

    private static boolean owns(CommandSourceStack source) {
        Minecraft client = Minecraft.getInstance();
        IntegratedServer server = client.getSingleplayerServer();
        return server != null && !server.isPublished() && server == source.getServer()
                && client.player != null && source.getPlayer() != null
                && client.player.getUUID().equals(source.getPlayer().getUUID());
    }

    private static int survey(CommandSourceStack source) {
        var level = source.getLevel();
        var context = ((FTFRandomState) (Object) level.getChunkSource().randomState()).generatorContext();
        if (context == null || context.preset.terrain().general.landscapeVersion != 1) return 0;
        var center = source.getPlayer().blockPosition();
        var pos = new BlockPos.MutableBlockPos();
        int loaded = 0, missing = 0, protectedColumns = 0, openRoofs = 0, caveAir = 0;
        List<Object> holes = new ArrayList<>(), entrances = new ArrayList<>();
        Map<String, Object> bestCave = new LinkedHashMap<>();
        Map<String, Integer> naturalMaterials = new LinkedHashMap<>();
        Map<String, Integer> surfaceBiomes = new LinkedHashMap<>();
        Map<Integer, Integer> publishedCurrents = new LinkedHashMap<>();
        int bestScore = -1;
        for (int dz = -64; dz <= 64; dz += 4) {
            for (int dx = -64; dx <= 64; dx += 4) {
                int x = center.getX() + dx, z = center.getZ() + dz;
                var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) { missing++; continue; }
                loaded++;
                var cell = context.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                int height = context.levels.scale(cell.height);
                String surfaceBiome = chunk.getBiome(x, height + 4, z)
                        .unwrapKey().orElseThrow().identifier().toString();
                surfaceBiomes.merge(surfaceBiome, 1, Integer::sum);
                var flow = dev.richasy.terravista.worldgen.full.RiverFlowData.get(chunk);
                if (flow != null && cell.terrain.isRiver() && cell.hasFlow) {
                    int strength = Math.round(flow.strength(x & 15, z & 15) * 7);
                    if (strength > 0) publishedCurrents.merge(strength, 1, Integer::sum);
                }

                for (int depth : new int[]{1, 6, 12, 24}) {
                    var state = chunk.getBlockState(pos.set(x, height - depth, z));
                    var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    if (id.getNamespace().equals("terravista")) naturalMaterials.merge(id.getPath(), 1, Integer::sum);
                }
                if (cell.natural != null && height > context.levels.waterY + 4
                        && cell.natural.portalDensity(height - 8, height) > 0) {
                    protectedColumns++;
                    if (chunk.getBlockState(pos.set(x, height - 8, z)).isAir()) {
                        openRoofs++;
                        if (holes.size() < 24) holes.add(List.of(x, height - 8, z));
                    }
                }
                if (cell.natural != null && cell.natural.mouthWeight() > 0.1f
                        && cell.natural.tubeDistanceSquared() < 1 && entrances.size() < 12) {
                    int y = Math.round(cell.natural.tubeHeight()
                            + (height - cell.natural.rawHeight()) * cell.natural.mouthWeight());
                    if (chunk.getBlockState(pos.set(x, y, z)).isAir()) entrances.add(List.of(x, y, z));
                }
                for (int y = height - 32; y > level.getMinY() + 16; y--) {
                    if (!chunk.getBlockState(pos.set(x, y, z)).isAir()) continue;
                    caveAir++;
                    if (chunk.getBlockState(pos.set(x, y - 1, z)).isAir()
                            || !chunk.getBlockState(pos).getFluidState().isEmpty()) continue;
                    boolean headroom = true;
                    for (int h = 1; h <= 5; h++) {
                        if (!chunk.getBlockState(pos.set(x, y + h, z)).isAir()) { headroom = false; break; }
                    }
                    if (!headroom) continue;
                    String biome = chunk.getBiome(x, y, z)
                            .unwrapKey().orElseThrow().identifier().toString();
                    int score = biome.endsWith("lush_caves") ? 50 : biome.endsWith("dripstone_caves") ? 30 : 0;
                    for (int oz = -8; oz <= 8; oz += 4) {
                        for (int ox = -8; ox <= 8; ox += 4) {
                            var neighbor = level.getChunkSource().getChunkNow((x + ox) >> 4, (z + oz) >> 4);
                            if (neighbor != null && neighbor.getBlockState(pos.set(x + ox, y + 2, z + oz)).isAir()) score++;
                        }
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        bestCave = new LinkedHashMap<>(Map.of("position", List.of(x + 0.5, (double) y, z + 0.5),
                                "biome", biome, "score", score, "surfaceY", height));
                    }
                }
            }
        }
        var report = new LinkedHashMap<String, Object>();
        report.put("world", source.getServer().getWorldData().getLevelName());
        report.put("seed", level.getSeed());
        report.put("ecosystemVersion", context.preset.terrain().general.ecosystemVersion);
        report.put("riverMorphologyVersion", context.preset.rivers().morphologyVersion);
        report.put("caveEntranceVersion", context.preset.caves().entranceVersion);
        report.put("landscapeMosaicVersion", context.preset.climate().ecotoneVersion);
        report.put("loadedSurfaceBiomes", surfaceBiomes);
        report.put("surfaceBiomeSampleRadius", 64);
        report.put("surfaceBiomeSampleStride", 4);
        if (context.generator.getHeightmap().terrain()
                instanceof dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape landscape) {
            var mouths = new ArrayList<Object>();
            for (var raw : landscape.mouthsNear(center.getX(), center.getZ(), 96)) {
                mouths.add(dev.richasy.terravista.worldgen.nature.CaveMouthFeature.resolve(context, raw));
            }
            report.put("nearbyCaveMouths", mouths);
        }
        report.put("publishedCurrentSamples", publishedCurrents);
        report.put("centerBiome", level.getBiome(center).unwrapKey().orElseThrow().identifier().toString());
        report.put("naturalMaterialSamples", naturalMaterials);
        report.put("center", List.of(center.getX(), center.getY(), center.getZ()));
        report.put("loadedColumns", loaded);
        report.put("unloadedColumns", missing);
        report.put("ordinaryRoofColumns", protectedColumns);
        report.put("openRoofsAtDepth8", openRoofs);
        report.put("openRoofPositions", holes);
        report.put("deepAirSamples", caveAir);
        report.put("entrances", entrances);
        report.put("bestCave", bestCave);
        try {
            Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve("terravista-acceptance-survey.json"),
                    GSON.toJson(report));
        } catch (java.io.IOException exception) {
            source.sendFailure(Component.literal(exception.toString()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(GSON.toJson(report)), false);
        return 1;
    }

    private static int underground(CommandSourceStack source) {
        var level = source.getLevel();
        var report = new LinkedHashMap<String,Object>();
        var centre = source.getPlayer().blockPosition();
        var c = ((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        if (c == null || !(c.generator.getHeightmap().terrain()
                instanceof dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape terrain)) return 0;
        report.put("seed", level.getSeed());
        report.put("world", source.getServer().getWorldData().getLevelName());
        var gallery = terrain.mouthsNear(centre.getX(), centre.getZ(), 4096).stream()
                .map(terrain::galleryAt).filter(g -> g != null && g.outlet()!=null && g.main().scale()>0.60)
                .min(java.util.Comparator.comparingDouble(g -> Math.hypot(g.main().x()-centre.getX(), g.main().z()-centre.getZ())));
        gallery.ifPresent(g -> report.put("cave",g));
        for (boolean trial : List.of(false,true)) {
            var where = level.findNearestMapStructure(trial ? net.minecraft.tags.StructureTags.ON_BURIED_TRIAL_CHAMBERS_MAPS
                    : net.minecraft.tags.StructureTags.EYE_OF_ENDER_LOCATED,centre,100,false);
            if (where == null) continue;
            var key=trial ? net.minecraft.world.level.levelgen.structure.BuiltinStructures.TRIAL_CHAMBERS
                    : net.minecraft.world.level.levelgen.structure.BuiltinStructures.STRONGHOLD;
            var original=level.getChunk(where).getStartForStructure(level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key).value());
            if (original == null) continue;
            original.getPieces().stream().filter(dev.richasy.terravista.worldgen.structure.HallPiece.class::isInstance)
                    .map(dev.richasy.terravista.worldgen.structure.HallPiece.class::cast).findFirst().ifPresent(h -> {
                        var p=h.gate();
                        report.put(trial ? "trial" : "stronghold",Map.of("gate",List.of(p.getX(),p.getY(),p.getZ()),
                                "navigation",List.of(where.getX(),where.getY(),where.getZ()),"courtY",h.courtY()));
                    });
        }
        try {
            Files.writeString(Minecraft.getInstance().gameDirectory.toPath().resolve("terravista-underground.json"), GSON.toJson(report));
        } catch (java.io.IOException e) { source.sendFailure(Component.literal(e.toString())); return 0; }
        source.sendSuccess(() -> Component.literal(GSON.toJson(report)),false);
        return 1;
    }

    private static void queueCapture(String id, String label) {
        Minecraft client = Minecraft.getInstance();
        if (busy() || client.player == null || client.level == null) {
            rejection = Map.of("id", id, "state", "failed", "error", "Client not ready or an acceptance operation is pending");
            publish(client);
            return;
        }
        capture = new Capture(id, label, client.level, client.gui.hud.isHidden(), frames + 3);
        capture.lockedYaw = client.player.getYRot();
        capture.lockedPitch = client.player.getXRot();
        client.options.pauseOnLostFocus = false;
        if (client.gui.screen() instanceof PauseScreen) client.gui.setScreen(null);
        if (!client.gui.hud.isHidden()) client.gui.hud.toggle();
        publish(client);
    }

    public static void beforeCamera(Minecraft client) {
        if (!ENABLED || capture == null || capture.finished() || client.player == null
                || client.level != capture.level) return;
        if (client.getCameraEntity() != client.player) client.setCameraEntity(client.player);
        client.player.setYRot(capture.lockedYaw);
        client.player.setXRot(capture.lockedPitch);
        client.player.yRotO = capture.lockedYaw;
        client.player.xRotO = capture.lockedPitch;
    }

    public static void afterRender(Minecraft client) {
        if (!ENABLED) return;
        frames++;
        if (capture == null || !capture.state.equals("queued")) return;
        if (client.level != capture.level) {
            finishCapture(client, capture, "failed", "World changed before capture");
            return;
        }
        if (System.currentTimeMillis() - capture.queuedAt > 30_000) {
            finishCapture(client, capture, "failed", "Renderer unavailable; no window activation requested");
            return;
        }
        if (frames < capture.afterFrame || client.getWindow().isIconified()
                || client.gui.screen() != null || client.player == null) return;
        Capture job = capture;
        IntegratedServer server = client.getSingleplayerServer();
        if (server == null || server.isPublished()) {
            finishCapture(client, job, "failed", "Owned singleplayer session is no longer available");
            return;
        }
        job.state = "capturing";
        job.activeWindow = client.isWindowActive();
        job.x = client.player.getX();
        job.y = client.player.getY();
        job.z = client.player.getZ();
        job.yaw = client.player.getYRot();
        job.pitch = client.player.getXRot();
        job.world = server.getWorldData().getLevelName();
        job.seed = server.overworld().getSeed();
        var camera = client.gameRenderer.mainCamera();
        job.cameraPose = List.of(camera.position().x, camera.position().y, camera.position().z,
                (double) camera.yRot(), (double) camera.xRot());
        job.dh = dhStatus();
        var target = client.gameRenderer.mainRenderTarget();
        job.width = target.width;
        job.height = target.height;
        String fileName = "terravista-" + job.label + "-" + job.id + ".png";
        job.file = client.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR).resolve(fileName);
        try {
            Screenshot.grab(client.gameDirectory, fileName, target, 1, feedback -> client.execute(() -> {
                boolean written = Files.isRegularFile(job.file);
                if (!job.finished()) {
                    finishCapture(client, job, written ? "completed" : "failed",
                            written ? null : feedback.getString());
                }
            }));
        } catch (Exception exception) {
            finishCapture(client, job, "failed", exception.toString());
        }
    }

    private static void finishCapture(Minecraft client, Capture job, String state, String error) {
        job.error = error;
        job.state = state;
        job.level = null;
        if (client.gui.hud.isHidden() != job.wasHidden) client.gui.hud.toggle();
        publish(client);
    }

    private static void queueCreation(long seed, String name, boolean island) {
        queueCreation(seed,name,island,null);
    }

    private static void queueCreation(long seed, String name, boolean island, AcceptanceIslandDraft draft) {
        Minecraft client = Minecraft.getInstance();
        if (busy()) {
            rejection = Map.of("world", name, "state", "failed", "error", "An acceptance operation is already pending");
            publish(client);
            return;
        }
        creation = new Creation(seed, name, client.getSingleplayerServer(), ticks + 3, island, draft);
        publish(client);
    }

    private static void tick(Minecraft client) {
        if (!ENABLED) return;
        ticks++;
        String reopening = System.getenv("TERRAVISTA_ACCEPTANCE_OPEN_WORLD");
        if (!experimentalBackupRequested && reopening != null
                && reopening.startsWith("TV-Acceptance-") && reopening.matches("[A-Za-z0-9_-]{1,96}")
                && Files.isDirectory(client.gameDirectory.toPath().resolve("saves").resolve(reopening))
                && client.gui.screen() instanceof BackupConfirmScreen screen
                && screen.getTitle().getString().equals(
                        Component.translatable("selectWorld.backupQuestion.experimental").getString())) {
            for (var child : screen.children()) {
                if (child instanceof Button button && button.getMessage().getString().equals(
                        Component.translatable("selectWorld.backupJoinConfirmButton").getString())) {
                    experimentalBackupRequested = true;
                    button.onPress(new InputWithModifiers() {
                        @Override
                        public int input() { return 0; }

                        @Override
                        public int modifiers() { return 0; }
                    });
                    break;
                }
            }
        }
        if (startupSeed != null && !startupConsumed && client.level == null
                && client.gui.screen() instanceof TitleScreen && client.gui.overlay() == null) {
            startupConsumed = true;
            boolean island="1".equals(System.getenv("TERRAVISTA_ACCEPTANCE_STARTING_ISLAND"));
            String spec=System.getenv("TERRAVISTA_ACCEPTANCE_ISLAND_SPEC");
            try {
                var draft=spec==null?null:AcceptanceIslandDraft.parse(spec);
                queueCreation(startupSeed,"TV-Acceptance-"+(draft!=null?"Draft-":island?"Island-":"")+startupSeed+"-"+System.currentTimeMillis(),island||draft!=null,draft);
            } catch (IllegalArgumentException ex) { startupError=ex.getMessage(); }
        }
        if (capture != null && !capture.finished() && System.currentTimeMillis() - capture.queuedAt > 30_000) {
            finishCapture(client, capture, capture.state.equals("capturing") ? "unknown" : "failed",
                    "Capture timeout; no window activation requested");
        }
        if (creation != null && creation.state.equals("queued") && ticks >= creation.afterTick) {
            Creation job = creation;
            job.state = "creating";
            try {
                client.disconnectWithSavingScreen();
                var packs=job.draft==null ? WorldDataConfiguration.DEFAULT : job.draft.export(client.gameDirectory.toPath(),job.name);
                client.createWorldOpenFlows().createFreshLevel(job.name,
                        new LevelSettings(job.name, GameType.SURVIVAL, LevelSettings.DifficultySettings.DEFAULT,
                                true, packs),
                        new WorldOptions(job.seed, true, false),
                        registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(
                                ResourceKey.create(Registries.WORLD_PRESET,
                                        Identifier.fromNamespaceAndPath("terravista", job.draft!=null ? "full_custom" : job.island ? "survival_island" : "perfect_world")))
                                .value().createWorldDimensions(),
                        new TitleScreen());
            } catch (Exception exception) {
                job.state = "failed";
                job.error = exception.toString();
                job.previous = null;
            }
        }
        if (creation != null && creation.state.equals("creating")
                && client.getSingleplayerServer() != null && client.getSingleplayerServer() != creation.previous
                && client.level != null && client.player != null) {
            creation.state = "ready";
            creation.previous = null;
        }
        if (ticks % 20 == 0) publish(client);
        if (eyes != null && eyes.outcome.equals("walking")) eyes.step(client);
        if (walk != null && !walkSaved) {
            walk.step(client);
            if (walk.active() && walk.ticks % 10 == 0 && enteredMarkedPassage(client)) {
                walk.finish(client, "entered-dry-marked-passage");
            }
            if (!walk.active()) {
                var evidence = new LinkedHashMap<>(walk.info(true));
                evidence.put("world", creation.name);
                evidence.put("seed", creation.seed);
                try {
                    Files.writeString(client.gameDirectory.toPath().resolve("terravista-walk-" + creation.name + ".json"),
                            GSON.toJson(evidence));
                } catch (java.io.IOException exception) {
                    startupError = "Unable to write field walk: " + exception;
                }
                walkSaved = true;
                publish(client);
            }
        }
    }

    // Grader only. The driver receives no seed, candidate coordinates, biome map or grading hints.
    private static boolean enteredMarkedPassage(Minecraft mc) {
        var p = mc.player;
        if (p == null || !p.onGround() || p.isInWater()) return false;
        var pos = p.blockPosition();
        var roof = mc.level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),
                p.getEyePosition().add(0, 7, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        if (roof.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return false;
        var owner = (FTFRandomState)(Object) mc.getSingleplayerServer().overworld().getChunkSource().randomState();
        var c = owner.generatorContext();
        if (c == null || !(c.generator.getHeightmap().terrain()
                instanceof dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape l)) return false;
        for (var raw : l.mouthsNear(pos.getX(), pos.getZ(), 16)) {
            float t = raw.forward(pos.getX(), pos.getZ());
            if (t < 3 || t > 18 || Math.abs(raw.side(pos.getX(), pos.getZ())) > 2.5f) continue;
            var m = dev.richasy.terravista.worldgen.nature.CaveMouthFeature.resolve(c, raw);
            if (Math.abs(p.getY() - (m.floor(t) + 1)) <= 2) return true;
        }
        return false;
    }

    private static void publish(Minecraft client) {
        var result = new LinkedHashMap<String, Object>();
        result.put("enabled", ENABLED);
        result.put("sampledAt", System.currentTimeMillis());
        result.put("windowActive", client.isWindowActive());
        result.put("iconified", client.getWindow().isIconified());
        result.put("renderedFrames", frames);
        result.put("experimentalBackupRequested", experimentalBackupRequested);
        if (startupError != null) result.put("startupError", startupError);
        result.put("screen", client.gui.screen() == null ? null : client.gui.screen().getClass().getName());
        result.put("screenTitle", client.gui.screen() == null ? null : client.gui.screen().getTitle().getString());
        if (client.getSingleplayerServer() != null) {
            result.put("world", client.getSingleplayerServer().getWorldData().getLevelName());
            result.put("seed", client.getSingleplayerServer().overworld().getSeed());
        }
        if (client.player != null) {
            result.put("position", List.of(client.player.getX(), client.player.getY(), client.player.getZ()));
            var camera = client.gameRenderer.mainCamera();
            result.put("cameraPose", List.of(camera.position().x, camera.position().y, camera.position().z,
                    (double) camera.yRot(), (double) camera.xRot()));
        }
        result.put("dh", dhStatus());
        if (capture != null) result.put("capture", capture.info());
        if (creation != null) result.put("creation", creation.info());
        if (walk != null) result.put("fieldwalk", walk.info(false));
        if (eyes != null) result.put("eyewalk", eyes.info());
        if (rejection != null) result.put("rejection", rejection);
        status = GSON.toJson(result);
        Path destination = client.gameDirectory.toPath().resolve("terravista-acceptance-status.json");
        Path temporary = destination.resolveSibling("terravista-acceptance-status.tmp");
        try {
            Files.writeString(temporary, status);
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.io.IOException ignored) {
            // The live command remains available if a filesystem reader holds the status file open.
        }
    }

    private static boolean busy() {
        return capture != null && !capture.finished() || creation != null && !creation.finished() || walk != null && walk.active()
                || eyes != null && eyes.outcome.equals("walking");
    }

    private static List<String> dhStatus() {
        if (!FabricLoader.getInstance().isModLoaded("distanthorizons")) return List.of("DH not installed");
        try {
            var lines = new ArrayList<String>();
            Class.forName("com.seibel.distanthorizons.core.logging.f3.F3Screen")
                    .getMethod("addStringToDisplay", List.class).invoke(null, lines);
            return lines.stream().filter(line -> line.contains("Tasks") || line.contains("in progress")
                    || line.contains("Queue")).limit(12).toList();
        } catch (Exception exception) {
            return List.of("DH public overlay unavailable: " + exception.getClass().getSimpleName());
        }
    }

    private static final class Capture {
        final String id;
        final String label;
        ClientLevel level;
        final boolean wasHidden;
        final long afterFrame;
        final long queuedAt = System.currentTimeMillis();
        String state = "queued";
        String error;
        Path file;
        int width;
        int height;
        boolean activeWindow;
        String world;
        long seed;
        double x;
        double y;
        double z;
        float yaw;
        float pitch;
        float lockedYaw;
        float lockedPitch;
        List<Double> cameraPose = List.of();
        List<String> dh = List.of();

        Capture(String id, String label, ClientLevel level, boolean wasHidden, long afterFrame) {
            this.id = id;
            this.label = label;
            this.level = level;
            this.wasHidden = wasHidden;
            this.afterFrame = afterFrame;
        }

        boolean finished() {
            return state.equals("completed") || state.equals("failed") || state.equals("unknown");
        }

        Map<String, Object> info() {
            var result = new LinkedHashMap<String, Object>();
            result.put("id", id);
            result.put("label", label);
            result.put("state", state);
            result.put("worldAtCapture", world);
            result.put("seedAtCapture", seed);
            result.put("error", error);
            result.put("file", file == null ? null : file.toString());
            result.put("width", width);
            result.put("height", height);
            result.put("windowActiveAtCapture", activeWindow);
            result.put("position", List.of(x, y, z));
            result.put("rotation", List.of(yaw, pitch));
            result.put("cameraPose", cameraPose);
            result.put("dhAtCapture", dh);
            return result;
        }
    }

    private static final class Creation {
        final boolean island;
        final AcceptanceIslandDraft draft;
        final long seed;
        final String name;
        IntegratedServer previous;
        final int afterTick;
        String state = "queued";
        String error;

        Creation(long seed, String name, IntegratedServer previous, int afterTick, boolean island, AcceptanceIslandDraft draft) {
            this.island=island;
            this.draft=draft;
            this.seed = seed;
            this.name = name;
            this.previous = previous;
            this.afterTick = afterTick;
        }

        boolean finished() {
            return state.equals("ready") || state.equals("failed");
        }

        Map<String, Object> info() {
            var result = new LinkedHashMap<String, Object>();
            result.put("world", name);
            result.put("seed", seed);
            result.put("state", state);
            result.put("error", error);
            return result;
        }
    }
}
