package io.github.richasy.rodel.ui.mc.compat.jei.mixin;

import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelRecipeStudioScreen;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.gui.recipes.RecipesGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Redirects all {@link mezz.jei.api.runtime.IRecipesGui} open calls (from mods, container clickable
 * areas, or JEI runtime API callers) directly into Rodel's native {@link RodelRecipeStudioScreen}.
 */
@Mixin(value = RecipesGui.class, remap = false)
public abstract class JeiRecipesGuiMixin {
    @Inject(method = "show(Ljava/util/List;)V", at = @At("HEAD"), cancellable = true)
    private void rodelUi$openNativeStudioForFocuses(List<IFocus<?>> focuses, CallbackInfo ci) {
        if (RodelJeiBridge.isOverhaulActive()) {
            RodelRecipeStudioScreen.openWithFocuses(null, focuses);
            ci.cancel();
        }
    }

    @Inject(method = "showTypes", at = @At("HEAD"), cancellable = true)
    private void rodelUi$openNativeStudioForTypes(List<IRecipeType<?>> recipeTypes, CallbackInfo ci) {
        if (RodelJeiBridge.isOverhaulActive()) {
            RodelRecipeStudioScreen.openWithTypes(null, recipeTypes);
            ci.cancel();
        }
    }

    @Inject(method = "showRecipes", at = @At("HEAD"), cancellable = true)
    private <T> void rodelUi$openNativeStudioForExplicitRecipes(
        IRecipeCategory<T> recipeCategory,
        List<T> recipes,
        List<IFocus<?>> focuses,
        CallbackInfo ci
    ) {
        if (RodelJeiBridge.isOverhaulActive()) {
            RodelRecipeStudioScreen.openWithExplicitRecipes(null, recipeCategory, recipes, focuses);
            ci.cancel();
        }
    }
}
