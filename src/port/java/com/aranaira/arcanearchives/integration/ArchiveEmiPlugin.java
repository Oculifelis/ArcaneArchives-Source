package com.aranaira.arcanearchives.integration;

import com.aranaira.arcanearchives.*;
import dev.emi.emi.api.*;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.runtime.EmiReloadManager;
import net.minecraft.resources.ResourceLocation;

@EmiEntrypoint
public final class ArchiveEmiPlugin implements EmiPlugin {
    @Override public void register(EmiRegistry registry) {if(!com.aranaira.arcanearchives.ArchiveModules.EMI)return;
        // JEMI skips every JEI category whose namespace has a native EMI plugin.
        var table = EmiStack.of(AA.block("gemcutters_table"));
        var category = new EmiRecipeCategory(AA.id("gemcutting"), table);
        registry.addCategory(category);
        registry.addWorkstation(category, table);
        if (ArchiveModules.RESONATOR) {
            var resonator = EmiStack.of(AA.block("radiant_resonator"));
            var resonance = new EmiRecipeCategory(AA.id("resonance"), resonator);
            registry.addCategory(resonance);
            registry.addWorkstation(resonance, resonator);
            var source = new GemcutterRecipes.Requirement("arcanearchives:radiant_resonator", false, 1);
            registry.addRecipe(new Display(resonance, new GemcutterRecipes.Recipe("resonance", "raw_quartz_cluster", 1, false, java.util.List.of(source))));
        }
        ViewMessages.refreshEmi = EmiReloadManager::reload;
        for (var recipe : ArchiveRecipes.client()) registry.addRecipe(new Display(category, recipe));
    }

    private static final class Display extends BasicEmiRecipe {
        Display(EmiRecipeCategory category, GemcutterRecipes.Recipe recipe) {
            super(category, idFor(category, recipe), 138, 54);
            for (var requirement : recipe.ingredients()) {
                inputs.add(EmiIngredient.of(requirement.examples().stream().map(EmiStack::of).toList(), requirement.count()));
            }
            outputs.add(EmiStack.of(recipe.result()));
        }
        private static ResourceLocation idFor(EmiRecipeCategory category, GemcutterRecipes.Recipe recipe) {
            var key = ResourceLocation.tryParse(ArchiveRecipes.key(recipe.id()));
            return AA.id("/" + category.getId().getPath() + "/" + key.getNamespace() + "/" + key.getPath());
        }
        @Override public void addWidgets(WidgetHolder widgets) {
            for (int i = 0; i < inputs.size(); i++) widgets.addSlot(inputs.get(i), i % 6 * 18, i / 6 * 18);
            widgets.addSlot(outputs.get(0), 120, 18).recipeContext(this);
        }
    }
}
