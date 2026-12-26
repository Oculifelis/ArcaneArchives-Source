package com.aranaira.arcanearchives.testing.data;

import com.aranaira.arcanearchives.*;
import com.aranaira.arcanearchives.integration.ArchiveJeiPlugin;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;

@JeiPlugin
public final class GemcutterDataJeiChecks implements IModPlugin {
    private static IJeiRuntime runtime;
    @Override public net.minecraft.resources.ResourceLocation getPluginUid(){return AA.id("data_test_jei");}
    @Override public void onRuntimeAvailable(IJeiRuntime value){runtime=value;}
    @Override public void onRuntimeUnavailable(){runtime=null;}
    public static void snapshot(){
        if(runtime==null)return;
        var recipes=runtime.getRecipeManager().createRecipeLookup(ArchiveJeiPlugin.GCT).get().toList();
        GemcutterDataChecks.jeiCount=recipes.size();
        GemcutterDataChecks.jeiOutput=recipes.stream().filter(r->ArchiveRecipes.key(r.id()).equals("arcanearchives:shaped_quartz"))
                .map(r->BuiltInRegistries.ITEM.getKey(r.result().getItem()).toString()).findFirst().orElse("");
    }
}
