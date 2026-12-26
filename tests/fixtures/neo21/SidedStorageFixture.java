package com.aranaira.arcanearchives.testing.data;

import com.aranaira.arcanearchives.AA;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.ItemStackHandler;

@EventBusSubscriber(modid = AA.ID, bus = EventBusSubscriber.Bus.MOD)
public final class SidedStorageFixture {
    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        var inventory = new ItemStackHandler(1);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BlockEntityType.SIGN,
                (sign, face) -> face == Direction.WEST ? null : inventory);
    }
}
