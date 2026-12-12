package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Style;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.DeliveryActionPacket;

/**
 * Passcode Keypad modal styled after the #95BFCC / #252B33 lock unit on
 * Drone Packages, Heavy Item Containers, and Apex Creature Cages.
 * Masks every typed character as '*' so account passwords remain private.
 */
public class PasscodeKeypadScreen extends Screen {
    private final int entityId;
    private final String label;
    private EditBox passBox;

    public PasscodeKeypadScreen(int entityId, String label) {
        super(Component.literal("Xotic Cargo Passcode"));
        this.entityId = entityId;
        this.label = label == null ? "Locked Cargo" : label;
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        int cy = this.height / 2;

        passBox = new EditBox(this.font, cx - 82, cy - 8, 164, 18, Component.literal("Passcode"));
        passBox.setMaxLength(64);
        passBox.setFormatter((str, idx) -> FormattedCharSequence.forward("*".repeat(str.length()), Style.EMPTY));
        this.addRenderableWidget(passBox);
        this.setInitialFocus(passBox);

        this.addRenderableWidget(Button.builder(Component.literal("Unlock Cargo"), b -> submitUnlock())
                .bounds(cx - 82, cy + 18, 102, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> this.onClose())
                .bounds(cx + 24, cy + 18, 58, 20).build());
    }

    private void submitUnlock() {
        if (passBox == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putInt("EntityId", entityId);
        tag.putString("Passcode", passBox.getValue());
        ModNetwork.sendToServer(new DeliveryActionPacket(DeliveryActionPacket.Action.UNLOCK_PASSCODE_ENTITY, tag));
        this.onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) { // Enter
            submitUnlock();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int cy = this.height / 2;

        // Brushed dark steel lock casing (#252B33) + ice-cyan keypad trim (#95BFCC / #5CD7E6)
        g.fill(cx - 102, cy - 52, cx + 102, cy + 52, 0xFF252B33);
        g.fill(cx - 100, cy - 50, cx + 100, cy + 50, 0xFF151C24);
        g.fill(cx - 100, cy - 50, cx + 100, cy - 47, 0xFF95BFCC);
        g.drawCenteredString(this.font, label, cx, cy - 40, 0xFF77E9FA);
        g.drawCenteredString(this.font, "Enter Xotic Account Password:", cx, cy - 24, 0xFFEAFBFF);

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
