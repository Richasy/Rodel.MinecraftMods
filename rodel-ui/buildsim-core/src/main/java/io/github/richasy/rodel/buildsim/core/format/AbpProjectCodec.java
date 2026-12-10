package io.github.richasy.rodel.buildsim.core.format;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BuildProjectDocument;
import io.github.richasy.rodel.buildsim.core.model.EntityAnchor;
import io.github.richasy.rodel.buildsim.core.model.FloorSpec;
import io.github.richasy.rodel.buildsim.core.model.GrammarOpRecord;
import io.github.richasy.rodel.buildsim.core.model.HostSlot;
import io.github.richasy.rodel.buildsim.core.model.MaterialRole;
import io.github.richasy.rodel.buildsim.core.model.MaterialRoleBinding;
import io.github.richasy.rodel.buildsim.core.model.ModulePort;
import io.github.richasy.rodel.buildsim.core.model.PlacedCell;
import io.github.richasy.rodel.buildsim.core.model.PreservedAbpEntry;
import io.github.richasy.rodel.buildsim.core.model.SceneComponent;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.TerrainContract;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Strict {@code abp-package/2} ZIP archive reader and writer extending the shared Launcher /
 * Artifact Blueprint contract with {@code extensions/rodel-buildsim/*} semantic payloads and
 * RFC 8785 JCS canonical {@code abp-authoring-revision/1} verification.
 */
public final class AbpProjectCodec {
    public static final String PACKAGE_SCHEMA = "abp-package/2";
    public static final String MODEL_SCHEMA = "blueprint-model/2";
    public static final String REVISION_PROFILE = "abp-authoring-revision/1";

    public static final String MODEL_PATH = "content/models/main.json";
    public static final String COMPONENTS_PATH = "content/editor/components.json";
    public static final String EXT_SCENE_PATH = "extensions/rodel-buildsim/scene.json";
    public static final String EXT_GRAMMAR_PATH = "extensions/rodel-buildsim/grammar.json";
    public static final String EXT_TERRAIN_PATH = "extensions/rodel-buildsim/terrain.json";
    public static final String EXT_PALETTE_PATH = "extensions/rodel-buildsim/palette-roles.json";

    private static final int MAX_ENTRIES = 4096;
    private static final long MAX_ENTRY_BYTES = 64L * 1024L * 1024L;
    private static final long MAX_TOTAL_BYTES = 128L * 1024L * 1024L;
    private static final Set<String> REVISION_ROLES = Set.of(
        "authoring-model", "authoring-components", "authoring-plan", "user-asset", "extension"
    );
    private static final Set<String> PRESERVED_NON_BUILDSIM_ROLES = Set.of(
        "extension", "authoring-plan", "user-asset"
    );
    private static final Set<String> SUPPORTED_CAPABILITIES = Set.of(
        "abp:authoring-project/1",
        "abp:stable-cells/1",
        "abp:component-enable/1",
        "abp:construction-plans/1",
        "abp:user-assets/1"
    );
    private static final Set<String> KNOWN_BUILDSIM_EXT_PATHS = Set.of(
        EXT_SCENE_PATH, EXT_GRAMMAR_PATH, EXT_TERRAIN_PATH, EXT_PALETTE_PATH
    );
    private static final Map<String, String> KNOWN_BUILDSIM_OWNERS = Map.of(
        EXT_SCENE_PATH, "rodel:buildsim-scene",
        EXT_GRAMMAR_PATH, "rodel:buildsim-grammar",
        EXT_TERRAIN_PATH, "rodel:buildsim-terrain",
        EXT_PALETTE_PATH, "rodel:buildsim-palette"
    );

    private AbpProjectCodec() {}

    public record ReadIssue(String role, @Nullable String ownerId, String path, String detail) {}

    public record ReadResult(
        BuildProjectDocument document,
        String revisionId,
        String archiveSha256,
        boolean revisionVerified,
        List<ReadIssue> issues
    ) {
        public ReadResult {
            issues = List.copyOf(issues);
        }
    }

    private static final class EntryPayload {
        private final String path;
        private final String role;
        private final @Nullable String ownerId;
        private final byte @Nullable [] bytes;
        private final boolean valid;

        private EntryPayload(String path, String role, @Nullable String ownerId, byte @Nullable [] bytes, boolean valid) {
            this.path = path;
            this.role = role;
            this.ownerId = ownerId;
            this.bytes = bytes;
            this.valid = valid;
        }

        String path() { return path; }
        String role() { return role; }
        @Nullable String ownerId() { return ownerId; }
        byte @Nullable [] bytes() { return bytes; }
        boolean valid() { return valid; }
    }

    public static byte[] write(BuildProjectDocument doc) throws IOException {
        Objects.requireNonNull(doc, "doc");
        List<SceneComponent> components = doc.components().isEmpty()
            ? List.of(new SceneComponent("main", "Main", SceneDomain.STRUCTURES, "1F", doc.siteBox().min(), true, null))
            : doc.components();

        Map<String, Integer> componentIndex = new HashMap<>();
        for (int i = 0; i < components.size(); i++) {
            String id = components.get(i).id();
            if (componentIndex.put(id, i) != null) {
                throw new IOException("Duplicate component id: " + id);
            }
        }

        List<BlockStateSpec> palette = new ArrayList<>();
        Map<String, Integer> paletteIndex = new HashMap<>();
        JsonArray cellsJson = new JsonArray();
        JsonArray cellIdsJson = new JsonArray();
        Set<String> seenCellIds = new HashSet<>();
        Set<BlockPos3i> seenPositions = new HashSet<>();
        for (PlacedCell cell : doc.cells()) {
            if (cell.state().isAir()) {
                continue;
            }
            if (!seenCellIds.add(cell.cellId())) {
                throw new IOException("Duplicate cell_id: " + cell.cellId());
            }
            if (!seenPositions.add(cell.pos())) {
                throw new IOException("Duplicate cell occupancy at " + cell.pos());
            }
            Integer compIdx = componentIndex.get(cell.componentId());
            if (compIdx == null) {
                throw new IOException("Unknown component id referenced by cell: " + cell.componentId());
            }
            String stateKey = cell.state().toCanonicalString();
            Integer palIdx = paletteIndex.get(stateKey);
            if (palIdx == null) {
                palIdx = palette.size();
                palette.add(cell.state());
                paletteIndex.put(stateKey, palIdx);
            }
            JsonArray row = new JsonArray();
            row.add(cell.pos().x());
            row.add(cell.pos().y());
            row.add(cell.pos().z());
            row.add(palIdx);
            row.add(compIdx);
            cellsJson.add(row);
            cellIdsJson.add(cell.cellId());
        }

        JsonObject modelJson = new JsonObject();
        modelJson.addProperty("schema", MODEL_SCHEMA);
        JsonObject gameObj = new JsonObject();
        gameObj.addProperty("id", "minecraft:java");
        gameObj.addProperty("version", doc.gameVersion());
        if (doc.dataVersion() != null) {
            gameObj.addProperty("data_version", doc.dataVersion());
        } else {
            gameObj.add("data_version", JsonNull.INSTANCE);
        }
        modelJson.add("game", gameObj);

        JsonArray compIdTable = new JsonArray();
        JsonArray compEditorArray = new JsonArray();
        for (SceneComponent c : components) {
            compIdTable.add(c.id());
            JsonObject co = new JsonObject();
            co.addProperty("id", c.id());
            co.addProperty("name", c.name());
            co.add("origin", posArray(c.origin()));
            co.addProperty("enabled", c.enabled());
            compEditorArray.add(co);
        }
        modelJson.add("components", compIdTable);

        JsonArray paletteJson = new JsonArray();
        for (BlockStateSpec state : palette) {
            JsonObject so = new JsonObject();
            so.addProperty("name", state.blockId());
            JsonObject props = new JsonObject();
            for (Map.Entry<String, String> prop : state.properties().entrySet()) {
                props.addProperty(prop.getKey(), prop.getValue());
            }
            so.add("properties", props);
            paletteJson.add(so);
        }
        modelJson.add("palette", paletteJson);
        modelJson.add("cells", cellsJson);
        modelJson.add("cell_ids", cellIdsJson);

        JsonObject sceneExt = serializeSceneExtension(doc, components);
        JsonObject grammarExt = serializeGrammarExtension(doc.grammarOps());
        JsonObject terrainExt = serializeTerrainExtension(doc.terrainContract());
        JsonObject paletteExt = serializePaletteExtension(doc.materialRoles());

        List<EntryPayload> payloads = new ArrayList<>();
        payloads.add(new EntryPayload(MODEL_PATH, "authoring-model", doc.projectId(), AbpCanonicalJson.canonical(modelJson), true));
        payloads.add(new EntryPayload(COMPONENTS_PATH, "authoring-components", doc.projectId(), AbpCanonicalJson.canonical(compEditorArray), true));
        payloads.add(new EntryPayload(EXT_SCENE_PATH, "extension", "rodel:buildsim-scene", AbpCanonicalJson.canonical(sceneExt), true));
        payloads.add(new EntryPayload(EXT_GRAMMAR_PATH, "extension", "rodel:buildsim-grammar", AbpCanonicalJson.canonical(grammarExt), true));
        payloads.add(new EntryPayload(EXT_TERRAIN_PATH, "extension", "rodel:buildsim-terrain", AbpCanonicalJson.canonical(terrainExt), true));
        payloads.add(new EntryPayload(EXT_PALETTE_PATH, "extension", "rodel:buildsim-palette", AbpCanonicalJson.canonical(paletteExt), true));

        boolean hasPreservedPlans = false;
        boolean hasPreservedAssets = false;
        for (PreservedAbpEntry preserved : doc.preservedEntries()) {
            String path = preserved.path();
            safePath(path);
            if (!KNOWN_BUILDSIM_EXT_PATHS.contains(path)
                && !MODEL_PATH.equals(path)
                && !COMPONENTS_PATH.equals(path)) {
                payloads.add(new EntryPayload(path, preserved.role(), preserved.ownerId(), preserved.bytesCopy(), true));
                if ("authoring-plan".equals(preserved.role())) {
                    hasPreservedPlans = true;
                } else if ("user-asset".equals(preserved.role())) {
                    hasPreservedAssets = true;
                }
            }
        }
        payloads.sort(Comparator.comparing(EntryPayload::path));

        String nowIso = Instant.now().toString();
        String sanitizedSlug = doc.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
        if (sanitizedSlug.isEmpty()) {
            sanitizedSlug = "project";
        }

        JsonObject manifest = new JsonObject();
        manifest.addProperty("schema", PACKAGE_SCHEMA);
        manifest.addProperty("package_id", "rodel:" + sanitizedSlug);
        manifest.addProperty("namespace", "rodel");
        manifest.addProperty("status", "draft");

        JsonArray reqCaps = new JsonArray();
        reqCaps.add("abp:authoring-project/1");
        reqCaps.add("abp:stable-cells/1");
        reqCaps.add("abp:component-enable/1");
        if (hasPreservedPlans) {
            reqCaps.add("abp:construction-plans/1");
        }
        if (hasPreservedAssets) {
            reqCaps.add("abp:user-assets/1");
        }
        manifest.add("requires_capabilities", reqCaps);

        JsonObject projectMeta = new JsonObject();
        projectMeta.addProperty("id", doc.projectId());
        projectMeta.addProperty("name", doc.name());
        projectMeta.addProperty("description", doc.description());
        projectMeta.addProperty("created_at", nowIso);
        projectMeta.addProperty("modified_at", nowIso);
        manifest.add("project", projectMeta);

        JsonObject authoringObj = new JsonObject();
        authoringObj.addProperty("model", MODEL_PATH);
        authoringObj.addProperty("components", COMPONENTS_PATH);
        manifest.add("authoring", authoringObj);

        JsonObject extDescriptors = new JsonObject();
        for (Map.Entry<String, String> ext : new TreeMap<>(doc.preservedExtensionDescriptors()).entrySet()) {
            if (!KNOWN_BUILDSIM_OWNERS.containsValue(ext.getKey())) {
                extDescriptors.add(ext.getKey(), AbpCanonicalJson.parse(ext.getValue().getBytes(StandardCharsets.UTF_8)));
            }
        }
        extDescriptors.add("rodel:buildsim-scene", extensionDescriptor(doc.projectId(), EXT_SCENE_PATH, "rodel:buildsim-scene/1"));
        extDescriptors.add("rodel:buildsim-grammar", extensionDescriptor(doc.projectId(), EXT_GRAMMAR_PATH, "rodel:buildsim-grammar/1"));
        extDescriptors.add("rodel:buildsim-terrain", extensionDescriptor(doc.projectId(), EXT_TERRAIN_PATH, "rodel:buildsim-terrain/1"));
        extDescriptors.add("rodel:buildsim-palette", extensionDescriptor(doc.projectId(), EXT_PALETTE_PATH, "rodel:buildsim-palette/1"));
        manifest.add("extensions", extDescriptors);

        String revisionId = computeRevision(manifest, payloads);
        projectMeta.addProperty("revision_id", revisionId);

        JsonArray filesArray = new JsonArray();
        for (EntryPayload p : payloads) {
            byte[] raw = Objects.requireNonNull(p.bytes());
            JsonObject fo = new JsonObject();
            fo.addProperty("path", p.path());
            fo.addProperty("role", p.role());
            if (p.ownerId() != null) {
                fo.addProperty("owner_id", p.ownerId());
            } else {
                fo.add("owner_id", JsonNull.INSTANCE);
            }
            fo.addProperty("size", raw.length);
            fo.addProperty("sha256", sha256Hex(raw));
            filesArray.add(fo);
        }
        manifest.add("files", filesArray);

        byte[] manifestBytes = AbpCanonicalJson.canonical(manifest);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            writeZipEntry(zos, "abp.json", manifestBytes);
            for (EntryPayload p : payloads) {
                writeZipEntry(zos, p.path(), Objects.requireNonNull(p.bytes()));
            }
        }
        return baos.toByteArray();
    }

    public static ReadResult read(byte[] archiveBytes) throws IOException {
        Objects.requireNonNull(archiveBytes, "archiveBytes");
        if (archiveBytes.length > MAX_TOTAL_BYTES) {
            throw new IOException("ABP compressed archive exceeds read budget");
        }
        Map<String, byte[]> files = new LinkedHashMap<>();
        Set<String> seenPaths = new HashSet<>();
        long total = 0L;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(archiveBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String path = entry.isDirectory()
                    ? entry.getName().substring(0, entry.getName().length() - 1)
                    : entry.getName();
                safePath(path);
                if (!seenPaths.add(path) || seenPaths.size() > MAX_ENTRIES) {
                    throw new IOException("Duplicate ABP path or entry budget exceeded: " + path);
                }
                byte[] raw = zis.readNBytes((int) MAX_ENTRY_BYTES + 1);
                total += raw.length;
                if (raw.length > MAX_ENTRY_BYTES || total > MAX_TOTAL_BYTES) {
                    throw new IOException("ABP expansion budget exceeded");
                }
                if (entry.isDirectory()) {
                    if (raw.length != 0) {
                        throw new IOException("ABP directory contains hidden data");
                    }
                    continue;
                }
                files.put(path, raw);
            }
        }

        JsonObject manifest = requireObject(files, "abp.json");
        require(PACKAGE_SCHEMA.equals(requireString(manifest, "schema")), "Unsupported ABP package schema");
        if (manifest.has("requires_capabilities") && !manifest.get("requires_capabilities").isJsonNull()) {
            for (String cap : stringList(requireArray(manifest, "requires_capabilities"))) {
                require(SUPPORTED_CAPABILITIES.contains(cap), "Unsupported required ABP capability: " + cap);
            }
        }
        Map<String, String> preservedExtensionDescriptors = new LinkedHashMap<>();
        if (manifest.has("extensions") && manifest.get("extensions").isJsonObject()) {
            for (Map.Entry<String, JsonElement> extEntry : manifest.getAsJsonObject("extensions").entrySet()) {
                String extId = extEntry.getKey();
                if (!KNOWN_BUILDSIM_OWNERS.containsValue(extId)) {
                    if (extEntry.getValue().isJsonObject()) {
                        JsonObject desc = extEntry.getValue().getAsJsonObject();
                        if (desc.has("required") && desc.get("required").isJsonPrimitive()
                            && desc.get("required").getAsJsonPrimitive().isBoolean()
                            && desc.get("required").getAsBoolean()) {
                            throw new IOException("Unsupported required ABP extension: " + extId);
                        }
                    }
                    preservedExtensionDescriptors.put(
                        extId,
                        new String(AbpCanonicalJson.canonical(extEntry.getValue()), StandardCharsets.UTF_8)
                    );
                }
            }
        }
        JsonObject projectMeta = requireObj(manifest, "project");
        JsonObject authoring = requireObj(manifest, "authoring");
        String projectId = requireString(projectMeta, "id");
        String revisionId = requireString(projectMeta, "revision_id");
        String name = requireString(projectMeta, "name");
        String description = optionalString(projectMeta, "description", "");
        require(revisionId.matches("sha256:[a-f0-9]{64}") && !name.isBlank(), "Invalid ABP project metadata");

        String modelPath = requireString(authoring, "model");
        String componentsPath = requireString(authoring, "components");
        safePath(modelPath);
        safePath(componentsPath);

        Map<String, EntryPayload> payloads = new LinkedHashMap<>();
        List<ReadIssue> issues = new ArrayList<>();
        Set<String> declared = new HashSet<>();
        declared.add("abp.json");

        for (JsonElement element : requireArray(manifest, "files")) {
            JsonObject fo = element.getAsJsonObject();
            String path = requireString(fo, "path");
            String role = requireString(fo, "role");
            safePath(path);
            require(declared.add(path), "Duplicate ABP manifest file declaration: " + path);
            String ownerId = optionalNullableString(fo, "owner_id");
            String digest = requireString(fo, "sha256");
            long expectedSize = requireLong(fo.get("size"));
            byte[] raw = files.get(path);
            boolean valid = digest.matches("[a-f0-9]{64}")
                && raw != null
                && raw.length == expectedSize
                && sha256Hex(raw).equals(digest);
            if (!valid) {
                if (path.equals(modelPath) || path.equals(componentsPath)
                    || "authoring-model".equals(role) || "authoring-components".equals(role)) {
                    throw new IOException("Invalid authoritative ABP payload: " + path);
                }
                issues.add(new ReadIssue(role, ownerId, path, "Payload integrity mismatch"));
            }
            payloads.put(path, new EntryPayload(path, role, ownerId, raw, valid));
        }
        require(declared.containsAll(files.keySet()), "Undeclared payload inside ABP archive");

        // Enforce strict path <-> role consistency for authoritative payloads so revision hashing
        // can never silently skip the actual model, components, or BuildSim semantic extensions.
        EntryPayload modelEntry = payloads.get(modelPath);
        require(
            modelEntry != null && modelEntry.valid() && "authoring-model".equals(modelEntry.role()),
            "Authoring model must be declared with role 'authoring-model': " + modelPath
        );
        EntryPayload compEntry = payloads.get(componentsPath);
        require(
            compEntry != null && compEntry.valid() && "authoring-components".equals(compEntry.role()),
            "Authoring components must be declared with role 'authoring-components': " + componentsPath
        );
        for (Map.Entry<String, String> knownExt : KNOWN_BUILDSIM_OWNERS.entrySet()) {
            EntryPayload ep = payloads.get(knownExt.getKey());
            if (ep != null) {
                require(
                    "extension".equals(ep.role()) && knownExt.getValue().equals(ep.ownerId()),
                    "BuildSim extension role or owner_id mismatch: " + knownExt.getKey()
                );
            }
        }

        JsonObject model = requireObject(files, modelPath);
        require(MODEL_SCHEMA.equals(requireString(model, "schema")), "Unsupported ABP model schema");
        JsonObject game = requireObj(model, "game");
        require("minecraft:java".equals(requireString(game, "id")), "Invalid ABP game id");
        String gameVersion = requireString(game, "version");
        Integer dataVersion = (!game.has("data_version") || game.get("data_version").isJsonNull())
            ? null
            : requireInt(game.get("data_version"));

        JsonArray rawComponents = AbpCanonicalJson.parse(requireBytes(files, componentsPath)).getAsJsonArray();
        List<String> compIds = new ArrayList<>();
        Map<String, SceneComponent> baseComponents = new LinkedHashMap<>();
        for (JsonElement elem : rawComponents) {
            JsonObject co = elem.getAsJsonObject();
            String cid = requireString(co, "id");
            require(!cid.isBlank() && !baseComponents.containsKey(cid), "Duplicate component id: " + cid);
            compIds.add(cid);
            baseComponents.put(cid, new SceneComponent(
                cid,
                requireString(co, "name"),
                SceneDomain.STRUCTURES,
                "1F",
                parsePos(requireArray(co, "origin")),
                requireBool(co, "enabled"),
                null
            ));
        }
        List<String> modelCompTable = stringList(requireArray(model, "components"));
        require(modelCompTable.equals(compIds), "Model component table mismatch");

        List<BlockStateSpec> palette = new ArrayList<>();
        for (JsonElement elem : requireArray(model, "palette")) {
            JsonObject so = elem.getAsJsonObject();
            String block = requireString(so, "name");
            require(!"minecraft:air".equals(block), "Sparse ABP model must not contain minecraft:air");
            Map<String, String> props = new TreeMap<>();
            JsonObject propObj = requireObj(so, "properties");
            for (Map.Entry<String, JsonElement> pe : propObj.entrySet()) {
                require(pe.getValue().isJsonPrimitive() && pe.getValue().getAsJsonPrimitive().isString(),
                    "Block property must be string");
                props.put(pe.getKey(), pe.getValue().getAsString());
            }
            palette.add(new BlockStateSpec(block, props));
        }

        JsonArray cellRows = requireArray(model, "cells");
        List<String> cellIds = stringList(requireArray(model, "cell_ids"));
        require(cellRows.size() == cellIds.size(), "cell_ids length does not match cells length");
        List<PlacedCell> cells = new ArrayList<>(cellRows.size());
        Set<String> uniqueCellIds = new HashSet<>();
        Set<BlockPos3i> occupied = new HashSet<>();
        for (int i = 0; i < cellRows.size(); i++) {
            JsonArray row = cellRows.get(i).getAsJsonArray();
            require(row.size() == 5, "Invalid ABP cell row");
            BlockPos3i pos = new BlockPos3i(
                requireInt(row.get(0)),
                requireInt(row.get(1)),
                requireInt(row.get(2))
            );
            int palIdx = requireInt(row.get(3));
            int compIdx = requireInt(row.get(4));
            String cellId = cellIds.get(i);
            require(!cellId.isBlank() && uniqueCellIds.add(cellId) && occupied.add(pos),
                "Duplicate cell_id or position");
            require(palIdx >= 0 && palIdx < palette.size() && compIdx >= 0 && compIdx < modelCompTable.size(),
                "Cell index out of range");
            cells.add(new PlacedCell(cellId, pos, modelCompTable.get(compIdx), palette.get(palIdx)));
        }

        boolean revisionComplete = payloads.values().stream()
            .filter(p -> REVISION_ROLES.contains(p.role()))
            .allMatch(EntryPayload::valid);
        if (revisionComplete) {
            String actualRevision = computeRevision(manifest, new ArrayList<>(payloads.values()));
            require(revisionId.equals(actualRevision), "ABP authoring revision_id mismatch");
        }

        // Parse optional rodel-buildsim structured extensions with role-isolated resilience.
        List<FloorSpec> floors = List.of();
        List<ModulePort> ports = List.of();
        List<HostSlot> hostSlots = List.of();
        List<EntityAnchor> entityAnchors = List.of();
        SiteBox siteBox = computeFallbackSiteBox(cells);
        TerrainContract terrainContract = TerrainContract.defaultFor(siteBox, siteBox.min().y());
        List<GrammarOpRecord> grammarOps = List.of();
        List<MaterialRoleBinding> materialRoles = List.of();
        List<PreservedAbpEntry> preservedEntries = new ArrayList<>();

        EntryPayload scenePayload = payloads.get(EXT_SCENE_PATH);
        if (scenePayload != null && scenePayload.valid() && scenePayload.bytes() != null) {
            try {
                JsonObject sceneObj = AbpCanonicalJson.parse(scenePayload.bytes()).getAsJsonObject();
                if (sceneObj.has("site_box")) {
                    siteBox = parseSiteBox(requireObj(sceneObj, "site_box"));
                }
                if (sceneObj.has("component_semantics")) {
                    for (JsonElement elem : requireArray(sceneObj, "component_semantics")) {
                        JsonObject cs = elem.getAsJsonObject();
                        String cid = requireString(cs, "id");
                        SceneComponent existing = baseComponents.get(cid);
                        if (existing != null) {
                            baseComponents.put(cid, new SceneComponent(
                                existing.id(),
                                existing.name(),
                                SceneDomain.fromId(optionalString(cs, "domain", "structures")),
                                optionalString(cs, "floor_id", "1F"),
                                existing.origin(),
                                existing.enabled(),
                                optionalNullableString(cs, "parent_id")
                            ));
                        }
                    }
                }
                if (sceneObj.has("floors")) {
                    List<FloorSpec> parsedFloors = new ArrayList<>();
                    for (JsonElement elem : requireArray(sceneObj, "floors")) {
                        JsonObject fo = elem.getAsJsonObject();
                        parsedFloors.add(new FloorSpec(
                            requireString(fo, "id"),
                            requireString(fo, "label"),
                            requireInt(fo.get("floor_y")),
                            requireInt(fo.get("min_y")),
                            requireInt(fo.get("max_y"))
                        ));
                    }
                    floors = parsedFloors;
                }
                if (sceneObj.has("ports")) {
                    List<ModulePort> parsedPorts = new ArrayList<>();
                    for (JsonElement elem : requireArray(sceneObj, "ports")) {
                        JsonObject po = elem.getAsJsonObject();
                        List<BlockPos3i> pCells = new ArrayList<>();
                        for (JsonElement ce : requireArray(po, "cells")) {
                            pCells.add(parsePos(ce.getAsJsonArray()));
                        }
                        parsedPorts.add(new ModulePort(
                            requireString(po, "id"),
                            requireString(po, "kind"),
                            requireString(po, "direction"),
                            requireInt(po.get("width")),
                            requireInt(po.get("floor_y")),
                            pCells,
                            po.has("internal_gate_width") ? requireInt(po.get("internal_gate_width")) : requireInt(po.get("width"))
                        ));
                    }
                    ports = parsedPorts;
                }
                if (sceneObj.has("host_slots")) {
                    List<HostSlot> parsedSlots = new ArrayList<>();
                    for (JsonElement elem : requireArray(sceneObj, "host_slots")) {
                        JsonObject so = elem.getAsJsonObject();
                        parsedSlots.add(new HostSlot(
                            requireString(so, "id"),
                            requireString(so, "floor_id"),
                            parseSiteBox(requireObj(so, "bounds")),
                            SceneDomain.fromId(optionalString(so, "accepts_domain", "interiors"))
                        ));
                    }
                    hostSlots = parsedSlots;
                }
                if (sceneObj.has("entity_anchors")) {
                    List<EntityAnchor> parsedAnchors = new ArrayList<>();
                    for (JsonElement elem : requireArray(sceneObj, "entity_anchors")) {
                        JsonObject eo = elem.getAsJsonObject();
                        parsedAnchors.add(new EntityAnchor(
                            requireString(eo, "id"),
                            requireString(eo, "entity_type"),
                            eo.get("x").getAsDouble(),
                            eo.get("y").getAsDouble(),
                            eo.get("z").getAsDouble(),
                            eo.get("yaw_deg").getAsFloat(),
                            SceneDomain.fromId(optionalString(eo, "domain", "husbandry"))
                        ));
                    }
                    entityAnchors = parsedAnchors;
                }
            } catch (IOException | RuntimeException ex) {
                issues.add(new ReadIssue("extension", "rodel:buildsim-scene", EXT_SCENE_PATH, "Unreadable scene extension"));
            }
        }

        EntryPayload terrainPayload = payloads.get(EXT_TERRAIN_PATH);
        if (terrainPayload != null && terrainPayload.valid() && terrainPayload.bytes() != null) {
            try {
                JsonObject to = AbpCanonicalJson.parse(terrainPayload.bytes()).getAsJsonObject();
                SiteBox tBox = to.has("site_box") ? parseSiteBox(requireObj(to, "site_box")) : siteBox;
                siteBox = tBox;
                List<BlockPos3i> carve = new ArrayList<>();
                if (to.has("carve_mask")) {
                    for (JsonElement ce : requireArray(to, "carve_mask")) {
                        carve.add(parsePos(ce.getAsJsonArray()));
                    }
                }
                List<BlockPos3i> reqEmpty = new ArrayList<>();
                if (to.has("required_empty")) {
                    for (JsonElement ce : requireArray(to, "required_empty")) {
                        reqEmpty.add(parsePos(ce.getAsJsonArray()));
                    }
                }
                terrainContract = new TerrainContract(
                    tBox,
                    to.has("datum_y") ? requireInt(to.get("datum_y")) : tBox.min().y(),
                    optionalString(to, "terrain_adaptation", "beard_thin"),
                    optionalString(to, "liquid_settings", "ignore_waterlogging"),
                    carve,
                    reqEmpty
                );
            } catch (IOException | RuntimeException ex) {
                issues.add(new ReadIssue("extension", "rodel:buildsim-terrain", EXT_TERRAIN_PATH, "Unreadable terrain extension"));
            }
        } else {
            terrainContract = TerrainContract.defaultFor(siteBox, siteBox.min().y());
        }

        EntryPayload grammarPayload = payloads.get(EXT_GRAMMAR_PATH);
        if (grammarPayload != null && grammarPayload.valid() && grammarPayload.bytes() != null) {
            try {
                JsonObject go = AbpCanonicalJson.parse(grammarPayload.bytes()).getAsJsonObject();
                List<GrammarOpRecord> ops = new ArrayList<>();
                if (go.has("ops")) {
                    for (JsonElement elem : requireArray(go, "ops")) {
                        JsonObject opObj = elem.getAsJsonObject();
                        Map<String, String> params = new TreeMap<>();
                        JsonObject pObj = requireObj(opObj, "parameters");
                        for (Map.Entry<String, JsonElement> pe : pObj.entrySet()) {
                            params.put(pe.getKey(), pe.getValue().getAsString());
                        }
                        ops.add(new GrammarOpRecord(
                            requireString(opObj, "op_id"),
                            requireString(opObj, "generator_kind"),
                            requireString(opObj, "component_id"),
                            params,
                            stringList(requireArray(opObj, "produced_cell_ids"))
                        ));
                    }
                }
                grammarOps = ops;
            } catch (IOException | RuntimeException ex) {
                issues.add(new ReadIssue("extension", "rodel:buildsim-grammar", EXT_GRAMMAR_PATH, "Unreadable grammar extension"));
            }
        }

        EntryPayload palettePayload = payloads.get(EXT_PALETTE_PATH);
        if (palettePayload != null && palettePayload.valid() && palettePayload.bytes() != null) {
            try {
                JsonObject po = AbpCanonicalJson.parse(palettePayload.bytes()).getAsJsonObject();
                List<MaterialRoleBinding> bindings = new ArrayList<>();
                if (po.has("roles")) {
                    for (JsonElement elem : requireArray(po, "roles")) {
                        JsonObject ro = elem.getAsJsonObject();
                        List<BlockStateSpec> cands = new ArrayList<>();
                        if (ro.has("candidates")) {
                            for (String s : stringList(requireArray(ro, "candidates"))) {
                                cands.add(BlockStateSpec.parse(s));
                            }
                        }
                        bindings.add(new MaterialRoleBinding(
                            MaterialRole.fromId(requireString(ro, "role")),
                            BlockStateSpec.parse(requireString(ro, "primary")),
                            cands
                        ));
                    }
                }
                materialRoles = bindings;
            } catch (IOException | RuntimeException ex) {
                issues.add(new ReadIssue("extension", "rodel:buildsim-palette", EXT_PALETTE_PATH, "Unreadable palette extension"));
            }
        }

        for (EntryPayload payload : payloads.values()) {
            if (PRESERVED_NON_BUILDSIM_ROLES.contains(payload.role())
                && !KNOWN_BUILDSIM_EXT_PATHS.contains(payload.path())
                && !modelPath.equals(payload.path())
                && !componentsPath.equals(payload.path())
                && payload.valid()
                && payload.bytes() != null) {
                preservedEntries.add(new PreservedAbpEntry(payload.path(), payload.role(), payload.ownerId(), payload.bytes()));
            }
        }

        if (floors.isEmpty()) {
            floors = FloorSpec.defaultFloors(siteBox.min().y(), siteBox.min().y(), siteBox.max().y());
        }

        BuildProjectDocument doc = new BuildProjectDocument(
            projectId,
            name,
            description,
            gameVersion,
            dataVersion,
            siteBox,
            new ArrayList<>(baseComponents.values()),
            cells,
            floors,
            materialRoles,
            terrainContract,
            ports,
            hostSlots,
            entityAnchors,
            grammarOps,
            preservedEntries,
            preservedExtensionDescriptors
        );
        return new ReadResult(doc, revisionId, sha256Hex(archiveBytes), revisionComplete, issues);
    }

    private static JsonObject extensionDescriptor(String projectId, String filePath, String capability) {
        JsonObject desc = new JsonObject();
        JsonObject owner = new JsonObject();
        owner.addProperty("kind", "project");
        owner.addProperty("id", projectId);
        desc.add("owner", owner);
        JsonArray files = new JsonArray();
        files.add(filePath);
        desc.add("files", files);
        JsonArray caps = new JsonArray();
        caps.add(capability);
        desc.add("requires_capabilities", caps);
        desc.addProperty("status", "valid");
        return desc;
    }

    private static JsonObject serializeSceneExtension(BuildProjectDocument doc, List<SceneComponent> components) {
        JsonObject obj = new JsonObject();
        obj.addProperty("schema", "rodel-buildsim-scene/1");
        obj.add("site_box", siteBoxObj(doc.siteBox()));

        JsonArray compSem = new JsonArray();
        for (SceneComponent c : components) {
            JsonObject co = new JsonObject();
            co.addProperty("id", c.id());
            co.addProperty("domain", c.domain().id());
            co.addProperty("floor_id", c.floorId());
            if (c.parentId() != null) {
                co.addProperty("parent_id", c.parentId());
            } else {
                co.add("parent_id", JsonNull.INSTANCE);
            }
            compSem.add(co);
        }
        obj.add("component_semantics", compSem);

        JsonArray floorsJson = new JsonArray();
        for (FloorSpec f : doc.floors()) {
            JsonObject fo = new JsonObject();
            fo.addProperty("id", f.id());
            fo.addProperty("label", f.label());
            fo.addProperty("floor_y", f.floorY());
            fo.addProperty("min_y", f.minY());
            fo.addProperty("max_y", f.maxY());
            floorsJson.add(fo);
        }
        obj.add("floors", floorsJson);

        JsonArray portsJson = new JsonArray();
        for (ModulePort p : doc.ports()) {
            JsonObject po = new JsonObject();
            po.addProperty("id", p.id());
            po.addProperty("kind", p.kind());
            po.addProperty("direction", p.direction());
            po.addProperty("width", p.width());
            po.addProperty("floor_y", p.floorY());
            po.addProperty("internal_gate_width", p.internalGateWidth());
            JsonArray pCells = new JsonArray();
            for (BlockPos3i pos : p.cells()) {
                pCells.add(posArray(pos));
            }
            po.add("cells", pCells);
            portsJson.add(po);
        }
        obj.add("ports", portsJson);

        JsonArray slotsJson = new JsonArray();
        for (HostSlot s : doc.hostSlots()) {
            JsonObject so = new JsonObject();
            so.addProperty("id", s.id());
            so.addProperty("floor_id", s.floorId());
            so.add("bounds", siteBoxObj(s.bounds()));
            so.addProperty("accepts_domain", s.acceptsDomain().id());
            slotsJson.add(so);
        }
        obj.add("host_slots", slotsJson);

        JsonArray anchorsJson = new JsonArray();
        for (EntityAnchor a : doc.entityAnchors()) {
            JsonObject ao = new JsonObject();
            ao.addProperty("id", a.id());
            ao.addProperty("entity_type", a.entityTypeId());
            ao.addProperty("x", a.x());
            ao.addProperty("y", a.y());
            ao.addProperty("z", a.z());
            ao.addProperty("yaw_deg", a.yawDeg());
            ao.addProperty("domain", a.domain().id());
            anchorsJson.add(ao);
        }
        obj.add("entity_anchors", anchorsJson);
        return obj;
    }

    private static JsonObject serializeGrammarExtension(List<GrammarOpRecord> ops) {
        JsonObject obj = new JsonObject();
        obj.addProperty("schema", "rodel-buildsim-grammar/1");
        JsonArray opsJson = new JsonArray();
        for (GrammarOpRecord op : ops) {
            JsonObject oo = new JsonObject();
            oo.addProperty("op_id", op.opId());
            oo.addProperty("generator_kind", op.generatorKind());
            oo.addProperty("component_id", op.componentId());
            JsonObject params = new JsonObject();
            for (Map.Entry<String, String> pe : op.parameters().entrySet()) {
                params.addProperty(pe.getKey(), pe.getValue());
            }
            oo.add("parameters", params);
            JsonArray ids = new JsonArray();
            for (String cid : op.producedCellIds()) {
                ids.add(cid);
            }
            oo.add("produced_cell_ids", ids);
            opsJson.add(oo);
        }
        obj.add("ops", opsJson);
        return obj;
    }

    private static JsonObject serializeTerrainExtension(TerrainContract terrain) {
        JsonObject obj = new JsonObject();
        obj.addProperty("schema", "rodel-buildsim-terrain/1");
        obj.add("site_box", siteBoxObj(terrain.siteBox()));
        obj.addProperty("datum_y", terrain.datumY());
        obj.addProperty("terrain_adaptation", terrain.terrainAdaptation());
        obj.addProperty("liquid_settings", terrain.liquidSettings());
        JsonArray carve = new JsonArray();
        for (BlockPos3i p : terrain.carveMaskCells()) {
            carve.add(posArray(p));
        }
        obj.add("carve_mask", carve);
        JsonArray reqEmpty = new JsonArray();
        for (BlockPos3i p : terrain.requiredEmptyCells()) {
            reqEmpty.add(posArray(p));
        }
        obj.add("required_empty", reqEmpty);
        return obj;
    }

    private static JsonObject serializePaletteExtension(List<MaterialRoleBinding> roles) {
        JsonObject obj = new JsonObject();
        obj.addProperty("schema", "rodel-buildsim-palette/1");
        JsonArray arr = new JsonArray();
        for (MaterialRoleBinding r : roles) {
            JsonObject ro = new JsonObject();
            ro.addProperty("role", r.role().id());
            ro.addProperty("primary", r.primaryState().toCanonicalString());
            JsonArray cands = new JsonArray();
            for (BlockStateSpec cand : r.candidates()) {
                cands.add(cand.toCanonicalString());
            }
            ro.add("candidates", cands);
            arr.add(ro);
        }
        obj.add("roles", arr);
        return obj;
    }

    private static String computeRevision(JsonObject manifest, List<EntryPayload> payloads) throws IOException {
        JsonObject copy = manifest.deepCopy();
        copy.remove("files");
        copy.remove("runtime");
        JsonObject project = copy.getAsJsonObject("project");
        for (String field : List.of("revision_id", "created_at", "modified_at", "thumbnail")) {
            project.remove(field);
        }
        copy.getAsJsonObject("authoring").remove("view");

        List<EntryPayload> sorted = payloads.stream()
            .filter(p -> REVISION_ROLES.contains(p.role()))
            .sorted(Comparator.comparing(EntryPayload::path))
            .toList();
        JsonArray sources = new JsonArray();
        for (EntryPayload p : sorted) {
            byte[] raw = Objects.requireNonNull(p.bytes());
            if (p.path().toLowerCase(Locale.ROOT).endsWith(".json")) {
                raw = AbpCanonicalJson.canonical(AbpCanonicalJson.parse(raw));
            }
            JsonObject source = new JsonObject();
            source.addProperty("path", p.path());
            source.addProperty("role", p.role());
            if (p.ownerId() != null) {
                source.addProperty("owner_id", p.ownerId());
            } else {
                source.add("owner_id", JsonNull.INSTANCE);
            }
            source.addProperty("sha256", sha256Hex(raw));
            sources.add(source);
        }
        JsonObject projection = new JsonObject();
        projection.addProperty("profile", REVISION_PROFILE);
        projection.add("manifest", copy);
        projection.add("payloads", sources);
        return "sha256:" + sha256Hex(AbpCanonicalJson.canonical(projection));
    }

    private static SiteBox computeFallbackSiteBox(List<PlacedCell> cells) {
        if (cells.isEmpty()) {
            return new SiteBox(new BlockPos3i(0, 0, 0), new BlockPos3i(15, 15, 15));
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (PlacedCell c : cells) {
            BlockPos3i p = c.pos();
            minX = Math.min(minX, p.x());
            minY = Math.min(minY, p.y());
            minZ = Math.min(minZ, p.z());
            maxX = Math.max(maxX, p.x());
            maxY = Math.max(maxY, p.y());
            maxZ = Math.max(maxZ, p.z());
        }
        return new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
    }

    private static void writeZipEntry(ZipOutputStream zos, String path, byte[] bytes) throws IOException {
        ZipEntry entry = new ZipEntry(path);
        entry.setTime(0L);
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }

    private static JsonArray posArray(BlockPos3i pos) {
        JsonArray arr = new JsonArray();
        arr.add(pos.x());
        arr.add(pos.y());
        arr.add(pos.z());
        return arr;
    }

    private static BlockPos3i parsePos(JsonArray arr) throws IOException {
        require(arr.size() == 3, "Invalid 3D position array");
        return new BlockPos3i(requireInt(arr.get(0)), requireInt(arr.get(1)), requireInt(arr.get(2)));
    }

    private static JsonObject siteBoxObj(SiteBox box) {
        JsonObject obj = new JsonObject();
        obj.add("min", posArray(box.min()));
        obj.add("max", posArray(box.max()));
        return obj;
    }

    private static SiteBox parseSiteBox(JsonObject obj) throws IOException {
        return new SiteBox(parsePos(requireArray(obj, "min")), parsePos(requireArray(obj, "max")));
    }

    private static byte[] requireBytes(Map<String, byte[]> files, String path) throws IOException {
        byte[] raw = files.get(path);
        if (raw == null) {
            throw new IOException("Missing ABP payload: " + path);
        }
        return raw;
    }

    private static JsonObject requireObject(Map<String, byte[]> files, String path) throws IOException {
        JsonElement el = AbpCanonicalJson.parse(requireBytes(files, path));
        require(el.isJsonObject(), "Expected JSON object at " + path);
        return el.getAsJsonObject();
    }

    private static JsonObject requireObj(JsonObject parent, String key) throws IOException {
        JsonElement el = parent.get(key);
        require(el != null && el.isJsonObject(), "Missing JSON object field: " + key);
        return el.getAsJsonObject();
    }

    private static JsonArray requireArray(JsonObject parent, String key) throws IOException {
        JsonElement el = parent.get(key);
        require(el != null && el.isJsonArray(), "Missing JSON array field: " + key);
        return el.getAsJsonArray();
    }

    private static String requireString(JsonObject parent, String key) throws IOException {
        JsonElement el = parent.get(key);
        require(el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString(), "Missing string field: " + key);
        return el.getAsString();
    }

    private static String optionalString(JsonObject parent, String key, String fallback) throws IOException {
        JsonElement el = parent.get(key);
        if (el == null || el.isJsonNull()) {
            return fallback;
        }
        require(el.isJsonPrimitive() && el.getAsJsonPrimitive().isString(), "Expected string field: " + key);
        return el.getAsString();
    }

    private static @Nullable String optionalNullableString(JsonObject parent, String key) throws IOException {
        JsonElement el = parent.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        require(el.isJsonPrimitive() && el.getAsJsonPrimitive().isString(), "Expected nullable string field: " + key);
        return el.getAsString();
    }

    private static boolean requireBool(JsonObject parent, String key) throws IOException {
        JsonElement el = parent.get(key);
        require(el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean(), "Missing boolean field: " + key);
        return el.getAsBoolean();
    }

    private static int requireInt(@Nullable JsonElement el) throws IOException {
        if (el == null || !el.isJsonPrimitive()) {
            throw new IOException("Expected integer");
        }
        try {
            return new BigDecimal(el.getAsString()).intValueExact();
        } catch (RuntimeException ex) {
            throw new IOException("Expected exact 32-bit integer", ex);
        }
    }

    private static long requireLong(@Nullable JsonElement el) throws IOException {
        if (el == null || !el.isJsonPrimitive()) {
            throw new IOException("Expected long integer");
        }
        try {
            return new BigDecimal(el.getAsString()).longValueExact();
        } catch (RuntimeException ex) {
            throw new IOException("Expected exact 64-bit integer", ex);
        }
    }

    private static List<String> stringList(JsonArray arr) throws IOException {
        List<String> list = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            require(el.isJsonPrimitive() && el.getAsJsonPrimitive().isString(), "Expected string list item");
            list.add(el.getAsString());
        }
        return List.copyOf(list);
    }

    private static void safePath(String path) throws IOException {
        require(
            path != null
                && !path.isEmpty()
                && !path.contains(":")
                && !path.contains("\\")
                && Arrays.stream(path.split("/", -1)).noneMatch(seg -> seg.isEmpty() || ".".equals(seg) || "..".equals(seg)),
            "Unsafe ABP archive path: " + path
        );
    }

    private static void require(boolean condition, String message) throws IOException {
        if (!condition) {
            throw new IOException(message);
        }
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new AssertionError(ex);
        }
    }
}
