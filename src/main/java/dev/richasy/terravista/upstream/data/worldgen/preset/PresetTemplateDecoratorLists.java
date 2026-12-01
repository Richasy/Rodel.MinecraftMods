package dev.richasy.terravista.upstream.data.worldgen.preset;

import java.util.List;

import com.google.common.collect.ImmutableList;

import dev.richasy.terravista.upstream.world.worldgen.feature.template.decorator.TemplateDecorator;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.decorator.TemplateDecorators;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.decorator.TreeContext;
import net.minecraft.world.level.levelgen.feature.treedecorators.BeehiveDecorator;

public class PresetTemplateDecoratorLists {
	public static final List<TemplateDecorator<TreeContext>> BEEHIVE_RARITY_005 = ImmutableList.of(TemplateDecorators.tree(new BeehiveDecorator(0.05F)));
	
}
