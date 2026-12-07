package com.aranaira.arcanearchives;

import com.automagy.archive.WorkshopRequisitions;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** One preview belongs to one open Gemcutter menu. Confirm always recomputes it. */
final class GemcutterRequisition {
    private record Choice(int ingredient, ItemStack stack, int needed, int count) {}
    private record Selection(GemcutterRecipes.Recipe recipe, WorkshopRequisitions.Quote quote, Choice choice) {}
    private Selection selected;

    boolean ready() { return selected != null; }

    Component click(ServerPlayer player, ArchiveBlockEntity table, GemcutterRecipes.Recipe recipe, boolean confirm) {
        var previous = selected;
        selected = null;
        if (recipe == null || !GemcutterCrafting.permitted(recipe, player)) return message("changed");
        var quote = WorkshopRequisitions.quote(player, table.getBlockPos());
        if (quote == null) return message("link");
        var stocks = GemcutterCrafting.inputs(table, player);
        var needs = recipe.ingredients();
        var missingNow = GemcutterCrafting.missing(needs, stocks);
        if (Arrays.stream(missingNow).allMatch(n -> n == 0)) return message("complete");
        // Count outstanding quantities as occupied demand for any compatible ingredient.
        // Keeping only relevant orders bounds work by the contents of this particular Tome.
        var withOrders = new ArrayList<>(stocks);
        for (var offer : quote.offers()) {
            if (offer.outstanding() <= 0 || needs.stream().noneMatch(r -> r.test(offer.stack()))) continue;
            if (withOrders.size() >= 256) return message("busy");
            withOrders.add(offer.stack().copyWithCount(offer.outstanding()));
        }
        var missing = GemcutterCrafting.missing(needs, withOrders);
        int shortage = Arrays.stream(missing).sum();
        if (shortage == 0) return message("pending");
        var choices = new ArrayList<Choice>();
        var gains = new HashMap<Integer,Integer>();
        for (var offer : quote.offers()) {
            int available = offer.available() - offer.outstanding();
            if (available <= 0) continue;
            // Variants matching the same subset of the (at most 18) recipe ingredients are interchangeable here.
            int mask = 0;
            for (int i = 0; i < needs.size(); i++) if (needs.get(i).test(offer.stack())) mask |= 1 << i;
            if (mask == 0) continue;
            int gain = gains.computeIfAbsent(mask, k -> usable(needs, withOrders, offer.stack(), shortage));
            int count = Math.min(Math.min(available, gain), offer.stack().getMaxStackSize());
            if (count > 0) choices.add(new Choice(Integer.numberOfTrailingZeros(mask), offer.stack(), count + offer.outstanding(), count));
        }
        if (choices.isEmpty()) return message("stock");
        choices.sort(Comparator.comparingInt(Choice::ingredient)
                .thenComparing(c -> BuiltInRegistries.ITEM.getKey(c.stack.getItem()).toString())
                .thenComparing(c -> c.stack.getComponentsPatch().toString()));
        int previousIndex = -1;
        if (previous != null && previous.recipe == recipe) {
            for (int i = 0; i < choices.size(); i++) {
                var c = choices.get(i);
                if (c.ingredient == previous.choice.ingredient && ItemStack.isSameItemSameComponents(c.stack, previous.choice.stack)) {
                    previousIndex = i;
                    break;
                }
            }
        }
        if (confirm) {
            if (previousIndex < 0) return message("changed");
            var choice = choices.get(previousIndex);
            if (choice.count != previous.choice.count || !quote.destination().equals(previous.quote.destination())
                    || quote.vis() != previous.quote.vis()) return message("changed");
            return WorkshopRequisitions.confirm(player, table.getBlockPos(), previous.quote, choice.stack, choice.needed, choice.count);
        }
        int index = (previousIndex + 1) % choices.size();
        var choice = choices.get(index);
        selected = new Selection(recipe, quote, choice);
        return Component.translatable("arcanearchives.workshop.preview", index + 1, choices.size(), choice.count,
                choice.stack.getHoverName(), quote.vis(), quote.destination().toShortString());
    }

    // An offered birch log can free a held oak log for a second, oak-only ingredient.
    static int usable(List<GemcutterRecipes.Requirement> needs, List<ItemStack> held, ItemStack offer, int shortage) {
        var augmented = new ArrayList<>(held);
        augmented.add(offer.copyWithCount(shortage));
        return shortage - Arrays.stream(GemcutterCrafting.missing(needs, augmented)).sum();
    }

    private static Component message(String key) { return Component.translatable("arcanearchives.workshop." + key); }
}
