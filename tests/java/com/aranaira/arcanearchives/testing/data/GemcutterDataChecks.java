package com.aranaira.arcanearchives.testing.data;

import com.aranaira.arcanearchives.*;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Native resource reload checks, included only by the dataTest build property. */
@Mod.EventBusSubscriber(modid=AA.ID)
public final class GemcutterDataChecks {
    private static final List<String> passed=new ArrayList<>(),failed=new ArrayList<>();
    private static final BlockPos POSITION=new BlockPos(0,100,0);
    private static int phase,ready,clientDeadline;
    private static CompletableFuture<Void> reload;
    private static ArchiveMenu oldMenu;
    private static ServerPlayer player;
    private static ArchiveBlockEntity tile;
    private static Path packs,config;
    private static final Object SCRIPT=new Object();
    public static volatile boolean done;
    public static volatile String clientOutput="";
    public static volatile int clientCount;
    public static volatile int clientCharge;
    public static volatile String jeiOutput="";
    public static volatile int jeiCount=-1;
    static void check(String name,Runnable test){
        try{test.run();passed.add(name);System.out.println("AA_DATA PASS "+name);}
        catch(Throwable error){failed.add(name+": "+error);error.printStackTrace();}
    }
    static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static GemcutterRecipes.Recipe recipe(String id){return ArchiveRecipes.server().stream().filter(r->ArchiveRecipes.key(r.id()).equals(ArchiveRecipes.key(id))).findFirst().orElseThrow();}
    private static void write(Path path,String text)throws Exception{Files.createDirectories(path.getParent());Files.writeString(path,text);}
    private static String edits(String output,int count){return "{\"recipes\":[{\"op\":\"replace\",\"name\":\"shaped_quartz\",\"output\":{\"item\":\""+output+"\",\"count\":"+count+"},\"inputs\":[{\"item\":\"minecraft:dirt\",\"count\":4}]},{\"op\":\"remove\",\"name\":\"radiant_lantern\"},{\"op\":\"add\",\"name\":\"data_extra\",\"output\":{\"item\":\"minecraft:amethyst_shard\",\"count\":2},\"inputs\":[{\"tag\":\"minecraft:logs\",\"count\":2}]}]}";}
    private static Path table(String pack){return packs.resolve(pack).resolve("data/data_test/gemcutting/edits.json");}
    private static void reload(MinecraftServer server,boolean enabled){
        server.getPackRepository().reload();
        var ids=new ArrayList<>(server.getPackRepository().getSelectedIds());
        ids.remove("file/aa-data-low");ids.remove("file/aa-data-high");
        if(enabled){ids.add("file/aa-data-low");ids.add("file/aa-data-high");}
        reload=server.reloadResources(ids);ready=server.getTickCount()+20;
    }
    private static void storageChecks(MinecraftServer server) {
        var level = server.overworld();
        var data = NetworkData.get(level);
        var owner = player.getUUID();
        var chestPos = POSITION.south(3);
        var chestState = AA.block("radiant_chest").defaultBlockState();
        level.setBlockAndUpdate(chestPos, chestState);
        var chest = (ArchiveBlockEntity) level.getBlockEntity(chestPos);
        chest.owner = owner;
        data.register(chest);
        data.unregister(tile);
        player.getInventory().clearContent();
        int multiplier = ArchiveConfig.CHEST_MULTIPLIER.get();
        try {
            ArchiveConfig.CHEST_MULTIPLIER.set(4);
            for (int i = 0; i < 54; i++) chest.inventory.setStackInSlot(i, new ItemStack(Items.STONE, 256));
            var menu = new ArchiveMenu(83, player.getInventory(), chest);
            check("chest_partial_and_rejected_deposits", () -> {
                chest.inventory.setStackInSlot(0, new ItemStack(Items.STONE, 255));
                player.getInventory().setItem(9, new ItemStack(Items.STONE, 4));
                require(!menu.quickMoveStack(player, 54).isEmpty(), "partial deposit reported no progress");
                require(menu.quickMoveStack(player, 54).isEmpty(), "full chest reported progress");
                require(player.getInventory().getItem(9).getCount() == 3 && chest.inventory.getStackInSlot(0).getCount() == 256, "chest transfer totals");
            });
            var signPos = POSITION.east(4);
            level.setBlockAndUpdate(signPos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(signPos, net.minecraft.world.level.block.Blocks.OAK_SIGN.defaultBlockState());
            var crystals = new ArrayList<ArchiveBlockEntity>();
            var crystalOwner = UUID.randomUUID();
            for (var face : List.of(Direction.WEST, Direction.EAST, Direction.NORTH)) {
                var pos = signPos.relative(face);
                level.setBlockAndUpdate(pos, AA.block("monitoring_crystal").defaultBlockState().setValue(ArchiveBlock.FACING, face));
                var crystal = (ArchiveBlockEntity) level.getBlockEntity(pos);
                crystal.owner = crystalOwner;
                data.register(crystal);
                crystals.add(crystal);
            }
            check("two_valid_faces_after_rejected_face_yield_one_handler", () ->
                    require(data.inventories(server, crystalOwner, (BlockPos) null).size() == 1, "sided discovery or deduplication"));
            var crystal = crystals.get(0);
            crystal.owner = owner;
            data.register(crystal);
            var manifest = new ManifestMenu(84, player.getInventory(), crystal);
            check("crystal_range_and_membership", () -> {
                require(manifest.stillValid(player), "nearby crystal denied");
                player.setPos(32.5, 101, .5);
                require(!manifest.stillValid(player), "out-of-range crystal accepted");
                player.setPos(.5, 101, .5);
                crystal.owner = crystalOwner;
                require(!manifest.stillValid(player), "foreign crystal accepted");
                crystal.owner = owner;
            });
            check("manifest_partial_and_rejected_deposits", () -> {
                chest.inventory.setStackInSlot(0, new ItemStack(Items.STONE, 255));
                player.getInventory().setItem(9, new ItemStack(Items.STONE, 4));
                manifest.mode = 1;
                require(!manifest.quickMoveStack(player, ManifestMenu.DISPLAY_SLOTS).isEmpty(), "partial deposit reported no progress");
                require(manifest.quickMoveStack(player, ManifestMenu.DISPLAY_SLOTS).isEmpty(), "full network reported progress");
                require(player.getInventory().getItem(9).getCount() == 3 && chest.inventory.getStackInSlot(0).getCount() == 256, "manifest transfer totals");
            });
            check("saved_over_capacity_chest_signal", () -> {
                var saved = chest.inventory.save();
                ArchiveConfig.CHEST_MULTIPLIER.set(1);
                chest.inventory.load(saved);
                require(chest.inventory.getStackInSlot(0).getCount() == 256, "saved items lost");
                require(chestState.getAnalogOutputSignal(level, chestPos) == 15, "signal exceeds 15");
            });
            for (var c : crystals) level.removeBlock(c.getBlockPos(), false);
            level.removeBlock(signPos, false);
        } finally {
            ArchiveConfig.CHEST_MULTIPLIER.set(multiplier);
            for (int i = 0; i < 54; i++) chest.inventory.setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(chestPos, false);
            data.register(tile);
            player.setPos(.5, 101, .5);
        }
    }
    private static void harvestChecks(MinecraftServer server) {
        var level = server.overworld();
        var pos = POSITION.south(5);
        var cluster = AA.block("raw_quartz_cluster").defaultBlockState();
        check("pickaxe_harvests_quartz_cluster", () -> {
            level.setBlockAndUpdate(pos, cluster);
            try {
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                for (var tool : List.of(Items.WOODEN_PICKAXE, Items.IRON_PICKAXE)) {
                    player.setItemInHand(hand, new ItemStack(tool));
                    require(player.hasCorrectToolForDrops(cluster), tool + " is not a correct tool");
                    var drops = net.minecraft.world.level.block.Block.getDrops(cluster, level, pos, null, player, player.getItemInHand(hand));
                    require(drops.size() == 1 && drops.get(0).is(AA.item("raw_quartz")), "cluster dropped " + drops);
                }
                player.setItemInHand(hand, new ItemStack(Items.STICK));
                require(!player.hasCorrectToolForDrops(cluster), "a stick harvests the cluster");
                player.setItemInHand(hand, ItemStack.EMPTY);
            } finally { level.removeBlock(pos, false); }
        });
        check("every_block_has_a_mining_tool", () -> {
            for (var entry : AA.BLOCK_MAP.entrySet()) if (!entry.getKey().equals("fake_air"))
                require(entry.getValue().get().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), entry.getKey() + " has no pickaxe tag");
        });
    }
    private static ItemStack drained(String name, int recharge) {
        var gem = new ItemStack(AA.item(name));
        GemItem.consume(gem, 5);
        var tag = StackData.data(gem);
        tag.putInt("recharge", recharge);
        StackData.data(gem, tag);
        return gem;
    }
    private static void gemChecks() {
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        check("agegleam_countdown_restores_a_charge", () -> {
            var gem = drained("agegleam", 5);
            int full = GemItem.maximum(gem);
            player.setItemInHand(hand, gem);
            for (int i = 0; i < 4; i++) GemRules.tick(player);
            require(GemItem.charge(gem) == full - 5, "charged early: " + GemItem.charge(gem));
            require(!StackData.data(gem).contains("recharge"), "the countdown is still written to the gem");
            GemRules.tick(player);
            require(GemItem.charge(gem) == full - 4, "the countdown never ran out: " + GemItem.charge(gem));
            player.setItemInHand(hand, ItemStack.EMPTY);
        });
        check("agegleam_countdown_is_saved_at_logout", () -> {
            GemTimers.logout(player);
            player.getInventory().clearContent();
            var held = drained("agegleam", 50);
            player.setItemInHand(hand, held);
            GemRules.tick(player);
            GemTimers.logout(player);
            require(StackData.data(held).getInt("recharge") == 49, "held gem saved " + StackData.data(held));
            GemRules.tick(player);
            player.setItemInHand(hand, ItemStack.EMPTY);
            player.getInventory().setItem(20, held);
            GemTimers.logout(player);
            require(StackData.data(held).getInt("recharge") == 48, "stored gem saved " + StackData.data(held));
            player.getInventory().clearContent();
        });
        check("held_gem_countdowns_leave_the_item_alone", () -> {
            for (var name : List.of("salvegleam", "agegleam")) {
                var gem = new ItemStack(AA.item(name));
                GemItem.consume(gem, 5);
                GemItem.toggle(gem, true);
                player.setItemInHand(hand, gem);
                player.setHealth(1);
                GemRules.tick(player);
                int charge = GemItem.charge(gem);
                var before = gem.copy();
                for (int i = 0; i < 10; i++) GemRules.tick(player);
                require(charge == (name.equals("salvegleam") ? 24 : 25), name + " charge " + charge);
                require(ItemStack.isSameItemSameTags(before, gem), name + " changed between charges");
                for (int i = 0; i < 10; i++) GemRules.tick(player);
                require(GemItem.charge(gem) == (name.equals("salvegleam") ? 23 : 25), name + " lost its countdown");
            }
            player.setHealth(player.getMaxHealth());
            player.setItemInHand(hand, ItemStack.EMPTY);
        });
    }
    private static void depositChecks(MinecraftServer server) {
        var level = server.overworld();
        var data = NetworkData.get(level);
        var owner = UUID.randomUUID();
        var stations = new ArrayList<ArchiveBlockEntity>();
        for (var name : List.of("radiant_crafting_table", "gemcutters_table")) {
            var pos = POSITION.south(6 + stations.size());
            level.setBlockAndUpdate(pos, AA.block(name).defaultBlockState());
            var station = (ArchiveBlockEntity) level.getBlockEntity(pos);
            station.owner = owner;
            data.register(station);
            stations.add(station);
        }
        check("network_deposits_leave_crafting_grids_alone", () -> {
            var grid = stations.get(0).inventory;
            var gemcutter = stations.get(1).inventory;
            require(data.insert(server, owner, new ItemStack(Items.DIRT, 8), null).getCount() == 8, "a station accepted a new item");
            grid.setStackInSlot(0, new ItemStack(Items.DIRT, 1));
            gemcutter.setStackInSlot(3, new ItemStack(Items.DIRT, 1));
            require(data.insert(server, owner, new ItemStack(Items.DIRT, 8), null).isEmpty(), "matching Gemcutter stack was not filled");
            require(grid.getStackInSlot(0).getCount() == 1 && gemcutter.getStackInSlot(3).getCount() == 9, "deposit went to the wrong station");
            require(data.extract(server, owner, new ItemStack(Items.DIRT), 64).getCount() == 9 && grid.getStackInSlot(0).getCount() == 1, "retrieval emptied the crafting grid");
            grid.setStackInSlot(0, ItemStack.EMPTY);
        });
        for (var station : stations) level.removeBlock(station.getBlockPos(), false);
    }
    private static void tableFixtures() throws Exception {
        var folder = packs.resolve("aa-data-high/data/data_test");
        write(folder.resolve("gem_charge/edits.json"), "{\"gems\":{\"slaughtergleam\":{\"charge\":40,\"recharge\":{\"item\":\"minecraft:dirt\",\"count\":2,\"charge_per_item\":7}},\"murdergleam\":{\"charge\":-5},\"no_such_gem\":{\"charge\":5}}}");
        write(folder.resolve("orderstone/edits.json"), "{\"changes\":[{\"from\":\"missing:block\",\"to\":\"minecraft:dirt\"},{\"from\":\"minecraft:gravel\",\"disabled\":true},{\"from\":\"minecraft:dirt\",\"to\":\"minecraft:clay\",\"cost\":2}]}");
        write(folder.resolve("munchstone/edits.json"), "{\"foods\":[{\"block\":\"minecraft:melon\",\"food\":3},{\"block\":\"minecraft:pumpkin\",\"food\":\"lots\"}]}");
        write(folder.resolve("munchstone/broken.json"), "not json");
    }
    private static void tableChecks(String name, boolean edited) {
        check(name, () -> {
            var gravel = net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState();
            var dirt = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
            var melon = net.minecraft.world.level.block.Blocks.MELON.defaultBlockState();
            var pumpkin = net.minecraft.world.level.block.Blocks.PUMPKIN.defaultBlockState();
            var gem = new ItemStack(AA.item("slaughtergleam"));
            require(GemItem.maximum(gem) == (edited ? 40 : 30), "gem charge " + GemItem.maximum(gem));
            require(GemItem.maximum(new ItemStack(AA.item("murdergleam"))) == 30, "a bad charge was applied");
            player.getInventory().clearContent();
            player.getInventory().setItem(9, new ItemStack(edited ? Items.DIRT : Items.GOLD_NUGGET, 10));
            GemItem.consume(gem, 1000);
            require(GemItem.recharge(player, gem) && GemItem.charge(gem) == (edited ? 14 : 30), "recharge gave " + GemItem.charge(gem));
            require(player.getInventory().getItem(9).getCount() == (edited ? 8 : 5), "recharge cost");
            require((ArchiveData.change(gravel) == null) == edited, "disabled Orderstone change");
            var change = ArchiveData.change(dirt);
            require(change.cost() == (edited ? 2 : 1) && ArchiveData.apply(change, dirt).is(edited ? net.minecraft.world.level.block.Blocks.CLAY : net.minecraft.world.level.block.Blocks.MYCELIUM), "Orderstone change");
            var furnace = net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.WEST);
            var lit = ArchiveData.apply(ArchiveData.change(furnace), furnace);
            require(lit.getValue(net.minecraft.world.level.block.FurnaceBlock.LIT) && lit.getValue(net.minecraft.world.level.block.FurnaceBlock.FACING) == Direction.WEST && ArchiveData.apply(ArchiveData.change(lit), lit) == lit, "furnace lighting");
            require(MunchstoneFood.value(melon) == (edited ? 3 : 15) && MunchstoneFood.value(pumpkin) == 15, "Munchstone foods");
            player.getInventory().clearContent();
            if (!Boolean.getBoolean("aa.dataClient")) ModuleChecks.charges(edited ? 40 : 30);
        });
    }
    private static void craft(GemcutterRecipes.Recipe recipe){
        player.setPos(.5,101,.5);
        player.getInventory().clearContent();
        for(int i=0;i<tile.inventory.getSlots();i++)tile.inventory.setStackInSlot(i,ItemStack.EMPTY);
        for(int i=0;i<recipe.ingredients().size();i++){
            var requirement=recipe.ingredients().get(i);var examples=requirement.examples();require(!examples.isEmpty(),"missing ingredient examples");
            tile.inventory.setStackInSlot(i,examples.get(0).copyWithCount(requirement.count()));
        }
        var menu=new ArchiveMenu(82,player.getInventory(),tile);menu.selectRecipe(player,ArchiveRecipes.key(recipe.id()));
        menu.clicked(ArchiveMenu.GCT_OUTPUT,0,ClickType.PICKUP,player);
        require(menu.getCarried().is(recipe.result().getItem())&&menu.getCarried().getCount()==recipe.count(),"wrong output or quantity for "+recipe.id()+": expected="+recipe.result()+", got="+menu.getCarried()+", valid="+menu.stillValid(player)+", selected="+menu.displayedRecipe(ArchiveMenu.GCT_OUTPUT).id()+", pos="+player.position()+", alive="+player.isAlive());
        for(int i=0;i<recipe.ingredients().size();i++)require(tile.inventory.getStackInSlot(i).isEmpty(),"ingredients were not consumed for "+recipe.id());
        menu.setCarried(ItemStack.EMPTY);menu.removed(player);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||done||Boolean.getBoolean("aa.ctTest"))return;
        var server=event.getServer();
        if(server.getTickCount()<ready)return;
        if(reload!=null){if(!reload.isDone())return;try{reload.join();}catch(Throwable error){failed.add("native_reload: "+error);finish(server);return;}reload=null;ready=server.getTickCount()+10;clientDeadline=server.getTickCount()+200;return;}
        try{
            switch(phase){
                case 0->{
                    if(server.getTickCount()<20)return;
                    boolean client=Boolean.getBoolean("aa.dataClient");
                    if(client&&(server.getPlayerList().getPlayers().isEmpty()||jeiCount<0))return;
                    player=client?server.getPlayerList().getPlayers().get(0):net.minecraftforge.common.util.FakePlayerFactory.get(server.overworld(),new com.mojang.authlib.GameProfile(UUID.fromString("11330000-0000-0000-0000-000000000003"),"ArchiveData"));
                    var level=server.overworld();level.setChunkForced(0,0,true);level.getChunk(POSITION);level.setBlockAndUpdate(POSITION,AA.block("gemcutters_table").defaultBlockState());
                    tile=(ArchiveBlockEntity)level.getBlockEntity(POSITION);tile.owner=player.getUUID();player.setPos(.5,101,.5);player.setNoGravity(true);
                    if(client)server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"tp @a 0.5 101 0.5");
                    if (Boolean.getBoolean("aa.groupsOff")) {
                        ModuleChecks.groupsOff(server);
                        check("core_recipe_crafts_with_every_group_off", () -> craft(recipe("shaped_quartz")));
                        finish(server);
                        return;
                    }
                    if (!client) { harvestChecks(server); gemChecks(); depositChecks(server); storageChecks(server); UnreadStackChecks.run(server, player); ItemSafetyChecks.run(server, player); AmphoraChecks.run(server, player); ModuleChecks.config(); }
                    check("all_35_defaults_craft_in_native_menu",()->{require(ArchiveRecipes.server().size()==35,"default count");for(var r:ArchiveRecipes.server())craft(r);require(recipe("letter_invitation").creator(),"creator default lost");});
                    packs=server.getWorldPath(LevelResource.DATAPACK_DIR);config=net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve(ArchiveRecipeConfig.FILE);
                    require(!Files.exists(config),"fixture would overwrite an existing config");
                    String metadata;
                    try(var stream=GemcutterDataChecks.class.getResourceAsStream("/pack.mcmeta")){metadata=new String(Objects.requireNonNull(stream).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}
                    for(var pack:List.of("aa-data-low","aa-data-high"))write(packs.resolve(pack).resolve("pack.mcmeta"),metadata);
                    write(table("aa-data-low"),edits("minecraft:emerald",2));write(table("aa-data-high"),edits("minecraft:diamond",3));
                    tableChecks("built_in_gem_tables", false);tableFixtures();
                    if(client){tile.openControls(player);oldMenu=(ArchiveMenu)player.containerMenu;}
                    reload(server,true);phase=1;
                }
                case 1->{
                    if(Boolean.getBoolean("aa.dataClient")&&server.getTickCount()<clientDeadline&&(player.containerMenu==oldMenu||clientCharge!=40||!clientOutput.equals("minecraft:diamond")||clientCount!=35||!jeiOutput.equals("minecraft:diamond")||jeiCount!=35))return;
                    check("winning_pack_add_replace_remove_and_tags",()->{
                        require(ArchiveRecipes.server().size()==35&&recipe("shaped_quartz").result().is(Items.DIAMOND)&&recipe("shaped_quartz").count()==3&&recipe("shaped_quartz").ingredients().get(0).count()==4,"pack priority or replacement");
                        require(ArchiveRecipes.server().stream().noneMatch(r->ArchiveRecipes.key(r.id()).equals("arcanearchives:radiant_lantern")),"removal failed");
                        require(recipe("data_extra").ingredients().get(0).test(new ItemStack(Items.OAK_LOG)),"tag matching lost");craft(recipe("shaped_quartz"));
                    });
                    if(Boolean.getBoolean("aa.dataClient"))check("reload_closes_real_menu_and_synchronizes_client",()->require(player.containerMenu!=oldMenu&&clientOutput.equals("minecraft:diamond")&&clientCount==35&&jeiOutput.equals("minecraft:diamond")&&jeiCount==35,"menuClosed="+(player.containerMenu!=oldMenu)+", client="+clientOutput+"/"+clientCount+", JEI="+jeiOutput+"/"+jeiCount));
                    tableChecks("pack_gem_tables_apply_and_bad_entries_are_skipped", true);
                    if(Boolean.getBoolean("aa.dataClient"))check("client_receives_gem_charges",()->require(clientCharge==40,"client charge "+clientCharge));
                    write(table("aa-data-high"),edits("minecraft:gold_ingot",1));reload(server,true);phase=2;
                }
                case 2->{
                    check("repeated_reload_replaces_without_duplicates",()->require(ArchiveRecipes.server().size()==35&&recipe("shaped_quartz").result().is(Items.GOLD_INGOT),"stale or duplicate catalogue"));
                    write(table("aa-data-high"),"{\"recipes\":[{\"op\":\"remove\",\"name\":\"shaped_quartz\"},{\"op\":\"add\",\"name\":\"bad\",\"output\":{\"item\":\"missing:item\"},\"inputs\":[]}]}" );
                    reload(server,true);phase=3;
                }
                case 3->{
                    check("invalid_pack_rolls_back_entire_catalogue",()->require(ArchiveRecipes.server().size()==35&&recipe("shaped_quartz").result().is(Items.GOLD_INGOT),"partial invalid data committed"));
                    write(table("aa-data-high"),edits("minecraft:diamond",3));
                    write(config,"{\"recipes\":[{\"op\":\"replace\",\"name\":\"shaped_quartz\",\"output\":{\"item\":\"minecraft:emerald\",\"count\":2},\"inputs\":[{\"item\":\"minecraft:dirt\",\"count\":3}]}]}");
                    reload(server,true);phase=4;
                }
                case 4->{
                    check("native_config_has_precedence_over_pack",()->require(recipe("shaped_quartz").result().is(Items.EMERALD),"config precedence"));
                    ArchiveRecipes.queueScript(SCRIPT,()->ArchiveRecipes.add(new GemcutterRecipes.Recipe("shaped_quartz","minecraft:iron_ingot",4,false,List.of(new GemcutterRecipes.Requirement("minecraft:dirt",false,2)),new ItemStack(Items.IRON_INGOT,4)),true));
                    phase=5;ready=server.getTickCount()+20;
                }
                case 5->{
                    check("script_layer_has_final_precedence",()->{require(recipe("shaped_quartz").result().is(Items.IRON_INGOT),"script precedence");craft(recipe("shaped_quartz"));});
                    reload(server,true);phase=6;
                }
                case 6->{
                    check("pack_reload_keeps_current_script_layer",()->require(recipe("shaped_quartz").result().is(Items.IRON_INGOT),"script layer discarded"));
                    ArchiveRecipes.undoScript(SCRIPT);phase=7;ready=server.getTickCount()+20;
                }
                case 7->{
                    check("script_undo_reveals_native_config",()->require(recipe("shaped_quartz").result().is(Items.EMERALD),"undo did not restore lower layers"));
                    Files.delete(config);reload(server,false);phase=8;
                }
                case 8->{
                    if(Boolean.getBoolean("aa.dataClient")&&server.getTickCount()<clientDeadline&&(clientCharge!=30||!clientOutput.equals("arcanearchives:shaped_quartz")||clientCount!=35||!jeiOutput.equals("arcanearchives:shaped_quartz")||jeiCount!=35))return;
                    check("removing_fixture_packs_restores_defaults",()->require(ArchiveRecipes.server().size()==35&&recipe("shaped_quartz").result().is(AA.item("shaped_quartz"))&&recipe("shaped_quartz").ingredients().get(0).count()==2,"pack removal retained edits"));
                    tableChecks("removing_packs_restores_gem_tables", false);
                    if(Boolean.getBoolean("aa.dataClient"))check("client_receives_restored_gem_charges",()->require(clientCharge==30,"client charge "+clientCharge));
                    if(Boolean.getBoolean("aa.dataClient"))check("client_receives_restored_defaults",()->require(clientOutput.equals("arcanearchives:shaped_quartz")&&clientCount==35&&jeiOutput.equals("arcanearchives:shaped_quartz")&&jeiCount==35,"client did not revert"));
                    finish(server);
                }
            }
        }catch(Throwable error){failed.add("phase_"+phase+": "+error);error.printStackTrace();finish(server);}
    }
    private static void finish(MinecraftServer server){
        try{Files.writeString(Path.of("gemcutting-data-results.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("passed",passed,"failed",failed,"client",Boolean.getBoolean("aa.dataClient"))));}
        catch(Exception error){throw new RuntimeException(error);}
        System.out.println("AA_DATA_RESULT passed="+passed.size()+" failed="+failed.size());done=true;
        if(server.isDedicatedServer())server.halt(false);
    }
}
