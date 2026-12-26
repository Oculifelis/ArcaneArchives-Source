package com.aranaira.arcanearchives;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
@net.neoforged.fml.common.EventBusSubscriber(modid=AA.ID)
public final class ArchiveRecipeEvents {
    private static net.minecraft.server.MinecraftServer configured;
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST)
    public static void started(net.neoforged.neoforge.event.server.ServerStartedEvent event){
        configured=event.getServer();ArchiveData.reload(configured);ArchiveRecipeData.reload(configured);
    }
    @SubscribeEvent public static void sync(OnDatapackSyncEvent event){
        if(event.getPlayer()!=null){ArchiveRecipes.sync(event.getPlayer());ArchiveData.sync(event.getPlayer());}else{
            var server=event.getPlayerList().getServer();ArchiveData.reload(server);event.getPlayerList().getPlayers().forEach(ArchiveData::sync);
            ArchiveRecipeData.reload(server);ArchiveRecipes.flush(server);
        }
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(configured!=event.getServer()){configured=event.getServer();ArchiveData.reload(configured);ArchiveRecipeData.reload(configured);}
        ArchiveRecipes.flush(event.getServer());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){configured=null;ArchiveRecipes.resetServer();}
}
