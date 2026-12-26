package com.aranaira.arcanearchives.testing.data;

import static com.aranaira.arcanearchives.testing.data.GemcutterDataChecks.*;

import com.aranaira.arcanearchives.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/** A saved stack of a missing item must not take anything else with it, and must return with its mod. */
final class UnreadStackChecks {
    private static final BlockPos POSITION=new BlockPos(0,100,12);

    static CompoundTag swap(CompoundTag tag,String from,String to){
        String text=tag.toString();require(text.contains(from),from+" is not in "+text);
        try{return TagParser.parseTag(text.replace(from,to));}catch(Exception error){throw new AssertionError(error);}
    }
    private static void swap(ItemStack stack,String from,String to){StackData.data(stack,swap(StackData.data(stack),from,to));}
    private static boolean names(ItemStack stack,String id){return StackData.data(stack).toString().contains(id);}
    private static ArchiveBlockEntity place(ServerLevel level,ServerPlayer player,String name,ItemStack carried){
        level.removeBlock(POSITION,false);
        var state=AA.block(name).defaultBlockState();level.setBlockAndUpdate(POSITION,state);
        state.getBlock().setPlacedBy(level,POSITION,state,player,carried);
        var tile=(ArchiveBlockEntity)level.getBlockEntity(POSITION);
        require(tile!=null&&player.getUUID().equals(tile.owner),name+" lost its owner");return tile;
    }
    private static ItemStack drop(ServerLevel level,ArchiveBlockEntity tile){
        var drops=Block.getDrops(tile.getBlockState(),level,POSITION,tile);require(drops.size()==1,"drops "+drops);return drops.get(0);
    }

