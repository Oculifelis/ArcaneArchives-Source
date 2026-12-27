package com.aranaira.arcanearchives;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/** Builds one server-owned catalogue from winning pack resources, config, then scripts. */
public final class ArchiveRecipeData {
    private static final String DEFAULT="arcanearchives:gemcutting/defaults.json";
    private static final int FILE_LIMIT=1048576,TOTAL_LIMIT=8388608;
    public static boolean reload(MinecraftServer server){
        var level=server.overworld();
        if(level==null)return false;
        var before=ArchiveRecipes.raw();int epoch=ArchiveRecipes.generation();
        ArchiveRecipes.clearScriptDirty();
        try{
            var resources=server.getResourceManager().listResources("gemcutting",id->id.getPath().endsWith(".json"));
            if(resources.size()>512)throw new IllegalArgumentException("At most512 Gemcutter data files are supported");
            var ids=new ArrayList<>(resources.keySet());
            ids.sort(Comparator.comparing((ResourceLocation id)->!id.toString().equals(DEFAULT)).thenComparing(ResourceLocation::toString));
            ArchiveRecipes.startData();int total=0;
            for(var id:ids){
                byte[] bytes;
                try(var input=resources.get(id).open()){bytes=input.readNBytes(FILE_LIMIT+1);}
                total+=bytes.length;
                if(bytes.length>FILE_LIMIT||total>TOTAL_LIMIT)throw new IllegalArgumentException("Gemcutter data size limit exceeded: "+id);
                try{ArchiveRecipeConfig.apply(JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject(),level);}
                catch(RuntimeException error){throw new IllegalArgumentException("Invalid Gemcutter data "+id,error);}
            }
            ArchiveRecipeConfig.load(level);
            ArchiveRecipes.replayScripts();
            ArchiveRecipes.commitData();
            com.mojang.logging.LogUtils.getLogger().info("Loaded {} Gemcutter recipes from {} data files",ArchiveRecipes.raw().size(),ids.size());
            return true;
        }catch(Exception error){
            ArchiveRecipes.restore(before,epoch);
            com.mojang.logging.LogUtils.getLogger().error("Gemcutter reload rejected; keeping the previous catalogue",error);
            return false;
        }
    }
}
