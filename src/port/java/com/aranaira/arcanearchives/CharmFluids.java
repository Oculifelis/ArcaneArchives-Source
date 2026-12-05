package com.aranaira.arcanearchives;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;
public final class CharmFluids {
    public static boolean accepts(ItemStack s){return !s.is(AA.item("radiant_amphora"))&&(s.is(AA.item("parchtear"))||ItemAccess.forStack(s.copy()).getCapability(Capabilities.Fluid.ITEM)!=null);}
    public static ItemStack drain(ItemStack s){
        if(s.is(AA.item("parchtear"))){GemItem.restore(s,-1);return s;}
        ItemAccess access=ItemAccess.forStack(s);
        var h=access.getCapability(Capabilities.Fluid.ITEM);
        if(h==null)return s;
        try(Transaction tx=Transaction.openRoot()){
            for(int i=0;i<h.size();i++){var r=h.getResource(i);if(!r.isEmpty())h.extract(i,r,h.getAmountAsInt(i),tx);}
            tx.commit();
        }
        return access.getResource().toStack(Math.max(1,access.getAmount()));
    }
}
