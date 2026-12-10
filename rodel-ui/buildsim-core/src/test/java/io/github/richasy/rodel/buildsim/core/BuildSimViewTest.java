package io.github.richasy.rodel.buildsim.core;

import io.github.richasy.rodel.buildsim.core.model.BlockCatalogEntry;
import io.github.richasy.rodel.buildsim.core.model.BlockCategory;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.tools.BuildTool;
import io.github.richasy.rodel.buildsim.core.ui.BlockThumbPayload;
import io.github.richasy.rodel.buildsim.core.ui.BuildSimState;
import io.github.richasy.rodel.buildsim.core.ui.BuildSimView;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BuildSimViewTest {
    private static final TextMeasurer MEASURER = (text, role, size) -> text == null ? 0f : text.length() * size * 0.54f;

    @Test
    void rendersSharpZeroCornerStudioAcrossAllToolsBlockPickerAndThemes() {
        AtomicInteger commits = new AtomicInteger();
        AtomicInteger saves = new AtomicInteger();
        AtomicInteger resizes = new AtomicInteger();
        AtomicInteger relocates = new AtomicInteger();
        AtomicInteger snaps = new AtomicInteger();
        BuildSimState.Actions actions = new BuildSimState.Actions() {
            @Override public void onProjectionChanged(BuildSimState.ProjectionMode mode) {}
            @Override public void onCameraPreset(BuildSimState.CameraPreset preset) {}
            @Override public void onFocusSite() {}
            @Override public void onCommitActiveTool() { commits.incrementAndGet(); }
            @Override public void onUndo() {}
            @Override public void onRedo() {}
            @Override public void onSaveAbp() { saves.incrementAndGet(); }
            @Override public void onRestoreSite() {}
            @Override public void onReturnToFirstPerson() {}
            @Override public void onRequestResizeSite(SiteBox requestedBox, boolean refocusCamera) { resizes.incrementAndGet(); }
            @Override public void onRelocateSiteToPlayer() { relocates.incrementAndGet(); }
            @Override public void onSnapSiteToGround() { snaps.incrementAndGet(); }
        };

        SiteBox box = SiteBox.centeredAt(new BlockPos3i(0, 64, 0), 32, 16, 32);
        BuildSimState state = new BuildSimState(BuildSimState.Strings.englishDefaults(), actions, box, new BlockPos3i(-4, 64, -4));
        assertEquals(BuildTool.PLACE, state.activeTool().get(), "Opening BuildSim must start cleanly on PLACE tool");
        assertEquals(BuildSimState.CameraMode.FREE, state.cameraMode().get(), "Camera must default to FREE choreography mode");
        assertEquals(BuildTool.PlaceMode.MC_STANDARD, state.placeMode().get(), "Place tool must default to MC-standard LMB break / RMB place");
        assertEquals(BuildTool.PlaceOpen.CLOSED, state.placeOpen().get(), "Open state must default to CLOSED");
        assertEquals(BuildSimState.AimMode.CURSOR, state.aimMode().get(), "Aim mode must default to CURSOR");
        assertTrue(state.activePreview().get().proposals().isEmpty(), "Initial studio must not pre-spawn unsolicited ghost structures");
        assertFalse(state.columnGridParams().get().includePlinth(), "ColumnGrid must not pre-enable stone plinth");
        assertFalse(state.columnGridParams().get().includePerimeterBeams(), "ColumnGrid must not pre-enable perimeter beams");
        assertFalse(state.columnGridParams().get().includeCrossBeams(), "ColumnGrid must not pre-enable cross-beams");
        assertEquals(0, state.columnGridParams().get().foundationDepth(), "ColumnGrid must not pre-dig foundation depth");
        assertFalse(state.roofParams().get().includeGableFill(), "Roof must not pre-enable gable fill");
        assertFalse(state.roofParams().get().includeRidgeCap(), "Roof must not pre-enable ridge cap");

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            UiRoot root = new UiRoot(null);
            root.setTheme(theme);
            root.setRoot(BuildSimView.compose(state, 1280f, 720f));
            RecordingCanvas canvas = new RecordingCanvas();
            root.render(canvas, 1280f, 720f, 0.016f, MEASURER);

            assertFalse(canvas.commands().isEmpty());
            for (DrawCommand cmd : canvas.commands()) {
                if (cmd instanceof DrawCommand.Surface s) {
                    assertEquals(0f, s.cornerRadius(), 0.001f, "All surfaces must enforce strict 90-degree sharp corners");
                } else if (cmd instanceof DrawCommand.Acrylic a) {
                    assertEquals(0f, a.cornerRadius(), 0.001f, "All acrylic surfaces must enforce strict 90-degree sharp corners");
                }
            }

            UiNode<?> commitNode = root.findById("buildsim-commit");
            assertNotNull(commitNode);
            float cx = commitNode.bounds().x() + commitNode.bounds().width() * 0.5f;
            float cy = commitNode.bounds().y() + commitNode.bounds().height() * 0.5f;
            root.pointerDown(cx, cy, 0);
            root.pointerUp(cx, cy, 0);
        }
        assertEquals(3, commits.get());

        // Exercise tool rail switching, Block Picker filtering, and Scene Layers tab.
        UiRoot root = new UiRoot(null);
        root.setTheme(RodelThemes.DARK);
        root.setRoot(BuildSimView.compose(state, 1280f, 720f));
        assertNotNull(root.findById("buildsim-camera-mode"), "Top toolbar must expose Free/Orbit camera mode toggle");
        for (BuildTool tool : BuildTool.values()) {
            state.selectTool(tool);
            RecordingCanvas c = new RecordingCanvas();
            root.render(c, 1280f, 720f, 0.016f, MEASURER);
            assertFalse(c.commands().isEmpty());
            if (tool == BuildTool.COLUMN_GRID) {
                assertNotNull(root.findById("buildsim-mat-grid-pillar"));
                assertEquals(null, root.findById("buildsim-mat-grid-beam"), "Beam picker stays hidden until beams are enabled");
                assertEquals(null, root.findById("buildsim-mat-grid-plinth"), "Plinth picker stays hidden until plinth/foundation is enabled");
            }
        }

        state.openBlockPicker(BuildSimState.PickerTarget.ACTIVE_SLOT);
        // Verify virtualized catalog preserves 2,000+ vanilla + modded blocks without arbitrary cap.
        List<BlockCatalogEntry> largeCatalog = new ArrayList<>(BlockCatalogEntry.curatedDefaults());
        for (int i = 0; i < 2000; i++) {
            largeCatalog.add(new BlockCatalogEntry("create:mod_block_" + i, "Mod Block " + i, BlockCategory.STONE, 0xFF8899AA, "create mod"));
        }
        state.setBlockCatalog(largeCatalog);
        state.setPickerCategory(BlockCategory.ALL);
        state.setPickerSearchQuery("");
        assertEquals(largeCatalog.size(), state.filteredCatalog().size(), "Catalog must not truncate blocks");

        RecordingCanvas pickerCanvas = new RecordingCanvas();
        root.render(pickerCanvas, 1280f, 720f, 0.016f, MEASURER);
        long thumbCmds = pickerCanvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Custom c && BlockThumbPayload.EFFECT_ID.equals(c.effectId()))
            .count();
        assertTrue(thumbCmds >= 15, "Expected native block thumbnail custom commands for picker + hotbar, got " + thumbCmds);

        // Verify Block Picker ScrollArea overflows cleanly and responds to real mouse wheel & scrollbar dragging!
        ScrollArea pickerScroll = (ScrollArea) root.findById("buildsim-picker-scroll");
        assertNotNull(pickerScroll);
        assertTrue(pickerScroll.maxScrollY() > 500f, "Large catalog must produce scrollable overflow, got maxScrollY=" + pickerScroll.maxScrollY());
        float scrollCenterX = pickerScroll.bounds().x() + pickerScroll.bounds().width() * 0.45f;
        float scrollCenterY = pickerScroll.bounds().y() + pickerScroll.bounds().height() * 0.5f;
        assertTrue(root.mouseScrolled(scrollCenterX, scrollCenterY, 0.0, -3.0), "Mouse wheel over Block Picker must be handled");
        for (int f = 0; f < 10; f++) {
            root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        }
        assertTrue(pickerScroll.scrollY() > 20f, "Block Picker scrollY must advance after wheel scroll, got " + pickerScroll.scrollY());

        float thumbX = pickerScroll.bounds().right() - 4f;
        float thumbStartY = pickerScroll.bounds().y() + 20f;
        float thumbEndY = pickerScroll.bounds().bottom() - 20f;
        assertTrue(root.pointerDown(thumbX, thumbStartY, 0), "Picker scrollbar thumb must accept pointerDown");
        root.pointerMoved(thumbX, thumbEndY);
        assertTrue(root.pointerUp(thumbX, thumbEndY, 0), "Picker scrollbar thumb must accept pointerUp");
        assertTrue(pickerScroll.scrollY() > 400f, "Dragging picker scrollbar must scroll deeply, got " + pickerScroll.scrollY());

        state.setPickerCategory(BlockCategory.MODDED);
        assertEquals(2000, state.filteredCatalog().size(), "MODDED tab must expose all non-minecraft blocks");

        state.setPickerCategory(BlockCategory.ROOF);
        state.setPickerSearchQuery("deepslate");
        List<BlockCatalogEntry> filtered = state.filteredCatalog();
        assertFalse(filtered.isEmpty());
        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        assertEquals(0f, pickerScroll.scrollY(), 0.01f, "Changing picker filter must reset scrollY to top");

        // Real pointer drag from CatalogGridNode onto Hotbar Slot #3 must assign dragged block without closing picker.
        UiNode<?> gridNode = root.findById("buildsim-picker-results");
        UiNode<?> slot3Node = root.findById("buildsim-hotbar-slot-3");
        assertNotNull(gridNode);
        assertNotNull(slot3Node);
        float cardX = gridNode.bounds().x() + 24f;
        float cardY = gridNode.bounds().y() + 18f;
        float slot3X = slot3Node.bounds().x() + slot3Node.bounds().width() * 0.5f;
        float slot3Y = slot3Node.bounds().y() + slot3Node.bounds().height() * 0.5f;
        assertTrue(root.pointerDown(cardX, cardY, 0), "CatalogGridNode must accept pointerDown");
        root.pointerMoved(slot3X, slot3Y);
        assertNotNull(state.draggingBlock(), "Dragging card must populate drag ghost state");
        assertTrue(root.pointerUp(slot3X, slot3Y, 0), "CatalogGridNode drag drop must be handled");
        assertTrue(state.blockPickerOpen().get(), "Dragging onto hotbar must keep picker open for rapid stocking");
        assertEquals(2, state.activeHotbarSlot().get());
        assertEquals(filtered.getFirst().blockId(), state.hotbarSlots().get().get(2).blockId());

        // Left-clicking a card in ACTIVE_SLOT mode must equip slot #1 AND keep picker open for easy replacement!
        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        UiNode<?> slot1Node = root.findById("buildsim-hotbar-slot-1");
        assertNotNull(slot1Node);
        float slot1X = slot1Node.bounds().x() + slot1Node.bounds().width() * 0.5f;
        float slot1Y = slot1Node.bounds().y() + slot1Node.bounds().height() * 0.5f;
        assertTrue(root.pointerDown(slot1X, slot1Y, 0), "HotbarSlotNode must accept pointerDown");
        assertTrue(root.pointerUp(slot1X, slot1Y, 0), "HotbarSlotNode click must switch slot");
        assertEquals(0, state.activeHotbarSlot().get());

        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        assertTrue(root.pointerDown(cardX, cardY, 0));
        assertTrue(root.pointerUp(cardX, cardY, 0));
        assertTrue(state.blockPickerOpen().get(), "Left-clicking block card in ACTIVE_SLOT mode must keep picker open");
        assertTrue(state.activeBlockState().blockId().contains("deepslate"));

        // Right-clicking a card in ACTIVE_SLOT mode must equip current slot AND advance to slot #2 while staying open!
        assertTrue(root.pointerDown(cardX, cardY, 1));
        assertTrue(root.pointerUp(cardX, cardY, 1));
        assertTrue(state.blockPickerOpen().get(), "Right-clicking block card must keep picker open");
        assertEquals(1, state.activeHotbarSlot().get(), "Right-clicking block card must advance active hotbar slot");

        // Close picker via close button.
        UiNode<?> closeBtn = root.findById("buildsim-picker-close");
        assertNotNull(closeBtn);
        float closeX = closeBtn.bounds().x() + closeBtn.bounds().width() * 0.5f;
        float closeY = closeBtn.bounds().y() + closeBtn.bounds().height() * 0.5f;
        assertTrue(root.pointerDown(closeX, closeY, 0));
        assertTrue(root.pointerUp(closeX, closeY, 0));
        assertFalse(state.blockPickerOpen().get(), "Clicking picker close button must close modal");
        state.selectHotbarSlot(0);

        // Single-field picker targets (e.g. REPLACE_FILTER) still close automatically upon selection.
        state.openBlockPicker(BuildSimState.PickerTarget.REPLACE_FILTER);
        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        assertTrue(root.pointerDown(cardX, cardY, 0));
        assertTrue(root.pointerUp(cardX, cardY, 0));
        assertFalse(state.blockPickerOpen().get(), "Picking a single inspector field material must close picker");
        assertTrue(state.replaceFilterBlockId().get().contains("deepslate"));

        // Real pointer click on ToolRailItemNode must switch active tool!
        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        UiNode<?> placeToolNode = root.findById("buildsim-tool-place");
        assertNotNull(placeToolNode);
        float px = placeToolNode.bounds().x() + placeToolNode.bounds().width() * 0.5f;
        float py = placeToolNode.bounds().y() + placeToolNode.bounds().height() * 0.5f;
        assertTrue(root.pointerDown(px, py, 0), "ToolRailItemNode must accept pointerDown");
        assertTrue(root.pointerUp(px, py, 0), "ToolRailItemNode click must switch tool");
        assertEquals(BuildTool.PLACE, state.activeTool().get());
        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        UiNode<?> inspectorNode = root.findById("buildsim-inspector");
        UiNode<?> facingNode = root.findById("buildsim-place-facing");
        UiNode<?> placeHintNode = root.findById("buildsim-place-hint");
        assertNotNull(inspectorNode, "Inspector panel must be present");
        assertNotNull(facingNode, "Place inspector must expose Block Direction selector");
        assertNotNull(placeHintNode, "Place inspector must expose place hint label");
        assertNotNull(root.findById("buildsim-place-half"), "Place inspector must expose Top/Bottom Half selector");
        assertNotNull(root.findById("buildsim-place-open"), "Place inspector must expose Open/Closed state selector");
        UiNode<?> aimModeBtn = root.findById("buildsim-aim-mode");
        UiNode<?> headerCard = root.findById("buildsim-header-card");
        UiNode<?> topToolbar = root.findById("buildsim-toolbar");
        assertNotNull(aimModeBtn, "Top toolbar must expose Crosshair/Cursor aim mode toggle");
        assertNotNull(headerCard);
        assertNotNull(topToolbar);
        assertTrue(topToolbar.bounds().x() > headerCard.bounds().right() + 4f, "Top-right toolbar must not overlap top-left header card at 1280x720");
        assertTrue(facingNode.bounds().x() >= inspectorNode.bounds().x() - 0.5f, "Place facing selector must stay inside left edge of inspector");
        assertTrue(facingNode.bounds().right() <= inspectorNode.bounds().right() + 0.5f, "Place facing selector must stay inside right edge of inspector");
        for (BuildTool.PlaceFacing dir : BuildTool.PlaceFacing.values()) {
            UiNode<?> dirBtn = root.findById("buildsim-place-facing-" + dir.name().toLowerCase(java.util.Locale.ROOT));
            assertNotNull(dirBtn, "Place facing button must exist for " + dir);
            assertTrue(dirBtn.bounds().width() > 20f, "Place facing button width must remain clickable for " + dir);
            assertTrue(dirBtn.bounds().x() >= inspectorNode.bounds().x() - 0.5f, "Place facing button " + dir + " must stay inside inspector left edge");
            assertTrue(dirBtn.bounds().right() <= inspectorNode.bounds().right() + 0.5f, "Place facing button " + dir + " must stay inside inspector right edge");
        }
        assertFalse(((Label) placeHintNode).isTruncated(MEASURER), "Place hint label must fit without ellipsis truncation");

        UiNode<?> eastBtn = root.findById("buildsim-place-facing-east");
        assertNotNull(eastBtn);
        float eastX = eastBtn.bounds().x() + eastBtn.bounds().width() * 0.5f;
        float eastY = eastBtn.bounds().y() + eastBtn.bounds().height() * 0.5f;
        assertTrue(root.pointerDown(eastX, eastY, 0), "East facing button must accept pointerDown");
        assertTrue(root.pointerUp(eastX, eastY, 0), "East facing button click must select EAST");
        assertEquals(BuildTool.PlaceFacing.EAST, state.placeFacing().get());
        state.setPlaceFacing(BuildTool.PlaceFacing.AUTO);
        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);

        state.rotatePlaceFacingClockwise(BuildTool.PlaceFacing.NORTH);
        assertEquals(BuildTool.PlaceFacing.EAST, state.placeFacing().get());
        state.cyclePlaceHalf();
        assertEquals(BuildTool.PlaceHalf.BOTTOM, state.placeHalf().get());
        state.cyclePlaceHalf();
        assertEquals(BuildTool.PlaceHalf.TOP, state.placeHalf().get());
        state.cyclePlaceVerticalAxis();
        assertEquals(BuildTool.PlaceFacing.AUTO, state.placeFacing().get());
        state.setPlaceHalf(BuildTool.PlaceHalf.AUTO);

        state.togglePlaceOpen();
        assertEquals(BuildTool.PlaceOpen.OPEN, state.placeOpen().get());
        state.togglePlaceOpen();
        assertEquals(BuildTool.PlaceOpen.CLOSED, state.placeOpen().get());

        // Crosshair Precision Aim mode must render a sharp 0-corner center crosshair across all themes.
        state.setAimMode(BuildSimState.AimMode.CROSSHAIR);
        assertEquals(BuildSimState.AimMode.CROSSHAIR, state.aimMode().get());
        RecordingCanvas crosshairCanvas = new RecordingCanvas();
        root.render(crosshairCanvas, 1280f, 720f, 0.016f, MEASURER);
        long centerArms = crosshairCanvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Surface s
                && s.bounds().x() >= 620f && s.bounds().right() <= 660f
                && s.bounds().y() >= 340f && s.bounds().bottom() <= 380f)
            .count();
        assertTrue(centerArms >= 8, "Crosshair mode must draw center crosshair arms + contrast outlines, got " + centerArms);
        for (DrawCommand cmd : crosshairCanvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 0.001f);
            }
        }
        state.setAimMode(BuildSimState.AimMode.CURSOR);

        // Real pointer click on MaterialPickerRowNode must open Block Picker!
        root.render(new RecordingCanvas(), 1280f, 720f, 0.016f, MEASURER);
        UiNode<?> matRowNode = root.findById("buildsim-mat-active-block");
        assertNotNull(matRowNode);
        float mx = matRowNode.bounds().x() + matRowNode.bounds().width() * 0.5f;
        float my = matRowNode.bounds().y() + matRowNode.bounds().height() * 0.5f;
        assertTrue(root.pointerDown(mx, my, 0), "MaterialPickerRowNode must accept pointerDown");
        assertTrue(root.pointerUp(mx, my, 0), "MaterialPickerRowNode click must open picker");
        assertTrue(state.blockPickerOpen().get());
        state.closeBlockPicker();

        state.setInspectorTab(BuildSimState.InspectorTab.SCENE_LAYERS);
        RecordingCanvas sceneCanvas = new RecordingCanvas();
        root.render(sceneCanvas, 1280f, 720f, 0.016f, MEASURER);
        // Real pointer click on DomainRowNode must switch domain!
        UiNode<?> domainNode = root.findById("buildsim-domain-interiors");
        assertNotNull(domainNode);
        float dx = domainNode.bounds().x() + domainNode.bounds().width() * 0.5f;
        float dy = domainNode.bounds().y() + domainNode.bounds().height() * 0.5f;
        assertTrue(root.pointerDown(dx, dy, 0), "DomainRowNode must accept pointerDown");
        assertTrue(root.pointerUp(dx, dy, 0), "DomainRowNode click must select domain");
        assertEquals(SceneDomain.INTERIORS, state.selectedDomain().get());
        assertNotNull(root.findById("buildsim-site-expand-up"));
        assertNotNull(root.findById("buildsim-site-expand-down"));
        assertNotNull(root.findById("buildsim-site-expand-out"));
        assertNotNull(root.findById("buildsim-site-relocate"));
        assertNotNull(root.findById("buildsim-site-snap-ground"));
        assertNotNull(root.findById("buildsim-site-flatten"));
        for (DrawCommand cmd : sceneCanvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 0.001f);
            } else if (cmd instanceof DrawCommand.Acrylic a) {
                assertEquals(0f, a.cornerRadius(), 0.001f);
            }
        }
        state.invokeExpandSiteUp();
        state.invokeRelocateSiteToPlayer();
        state.invokeSnapSiteToGround();
        assertEquals(1, resizes.get());
        assertEquals(1, relocates.get());
        assertEquals(1, snaps.get());
        state.invokeSaveAbp();
        assertEquals(1, saves.get());
    }

    @Test
    void buildSimViewSourceContainsZeroHardcodedHexColorsAndZeroNonZeroCornerRadius() throws Exception {
        Path src = Path.of("src/main/java/io/github/richasy/rodel/buildsim/core/ui/BuildSimView.java");
        String text = Files.readString(src);
        assertFalse(Pattern.compile("0x[0-9A-Fa-f]{6,8}").matcher(text).find(), "BuildSimView must not hardcode hex colors");
        assertFalse(Pattern.compile("\\.cornerRadius\\(\\s*[1-9]").matcher(text).find(), "BuildSimView must not pass non-zero cornerRadius");
    }
}
