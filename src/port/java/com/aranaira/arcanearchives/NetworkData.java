package com.aranaira.arcanearchives;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import com.aranaira.arcanearchives.legacy.*;

/** Only loaded chunks are queried. No world/chunk references are retained. */
public final class NetworkData extends SavedData {
    public record Node(Identifier dimension, BlockPos pos, UUID owner,String kind) {}
    public record Entry(ItemStack stack, long count) {}
    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final Map<UUID, UUID> members = new HashMap<>();
    private final Set<UUID> receivedBooks=new HashSet<>();
    private final Map<UUID,Boolean> trovePreferences=new HashMap<>(),routingPreferences=new HashMap<>();
    public boolean trovesDispense(UUID owner){return trovePreferences.getOrDefault(owner,true);}
    public boolean defaultNoNew(UUID owner){return routingPreferences.getOrDefault(owner,false);}
    public void preferences(UUID player,boolean trovesDispense,boolean noNew){trovePreferences.put(player,trovesDispense);routingPreferences.put(player,noNew);setDirty();}
    public boolean grantBook(UUID player){boolean first=receivedBooks.add(player);if(first)setDirty();return first;}
    public static NetworkData get(Level level) {
        return ((ServerLevel)level).getServer().overworld().getDataStorage().computeIfAbsent(new net.minecraft.world.level.saveddata.SavedDataType<>(AA.id("networks"), NetworkData::new, CompoundTag.CODEC.xmap(NetworkData::load, d -> d.save(new CompoundTag()))));
    }
    public UUID network(UUID player) { return members.getOrDefault(player, player); }
    public boolean sameNetwork(UUID a, UUID b) { return a != null && b != null && network(a).equals(network(b)); }
    public List<UUID> members(UUID player){
        UUID root=network(player);List<UUID> result=new ArrayList<>();result.add(root);
        members.forEach((member,owner)->{if(owner.equals(root))result.add(member);});return List.copyOf(result);
    }
    public int rebuild(MinecraftServer server,UUID player){
        int count=0;
        for(Node node:List.copyOf(nodes(player))){
            var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,node.dimension()));
            if(level==null||!level.hasChunkAt(node.pos()))continue;
            if(level.getBlockEntity(node.pos()) instanceof ArchiveBlockEntity archive&&sameNetwork(archive.owner,player)){register(archive);count++;}
            else{nodes.remove(key(node));setDirty();}
        }
        return count;
    }
    public boolean join(UUID issuer, UUID member) {
        if (!network(issuer).equals(issuer) || member.equals(issuer) || members.containsKey(member)||members.containsValue(member)) return false;
        members.put(member, issuer); setDirty(); return true;
    }
    public void leave(UUID member) { members.remove(member); setDirty(); }
    public boolean expel(UUID issuer, UUID member) { if (!issuer.equals(members.get(member)))return false;leave(member);return true; }
    private String key(Node n) { return n.dimension() + ":" + n.pos().asLong(); }
    public void register(ArchiveBlockEntity tile) {
        if (tile.owner == null || tile.getLevel() == null) return;
        register(new Node(tile.getLevel().dimension().identifier(), tile.getBlockPos().immutable(), tile.owner,tile.kind()));
    }
    public void register(Node node) { if (!node.equals(nodes.put(key(node), node))) setDirty(); }
    public void unregister(ArchiveBlockEntity tile) {
        if (tile.getLevel() != null && nodes.remove(tile.getLevel().dimension().identifier() + ":" + tile.getBlockPos().asLong()) != null) setDirty();
    }
    public List<Node> nodes(UUID owner) {
        return nodes.values().stream().filter(n -> sameNetwork(n.owner(), owner)).toList();
    }
    public List<IItemHandler> inventories(MinecraftServer server, UUID owner, BlockPos exclude) {
        return inventories(server,owner,(ArchiveBlockEntity)null);
    }
    private List<IItemHandler> inventories(MinecraftServer server,UUID owner,ArchiveBlockEntity source){
        return inventories(server,owner,source,nodes(owner));
    }
    private List<IItemHandler> inventories(MinecraftServer server,UUID owner,ArchiveBlockEntity source,List<Node> selected){
        List<IItemHandler> result = new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for (Node node : selected) {
            if(source!=null&&(!node.dimension().equals(source.getLevel().dimension().identifier())||
                    Math.pow(node.pos().getX()-source.getBlockPos().getX(),2)+Math.pow(node.pos().getZ()-source.getBlockPos().getZ(),2)>source.routingRadius*source.routingRadius))continue;
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, node.dimension()));
            if (level == null || !level.hasChunkAt(node.pos())) continue;
            var tile = level.getBlockEntity(node.pos());
            if (tile instanceof ArchiveBlockEntity archive) {
                // A Radiant Crafting Table's grid is a saved recipe, not storage.
                if (!sameNetwork(archive.owner, owner) || !Set.of("radiant_chest","radiant_trove","monitoring_crystal","gemcutters_table").contains(archive.kind())) continue;
                if (archive.kind().equals("monitoring_crystal")) {
                    BlockPos target = node.pos().relative(archive.getBlockState().getValue(ArchiveBlock.FACING).getOpposite());
                    if (!level.hasChunkAt(target)) continue;
                    var other = level.getBlockEntity(target);
                    String key = node.dimension() + ":" + target.asLong();
                    if (other == null || other instanceof ArchiveBlockEntity || seen.contains(key)) continue;
                    Direction face = archive.getBlockState().getValue(ArchiveBlock.FACING);
                    var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, target, face);
                    if (handler != null) {
                        result.add(com.aranaira.arcanearchives.legacy.IItemHandler.of(handler));
                        seen.add(key);
                    }
                } else result.add(archive.inventory);
            }
        }
        return result;
    }
    public record LocationDetail(Node node,String label,long count){}
    private record StockSlot(Object dimension, BlockPos pos, int slot) {}
    private interface StockVisitor { void accept(Node node, ItemStack stack); }

    private void visitStock(MinecraftServer server, UUID owner, StockVisitor visitor) {
        var seen = new HashSet<StockSlot>();
        for (Node node : nodes(owner)) {
            var handlers = inventories(server, owner, null, List.of(node));
            if (handlers.isEmpty()) continue;
            var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, node.dimension()));
            BlockPos target = node.pos();
            if (node.kind().equals("monitoring_crystal"))
                target = target.relative(level.getBlockState(target).getValue(ArchiveBlock.FACING).getOpposite());
            var handler = handlers.get(0);
            for (var range : SophisticatedStores.ranges(level, target, handler.getSlots())) {
                for (int slot = range.start(); slot < range.end(); slot++) {
                    var stack = handler.getStackInSlot(slot);
                    if (!stack.isEmpty() && seen.add(new StockSlot(node.dimension(), range.pos(), slot - range.start())))
                        visitor.accept(node, stack);
                }
            }
        }
    }

    private Map<Node, Long> countsByLocation(MinecraftServer server, UUID owner, ItemStack template) {
        Map<Node, Long> counts = new LinkedHashMap<>();
        visitStock(server, owner, (node, stack) -> {
            if (ItemStack.isSameItemSameComponents(stack, template)) counts.merge(node, (long) stack.getCount(), Long::sum);
        });
        return counts;
    }

    public List<LocationDetail> locationDetails(MinecraftServer server, UUID owner, ItemStack template) {
        var details = new ArrayList<LocationDetail>();
        for (var entry : countsByLocation(server, owner, template).entrySet()) {
            var node = entry.getKey();
            var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, node.dimension()));
            var label = level.getBlockEntity(node.pos()) instanceof ArchiveBlockEntity tile
                    ? tile.getDisplayName().getString() : node.kind();
            details.add(new LocationDetail(node, label, entry.getValue()));
            if (details.size() == 16) break;
        }
        return details;
    }

    public List<Node> locations(MinecraftServer server, UUID owner, ItemStack template) {
        return countsByLocation(server, owner, template).keySet().stream().limit(1024).toList();
    }

    public List<Entry> entries(MinecraftServer server, UUID owner) {
        Map<StackIdentity, Entry> grouped = new LinkedHashMap<>();
        visitStock(server, owner, (node, stack) -> addStock(grouped, stack));
        return sortedStock(grouped);
    }

    private static void addStock(Map<StackIdentity, Entry> grouped, ItemStack stack) {
        var key = new StackIdentity(stack);
        grouped.compute(key, (ignored, old) -> old == null ? new Entry(stack.copyWithCount(1), stack.getCount())
                : new Entry(old.stack(), old.count() + stack.getCount()));
    }

    private static List<Entry> sortedStock(Map<StackIdentity, Entry> grouped) {
        var entries = new ArrayList<>(grouped.values());
        entries.sort(Comparator.comparing(entry -> entry.stack().getHoverName().getString()));
        return entries;
    }
    public static List<Entry> collate(List<IItemHandler> handlers){
        Map<StackIdentity,Entry> grouped=new LinkedHashMap<>();
        for (IItemHandler handler : handlers) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (stack.isEmpty()) continue;
                addStock(grouped, stack);
            }
        }
        List<Entry> result=new ArrayList<>(grouped.values());result.sort(Comparator.comparing(e -> e.stack().getHoverName().getString()));
        return result;
    }
    public ItemStack insert(MinecraftServer server, UUID owner, ItemStack input, BlockPos exclude) {
        return route(inventories(server,owner,(BlockPos)null),input,false);
    }
    public ItemStack insertFromBrazier(ArchiveBlockEntity source,ItemStack input,boolean simulate){
        if(source.owner==null||source.getLevel()==null||source.getLevel().isClientSide())return input;
        ItemStack remaining=input.copy();
        for(var tile:brazierTargets(source,input)){
            if(tile.kind().equals("gemcutters_table")){
                for(int i=0;i<tile.inventory.getSlots()&&!remaining.isEmpty();i++)
                    if(ItemStack.isSameItemSameComponents(tile.inventory.getStackInSlot(i),remaining))remaining=tile.inventory.insertItem(i,remaining,simulate);
            }else remaining=ItemHandlerHelper.insertItemStacked(tile.inventory,remaining,simulate);
            if(remaining.isEmpty())break;
        }
        return remaining;
    }
    /** Source weights: Gemcutter 5000, no-new chest 4999, Trove 4000–4700. */
    public List<ArchiveBlockEntity> brazierTargets(ArchiveBlockEntity source,ItemStack input){
        if(!(source.getLevel() instanceof ServerLevel level)||source.owner==null)return List.of();
        List<ArchiveBlockEntity> targets=new ArrayList<>();
        for(Node node:nodes(source.owner)){
            if(!node.dimension().equals(level.dimension().identifier())||source.subnetworkOnly&&!node.owner().equals(source.owner))continue;
            long dx=(long)node.pos().getX()-source.getBlockPos().getX(),dz=(long)node.pos().getZ()-source.getBlockPos().getZ();
            if(dx*dx+dz*dz>(long)source.routingRadius*source.routingRadius||!level.hasChunkAt(node.pos()))continue;
            if(level.getBlockEntity(node.pos()) instanceof ArchiveBlockEntity tile&&sameNetwork(tile.owner,source.owner)
                    &&(!source.subnetworkOnly||source.owner.equals(tile.owner))&&routingWeight(tile,input)>=0)targets.add(tile);
        }
        targets.sort(Comparator.comparingInt((ArchiveBlockEntity t)->routingWeight(t,input)).reversed());
        return targets;
    }
    public static int routingWeight(ArchiveBlockEntity tile,ItemStack input){
        if(tile.busy)return -1;
        if(!Set.of("radiant_chest","radiant_trove","gemcutters_table").contains(tile.kind()))return -1;
        int occupied=0;long matching=0;
        for(int i=0;i<tile.inventory.getSlots();i++){
            ItemStack stack=tile.inventory.getStackInSlot(i);if(!stack.isEmpty())occupied++;
            if(ItemStack.isSameItemSameComponents(stack,input))matching+=stack.getCount();
        }
        if(tile.kind().equals("radiant_trove")){
            if(!ItemStack.isSameItemSameComponents(tile.reference,input))return -1;
            return !tile.voiding?4500:tile.inventory.getStackInSlot(0).getCount()<tile.inventory.getSlotLimit(0)?4700:4000;
        }
        if(tile.kind().equals("gemcutters_table"))return matching==0?-1:5000;
        if(tile.noNew)return matching==0?-1:4999;
        if(occupied==0)return 0;
        if(matching==0)return occupied;
        int capacity=input.getMaxStackSize()==1?1:input.getMaxStackSize()*ArchiveConfig.CHEST_MULTIPLIER.get();
        return (int)Math.ceil((double)matching/(capacity*tile.inventory.getSlots())*1000+500);
    }
    private ItemStack route(List<IItemHandler> handlers,ItemStack input,boolean simulate){
        ItemStack rest = input.copy();
        // Fill matching slots before opening new slots, including across containers.
        for (boolean existing : new boolean[]{true,false}) {
            for (IItemHandler handler : handlers) {
                for (int slot = 0; slot < handler.getSlots() && !rest.isEmpty(); slot++) {
                    if(!existing && handler instanceof BulkInventory bulk && !bulk.acceptsNew())continue;
                    ItemStack present = handler.getStackInSlot(slot);
                    if (present.isEmpty() == existing) continue;
                    rest = handler.insertItem(slot, rest, simulate);
                }
            }
        }
        return rest;
    }
    public ItemStack extract(MinecraftServer server, UUID owner, ItemStack template, int amount) {
        ItemStack result = ItemStack.EMPTY;
        int wanted = Math.min(amount, template.getMaxStackSize());
        for (IItemHandler handler : inventories(server, owner, (BlockPos)null)) {
            for (int slot = 0; slot < handler.getSlots() && wanted > 0; slot++) {
                ItemStack present = handler.getStackInSlot(slot);
                if (!ItemStack.isSameItemSameComponents(present, template)) continue;
                ItemStack extracted = handler.extractItem(slot, wanted, false);
                if (extracted.isEmpty()) continue;
                if (result.isEmpty()) result = extracted; else result.grow(extracted.getCount());
                wanted -= extracted.getCount();
            }
        }
        return result;
    }
    public static NetworkData load(CompoundTag tag) {
        NetworkData data = new NetworkData();
        ListTag list = tag.getListOrEmpty("Nodes");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag n = list.getCompoundOrEmpty(i);
            Identifier dim = Identifier.tryParse(n.getStringOr("Dimension",""));
            if (dim != null && StackData.hasUuid(n,"Owner")) {
                Node node = new Node(dim, BlockPos.of(n.getLongOr("Position",0L)), StackData.uuid(n,"Owner"),n.getStringOr("Kind",""));
                data.nodes.put(data.key(node), node);
            }
        }
        ListTag members = tag.getListOrEmpty("Members");
        for (int i = 0; i < members.size(); i++) {
            CompoundTag n = members.getCompoundOrEmpty(i);
            if (StackData.hasUuid(n,"Member") && StackData.hasUuid(n,"Owner")) data.members.put(StackData.uuid(n,"Member"), StackData.uuid(n,"Owner"));
        }
        ListTag books=tag.getListOrEmpty("Books");
        for(int i=0;i<books.size();i++){var book=books.getCompoundOrEmpty(i);if(StackData.hasUuid(book,"Player"))data.receivedBooks.add(StackData.uuid(book,"Player"));}
        var preferences=tag.getListOrEmpty("Preferences");for(int i=0;i<preferences.size();i++){var entry=preferences.getCompoundOrEmpty(i);if(StackData.hasUuid(entry,"Player")){var player=StackData.uuid(entry,"Player");data.trovePreferences.put(player,entry.getBooleanOr("TrovesDispense",false));data.routingPreferences.put(player,entry.getBooleanOr("NoNew",false));}}
        return data;
    }
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Node n : nodes.values()) {
            CompoundTag t = new CompoundTag(); t.putString("Dimension",n.dimension().toString()); t.putLong("Position",n.pos().asLong()); t.putString("Owner",(n.owner()).toString());t.putString("Kind",n.kind()); list.add(t);
        }
        tag.put("Nodes",list);
        ListTag membership = new ListTag();
        members.forEach((member,owner) -> { CompoundTag t = new CompoundTag(); t.putString("Member",(member).toString()); t.putString("Owner",(owner).toString()); membership.add(t); });
        tag.put("Members",membership);
        ListTag books=new ListTag();for(var player:receivedBooks){var book=new CompoundTag();book.putString("Player",(player).toString());books.add(book);}tag.put("Books",books);
        var preferences=new ListTag();var players=new HashSet<UUID>(trovePreferences.keySet());players.addAll(routingPreferences.keySet());for(var player:players){var entry=new CompoundTag();entry.putString("Player",(player).toString());entry.putBoolean("TrovesDispense",trovesDispense(player));entry.putBoolean("NoNew",defaultNoNew(player));preferences.add(entry);}tag.put("Preferences",preferences);
        return tag;
    }
}
