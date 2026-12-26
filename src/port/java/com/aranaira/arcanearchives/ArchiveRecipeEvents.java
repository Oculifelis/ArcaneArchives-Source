package com.aranaira.arcanearchives;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid=AA.ID)
public final class ArchiveRecipeEvents {
    private static net.minecraft.server.MinecraftServer configured;
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void started(net.minecraftforge.event.server.ServerStartedEvent event){
        configured=event.getServer();ArchiveData.reload(configured);ArchiveRecipeData.reload(configured);
    }
    @SubscribeEvent public static void sync(OnDatapackSyncEvent event){
        if(event.getPlayer()!=null){ArchiveRecipes.sync(event.getPlayer());ArchiveData.sync(event.getPlayer());}else{
            var server=event.getPlayerList().getServer();ArchiveData.reload(server);event.getPlayerList().getPlayers().forEach(ArchiveData::sync);
            ArchiveRecipeData.reload(server);ArchiveRecipes.flush(server);
        }
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){if(event.phase!=TickEvent.Phase.END)return;
        if(configured!=event.getServer()){configured=event.getServer();ArchiveData.reload(configured);ArchiveRecipeData.reload(configured);}
        ArchiveRecipes.flush(event.getServer());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){configured=null;ArchiveRecipes.resetServer();}
}
