package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.format.AbpCanonicalJson;
import io.github.richasy.rodel.buildsim.core.format.AbpProjectCodec;
import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridGenerator;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.grammar.GrammarPreview;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BuildProjectDocument;
import io.github.richasy.rodel.buildsim.core.model.EntityAnchor;
import io.github.richasy.rodel.buildsim.core.model.FloorSpec;
import io.github.richasy.rodel.buildsim.core.model.GrammarOpRecord;
import io.github.richasy.rodel.buildsim.core.model.MaterialRole;
import io.github.richasy.rodel.buildsim.core.model.MaterialRoleBinding;
import io.github.richasy.rodel.buildsim.core.model.ModulePort;
import io.github.richasy.rodel.buildsim.core.model.PlacedCell;
import io.github.richasy.rodel.buildsim.core.model.PreservedAbpEntry;
import io.github.richasy.rodel.buildsim.core.model.SceneComponent;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.TerrainContract;
import io.github.richasy.rodel.buildsim.core.model.UndoRedoHistory;
import io.github.richasy.rodel.buildsim.core.model.WorldBlockChange;
import io.github.richasy.rodel.buildsim.core.model.WorldTransaction;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AbpProjectCodecTest {
    @Test
    void jcsCanonicalizationMatchesRfc8785AndRejectsDuplicateKeys() throws Exception {
        byte[] canonical = AbpCanonicalJson.canonical(
            AbpCanonicalJson.parse("{\"b\":1.0,\"a\":-0.0,\"c\":1e21}".getBytes(StandardCharsets.UTF_8))
        );
        assertEquals("{\"a\":0,\"b\":1,\"c\":1e+21}", new String(canonical, StandardCharsets.UTF_8));

        // RFC 8785 / ECMAScript shortest round-trip counterexample: 2^-44 = 5.684341886080802e-14
        double twoPowNeg44 = Math.scalb(1.0, -44);
        byte[] edgeCanonical = AbpCanonicalJson.canonical(
            AbpCanonicalJson.parse(
                ("{\"p\":" + Double.toString(twoPowNeg44)
                    + ",\"q\":1e-6,\"r\":1e-7,\"s\":1e20,\"t\":9007199254740991}").getBytes(StandardCharsets.UTF_8)
            )
        );
        assertEquals(
            "{\"p\":5.684341886080802e-14,\"q\":0.000001,\"r\":1e-7,\"s\":100000000000000000000,\"t\":9007199254740991}",
            new String(edgeCanonical, StandardCharsets.UTF_8)
        );

        assertThrows(
            IOException.class,
            () -> AbpCanonicalJson.parse("{\"a\":1,\"a\":2}".getBytes(StandardCharsets.UTF_8))
        );
    }

    @Test
    void writesAndReadsAbpPackage2WithBuildSimExtensionsAndPreservesUnknownExtensions() throws Exception {
        BlockPos3i origin = new BlockPos3i(-6, 64, -6);
        SiteBox siteBox = SiteBox.centeredAt(origin, 32, 16, 32);
        assertTrue(siteBox.isCrossChunk());

        ColumnGridParams params = ColumnGridParams.defaultsAt(origin);
        GrammarPreview preview = ColumnGridGenerator.generate(params);

        List<PlacedCell> cells = new ArrayList<>();
        List<String> cellIds = new ArrayList<>();
        int idx = 0;
        for (CellProposal proposal : preview.proposals()) {
            idx++;
            String cid = "cell-" + idx;
            cellIds.add(cid);
            cells.add(new PlacedCell(cid, proposal.pos(), "comp-frame", proposal.state()));
        }

        byte[] unknownExtBytes = "{\"custom\":true}".getBytes(StandardCharsets.UTF_8);
        byte[] planBytes = "{\"schema\":\"building-construction-plan/2\",\"steps\":[]}".getBytes(StandardCharsets.UTF_8);
        String thirdPartyDesc = "{\"owner_id\":\"thirdparty:meta\",\"path\":\"extensions/third-party/meta.json\",\"required\":false,\"schema\":\"thirdparty:meta/1\"}";
        BuildProjectDocument doc = new BuildProjectDocument(
            UUID.randomUUID().toString(),
            "Timber Pavilion Frame",
            "Phase 1 vertical slice project",
            "26.3",
            5023,
            siteBox,
            List.of(new SceneComponent("comp-frame", "Timber Frame", SceneDomain.STRUCTURES, "1F", origin, true, null)),
            cells,
            FloorSpec.defaultFloors(64, siteBox.min().y(), siteBox.max().y()),
            List.of(new MaterialRoleBinding(
                MaterialRole.PRIMARY_FRAME,
                BlockStateSpec.of("minecraft:stripped_spruce_log", "axis", "y"),
                List.of(BlockStateSpec.of("minecraft:stripped_oak_log", "axis", "y"))
            )),
            TerrainContract.defaultFor(siteBox, 64),
            List.of(new ModulePort("south-entry", "path", "south", 3, 64, List.of(new BlockPos3i(-2, 64, 2)), 1)),
            List.of(),
            List.of(new EntityAnchor("sheep-1", "minecraft:sheep", 2.5, 64.0, 2.5, 90f, SceneDomain.HUSBANDRY)),
            List.of(new GrammarOpRecord("op-1", ColumnGridGenerator.GENERATOR_KIND, "comp-frame", preview.parameterMap(), cellIds)),
            List.of(
                new PreservedAbpEntry("extensions/third-party/meta.json", "extension", "thirdparty:meta", unknownExtBytes),
                new PreservedAbpEntry("content/plans/default.json", "authoring-plan", "default", planBytes)
            ),
            Map.of("thirdparty:meta", thirdPartyDesc)
        );

        byte[] archive = AbpProjectCodec.write(doc);
        AbpProjectCodec.ReadResult read = AbpProjectCodec.read(archive);

        assertTrue(read.revisionVerified());
        assertTrue(read.issues().isEmpty());
        assertEquals(doc.projectId(), read.document().projectId());
        assertEquals(doc.name(), read.document().name());
        assertEquals(doc.cells(), read.document().cells());
        assertEquals(doc.siteBox(), read.document().siteBox());
        assertEquals(1, read.document().grammarOps().size());
        assertEquals(1, read.document().entityAnchors().size());
        assertEquals(1, read.document().ports().size());
        PreservedAbpEntry readExt = read.document().findPreservedEntry("extensions/third-party/meta.json");
        PreservedAbpEntry readPlan = read.document().findPreservedEntry("content/plans/default.json");
        assertTrue(readExt != null && "thirdparty:meta".equals(readExt.ownerId()) && "extension".equals(readExt.role()));
        assertArrayEquals(unknownExtBytes, readExt.bytesCopy());
        assertTrue(readPlan != null && "authoring-plan".equals(readPlan.role()) && "default".equals(readPlan.ownerId()));
        assertArrayEquals(planBytes, readPlan.bytesCopy());
        assertEquals(thirdPartyDesc, read.document().preservedExtensionDescriptors().get("thirdparty:meta"));

        // Deterministic revision_id across re-serialization of identical semantic content.
        byte[] archiveAgain = AbpProjectCodec.write(read.document());
        AbpProjectCodec.ReadResult readAgain = AbpProjectCodec.read(archiveAgain);
        assertEquals(read.revisionId(), readAgain.revisionId());
    }

    @Test
    void rejectsUnsafeZipTraversalPaths() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            zos.putNextEntry(new ZipEntry("../evil.json"));
            zos.write("{}".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        assertThrows(IOException.class, () -> AbpProjectCodec.read(baos.toByteArray()));
    }

    @Test
    void rejectsAuthoritativeModelRoleTamperingAndUnsupportedRequiredExtensions() throws Exception {
        BlockPos3i origin = new BlockPos3i(0, 64, 0);
        SiteBox box = SiteBox.centeredAt(origin, 16, 16, 16);
        BuildProjectDocument doc = new BuildProjectDocument(
            UUID.randomUUID().toString(),
            "Security Check",
            "",
            "26.3",
            5023,
            box,
            List.of(new SceneComponent("main", "Main", SceneDomain.STRUCTURES, "1F", origin, true, null)),
            List.of(new PlacedCell("c1", origin, "main", BlockStateSpec.of("minecraft:stone_bricks"))),
            FloorSpec.defaultFloors(64, box.min().y(), box.max().y()),
            List.of(),
            TerrainContract.defaultFor(box, 64),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            Map.of()
        );
        byte[] validZip = AbpProjectCodec.write(doc);

        // Tamper model file role from "authoring-model" to "runtime-cache" -> must fail strict role validation.
        byte[] tamperedRole = rewriteAbpManifest(validZip, json -> json.replace("\"role\":\"authoring-model\"", "\"role\":\"runtime-cache\""));
        assertThrows(IOException.class, () -> AbpProjectCodec.read(tamperedRole));

        // Inject an unsupported required extension -> must be rejected cleanly.
        byte[] requiredUnknownExt = rewriteAbpManifest(
            validZip,
            json -> json.replace(
                "\"extensions\":{",
                "\"extensions\":{\"vendor:mandatory\":{\"required\":true,\"schema\":\"vendor:mandatory/1\"},"
            )
        );
        assertThrows(IOException.class, () -> AbpProjectCodec.read(requiredUnknownExt));
    }

    private static byte[] rewriteAbpManifest(byte[] zipBytes, java.util.function.UnaryOperator<String> manifestTransform) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8);
             ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                byte[] data = zis.readAllBytes();
                if ("abp.json".equals(entry.getName())) {
                    String transformed = manifestTransform.apply(new String(data, StandardCharsets.UTF_8));
                    data = transformed.getBytes(StandardCharsets.UTF_8);
                }
                ZipEntry copy = new ZipEntry(entry.getName());
                copy.setTime(0L);
                zos.putNextEntry(copy);
                zos.write(data);
                zos.closeEntry();
            }
        }
        return out.toByteArray();
    }

    @Test
    void undoRedoHistoryMaintainsExactOrderAndClearsRedoOnNewCommit() {
        UndoRedoHistory history = new UndoRedoHistory(16);
        WorldTransaction t1 = new WorldTransaction(
            "tx-1",
            "Frame 1",
            null,
            List.of(new WorldBlockChange(BlockPos3i.ZERO, BlockStateSpec.AIR, BlockStateSpec.of("minecraft:stone_bricks"))),
            List.of(),
            List.of()
        );
        history.record(t1);
        assertTrue(history.canUndo());
        assertEquals(t1, history.popUndo());
        assertTrue(history.canRedo());
        assertEquals(t1, history.popRedo());
        assertEquals(1, history.undoCount());
        assertEquals(0, history.redoCount());
    }

    @Test
    void worldTransactionMergeCombinesContinuousStrokeIntoSingleLosslessUndoEntry() {
        UndoRedoHistory history = new UndoRedoHistory(16);
        BlockPos3i p1 = new BlockPos3i(0, 64, 0);
        BlockPos3i p2 = new BlockPos3i(1, 64, 0);
        BlockStateSpec stone = BlockStateSpec.of("minecraft:stone_bricks");
        BlockStateSpec oak = BlockStateSpec.of("minecraft:oak_planks");
        PlacedCell c1 = new PlacedCell("c1", p1, "domain-structures", stone);
        PlacedCell c2 = new PlacedCell("c2", p2, "domain-structures", stone);
        PlacedCell c1Updated = new PlacedCell("c3", p1, "domain-structures", oak);

        WorldTransaction step1 = new WorldTransaction(
            "tx-1",
            "Place (1)",
            null,
            List.of(new WorldBlockChange(p1, BlockStateSpec.AIR, stone)),
            List.of(c1),
            List.of()
        );
        WorldTransaction step2 = new WorldTransaction(
            "tx-2",
            "Place (2)",
            null,
            List.of(
                new WorldBlockChange(p1, stone, oak),
                new WorldBlockChange(p2, BlockStateSpec.AIR, stone)
            ),
            List.of(c1Updated, c2),
            List.of(c1)
        );

        history.record(step1);
        WorldTransaction merged = history.peekUndo().mergeWith(step2, "Place");
        history.replaceTopUndo(merged);

        assertEquals(1, history.undoCount());
        WorldTransaction popped = history.popUndo();
        assertNotNull(popped);
        assertEquals("tx-1", popped.id());
        assertEquals(2, popped.changes().size());
        assertEquals(BlockStateSpec.AIR, popped.changes().get(0).before());
        assertEquals(oak, popped.changes().get(0).after());
        assertEquals(BlockStateSpec.AIR, popped.changes().get(1).before());
        assertEquals(stone, popped.changes().get(1).after());
        assertEquals(2, popped.addedCells().size());
        assertEquals(0, popped.replacedCells().size(), "In-stroke replaced cell must not leak into pre-stroke replacedCells");
    }
}
