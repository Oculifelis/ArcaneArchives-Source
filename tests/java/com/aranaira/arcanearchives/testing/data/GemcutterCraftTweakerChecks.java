package com.aranaira.arcanearchives.testing.data;

import com.aranaira.arcanearchives.*;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=AA.ID)
public final class GemcutterCraftTweakerChecks {
    private static final List<String> passed=new ArrayList<>(),failed=new ArrayList<>();
    private static final Path SCRIPT=Path.of("scripts/gemcutting-data.zs");
    private static final String EXTRA="\nmods.arcanearchives.GCT.replaceRecipe(\"ct_pack_only\", <item:minecraft:gold_ingot> * 3, [<item:minecraft:dirt> * 5]);\n";
    private static String original;
    private static int phase,ready;
    private static boolean done;
    private static CompletableFuture<Void> reload;
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static void check(String name,Runnable test){try{test.run();passed.add(name);System.out.println("AA_CT PASS "+name);}catch(Throwable error){failed.add(name+": "+error);error.printStackTrace();}}
    private static GemcutterRecipes.Recipe recipe(String id){return ArchiveRecipes.server().stream().filter(r->ArchiveRecipes.key(r.id()).equals(ArchiveRecipes.key(id))).findFirst().orElseThrow();}
    private static boolean has(String id){return ArchiveRecipes.server().stream().anyMatch(r->ArchiveRecipes.key(r.id()).equals(ArchiveRecipes.key(id)));}
    private static void reload(MinecraftServer server,boolean pack){
        server.getPackRepository().reload();var ids=new ArrayList<>(server.getPackRepository().getSelectedIds());ids.remove("file/aa-ct-data");if(pack)ids.add("file/aa-ct-data");
        reload=server.reloadResources(ids);ready=server.getTickCount()+20;
    }
    private static void craft(MinecraftServer server,String id){
        var level=server.overworld();level.setChunkForced(0,0,true);var pos=new BlockPos(0,100,0);level.getChunk(pos);level.setBlockAndUpdate(pos,AA.block("gemcutters_table").defaultBlockState());
        var tile=(ArchiveBlockEntity)level.getBlockEntity(pos);ServerPlayer player=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.fromString("11330000-0000-0000-0000-000000000004"),"ArchiveCTData"));
        tile.owner=player.getUUID();player.setPos(.5,101,.5);player.getInventory().clearContent();for(int i=0;i<tile.inventory.getSlots();i++)tile.inventory.setStackInSlot(i,ItemStack.EMPTY);
        var recipe=recipe(id);for(int i=0;i<recipe.ingredients().size();i++){var input=recipe.ingredients().get(i);tile.inventory.setStackInSlot(i,input.examples().get(0).copyWithCount(input.count()));}
        var menu=new ArchiveMenu(83,player.getInventory(),tile);menu.selectRecipe(player,ArchiveRecipes.key(id));menu.clicked(ArchiveMenu.GCT_OUTPUT,0,ClickType.PICKUP,player);
        require(menu.getCarried().is(recipe.result().getItem())&&menu.getCarried().getCount()==recipe.count(),"script recipe failed native crafting");for(int i=0;i<recipe.ingredients().size();i++)require(tile.inventory.getStackInSlot(i).isEmpty(),"script ingredients not consumed");menu.setCarried(ItemStack.EMPTY);menu.removed(player);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||done||!Boolean.getBoolean("aa.ctTest"))return;var server=event.getServer();if(server.getTickCount()<Math.max(20,ready))return;
        if(reload!=null){if(!reload.isDone())return;try{reload.join();}catch(Throwable error){failed.add("native_reload: "+error);finish(server);return;}reload=null;ready=server.getTickCount()+10;return;}
        try{switch(phase){
            case 0->{
                require(net.minecraftforge.fml.ModList.get().isLoaded("crafttweaker"),"actual CraftTweaker runtime missing");original=Files.readString(SCRIPT);
                check("actual_scripts_add_replace_remove_and_craft",()->{require(ArchiveRecipes.server().size()==35&&has("ct_data_extra")&&!has("radiant_lantern")&&recipe("shaped_quartz").ingredients().get(0).count()==3,"initial script catalogue");craft(server,"ct_data_extra");});
                var pack=server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("aa-ct-data");Files.createDirectories(pack.resolve("data/ct_test/gemcutting"));
                try(var input=GemcutterCraftTweakerChecks.class.getResourceAsStream("/pack.mcmeta")){Files.write(pack.resolve("pack.mcmeta"),Objects.requireNonNull(input).readAllBytes());}
                Files.writeString(pack.resolve("data/ct_test/gemcutting/edits.json"),"{\"recipes\":[{\"op\":\"replace\",\"name\":\"shaped_quartz\",\"output\":{\"item\":\"minecraft:diamond\"},\"inputs\":[{\"item\":\"minecraft:dirt\",\"count\":1}]},{\"op\":\"add\",\"name\":\"ct_pack_only\",\"output\":{\"item\":\"minecraft:diamond\",\"count\":2},\"inputs\":[{\"item\":\"minecraft:dirt\",\"count\":2}]}]}");
                Files.writeString(SCRIPT,original+EXTRA);reload(server,true);phase=1;
            }
            case 1->{
                check("script_can_replace_recipe_added_by_new_pack",()->{require(ArchiveRecipes.server().size()==36&&recipe("ct_pack_only").result().is(Items.GOLD_INGOT)&&recipe("ct_pack_only").ingredients().get(0).count()==5,"new pack recipe was not visible to scripts");craft(server,"ct_pack_only");require(recipe("shaped_quartz").result().is(AA.item("shaped_quartz")),"pack overrode script");});
                Files.writeString(SCRIPT,"// Empty for script undo verification\n");reload(server,true);phase=2;
            }
            case 2->{
                check("empty_script_undo_reveals_pack_and_ignores_native_config",()->require(ArchiveRecipes.server().size()==36&&!has("ct_data_extra")&&has("radiant_lantern")&&recipe("shaped_quartz").result().is(Items.DIAMOND),"undo or config precedence"));
                Files.writeString(SCRIPT,original+EXTRA);reload(server,true);phase=3;
            }
            case 3->{
                check("scripts_reapply_after_undo_without_duplicates",()->require(ArchiveRecipes.server().size()==36&&has("ct_data_extra")&&recipe("ct_pack_only").result().is(Items.GOLD_INGOT),"script restore failed"));reload(server,true);phase=4;
            }
            case 4->{
                check("repeated_actual_script_reload_keeps_one_batch",()->require(ArchiveRecipes.server().size()==36&&recipe("ct_data_extra").count()==2&&recipe("ct_pack_only").count()==3,"duplicate or stale script batch"));
                Files.writeString(SCRIPT,original);reload(server,false);phase=5;
            }
            case 5->{
                check("removing_pack_and_its_script_edits_discards_pack_recipe",()->require(ArchiveRecipes.server().size()==35&&!has("ct_pack_only")&&has("ct_data_extra")&&recipe("shaped_quartz").ingredients().get(0).count()==3,"pack recipe survived removal"));
                Files.writeString(SCRIPT,"// Empty for final cleanup\n");reload(server,false);phase=6;
            }
            case 6->{
                check("final_script_undo_restores_all_35_defaults",()->require(ArchiveRecipes.server().size()==35&&!has("ct_data_extra")&&has("radiant_lantern")&&recipe("shaped_quartz").ingredients().get(0).count()==2,"defaults not restored"));finish(server);
            }
        }}catch(Throwable error){failed.add("phase_"+phase+": "+error);error.printStackTrace();finish(server);}
    }
    private static void finish(MinecraftServer server){try{Files.writeString(Path.of("ct-data-results.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("passed",passed,"failed",failed)));}catch(Exception error){throw new RuntimeException(error);}done=true;System.out.println("AA_CT_RESULT passed="+passed.size()+" failed="+failed.size());server.halt(false);}
}
