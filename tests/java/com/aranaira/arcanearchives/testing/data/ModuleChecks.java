package com.aranaira.arcanearchives.testing.data;

import static com.aranaira.arcanearchives.testing.data.GemcutterDataChecks.*;

import com.aranaira.arcanearchives.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.*;

/** The startup file, a game with every feature group off, and the gem charges a client is told about. */
final class ModuleChecks {
    private interface FileTest{void run(Path startup,Path common)throws Exception;}
    private static void files(String name,FileTest test){
        check(name,()->{
            try{
                var folder=Files.createTempDirectory(Path.of("").toAbsolutePath(),"aa-config");
                try{test.run(folder.resolve(ArchiveModules.FILE),folder.resolve("arcanearchives-common.toml"));}
                finally{try(var found=Files.list(folder)){for(var file:found.toList())Files.delete(file);}Files.delete(folder);}
            }catch(Exception error){throw new AssertionError(error);}
        });
    }
    private static long backups(Path file)throws Exception{try(var found=Files.list(file.getParent())){return found.filter(other->other.getFileName().toString().startsWith(file.getFileName()+".")).count();}}
    private static boolean on(Map<String,Boolean> values,String group){return values.getOrDefault(group,true);}

    static void config(){
        files("a_new_startup_file_turns_everything_on",(startup,common)->{
            var values=ArchiveModules.read(startup);
            require(Files.readString(startup).contains("arsenal = true")&&on(values,"arsenal")&&backups(startup)==0,"new file");
            String written=Files.readString(startup).replace("arsenal = true","arsenal = false");Files.writeString(startup,written);
            require(!on(ArchiveModules.read(startup),"arsenal")&&Files.readString(startup).equals(written)&&backups(startup)==0,"a complete file was changed");
        });
        files("a_mistyped_value_leaves_the_startup_file_alone",(startup,common)->{
            String typed="arsenal = flase\nbrazier = \"false\"\nmanifest = off # later\n";Files.writeString(startup,typed);
            var values=ArchiveModules.read(startup);
            require(on(values,"arsenal")&&!on(values,"brazier")&&!on(values,"manifest"),"values "+values);
            require(Files.readString(startup).equals(typed)&&backups(startup)==0,"the typed file was replaced");
        });
        files("a_mistyped_name_is_backed_up_and_other_values_stay",(startup,common)->{
            String typed="arsenall = false\nbrazier = false\n";Files.writeString(startup,typed);
            ArchiveModules.read(startup);
            require(Files.readString(startup).contains("brazier = false")&&Files.readString(startup).contains("arsenal = true"),"values were not kept");
            require(backups(startup)==1&&Files.readString(startup.resolveSibling(ArchiveModules.FILE+".1.bak")).equals(typed),"no backup");
        });
        files("old_26_3_settings_merge_once",(startup,common)->{
            Files.writeString(startup,"#Default: true\nenableArsenal = false\nresonatorCompleteSound = true\nresonatorTickVolume = 0.4\nbrazierPickupSound = false\n");
            Files.writeString(common,"# mine\nenableArsenal = true\nresonatorTickVolume = 0.9\n");
            ArchiveModules.read(startup);
            String merged=Files.readString(common);
            require(merged.contains("# mine")&&merged.contains("enableArsenal = false")&&merged.contains("brazierPickupSound = false")&&merged.contains("resonatorCompleteSound = true"),"not moved: "+merged);
            require(merged.contains("resonatorTickVolume = 0.9")&&!merged.contains("0.4"),"an edited value was overwritten");
            require(backups(common)==1&&backups(startup)==1&&!Files.readString(startup).contains("resonator"+"TickVolume"),"backups or leftovers");
            Files.writeString(common,"enableArsenal = true\n");ArchiveModules.read(startup);
            require(Files.readString(common).equals("enableArsenal = true\n"),"the settings moved twice");
        });
        files("old_26_3_settings_create_a_common_file",(startup,common)->{
            Files.writeString(startup,"enableArsenal = false\narsenal = maybe\n");ArchiveModules.read(startup);
            require(Files.readString(common).contains("enableArsenal = false"),"not moved");
            String left=Files.readString(startup);require(left.contains("arsenal = maybe")&&!left.contains("enableArsenal")&&backups(startup)==1,"startup file "+left);
        });
    }

    /** Sends the charges through a packet buffer and reads them away from the server thread, as a client does. */
    static void charges(int expected){
        var buffer=new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            buffer.writeNbt(ArchiveData.charges());ArchiveData.show(buffer.readNbt());
            int shown=CompletableFuture.supplyAsync(()->GemItem.maximum(new ItemStack(AA.item("slaughtergleam")))).join();
            require(shown==expected,"a client would show "+shown+" instead of "+expected);
        }finally{ArchiveData.show(null);buffer.release();}
    }

    static void groupsOff(MinecraftServer server){
        check("every_feature_group_is_off",()->{
            for(var group:ArchiveModules.features())require(!ArchiveModules.on(group),group+" is on");
            require(ArchiveModules.protocol().contains("manifest")&&!ArchiveModules.protocol().equals("6"),"both sides would connect: "+ArchiveModules.protocol());
        });
        check("switched_off_groups_register_nothing",()->{
            for(var name:List.of("gemsocket","agegleam","radiant_resonator","raw_quartz_cluster","brazier_of_hoarding","manifest","lectern_manifest","monitoring_crystal",
                    "radiant_trove","radiant_tank","radiant_key","devouring_charm","radiant_amphora"))
                require(!BuiltInRegistries.ITEM.containsKey(AA.id(name))&&AA.item(name)==null&&AA.stack(name).isEmpty(),name+" is registered");
            for(var name:List.of("radiant_chest","gemcutters_table","radiant_crafting_table","raw_quartz"))require(BuiltInRegistries.ITEM.containsKey(AA.id(name)),name+" is missing");
        });
        check("recipes_of_switched_off_items_are_gone",()->{
            require(!ArchiveRecipes.server().isEmpty(),"no recipes left");
            for(var recipe:ArchiveRecipes.server())require(!recipe.result().isEmpty()&&!ArchiveModules.omitted(BuiltInRegistries.ITEM.getKey(recipe.result().getItem()).toString()),recipe.id()+" is still there");
        });
        check("a_chest_keeps_the_stacks_beside_a_switched_off_item",()->{
            var level=server.overworld();var pos=new BlockPos(0,100,12);level.setBlockAndUpdate(pos,AA.block("radiant_chest").defaultBlockState());
            try{
                var chest=(ArchiveBlockEntity)level.getBlockEntity(pos);
                chest.inventory.setStackInSlot(0,new ItemStack(Items.STONE,1));chest.inventory.setStackInSlot(1,new ItemStack(Items.DIRT,200));
                chest.inventory.load(UnreadStackChecks.swap(chest.inventory.save(),"minecraft:stone","arcanearchives:manifest"));
                require(chest.inventory.getStackInSlot(0).isEmpty()&&chest.inventory.getStackInSlot(1).getCount()==200,"the chest was emptied");
                require(chest.inventory.save().toString().contains("arcanearchives:manifest"),"the Manifest is gone for good");
            }finally{level.removeBlock(pos,false);}
        });
    }
}
