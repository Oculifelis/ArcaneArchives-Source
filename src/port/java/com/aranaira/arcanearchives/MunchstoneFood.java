package com.aranaira.arcanearchives;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.state.BlockState;

/** A server's own config list replaces the built-in food file. Files added by packs are read before either. */
public final class MunchstoneFood {
    public static int value(BlockState state){
        var own=ArchiveConfig.ownFoods();var added=ArchiveData.packFood(state);
        if(added!=null){
            // An exact config entry still overrides a pack's food.
            var block=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            for(String entry:own){String[] parts=entry.split(",");if(parts[0].trim().equals(block))return food(parts,added);}
            return added;
        }
        if(own.isEmpty()){var base=ArchiveData.baseFood(state);return base==null?0:base;}
        for(String entry:own){
            String[] parts=entry.split(",");boolean tag=parts[0].startsWith("#");
            var id=ResourceLocation.tryParse(tag?parts[0].substring(1):parts[0]);if(id==null)continue;
            if(tag?state.is(TagKey.create(Registries.BLOCK,id)):id.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock())))return food(parts,0);
        }
        return 0;
    }
    private static int food(String[] parts,int fallback){
        try{return Math.min(1000,Integer.parseInt(parts[1].trim()));}catch(NumberFormatException|ArrayIndexOutOfBoundsException bad){return fallback;}
    }
}
