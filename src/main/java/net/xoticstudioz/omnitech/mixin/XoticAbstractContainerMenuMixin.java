package net.xoticstudioz.omnitech.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.Block;
import net.xoticstudioz.omnitech.nexus.NexusSessionTracker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerMenu.class)
public abstract class XoticAbstractContainerMenuMixin {

    @Shadow @Final public NonNullList<Slot> slots;

    /** Keeps vanilla & modded menus that use ContainerLevelAccess open remotely during Nexus Connect. */
    @Inject(method = "stillValid(Lnet/minecraft/world/inventory/ContainerLevelAccess;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/Block;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void xotic$keepNexusValid(ContainerLevelAccess access, Player player, Block targetBlock,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (NexusSessionTracker.isInNexusSession(player)) {
            cir.setReturnValue(true);
        }
    }

    /** Blocks clicking, quick-moving, or swapping locked inventory/armor slots during Loan Default enforcement. */
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void xotic$enforceLoanDefaultSlotLock(int slotId, int button, ClickType clickType, Player player, CallbackInfo ci) {
        if (!NexusSessionTracker.isPlayerSlotLocked(player)) return;

        if (clickType == ClickType.SWAP && button != 0) {
            ci.cancel();
            return;
        }
        if (slotId >= 0 && slotId < this.slots.size()) {
            Slot slot = this.slots.get(slotId);
            if (NexusSessionTracker.isSlotBlockedForLockedPlayer(player, slot)) {
                ci.cancel();
            }
        }
    }
}
