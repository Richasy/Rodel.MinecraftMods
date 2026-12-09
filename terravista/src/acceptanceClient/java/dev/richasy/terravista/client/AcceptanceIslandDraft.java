package dev.richasy.terravista.client;

import dev.richasy.terravista.terrain.landscape.SurvivalIsland.*;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;

/** Exercise the same exportTo and inline settings as the editor's Done button, in a new disposable save. */
public record AcceptanceIslandDraft(IslandSize size, IslandLayout layout) {
    public static AcceptanceIslandDraft parse(String text) {
        var parts=text.toUpperCase(Locale.ROOT).split("-",-1);
        if(parts.length!=2) throw new IllegalArgumentException("Expected size-layout");
        return new AcceptanceIslandDraft(IslandSize.valueOf(parts[0]),IslandLayout.valueOf(parts[1]));
    }

    public WorldDataConfiguration export(Path game,String world) throws IOException {
        if(!world.matches("TV-Acceptance-[A-Za-z0-9-]{1,82}")) throw new IOException("Not an acceptance world");
        Path fresh=Files.createDirectory(game.resolve("saves").resolve(world));
        String file="terravista-island-draft.zip";
        var preset=Presets.makeSurvivalIsland();
        var p=preset.world().properties;
        p.startingIslandSize=size;p.islandLayout=layout;
        new PresetFiles(game).exportTo(fresh.resolve("datapacks").resolve(file),world,preset);
        var base=WorldDataConfiguration.DEFAULT;
        var enabled=new ArrayList<>(base.dataPacks().getEnabled()); enabled.add("file/"+file);
        return new WorldDataConfiguration(new DataPackConfig(enabled,base.dataPacks().getDisabled()),base.enabledFeatures());
    }
}
