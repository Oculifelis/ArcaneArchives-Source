package com.aranaira.arcanearchives;
import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
/** Native recipe lookup and assembly; this small boundary differs between the three targets. */
public final class BookmarkRecipes {
    public record Match(String id,List<Ingredient> ingredients,ItemStack result,Object nativeRecipe){}
    public static Match find(Player p,List<ItemStack> items,String id){
        var grid=new TransientCraftingContainer(new AbstractContainerMenu(null,-1){public boolean stillValid(Player p){return false;}public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}},3,3);
        for(int i=0;i<9;i++)grid.setItem(i,items.get(i).copyWithCount(items.get(i).isEmpty()?0:1));
        var key = net.minecraft.resources.Identifier.tryParse(id);
        if (key == null) return null;
        var holder = ((net.minecraft.server.level.ServerLevel)p.level()).getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,key)).orElse(null);
        if (holder == null || !(holder.value() instanceof CraftingRecipe recipe) || !recipe.matches(grid.asCraftInput(),p.level())) return null;
        return new Match(holder.id().identifier().toString(),recipe.placementInfo().ingredients(),recipe.assemble(grid.asCraftInput()),holder);
    }
    public static String selected(PersistentCraftingMenu menu) {
        var result = (ResultContainer) menu.getSlot(0).container;
        var used = result.getRecipeUsed();
        return used == null || menu.getSlot(0).getItem().isEmpty() ? "" : used.id().identifier().toString();
    }
    public static List<ItemStack> finish(Player p,Match match,List<ItemStack> items){
        var grid=new TransientCraftingContainer(new AbstractContainerMenu(null,-1){public boolean stillValid(Player p){return false;}public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}},3,3);for(int i=0;i<9;i++)grid.setItem(i,items.get(i).copy());
        var holder = (RecipeHolder<?>) match.nativeRecipe();
        var result = new ResultContainer();
        result.setRecipeUsed(holder);
        result.setItem(0, match.result().copy());
        // Award normal crafting events and statistics. Payment already consumed one item per input.
        var slot = new ResultSlot(p, grid, result, 0, 0, 0) {
            @Override public void onTake(Player player, ItemStack output) { checkTakeAchievements(output); }
        };
        var output = slot.remove(match.result().getCount());
        slot.onTake(p, output);
        var returned = new ArrayList<ItemStack>();
        returned.add(output);
        var recipe = (CraftingRecipe) holder.value();
        net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(p);
        try {
            for (var remainder : recipe.getRemainingItems(grid.asCraftInput()))
                if (!remainder.isEmpty()) returned.add(remainder.copy());
        } finally {
            net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(null);
        }
        return returned;
    }
}
