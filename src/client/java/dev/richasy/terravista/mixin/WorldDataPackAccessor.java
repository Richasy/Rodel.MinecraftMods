package dev.richasy.terravista.mixin;

import com.mojang.datafixers.util.Pair;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.WorldDataConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CreateWorldScreen.class)
public interface WorldDataPackAccessor {
    @Invoker("getDataPackSelectionSettings")
    Pair<Path, PackRepository> terravista$dataPackSettings(WorldDataConfiguration configuration);

    @Invoker("tryApplyNewDataPacks")
    void terravista$applyDataPacks(PackRepository repository, boolean reset,
                                  Consumer<WorldDataConfiguration> completed);
}
