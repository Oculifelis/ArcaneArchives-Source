package com.aranaira.arcanearchives.mixin;

import com.aranaira.arcanearchives.ArchiveDisplaySlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "yalter.mousetweaks.handlers.GuiContainerHandler", remap = false)
abstract class MouseTweaksSlots {
    @Inject(method = "isIgnored", at = @At("HEAD"), cancellable = true, remap = false)
    private void archives$ignorePreview(Slot slot, CallbackInfoReturnable<Boolean> result) {
        if (slot instanceof ArchiveDisplaySlot) result.setReturnValue(true);
    }
}
