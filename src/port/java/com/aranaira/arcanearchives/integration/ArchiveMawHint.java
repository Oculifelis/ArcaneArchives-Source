package com.aranaira.arcanearchives.integration;

import com.aranaira.arcanearchives.AA;
import com.automagy.block.FinicalMawBlock;
import com.automagy.block.FinicalMawBlockEntity;
import com.automagy.filter.Filter;
import com.automagy.filter.RunicList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

/** A quota counts the attached inventory. The routing Brazier has no stock of its own. */
public final class ArchiveMawHint {
    public static void register(IWailaCommonRegistration reg) {
        reg.registerBlockDataProvider(Data.INSTANCE, FinicalMawBlockEntity.class);
    }
    public static void registerClient(IWailaClientRegistration reg) {
        reg.registerBlockComponent(Hint.INSTANCE, FinicalMawBlock.class);
    }
    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;
        public ResourceLocation getUid() { return AA.id("maw_quota"); }
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof FinicalMawBlockEntity maw)) return;
            var behind = maw.getBlockPos().relative(maw.getBlockState().getValue(FinicalMawBlock.FACING).getOpposite());
            if (!accessor.getLevel().getBlockState(behind).is(AA.block("brazier_of_hoarding"))) return;
            var filter = Filter.of(maw.list());
            if (filter != null && filter.white() && filter.list().entries().stream().anyMatch(RunicList.Entry::hasQty))
                data.putBoolean("ArchiveMawQuota", true);
        }
    }
    enum Hint implements IBlockComponentProvider {
        INSTANCE;
        public ResourceLocation getUid() { return AA.id("maw_quota"); }
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getServerData().contains("ArchiveMawQuota"))
                tooltip.add(Component.translatable("arcanearchives.workshop.maw_quota"));
        }
    }
}
