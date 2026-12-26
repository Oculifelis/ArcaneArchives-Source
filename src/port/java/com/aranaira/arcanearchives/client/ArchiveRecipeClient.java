package com.aranaira.arcanearchives.client;
import com.aranaira.arcanearchives.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
public final class ArchiveRecipeClient {
    private static final List<CompoundTag> pending=new ArrayList<>();
    private static int revision=-1,count;
    private static boolean ready,applied;
    public static boolean received(){return applied;}
    public static void clear(){pending.clear();ready=false;applied=false;revision=-1;ArchiveRecipes.clearClient();}
    public static void accept(CompoundTag tag){
        String kind=tag.getStringOr("Kind","");int incoming=tag.getIntOr("Revision",0);
        if(kind.equals("recipes_begin")){pending.clear();ready=false;revision=incoming;count=tag.getIntOr("Count",0);if(count<0||count>ArchiveRecipes.MAX_RECIPES)throw new IllegalArgumentException("Invalid recipe count");}
        else if(incoming==revision&&kind.equals("recipes_entry")&&pending.size()<count)pending.add(tag.copy());
        else if(incoming==revision&&kind.equals("recipes_end")){if(pending.size()!=count)throw new IllegalArgumentException("Incomplete recipe snapshot");ready=true;tick();}
    }
    public static void tick(){
        var level=Minecraft.getInstance().level;if(!ready||level==null)return;
        var recipes=new ArrayList<GemcutterRecipes.Recipe>();for(var tag:pending)try{recipes.add(ArchiveRecipeCodec.decode(tag,level));}
            catch(RuntimeException problem){System.getLogger("ArcaneArchives").log(System.Logger.Level.WARNING,"Skipped recipe "+tag.getStringOr("Id","")+": "+problem);}
        ready=false;applied=true;pending.clear();ArchiveRecipes.setClient(recipes);
    }
}
