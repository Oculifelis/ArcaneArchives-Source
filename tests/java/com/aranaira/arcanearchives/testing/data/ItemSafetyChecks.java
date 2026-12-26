package com.aranaira.arcanearchives.testing.data;

import static com.aranaira.arcanearchives.testing.data.GemcutterDataChecks.*;

import com.aranaira.arcanearchives.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;

/** A gem belongs to its socket only while it sits in it, and looking at an item must not change it. */
final class ItemSafetyChecks {
    private static ItemStack socket(MinecraftServer server,String gem){
        var socket=AA.stack("gemsocket");var tag=new CompoundTag();tag.put("SocketGem",StackData.save(AA.stack(gem),server.overworld()));
        StackData.data(socket,tag);return socket;
    }
    static void run(MinecraftServer server,ServerPlayer player){
        check("socketed_gem_saves_its_charge",()->{
            var socket=socket(server,"agegleam");var worn=SocketMenu.readGem(socket,player);int full=GemItem.maximum(worn);
            GemItem.consume(worn,2);
            require(GemItem.charge(SocketMenu.readGem(socket,player))==full-2,"a worn gem did not save its charge");
            var menu=new SocketMenu(87,player.getInventory(),socket);
            GemItem.consume(menu.getSlot(0).getItem(),1);
            require(GemItem.charge(SocketMenu.readGem(socket,player))==full-3,"a gem in the open window did not save its charge");
            menu.removed(player);
        });
        check("gem_swapped_out_by_number_key_leaves_its_socket",()->{
            player.getInventory().clearContent();
            var socket=socket(server,"agegleam");player.getInventory().setItem(0,socket);
            var menu=new SocketMenu(88,player.getInventory(),socket);
            menu.clicked(0,3,ClickType.SWAP,player);
            var taken=player.getInventory().getItem(3);
            require(taken.is(AA.item("agegleam"))&&menu.getSlot(0).getItem().isEmpty(),"the number key did not take the gem");
            menu.removed(player);
            GemItem.consume(taken,1);
            require(SocketMenu.readGem(socket,player).isEmpty(),"the used gem came back in the empty socket");
            menu=new SocketMenu(89,player.getInventory(),socket);menu.getSlot(0).set(AA.stack("rivertear"));menu.removed(player);
            GemItem.consume(taken,1);
            require(SocketMenu.readGem(socket,player).is(AA.item("rivertear")),"the used gem replaced the next one");
            player.getInventory().clearContent();
        });
        check("reading_a_plain_item_leaves_it_plain",()->{
            var read=new ItemStack(Items.STONE);StackData.data(read).putInt("probe",1);
            require(ItemStack.isSameItemSameTags(read,new ItemStack(Items.STONE)),"a read item no longer stacks with a plain one");
        });
    }
}
