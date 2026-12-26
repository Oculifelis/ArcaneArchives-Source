package com.aranaira.arcanearchives.integration;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Optional Baubles BODY-slot successor. No Curios classes are linked when absent. */
public final class CuriosBridge {
    private static final Method INVENTORY,FIND,STACK;
    private static boolean reported;
    static{
        Method inventory=null,find=null,stack=null;
        if(com.aranaira.arcanearchives.ArchiveModules.CURIOS)try{
            var api=Class.forName("top.theillusivec4.curios.api.CuriosApi");
            var handler=Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            inventory=api.getMethod("getCuriosInventory",LivingEntity.class);
            find=handler.getMethod("findCurios",java.util.function.Predicate.class,boolean.class,String.class);
            stack=Class.forName("top.theillusivec4.curios.api.SlotResult").getMethod("stack");
        }catch(ClassNotFoundException absent){/* Ordinary standalone operation. */}
        catch(ReflectiveOperationException failure){System.getLogger("ArcaneArchives").log(System.Logger.Level.WARNING,"Curios inventory API unavailable",failure);}
        INVENTORY=inventory;FIND=find;STACK=stack;
    }
    /** The worn stacks themselves. Curios 17 hands out copies from getEquippedCurios, and a change to a copy is lost. */
    public static List<ItemStack> equipped(Player player){
        if(INVENTORY==null||FIND==null||STACK==null)return List.of();
        try{
            Object result=INVENTORY.invoke(null,player);
            Object handler=((Optional<?>)result).orElse(null);if(handler==null)return List.of();
            java.util.function.Predicate<ItemStack> any=stack->!stack.isEmpty();
            List<ItemStack> values=new ArrayList<>();
            for(Object slot:(List<?>)FIND.invoke(handler,any,true,""))values.add((ItemStack)STACK.invoke(slot));
            return values;
        }catch(ReflectiveOperationException|ClassCastException failure){
            if(!reported){reported=true;System.getLogger("ArcaneArchives").log(System.Logger.Level.WARNING,"Could not inspect equipped Curios",failure);}
            return List.of();
        }
    }
}
