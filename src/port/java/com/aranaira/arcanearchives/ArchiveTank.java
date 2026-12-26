package com.aranaira.arcanearchives;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.fluid.*;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
public final class ArchiveTank extends FluidStacksResourceHandler {
    private final ArchiveBlockEntity parent;
    public ArchiveTank(ArchiveBlockEntity p){super(1,16000);parent=p;}
    @Override protected int getCapacity(int i,FluidResource r){return getCapacity();}
    public int getCapacity(){return 16000*(parent.upgrades+1);}
    public int getFluidAmount(){return getAmountAsInt(0);}
    public FluidStack getFluid(){return getResource(0).toStack(getFluidAmount());}
    @Override protected void onContentsChanged(int index,FluidStack before){parent.changed();}
    @Override public int insert(int index,FluidResource resource,int amount,TransactionContext tx){
        boolean discardOverflow=parent.voiding&&getFluidAmount()>=getCapacity()&&getResource(index).equals(resource);
        int filled=super.insert(index,resource,amount,tx);
        return discardOverflow?amount:filled;
    }
    /** Fills with the given fluid; returns the amount accepted. */
    public int fill(FluidStack stack,boolean simulate){
        if(stack.isEmpty())return 0;
        try(Transaction tx=Transaction.openRoot()){int n=insert(0,FluidResource.of(stack),stack.getAmount(),tx);if(!simulate)tx.commit();return n;}
    }
    /** Drains up to the amount of whatever is stored; returns what was removed. */
    public FluidStack drain(int amount,boolean simulate){
        FluidResource r=getResource(0);if(r.isEmpty()||amount<=0)return FluidStack.EMPTY;
        try(Transaction tx=Transaction.openRoot()){int n=extract(0,r,amount,tx);if(!simulate)tx.commit();return n<=0?FluidStack.EMPTY:r.toStack(n);}
    }
    public CompoundTag save(HolderLookup.Provider registries){return FluidStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),getFluid()).result().map(tag->tag instanceof CompoundTag saved?saved:null).orElseGet(CompoundTag::new);}
    /** An unreadable fluid leaves the tank empty and everything else in the block intact. */
    public void load(CompoundTag tag,HolderLookup.Provider registries){
        stacks.set(0,FluidStack.OPTIONAL_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE),tag).resultOrPartial(error->UnreadStacks.report(tag,error)).orElse(FluidStack.EMPTY));
    }
}
