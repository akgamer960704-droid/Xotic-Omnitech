package net.xoticstudioz.omnitech.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.xoticstudioz.omnitech.nexus.ClientNexusBridge;
import net.xoticstudioz.omnitech.nexus.NexusSessionTracker;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class XoticAbstractContainerScreenMixin<T extends AbstractContainerMenu> extends Screen {

    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;
    @Shadow @Final protected T menu;

    @Unique private int xotic$baseLeftPos;
    @Unique private int xotic$baseTopPos;
    @Unique private boolean xotic$draggingWindow = false;
    @Unique private double xotic$dragStartX;
    @Unique private double xotic$dragStartY;
    @Unique private int xotic$dragOrigOffX;
    @Unique private int xotic$dragOrigOffY;

    protected XoticAbstractContainerScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void xotic$captureBasePos(CallbackInfo ci) {
        this.xotic$baseLeftPos = this.leftPos;
        this.xotic$baseTopPos = this.topPos;
        if (ClientNexusBridge.isActive()) {
            this.leftPos = this.xotic$baseLeftPos + ClientNexusBridge.getDragOffsetX();
            this.topPos = this.xotic$baseTopPos + ClientNexusBridge.getDragOffsetY();
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void xotic$renderNexusMonitorFrame(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!ClientNexusBridge.isActive()) return;

        // Near-fullscreen (~94%) ceramic octagonal CRT monitor bezel
        int mPadX = Math.max(8, (int) (this.width * 0.03F));
        int mPadY = Math.max(6, (int) (this.height * 0.03F));
        int mX1 = mPadX;
        int mY1 = mPadY;
        int mX2 = this.width - mPadX;
        int mY2 = this.height - mPadY;

        // Outer ceramic chassis + cyan LED accent + dark desktop backdrop
        g.fill(mX1 - 3, mY1 - 3, mX2 + 3, mY2 + 3, 0xFF343B44);
        g.fill(mX1, mY1, mX2, mY2, 0xFFE6E1D3);
        g.fill(mX1 + 6, mY1 + 6, mX2 - 6, mY2 - 18, 0xFF101922);
        // Bottom CRT chin badge & cyan strip
        g.fill(mX1 + 12, mY2 - 14, mX1 + 48, mY2 - 12, 0xFF56E4F8);
        g.fill(mX2 - 48, mY2 - 14, mX2 - 12, mY2 - 12, 0xFF56E4F8);
        g.drawCenteredString(this.font, "XOTIC OS  //  NEXUS CONNECT", this.width / 2, mY2 - 14, 0xFF283038);

        // Draggable OS Window Titlebar directly above the vanilla/modded container UI
        int tbX1 = this.leftPos - 4;
        int tbY1 = this.topPos - 18;
        int tbX2 = this.leftPos + this.imageWidth + 4;
        int tbY2 = this.topPos - 2;
        g.fill(tbX1, tbY1, tbX2, this.topPos + this.imageHeight + 4, 0xCC162532);
        g.fill(tbX1, tbY1, tbX2, tbY2, 0xFF1F6E88);
        g.fill(tbX1, tbY1, tbX2, tbY1 + 1, 0xFF6EF0FF);
        g.drawString(this.font, ClientNexusBridge.getWindowTitle(), tbX1 + 6, tbY1 + 4, 0xFFEAFBFF, false);

        // [X] Close button
        int closeX = tbX2 - 14;
        int closeY = tbY1 + 2;
        g.fill(closeX, closeY, closeX + 12, closeY + 12, 0xFFD0404B);
        g.drawCenteredString(this.font, "x", closeX + 6, closeY + 2, 0xFFFFFFFF);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void xotic$renderLoanLockOverlays(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !NexusSessionTracker.isPlayerSlotLocked(player)) return;

        for (Slot slot : this.menu.slots) {
            if (NexusSessionTracker.isSlotBlockedForLockedPlayer(player, slot)) {
                int sx = this.leftPos + slot.x;
                int sy = this.topPos + slot.y;
                g.fill(sx, sy, sx + 16, sy + 16, 0xAA8B121C);
                g.fill(sx + 5, sy + 7, sx + 11, sy + 13, 0xFFFF5555);
                g.fill(sx + 6, sy + 4, sx + 10, sy + 7, 0xFFFFAAAA);
            }
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void xotic$handleTitlebarClick(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (!ClientNexusBridge.isActive() || button != 0) return;

        int tbX1 = this.leftPos - 4;
        int tbY1 = this.topPos - 18;
        int tbX2 = this.leftPos + this.imageWidth + 4;
        int tbY2 = this.topPos - 2;

        int closeX = tbX2 - 14;
        int closeY = tbY1 + 2;
        if (mouseX >= closeX && mouseX <= closeX + 12 && mouseY >= closeY && mouseY <= closeY + 12) {
            this.onClose();
            ClientNexusBridge.triggerReturnToDesktop();
            cir.setReturnValue(true);
            return;
        }

        if (mouseX >= tbX1 && mouseX <= tbX2 && mouseY >= tbY1 && mouseY <= tbY2) {
            this.xotic$draggingWindow = true;
            this.xotic$dragStartX = mouseX;
            this.xotic$dragStartY = mouseY;
            this.xotic$dragOrigOffX = ClientNexusBridge.getDragOffsetX();
            this.xotic$dragOrigOffY = ClientNexusBridge.getDragOffsetY();
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void xotic$handleTitlebarDrag(double mouseX, double mouseY, int button, double dx, double dy,
                                          CallbackInfoReturnable<Boolean> cir) {
        if (!ClientNexusBridge.isActive() || !this.xotic$draggingWindow) return;

        int newOffX = this.xotic$dragOrigOffX + (int) (mouseX - this.xotic$dragStartX);
        int newOffY = this.xotic$dragOrigOffY + (int) (mouseY - this.xotic$dragStartY);

        int padX = Math.max(18, (int) (this.width * 0.04F));
        int padY = Math.max(26, (int) (this.height * 0.04F) + 18);
        int clampedLeft = Math.max(padX, Math.min(this.width - padX - this.imageWidth, this.xotic$baseLeftPos + newOffX));
        int clampedTop = Math.max(padY, Math.min(this.height - padY - this.imageHeight, this.xotic$baseTopPos + newOffY));

        ClientNexusBridge.setDragOffset(clampedLeft - this.xotic$baseLeftPos, clampedTop - this.xotic$baseTopPos);
        this.leftPos = clampedLeft;
        this.topPos = clampedTop;
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"))
    private void xotic$handleTitlebarRelease(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        this.xotic$draggingWindow = false;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void xotic$handleEscReturnToDesktop(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (ClientNexusBridge.isActive() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            ClientNexusBridge.triggerReturnToDesktop();
            cir.setReturnValue(true);
        }
    }
}