    static void run(MinecraftServer server,ServerPlayer player){
        var level=server.overworld();
        try{
            check("chest_keeps_everything_beside_an_unreadable_stack",()->{
                var chest=place(level,player,"radiant_chest",AA.stack("radiant_chest"));
                chest.inventory.setStackInSlot(0,new ItemStack(Items.STONE,100));
                chest.inventory.setStackInSlot(1,new ItemStack(Items.DIRT,5));
                chest.inventory.load(swap(chest.inventory.save(),"minecraft:stone","removedmod:stone"));
                require(chest.inventory.getStackInSlot(0).isEmpty()&&chest.inventory.getStackInSlot(1).is(Items.DIRT)&&chest.inventory.getStackInSlot(1).getCount()==5,"the readable stack was lost");
                chest.inventory.setStackInSlot(0,new ItemStack(Items.GOLD_INGOT,3));
                var carried=drop(level,chest);
                require(names(carried,"removedmod:stone")&&!names(carried,"minecraft:dirt"),"a broken chest dropped "+StackData.data(carried));
                chest.inventory.load(swap(chest.inventory.save(),"removedmod:stone","minecraft:stone"));
                require(chest.inventory.getStackInSlot(0).is(Items.GOLD_INGOT)&&chest.inventory.getStackInSlot(2).is(Items.STONE)&&chest.inventory.getStackInSlot(2).getCount()==100,"the kept stack did not return to a free slot");
                require(chest.inventory.unread.isEmpty(),"the returned stack is still kept");
                var again=place(level,player,"radiant_chest",carried);
                require(again.inventory.save().toString().contains("removedmod:stone"),"a placed chest forgot the kept stack");
            });
            check("trove_survives_unreadable_contents_and_charm",()->{
                var trove=place(level,player,"radiant_trove",AA.stack("radiant_trove"));
                trove.optionalModules[0]=AA.stack("devouring_charm");trove.optionalModules[1]=AA.stack("radiant_key");trove.voiding=true;trove.locked=true;
                require(trove.inventory.insertItem(0,new ItemStack(Items.STONE,64),false).isEmpty(),"trove refused stone");
                var carried=drop(level,trove);
                swap(carried,"minecraft:stone","removedmod:stone");swap(carried,"arcanearchives:devouring_charm","arcanearchives:removed_charm");
                trove=place(level,player,"radiant_trove",carried);
                require(trove.inventory.getStackInSlot(0).isEmpty()&&trove.optionalModules[0].isEmpty(),"unreadable stacks loaded");
                require(trove.optionalModules[1].is(AA.item("radiant_key"))&&trove.locked,"the readable module was lost");
                require(!trove.voiding,"overflow is still deleted without a charm");
                carried=drop(level,trove);
                swap(carried,"removedmod:stone","minecraft:stone");swap(carried,"arcanearchives:removed_charm","arcanearchives:devouring_charm");
                trove=place(level,player,"radiant_trove",carried);
                require(trove.inventory.getStackInSlot(0).is(Items.STONE)&&trove.inventory.getStackInSlot(0).getCount()==64&&trove.reference.is(Items.STONE),"contents did not return");
                require(trove.voiding&&trove.optionalModules[0].is(AA.item("devouring_charm")),"the charm did not return");
            });
            check("tank_keeps_an_unreadable_fluid",()->{
                var tank=place(level,player,"radiant_tank",AA.stack("radiant_tank"));
                require(tank.tank.fill(new FluidStack(Fluids.WATER,3000),FluidAction.EXECUTE)==3000,"tank refused water");
                tank.optionalModules[0]=AA.stack("radiant_key");tank.locked=true;
                var carried=drop(level,tank);swap(carried,"minecraft:water","removedmod:water");
                tank=place(level,player,"radiant_tank",carried);
                require(tank.tank.getFluidAmount()==0&&tank.locked,"the rest of the tank was lost");
                carried=drop(level,tank);swap(carried,"removedmod:water","minecraft:water");
                tank=place(level,player,"radiant_tank",carried);
                require(tank.tank.getFluidAmount()==3000,"the fluid did not return");
            });
        }finally{level.removeBlock(POSITION,false);}
        check("charm_filter_skips_an_unreadable_item",()->{
            var charm=AA.stack("devouring_charm");var tag=new CompoundTag();var list=new ListTag();
            for(var item:java.util.List.of(Items.STONE,Items.DIRT))list.add(StackData.save(new ItemStack(item),level));
            tag.put("CharmFilters",list);StackData.data(charm,tag);
            require(DevouringCharmMenu.matches(charm,new ItemStack(Items.STONE),player),"filter does not match");
            swap(charm,"minecraft:stone","removedmod:stone");
            require(!DevouringCharmMenu.matches(charm,new ItemStack(Items.STONE),player)&&DevouringCharmMenu.matches(charm,new ItemStack(Items.DIRT),player),"wrong filter match");
            new DevouringCharmMenu(85,player.getInventory(),charm).removed(player);
            require(names(charm,"removedmod:stone")&&names(charm,"minecraft:dirt"),"closing the window dropped a filter");
        });
        check("socket_keeps_an_unreadable_gem",()->{
            var socket=AA.stack("gemsocket");var tag=new CompoundTag();tag.put("SocketGem",StackData.save(AA.stack("agegleam"),level));StackData.data(socket,tag);
            require(SocketMenu.readGem(socket,player).is(AA.item("agegleam")),"gem did not load");
            swap(socket,"arcanearchives:agegleam","arcanearchives:removed_gem");
            require(SocketMenu.readGem(socket,player).isEmpty(),"an unknown gem loaded");
            var menu=new SocketMenu(86,player.getInventory(),socket);
            require(!menu.getSlot(0).mayPlace(AA.stack("rivertear")),"another gem would replace the kept one");
            menu.removed(player);require(names(socket,"arcanearchives:removed_gem"),"closing the window dropped the gem");
        });
        check("bookmark_with_an_unreadable_item_shows_nothing",()->{
            var tag=new CompoundTag();tag.putString("Recipe","minecraft:crafting_table");var list=new ListTag();
            for(int i=0;i<9;i++)list.add(StackData.save(i==0||i==1||i==3||i==4?new ItemStack(Items.OAK_PLANKS):ItemStack.EMPTY,level));
            tag.put("Grid",list);
            require(CraftingBookmarks.display(player,tag).is(Items.CRAFTING_TABLE),"the bookmark does not work");
            require(CraftingBookmarks.display(player,swap(tag,"minecraft:oak_planks","removedmod:planks")).isEmpty(),"an unreadable bookmark shows a result");
        });
    }
}
