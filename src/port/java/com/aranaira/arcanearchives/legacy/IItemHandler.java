package com.aranaira.arcanearchives.legacy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
/** Slot-and-stack view over a transfer handler, so the storage code can keep its slot logic. */
public interface IItemHandler {
    int getSlots();
    ItemStack getStackInSlot(int slot);
    ItemStack insertItem(int slot,ItemStack stack,boolean simulate);
    ItemStack extractItem(int slot,int amount,boolean simulate);
    int getSlotLimit(int slot);
    boolean isItemValid(int slot,ItemStack stack);
    static IItemHandler of(ResourceHandler<ItemResource> h){
        return new IItemHandler(){
            public int getSlots(){return h.size();}
            public ItemStack getStackInSlot(int i){ItemResource r=h.getResource(i);int n=h.getAmountAsInt(i);return r.isEmpty()||n<=0?ItemStack.EMPTY:r.toStack(n);}
            public ItemStack insertItem(int i,ItemStack s,boolean sim){
                if(s.isEmpty())return s;
                try(Transaction tx=Transaction.openRoot()){
                    int in=h.insert(i,ItemResource.of(s),s.getCount(),tx);
                    if(!sim)tx.commit();
                    return in>=s.getCount()?ItemStack.EMPTY:s.copyWithCount(s.getCount()-in);
                }
            }
            public ItemStack extractItem(int i,int amount,boolean sim){
                ItemResource r=h.getResource(i);if(r.isEmpty()||amount<=0)return ItemStack.EMPTY;
                try(Transaction tx=Transaction.openRoot()){
                    int out=h.extract(i,r,amount,tx);
                    if(!sim)tx.commit();
                    return out<=0?ItemStack.EMPTY:r.toStack(out);
                }
            }
            public int getSlotLimit(int i){return h.getCapacityAsInt(i,h.getResource(i));}
            public boolean isItemValid(int i,ItemStack s){return h.isValid(i,ItemResource.of(s));}
        };
    }
}
