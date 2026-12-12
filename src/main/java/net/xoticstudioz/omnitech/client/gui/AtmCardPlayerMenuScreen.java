package net.xoticstudioz.omnitech.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.EconomyActionPacket;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;

import java.util.UUID;

/**
 * Opened when holding your ATM Card in hand and Right-Clicking another player.
 * Starts with 2 classic Minecraft beveled buttons: [Gift] and [Loan].
 */
public class AtmCardPlayerMenuScreen extends Screen {
    private enum Mode { SELECT, GIFT, LOAN }

    private final UUID targetUuid;
    private final String targetName;
    private Mode mode = Mode.SELECT;

    private EditBox giftAmountBox;
    private EditBox loanAmountBox;
    private EditBox loanDaysBox;
    private EditBox loanInterestBox;
    private EditBox loanPenaltyBox;
    private boolean strictEnforcement = true;

    public AtmCardPlayerMenuScreen(UUID targetUuid, String targetName) {
        super(Component.literal("ATM Card Transfer: " + targetName));
        this.targetUuid = targetUuid;
        this.targetName = targetName;
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        int cx = this.width / 2;
        int cy = this.height / 2;

        if (mode == Mode.SELECT) {
            this.addRenderableWidget(Button.builder(Component.literal("Gift"), b -> {
                mode = Mode.GIFT;
                init();
            }).bounds(cx - 85, cy - 22, 170, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Loan"), b -> {
                mode = Mode.LOAN;
                init();
            }).bounds(cx - 85, cy + 4, 170, 20).build());
        } else if (mode == Mode.GIFT) {
            giftAmountBox = new EditBox(this.font, cx - 70, cy - 16, 140, 18, Component.literal("Amount"));
            giftAmountBox.setValue("100");
            this.addRenderableWidget(giftAmountBox);

            this.addRenderableWidget(Button.builder(Component.literal("Send Gift"), b -> {
                long amt = parseLong(giftAmountBox.getValue(), 0L);
                if (amt > 0) {
                    CompoundTag tag = new CompoundTag();
                    tag.putUUID("Target", targetUuid);
                    tag.putLong("Amount", amt);
                    ModNetwork.sendToServer(new EconomyActionPacket(EconomyActionPacket.Action.SEND_GIFT, tag));
                    this.onClose();
                }
            }).bounds(cx - 70, cy + 12, 88, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Back"), b -> {
                mode = Mode.SELECT;
                init();
            }).bounds(cx + 22, cy + 12, 48, 20).build());
        } else if (mode == Mode.LOAN) {
            int left = cx - 90;
            int top = cy - 72;

            loanAmountBox = new EditBox(this.font, left + 105, top, 75, 16, Component.literal("Principal"));
            loanAmountBox.setValue("500");
            this.addRenderableWidget(loanAmountBox);

            loanDaysBox = new EditBox(this.font, left + 105, top + 22, 75, 16, Component.literal("Days"));
            loanDaysBox.setValue("7");
            this.addRenderableWidget(loanDaysBox);

            loanInterestBox = new EditBox(this.font, left + 105, top + 44, 75, 16, Component.literal("Interest"));
            loanInterestBox.setValue("10");
            this.addRenderableWidget(loanInterestBox);

            loanPenaltyBox = new EditBox(this.font, left + 105, top + 66, 75, 16, Component.literal("Penalty"));
            loanPenaltyBox.setValue("25");
            this.addRenderableWidget(loanPenaltyBox);

            this.addRenderableWidget(Button.builder(
                    Component.literal("Strict Enforcement: " + (strictEnforcement ? "ON" : "OFF")),
                    b -> {
                        strictEnforcement = !strictEnforcement;
                        b.setMessage(Component.literal("Strict Enforcement: " + (strictEnforcement ? "ON" : "OFF")));
                    }).bounds(left, top + 90, 180, 18).build());

            this.addRenderableWidget(Button.builder(Component.literal("Send Loan Offer"), b -> {
                long principal = parseLong(loanAmountBox.getValue(), 0L);
                int days = (int) parseLong(loanDaysBox.getValue(), 7L);
                int interest = (int) parseLong(loanInterestBox.getValue(), 10L);
                int penalty = (int) parseLong(loanPenaltyBox.getValue(), 25L);
                if (principal > 0) {
                    CompoundTag tag = new CompoundTag();
                    tag.putUUID("Target", targetUuid);
                    tag.putLong("Principal", principal);
                    tag.putInt("Days", Math.max(1, days));
                    tag.putInt("Interest", Math.max(0, interest));
                    tag.putInt("Penalty", Math.max(0, penalty));
                    tag.putBoolean("Strict", strictEnforcement);
                    ModNetwork.sendToServer(new EconomyActionPacket(EconomyActionPacket.Action.PROPOSE_LOAN, tag));
                    this.onClose();
                }
            }).bounds(left, top + 128, 122, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Back"), b -> {
                mode = Mode.SELECT;
                init();
            }).bounds(left + 128, top + 128, 52, 20).build());
        }
    }

    private static long parseLong(String s, long def) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int cx = this.width / 2;
        int cy = this.height / 2;

        if (mode == Mode.SELECT) {
            g.fill(cx - 105, cy - 52, cx + 105, cy + 40, 0xCC101A20);
            g.fill(cx - 105, cy - 52, cx + 105, cy - 50, 0xFF5CD7E6);
            g.drawCenteredString(this.font, "Player: " + targetName, cx, cy - 42, 0xFFD7FDFF);
            g.drawCenteredString(this.font, "Balance: " + ClientXoticState.getBalance() + " XZ", cx, cy - 31, 0xFF77E9FA);
        } else if (mode == Mode.GIFT) {
            g.fill(cx - 105, cy - 52, cx + 105, cy + 44, 0xCC101A20);
            g.fill(cx - 105, cy - 52, cx + 105, cy - 50, 0xFF5CD7E6);
            g.drawCenteredString(this.font, "Gift XZ Coins to " + targetName, cx, cy - 42, 0xFFD7FDFF);
            g.drawCenteredString(this.font, "Available: " + ClientXoticState.getBalance() + " XZ", cx, cy - 29, 0xFF77E9FA);
        } else if (mode == Mode.LOAN) {
            int left = cx - 90;
            int top = cy - 72;
            g.fill(left - 14, top - 28, left + 194, top + 158, 0xDD101A20);
            g.fill(left - 14, top - 28, left + 194, top - 26, 0xFF5CD7E6);
            g.drawCenteredString(this.font, "Loan Contract -> " + targetName, cx, top - 19, 0xFFD7FDFF);

            g.drawString(this.font, "Loan Amount (XZ):", left, top + 4, 0xFFB0F5FE, false);
            g.drawString(this.font, "Due Time (Days):", left, top + 26, 0xFFB0F5FE, false);
            g.drawString(this.font, "Interest (%):", left, top + 48, 0xFFB0F5FE, false);
            g.drawString(this.font, "Default Penalty (%):", left, top + 70, 0xFFB0F5FE, false);

            long principal = parseLong(loanAmountBox != null ? loanAmountBox.getValue() : "0", 0L);
            int interest = (int) parseLong(loanInterestBox != null ? loanInterestBox.getValue() : "0", 0L);
            int penalty = (int) parseLong(loanPenaltyBox != null ? loanPenaltyBox.getValue() : "0", 0L);
            long totalDue = principal + Math.round(principal * (interest / 100.0));
            long defaultDue = totalDue + Math.round(totalDue * (penalty / 100.0));
            g.drawString(this.font, "Total Due: " + totalDue + " XZ  |  If Default: " + defaultDue + " XZ", left, top + 114, 0xFFFFD166, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
