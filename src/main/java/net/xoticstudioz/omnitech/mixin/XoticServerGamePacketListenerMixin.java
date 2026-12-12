package net.xoticstudioz.omnitech.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.xoticstudioz.omnitech.nexus.NexusSessionTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class XoticServerGamePacketListenerMixin {

    @Shadow public ServerPlayer player;

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void xotic$clearNexusOnDisconnect(Component reason, CallbackInfo ci) {
        if (this.player != null) {
            NexusSessionTracker.endSession(this.player.getUUID());
        }
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
    private void xotic$lockHotbarSlotOnDefault(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
        if (this.player != null && NexusSessionTracker.isPlayerSlotLocked(this.player)) {
            if (packet.getSlot() != 0) {
                this.player.getInventory().selected = 0;
                ci.cancel();
            }
        }
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void xotic$blockOffhandSwapOnDefault(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (this.player != null && NexusSessionTracker.isPlayerSlotLocked(this.player)) {
            if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) {
                ci.cancel();
            }
        }
    }
}
