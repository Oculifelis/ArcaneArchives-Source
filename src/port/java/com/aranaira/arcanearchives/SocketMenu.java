package com.aranaira.arcanearchives;
import java.util.*;
import java.lang.ref.WeakReference;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
public final class SocketMenu extends AbstractContainerMenu {
    private final ItemStack socket;
    private final Level level;
    public final SimpleContainer gem;
    /** The slot is null for a gem read outside a window. Otherwise the link only counts while that slot holds the gem. */
    private record Link(WeakReference<ItemStack> parent,WeakReference<Level> level,WeakReference<SimpleContainer> slot){
        boolean holds(ItemStack gem){if(slot==null)return true;var open=slot.get();return open!=null&&open.getItem(0)==gem;}
    }
    private static final Map<ItemStack,Link> PARENTS=Collections.synchronizedMap(new WeakHashMap<>());
    public SocketMenu(int id,Inventory inv){this(id,inv,ItemStack.EMPTY);}
    public SocketMenu(int id,Inventory inv,ItemStack socket){
        super(AA.SOCKET_MENU.get(),id);this.socket=socket;level=inv.player.level();
        gem=new SimpleContainer(1){@Override public void setChanged(){super.setChanged();save();}};
        if(!socket.isEmpty())gem.setItem(0,readGem(socket,inv.player,gem));
        addSlot(new Slot(gem,0,81,3){
            @Override public boolean mayPlace(ItemStack s){return s.getItem() instanceof GemItem&&!unread(SocketMenu.this.socket,level);}
            @Override public int getMaxStackSize(){return 1;}
        });
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)addInventorySlot(inv,c+r*9+9,10+c*18,57+r*18);
        for(int c=0;c<9;c++)addInventorySlot(inv,c,10+c*18,115);
        addInventorySlot(inv,40,-23,115);
    }
    private void addInventorySlot(Inventory inv,int index,int x,int y){
        addSlot(new Slot(inv,index,x,y){@Override public boolean mayPickup(Player p){return getItem()!=socket;}});
    }
    private void save(){
        if(socket.isEmpty()||gem==null||level.isClientSide())return;
        store(socket,gem.getItem(0),level);
    }
    /** An unchanged gem leaves the socket alone, so nothing is sent to the client. */
    private static void store(ItemStack socket,ItemStack gem,Level level){
        CompoundTag tag=StackData.data(socket),saved=StackData.save(gem,level);
        if(saved.equals(tag.get("SocketGem"))||gem.isEmpty()&&unread(socket,level))return;
        tag.put("SocketGem",saved);StackData.data(socket,tag);
    }
    /** The socket holds a gem this game cannot read. It stays there. */
    private static boolean unread(ItemStack socket,Level level){
        if(socket.isEmpty())return false;
        var saved=StackData.data(socket).getCompoundOrEmpty("SocketGem");return !UnreadStacks.id(saved).isEmpty()&&StackData.load(saved,level).isEmpty();
    }
    public static ItemStack readGem(ItemStack socket,Player p){return readGem(socket,p,null);}
    private static ItemStack readGem(ItemStack socket,Player p,SimpleContainer slot){
        CompoundTag tag=StackData.data(socket);
        ItemStack gem=StackData.load(tag.getCompoundOrEmpty("SocketGem"),p.level());
        if(!gem.isEmpty())PARENTS.put(gem,new Link(new WeakReference<>(socket),new WeakReference<>(p.level()),slot==null?null:new WeakReference<>(slot)));
        return gem;
    }
    public static ItemStack equippedGem(ItemStack socket,Player player){
        return player.containerMenu instanceof SocketMenu menu&&menu.socket==socket?menu.gem.getItem(0):readGem(socket,player);
    }
    /** A gem taken out of its socket is no longer saved to it, and an emptied socket is never filled again from here. */
    public static void saveGemToParent(ItemStack gem){
        var ref=PARENTS.get(gem);if(ref!=null&&!ref.holds(gem)){PARENTS.remove(gem);return;}
        ItemStack parent=ref==null?null:ref.parent().get();Level level=ref==null?null:ref.level().get();if(parent==null||level==null||StackData.data(parent).getCompoundOrEmpty("SocketGem").isEmpty())return;
        store(parent,gem,level);
    }
    @Override public void removed(Player p){save();super.removed(p);}
    @Override public void broadcastChanges(){
        if(!socket.isEmpty()){
            Player player=((Inventory)slots.get(1).container).player;
            if(!player.level().isClientSide())store(socket,gem.getItem(0),player.level());
        }super.broadcastChanges();
    }
    public static void open(ServerPlayer p,ItemStack s){p.openMenu(new SimpleMenuProvider((id,inv,player)->new SocketMenu(id,inv,s),ArchiveText.item("gemsocket")));}
    @Override public boolean stillValid(Player p){
        if(socket.isEmpty())return true;
        for(int i=0;i<36;i++)if(p.getInventory().getItem(i)==socket)return true;
        return p.getOffhandItem()==socket||com.aranaira.arcanearchives.integration.CuriosBridge.equipped(p).stream().anyMatch(stack->stack==socket);
    }
    @Override public boolean clickMenuButton(Player p,int button){
        if(button!=0||p.level().isClientSide()||!stillValid(p))return false;
        var gems=Collections.newSetFromMap(new IdentityHashMap<ItemStack,Boolean>());gems.add(gem.getItem(0));
        for(int i=0;i<p.getInventory().getContainerSize();i++){var s=p.getInventory().getItem(i);if(s.getItem() instanceof GemItem)gems.add(s);else if(s.is(AA.item("gemsocket")))gems.add(equippedGem(s,p));}
        for(var s:com.aranaira.arcanearchives.integration.CuriosBridge.equipped(p))if(s.is(AA.item("gemsocket")))gems.add(equippedGem(s,p));
        for(var s:gems)if(s.getItem() instanceof GemItem)GemItem.recharge(p,s);save();broadcastChanges();return true;
    }
    @Override public ItemStack quickMoveStack(Player p,int index){
        if(index<0||index>=slots.size()||!stillValid(p))return ItemStack.EMPTY;
        Slot slot=slots.get(index);if(!slot.mayPickup(p))return ItemStack.EMPTY;
        ItemStack s=slot.getItem(),copy=s.copy();
        if(!moveItemStackTo(s,index==0?1:0,index==0?slots.size():1,false))return ItemStack.EMPTY;
        if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();broadcastChanges();return copy;
    }
}
