package dev.richasy.terravista.upstream;

import dev.richasy.terravista.TerraVista;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FTFCommon {
    public static final String MOD_ID = TerraVista.MOD_ID;
    public static final Logger LOGGER = LoggerFactory.getLogger("TerraVista");

    private FTFCommon() {
    }

    public static Identifier location(String path) {
        return TerraVista.id(path);
    }
}
