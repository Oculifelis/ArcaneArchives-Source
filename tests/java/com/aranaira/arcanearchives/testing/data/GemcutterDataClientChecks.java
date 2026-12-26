package com.aranaira.arcanearchives.testing.data;

import com.aranaira.arcanearchives.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=AA.ID,value=Dist.CLIENT)
public final class GemcutterDataClientChecks {
    private static int stop;
    private static boolean checkedManifest;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!Boolean.getBoolean("aa.dataClient"))return;
        var minecraft=Minecraft.getInstance();
        if(minecraft.screen!=null&&minecraft.screen.getClass().getSimpleName().equals("BackupConfirmScreen")){
            try{
                for(var field:minecraft.screen.getClass().getDeclaredFields())if(field.getType().isInterface()){
                    for(var method:field.getType().getMethods())if(method.getName().equals("proceed")&&method.getParameterCount()==2){
                        field.setAccessible(true);method.invoke(field.get(minecraft.screen),false,false);return;
                    }
                }
            }catch(ReflectiveOperationException error){throw new RuntimeException(error);}
        }
        if(minecraft.level!=null){
            if (!checkedManifest && minecraft.player != null) {
                var menu = new ManifestMenu(83, minecraft.player.getInventory());
                menu.mode = 1;
                if (!menu.quickMoveStack(minecraft.player, ManifestMenu.DISPLAY_SLOTS).isEmpty())
                    throw new AssertionError("client predicted a server-owned Manifest deposit");
                checkedManifest = true;
            }
            GemcutterDataJeiChecks.snapshot();
            GemcutterDataChecks.clientCharge=GemItem.maximum(new net.minecraft.world.item.ItemStack(AA.item("slaughtergleam")));
            var recipes=ArchiveRecipes.client();GemcutterDataChecks.clientCount=recipes.size();
            GemcutterDataChecks.clientOutput=recipes.stream().filter(r->ArchiveRecipes.key(r.id()).equals("arcanearchives:shaped_quartz"))
                    .map(r->BuiltInRegistries.ITEM.getKey(r.result().getItem()).toString()).findFirst().orElse("");
        }
        if(GemcutterDataChecks.done&&++stop>20)minecraft.stop();
    }
}
