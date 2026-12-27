package com.aranaira.arcanearchives;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.*;

public class ArchiveBlockEntity extends BlockEntity implements MenuProvider {
    private static final Random RESONATOR_RANDOM=new Random();
    public UUID owner;
    public int upgrades, upgradeStage, progress;
    public boolean busy;
    public int routingRadius=150;
    public boolean subnetworkOnly;
    public String gctRecipe="arcanearchives:radiant_dust",chestName="";
    public final CompoundTag[] craftingBookmarks={new CompoundTag(),new CompoundTag(),new CompoundTag()};
    public final ItemStack[] optionalModules={ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY};
    public boolean resonating,clientSoundActive;
    private long lastAbsorbSound;
    private UUID lastDepositor;
    private long lastDepositAt;
    private ItemStack lastDeposit=ItemStack.EMPTY;
    public boolean voiding, locked, noNew;
    public ItemStack reference = ItemStack.EMPTY;
    public ItemStack displayStack=ItemStack.EMPTY;
    public Direction displayFacing=Direction.NORTH;
    private final UnreadStacks unreadModules=new UnreadStacks(),unreadReference=new UnreadStacks(),unreadDisplay=new UnreadStacks(),unreadTank=new UnreadStacks();
    public final BulkInventory inventory;
    public final RoutingInventory router=new RoutingInventory(this);
    public final FluidTank tank;
    private LazyOptional<IItemHandler> itemCap;
    private LazyOptional<IFluidHandler> fluidCap;
    public ArchiveBlockEntity(BlockPos pos, BlockState state) {
        super(AA.ARCHIVE.get(), pos, state);
        inventory = new BulkInventory(this, kind().equals("radiant_chest") ? 54 : kind().equals("radiant_trove") ? 1 : kind().equals("gemcutters_table") ? 18 : 9);
        tank = new FluidTank(16000) {
            @Override protected void onContentsChanged() { changed(); }
            @Override public int fill(FluidStack fluid, FluidAction action) {
                boolean discardOverflow=voiding&&getFluidAmount()>=getCapacity()&&!getFluid().isEmpty()&&getFluid().isFluidEqual(fluid);
                int filled = super.fill(fluid, action);
                return discardOverflow?fluid.getAmount():filled;
            }
        };
        itemCap = LazyOptional.of(this::itemHandler);
        fluidCap = LazyOptional.of(() -> tank);
    }
    public String kind() { return ((ArchiveBlock)getBlockState().getBlock()).name; }
    @Override public void onLoad(){super.onLoad();if(level!=null&&!level.isClientSide&&owner!=null)NetworkData.get(level).register(this);}
    public int menuStation(){return kind().equals("gemcutters_table")?1:kind().equals("radiant_chest")?2:kind().equals("brazier_of_hoarding")?3:0;}
    public void openControls(net.minecraft.server.level.ServerPlayer player){net.minecraftforge.network.NetworkHooks.openScreen(player,this,buffer->buffer.writeVarInt(menuStation()));}
    /** A second click within 300 ms deposits matching stacks from the main inventory. */
    public void deposit(Player player,net.minecraft.world.InteractionHand hand){
        if(hand!=net.minecraft.world.InteractionHand.MAIN_HAND||!allowed(player))return;
        long now=System.currentTimeMillis();boolean twice=player.getUUID().equals(lastDepositor)&&now-lastDepositAt<=300;
        ItemStack held=player.getItemInHand(hand),template=held.isEmpty()&&twice?lastDeposit:held;
        lastDepositor=player.getUUID();lastDepositAt=now;
        if(template.isEmpty()||StackData.data(template).contains("Quark:FavoriteItem"))return;
        lastDeposit=template.copyWithCount(1);
        if(twice){
            for(int i=0;i<36;i++){
                ItemStack candidate=player.getInventory().getItem(i);
                if(!candidate.isEmpty()&&ItemStack.isSameItemSameTags(candidate,template)&&!StackData.data(candidate).contains("Quark:FavoriteItem"))
                    player.getInventory().setItem(i,router.insertItem(0,candidate,false));
            }
        }else player.setItemInHand(hand,router.insertItem(0,held,false));
        player.containerMenu.broadcastChanges();
    }
    public IItemHandler itemHandler(){return kind().equals("brazier_of_hoarding")?router:inventory;}
    public boolean allowed(Player p) {
        return owner == null || p.getUUID().equals(owner) || (!p.level().isClientSide && NetworkData.get(p.level()).sameNetwork(owner,p.getUUID()));
    }
    public boolean tryUpgrade(Player player, ItemStack held) {
        if (!allowed(player) || !Set.of("radiant_trove","radiant_tank").contains(kind()) || upgradeStage>=3) return false;
        String expected=upgradeStage==0?"matrix_brace":upgradeStage==1?(kind().equals("radiant_tank")?"containment_field":"material_interface"):"storage_shaped_quartz";
        if (!held.is(AA.item(expected))) return false;
        upgrades+=upgradeStage==0?2:upgradeStage==1?3:4;upgradeStage++;
        tank.setCapacity(16000*(upgrades+1));
        if(!player.getAbilities().instabuild)held.shrink(1);
        changed();return true;
    }
    public void recalculateUpgrades(){upgrades=upgradeStage==0?0:upgradeStage==1?2:upgradeStage==2?5:9;tank.setCapacity(16000*(upgrades+1));changed();}
    public boolean configureChestDisplay(Player p,Direction face){if(!kind().equals("radiant_chest")||!allowed(p))return false;var main=p.getMainHandItem();var off=p.getOffhandItem();boolean mainScepter=main.is(AA.item("scepter_manipulation")),offScepter=off.is(AA.item("scepter_manipulation"));if(!mainScepter&&!offScepter)return false;var template=mainScepter?off:main;if(template.isEmpty()&&!p.isShiftKeyDown())return false;displayStack=template.copyWithCount(1);displayFacing=face;changed();return true;}
    public void changed() {
        setChanged();
        if (level != null && !level.isClientSide){
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
        }
    }
    public void removeContents(){
        if(level==null||level.isClientSide)return;
        NetworkData.get(level).unregister(this);
        if(Set.of("radiant_trove","radiant_tank").contains(kind()))return;
        for(int i=0;i<inventory.getSlots();i++){
            ItemStack stack=inventory.getStackInSlot(i);
            while(!stack.isEmpty())net.minecraft.world.level.block.Block.popResource(level,worldPosition,stack.split(Math.min(stack.getMaxStackSize(),stack.getCount())));
        }
        changed();
    }
    public void tick() {
        if(level!=null&&level.isClientSide){ViewMessages.blockTick.accept(this);return;}
        if (!(level instanceof ServerLevel server)) return;
        if (server.getGameTime() % 100 == 0 && owner != null) NetworkData.get(level).register(this);
        boolean running=kind().equals("radiant_resonator")&&owner!=null&&server.getServer().getPlayerList().getPlayer(owner)!=null&&level.isEmptyBlock(worldPosition.above());
        if(resonating!=running){resonating=running;changed();}
        if (running) {
            if (++progress > ArchiveConfig.RESONATOR_TICKS.get()) {
                progress = 0; level.setBlockAndUpdate(worldPosition.above(), AA.block("raw_quartz_cluster").defaultBlockState());
                var up=worldPosition.above();var box=new AABB(up.getX()-.9,up.getY()-.9,up.getZ()-.9,up.getX()+.9,up.getY()+.9,up.getZ()+.9);
                for(var cat:server.getEntities((net.minecraft.world.entity.Entity)null,box,e->e.getType()==net.minecraft.world.entity.EntityType.OCELOT||e.getType()==net.minecraft.world.entity.EntityType.CAT)){
                    double dy=RESONATOR_RANDOM.nextFloat()*5,dx=(RESONATOR_RANDOM.nextFloat()-.5)*3,dz=(RESONATOR_RANDOM.nextFloat()-.5)*3;
                    cat.setDeltaMovement(cat.getDeltaMovement().add(dx,dy,dz));
                }
                if(ArchiveConfig.SOUNDS.get()&&ArchiveLegacyConfig.RESONATOR_COMPLETE.get())level.playSound(null,worldPosition,AA.RESONATOR_COMPLETE.get(),net.minecraft.sounds.SoundSource.BLOCKS,1,1);
            }
            if(server.getGameTime()%50==0)changed();
            setChanged();
        }
    }
    public void acceptDropped(ItemEntity entity){
        if(level==null||level.isClientSide||!entity.isAlive()||owner==null||entity.getPersistentData().getBoolean("ArcaneRejected"))return;
        int before=entity.getItem().getCount();ItemStack rest=router.insertItem(0,entity.getItem(),false);
        if(rest.isEmpty())entity.discard();else{
            entity.setItem(rest);entity.getPersistentData().putBoolean("ArcaneRejected",true);entity.setPickUpDelay(20);
            entity.setDeltaMovement(Math.min(.2,(level.getRandom().nextFloat()-.5)*.6),.1,Math.min(.2,(level.getRandom().nextFloat()-.5)*.6));
        }
        long now=System.currentTimeMillis();
        if(ArchiveConfig.SOUNDS.get()&&ArchiveLegacyConfig.BRAZIER_PICKUP.get()&&now-lastAbsorbSound>=300){lastAbsorbSound=now;level.playSound(null,worldPosition,AA.BRAZIER_ABSORB.get(),net.minecraft.sounds.SoundSource.BLOCKS,1,1);}
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Upgrades", upgrades); tag.putInt("UpgradeStage",upgradeStage); tag.putInt("Progress", progress);tag.putInt("RoutingRadius",routingRadius);
        tag.putBoolean("Voiding", voiding); tag.putBoolean("Locked",locked); tag.putBoolean("NoNew",noNew);
        tag.putBoolean("SubnetworkOnly",subnetworkOnly);
        tag.putString("GemcutterRecipe",gctRecipe);tag.putString("ChestName",chestName);
        var bookmarks=new ListTag();for(var bookmark:craftingBookmarks)bookmarks.add(bookmark.copy());tag.put("CraftingBookmarks",bookmarks);
        var modules=new ListTag();for(var module:optionalModules)modules.add(saveStack(module));tag.put("OptionalModules",modules);
        var unread=unreadData();if(!unread.isEmpty())tag.put("Unread",unread);
        tag.putBoolean("Resonating",resonating);
        tag.put("Inventory", inventory.save());
        tag.put("Reference", saveStack(reference));
        tag.put("DisplayStack",saveStack(displayStack));tag.putInt("DisplayFacing",displayFacing.get3DDataValue());
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        upgrades = Math.max(0, Math.min(9, tag.getInt("Upgrades"))); upgradeStage=Math.max(0,Math.min(3,tag.getInt("UpgradeStage"))); progress = tag.getInt("Progress");
        routingRadius=tag.contains("RoutingRadius")?Math.max(0,Math.min(300,tag.getInt("RoutingRadius"))):150;
        voiding = tag.getBoolean("Voiding"); locked = tag.getBoolean("Locked"); noNew = tag.getBoolean("NoNew");
        subnetworkOnly=tag.getBoolean("SubnetworkOnly");
        gctRecipe=tag.contains("GemcutterRecipe")?tag.getString("GemcutterRecipe"):"arcanearchives:radiant_dust";chestName=tag.getString("ChestName");
        var bookmarks=tag.getList("CraftingBookmarks",Tag.TAG_COMPOUND);for(int i=0;i<3;i++)craftingBookmarks[i]=i<bookmarks.size()?bookmarks.getCompound(i).copy():new CompoundTag();
        var modules=tag.getList("OptionalModules",Tag.TAG_COMPOUND);var unread=tag.getCompound("Unread");
        unreadModules.begin(unread.getList("Modules",Tag.TAG_COMPOUND));
        for(int i=0;i<3;i++)optionalModules[i]=unreadModules.load(i<modules.size()?modules.getCompound(i):new CompoundTag(),this::loadStack,ItemStack::isEmpty);
        if(modules.isEmpty()&&voiding)optionalModules[0]=oldModule("devouring_charm");
        if(modules.isEmpty()&&locked)optionalModules[voiding?1:0]=oldModule("radiant_key");
        // Both follow the fitted modules. A charm or key that is switched off stops working until it is back.
        voiding=fitted("devouring_charm");locked=fitted("radiant_key");
        resonating=tag.getBoolean("Resonating");
        unreadReference.begin(unread.getList("Reference",Tag.TAG_COMPOUND));reference=unreadReference.load(tag.getCompound("Reference"),this::loadStack,ItemStack::isEmpty);
        unreadDisplay.begin(unread.getList("Display",Tag.TAG_COMPOUND));displayStack=unreadDisplay.load(tag.getCompound("DisplayStack"),this::loadStack,ItemStack::isEmpty);displayFacing=Direction.from3DDataValue(tag.getInt("DisplayFacing"));
        inventory.load(tag.getCompound("Inventory"));
        if(unread.contains("Reference")&&!locked&&inventory.getStackInSlot(0).isEmpty())reference=ItemStack.EMPTY;
        tank.setCapacity(16000*(upgrades+1));
        unreadTank.begin(unread.getList("Tank",Tag.TAG_COMPOUND));unreadTank.load(tag.getCompound("Tank"),this::loadFluid,FluidStack::isEmpty);
    }
    private ItemStack loadStack(CompoundTag saved){return StackData.load(saved,level);}
    private CompoundTag saveStack(ItemStack stack){return StackData.save(stack,level);}
    private FluidStack loadFluid(CompoundTag saved){tank.readFromNBT(saved);if(tank.getFluid().isEmpty())UnreadStacks.report(saved,"");return tank.getFluid();}
    private boolean fitted(String name){for(var module:optionalModules)if(module.is(AA.item(name)))return true;return false;}
    /** Early saves stored only the two flags. */
    private ItemStack oldModule(String name){
        var stack=AA.stack(name);
        if(stack.isEmpty()){var saved=new CompoundTag();saved.putString("id",AA.ID+":"+name);saved.putInt("count",1);saved.putByte("Count",(byte)1);unreadModules.keep(saved);}
        return stack;
    }
    private CompoundTag unreadData(){
        var data=new CompoundTag();
        unreadModules.save(data,"Modules");unreadReference.save(data,"Reference");unreadDisplay.save(data,"Display");unreadTank.save(data,"Tank");
        return data;
    }
    /** What a broken block still has to carry when it held something unreadable. Null for every other block. */
    public CompoundTag unreadCarry(){
        var data=unreadData();var slots=new CompoundTag();inventory.unread.save(slots,"Unread");
        if(data.isEmpty()&&slots.isEmpty())return null;
        var carry=new CompoundTag();carry.put("Unread",data);carry.put("Inventory",slots);carry.putInt("DisplayFacing",displayFacing.get3DDataValue());return carry;
    }
    /** Clients have no use for data they cannot read. */
    private static CompoundTag shown(CompoundTag tag){tag.remove("Unread");tag.getCompound("Inventory").remove("Unread");return tag;}
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && !Set.of("radiant_tank","radiant_resonator","lectern_manifest").contains(kind())) return itemCap.cast();
        if (cap == ForgeCapabilities.FLUID_HANDLER && kind().equals("radiant_tank")) return fluidCap.cast();
        return super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); itemCap.invalidate(); fluidCap.invalidate(); }
    @Override public void reviveCaps() {
        super.reviveCaps(); itemCap = LazyOptional.of(this::itemHandler); fluidCap = LazyOptional.of(() -> tank);
    }
    @Override public Component getDisplayName() { return chestName.isBlank()?blockName():Component.literal(chestName); }
    public Component blockName() { return getBlockState().getBlock().getName(); }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket(){return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);}
    @Override public CompoundTag getUpdateTag(){return shown(saveWithoutMetadata());}
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new ArchiveMenu(id, inv, this); }
}
