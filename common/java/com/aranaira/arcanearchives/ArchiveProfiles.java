package com.aranaira.arcanearchives;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;

/** Finds a network member by account name from players online and names this server already knows. It never asks Mojang. */
public final class ArchiveProfiles {
    public static UUID member(ServerPlayer player,String name,List<UUID> members){
        var server=((net.minecraft.server.level.ServerLevel)player.level()).getServer();
        for(UUID id:members){
            var online=server.getPlayerList().getPlayer(id);
            var known=online!=null?online.getName().getString():knownName(server,id);
            if(name.equalsIgnoreCase(known))return id;
        }
        return null;
    }
    private static String knownName(net.minecraft.server.MinecraftServer server,UUID id){
        var cache=server.getProfileCache();return cache==null?null:cache.get(id).map(com.mojang.authlib.GameProfile::getName).orElse(null);
    }
}
