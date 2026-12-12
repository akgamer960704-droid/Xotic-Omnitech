package net.xoticstudioz.omnitech.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.xoticstudioz.omnitech.nexus.NexusSessionTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class XoticServerPlayerMixin {

    @Inject(method = "doCloseContainer", at = @At("HEAD"))
    private void xotic$cleanupNexusOnClose(CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        NexusSessionTracker.endSession(self.getUUID());
    }
}
