package net.xoticstudioz.omnitech.network.packet;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudioz.omnitech.block.XoticComputerBlock;
import net.xoticstudioz.omnitech.blockentity.XoticComputerBlockEntity;
import net.xoticstudioz.omnitech.data.XoticAccountsData;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.registry.ModSounds;

import java.util.function.Supplier;

public class ComputerSessionActionPacket {
    public enum Action {
        POWER_ON,
        LOGIN,
        REGISTER_AND_LOGIN,
        SAVE_AWAKE_STATE,
        SHUT_DOWN
    }

    private final BlockPos pos;
    private final Action action;
    private final String username;
    private final String password;
    private final String activeAppId;
    private final String windowTitle;
    private final String previewSnippet;
    private final int wallpaperColor;

    public ComputerSessionActionPacket(BlockPos pos, Action action, String username, String password,
                                       String activeAppId, String windowTitle, String previewSnippet, int wallpaperColor) {
        this.pos = pos;
        this.action = action;
        this.username = username == null ? "" : username;
        this.password = password == null ? "" : password;
        this.activeAppId = activeAppId == null ? "" : activeAppId;
        this.windowTitle = windowTitle == null ? "" : windowTitle;
        this.previewSnippet = previewSnippet == null ? "" : previewSnippet;
        this.wallpaperColor = wallpaperColor;
    }

    public static void encode(ComputerSessionActionPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeEnum(msg.action);
        buf.writeUtf(msg.username, 64);
        buf.writeUtf(msg.password, 64);
        buf.writeUtf(msg.activeAppId, 64);
        buf.writeUtf(msg.windowTitle, 96);
        buf.writeUtf(msg.previewSnippet, 256);
        buf.writeInt(msg.wallpaperColor);
    }

    public static ComputerSessionActionPacket decode(FriendlyByteBuf buf) {
        return new ComputerSessionActionPacket(
                buf.readBlockPos(),
                buf.readEnum(Action.class),
                buf.readUtf(64),
                buf.readUtf(64),
                buf.readUtf(64),
                buf.readUtf(96),
                buf.readUtf(256),
                buf.readInt()
        );
    }

    public static void handle(ComputerSessionActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || player.getServer() == null) return;
            ServerLevel level = player.serverLevel();
            if (!level.isLoaded(msg.pos) || player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            BlockEntity be = level.getBlockEntity(msg.pos);
            if (!(be instanceof XoticComputerBlockEntity comp)) return;

            XoticAccountsData accounts = XoticAccountsData.get(player.getServer());
            BlockState state = level.getBlockState(msg.pos);

            switch (msg.action) {
                case POWER_ON -> {
                    if (state.hasProperty(XoticComputerBlock.POWERED) && !state.getValue(XoticComputerBlock.POWERED)) {
                        level.setBlock(msg.pos, state.setValue(XoticComputerBlock.POWERED, true), 3);
                        level.playSound(null, msg.pos, ModSounds.COMPUTER_POWER_ON.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
                    }
                    comp.syncLiveScreenToTracking(level);
                }
                case LOGIN -> {
                    if (accounts.verifyCredentials(msg.username, msg.password)) {
                        XoticAccountsData.XoticAccount acc = accounts.getAccount(msg.username);
                        comp.setSession(acc.displayUsername, "desktop", "Xotic OS Desktop", "Signed in as " + acc.displayUsername, acc.accentColor);
                        ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Xotic OS", "Welcome back, " + acc.displayUsername));
                        comp.syncLiveScreenToTracking(level);
                    } else {
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Login Failed", "Invalid username or password."));
                    }
                }
                case REGISTER_AND_LOGIN -> {
                    XoticAccountsData.XoticAccount acc = accounts.createAccount(msg.username, msg.password, player.getUUID());
                    if (acc != null) {
                        comp.setSession(acc.displayUsername, "desktop", "Xotic OS Desktop", "Signed in as " + acc.displayUsername, acc.accentColor);
                        ModNetwork.sendToPlayer(player, new SyncAccountStatePacket(acc.toClientSafeNbt()));
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Account Created", "Registered " + acc.displayUsername));
                        comp.syncLiveScreenToTracking(level);
                    } else {
                        ModNetwork.sendToPlayer(player, new ClientToastPacket("Registration Failed", "Username is empty or already taken."));
                    }
                }
                case SAVE_AWAKE_STATE -> {
                    if (!comp.getLoggedInUser().isEmpty()) {
                        comp.setSession(comp.getLoggedInUser(), msg.activeAppId, msg.windowTitle, msg.previewSnippet, msg.wallpaperColor);
                        comp.syncLiveScreenToTracking(level);
                    }
                }
                case SHUT_DOWN -> {
                    comp.clearSession();
                    if (state.hasProperty(XoticComputerBlock.POWERED)) {
                        level.setBlock(msg.pos, state.setValue(XoticComputerBlock.POWERED, false), 3);
                        level.playSound(null, msg.pos, ModSounds.COMPUTER_POWER_OFF.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
                    }
                    comp.syncLiveScreenToTracking(level);
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
