package io.github.richasy.rodel.ui.mc.render;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Centralized lifecycle owner coordinating RenderPearl pre-GUI offscreen passes and deterministic
 * GPU/native resource release during {@code GuiRenderer.close()} (ensuring zero Vulkan leaks and
 * decoupling {@code GuiRendererMixin} from feature-specific renderers).
 */
public final class GpuResourceRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-GPU");

    private record NamedPass(String id, int order, Runnable pass) {}

    private static final List<NamedPass> PRE_GUI_PASSES = new CopyOnWriteArrayList<>();
    private static final List<AutoCloseable> CLOSEABLES = new CopyOnWriteArrayList<>();

    private GpuResourceRegistry() {}

    /**
     * Registers an ordered offscreen pass executed after world/panorama rendering and before 2D GUI draws.
     * Lower {@code order} values run earlier (e.g. backdrop=10, progressive blur=20, 3D poster=30).
     */
    public static void registerPreGuiPass(String id, int order, Runnable pass) {
        if (id == null || pass == null) {
            return;
        }
        PRE_GUI_PASSES.removeIf(p -> p.id().equals(id));
        PRE_GUI_PASSES.add(new NamedPass(id, order, pass));
        PRE_GUI_PASSES.sort((a, b) -> Integer.compare(a.order(), b.order()));
    }

    public static void registerCloseable(AutoCloseable closeable) {
        if (closeable != null && !CLOSEABLES.contains(closeable)) {
            CLOSEABLES.add(closeable);
        }
    }

    public static void runPreGuiPasses() {
        for (NamedPass entry : PRE_GUI_PASSES) {
            entry.pass().run();
        }
    }

    public static void closeAll() {
        for (int i = CLOSEABLES.size() - 1; i >= 0; i--) {
            try {
                CLOSEABLES.get(i).close();
            } catch (Exception e) {
                LOGGER.warn("Error releasing Rodel UI GPU resource during shutdown", e);
            }
        }
    }
}
