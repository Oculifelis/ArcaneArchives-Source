package com.aranaira.arcanearchives;
import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Countdowns of held and worn gems, kept on the server so the item changes only when its charge does. */
public final class GemTimers {
    private static final Map<UUID,Map<String,Integer>> RUNNING=new HashMap<>();
    /** Ticks left on one countdown. Older versions saved it on the gem, and a saved value is taken over once. */
    static int left(Player player,String gem,ItemStack stack,String saved,int fresh){
        var running=RUNNING.computeIfAbsent(player.getUUID(),id->new HashMap<>());
        var left=running.get(gem);
        var tag=StackData.data(stack);
        if(tag.contains(saved)){
            int kept=saved.equals("pulse")?tag.getIntOr("pulse",0):tag.getIntOr("recharge",0);left=left==null?kept:Integer.valueOf(Math.min(left,kept));
            tag.remove(saved);StackData.data(stack,tag);SocketMenu.saveGemToParent(stack);
        }
        return left==null?fresh:left;
    }
    static void set(Player player,String gem,int ticks){RUNNING.computeIfAbsent(player.getUUID(),id->new HashMap<>()).put(gem,ticks);}
    /** Two gems of one kind count down separately. */
    static String key(Map<String,Integer> seen,GemItem item){return item.name+seen.merge(item.name,1,Integer::sum);}
    /** Saves a long recharge with the gem so it resumes after a relog. */
    public static void logout(Player player){
        var running=RUNNING.remove(player.getUUID());if(running==null)return;
        var seen=new HashMap<String,Integer>();
        for(ItemStack stack:GemRules.held(player)){
            var item=(GemItem)stack.getItem();var left=running.remove(key(seen,item));
            if(left!=null&&item.name.equals("agegleam"))save(stack,left);
        }
        // A gem put away before leaving keeps its countdown too.
        var stored=new ArrayDeque<Integer>();running.forEach((gem,left)->{if(gem.startsWith("agegleam"))stored.add(left);});
        var inventory=player.getInventory();
        for(int i=0;i<inventory.getContainerSize()&&!stored.isEmpty();i++){
            var stack=inventory.getItem(i);if(stack==player.getMainHandItem()||stack==player.getOffhandItem())continue;
            var gem=stack.is(AA.item("gemsocket"))?SocketMenu.readGem(stack,player):stack;
            if(gem.getItem() instanceof GemItem item&&item.name.equals("agegleam")&&GemItem.charge(gem)<GemItem.maximum(gem)&&!StackData.data(gem).contains("recharge"))save(gem,stored.remove());
        }
    }
    private static void save(ItemStack gem,int left){var tag=StackData.data(gem);tag.putInt("recharge",left);StackData.data(gem,tag);SocketMenu.saveGemToParent(gem);}
}
