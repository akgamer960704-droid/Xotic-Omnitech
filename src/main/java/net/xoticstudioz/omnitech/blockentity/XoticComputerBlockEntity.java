package net.xoticstudioz.omnitech.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.xoticstudioz.omnitech.block.XoticComputerBlock;
import net.xoticstudioz.omnitech.network.ModNetwork;
import net.xoticstudioz.omnitech.network.packet.SyncComputerScreenPacket;
import net.xoticstudioz.omnitech.registry.ModBlockEntities;
import org.jetbrains.annotations.Nullable;

public class XoticComputerBlockEntity extends BlockEntity {
    private String loggedInUser = "";
    private String activeAppId = "login";
    private String windowTitle = "Xotic OS Login";
    private String previewSnippet = "Enter username & password";
    private int wallpaperColor = 0xFF143C52;

    public XoticComputerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.XOTIC_COMPUTER.get(), pos, state);
    }

    public String getLoggedInUser() { return loggedInUser; }
    public String getActiveAppId() { return activeAppId; }
    public String getWindowTitle() { return windowTitle; }
    public String getPreviewSnippet() { return previewSnippet; }
    public int getWallpaperColor() { return wallpaperColor; }

    public boolean isPowered() {
        return getBlockState().hasProperty(XoticComputerBlock.POWERED)
                && getBlockState().getValue(XoticComputerBlock.POWERED);
    }

    public void setSession(String user, String appId, String title, String snippet, int color) {
        this.loggedInUser = user == null ? "" : user;
        this.activeAppId = (appId == null || appId.isEmpty()) ? "desktop" : appId;
        this.windowTitle = (title == null || title.isEmpty()) ? "Xotic OS" : title;
        this.previewSnippet = snippet == null ? "" : snippet;
        this.wallpaperColor = color;
        setChanged();
    }

    public void clearSession() {
        this.loggedInUser = "";
        this.activeAppId = "login";
        this.windowTitle = "Xotic OS Login";
        this.previewSnippet = "Enter username & password";
        setChanged();
    }

    public void syncLiveScreenToTracking(ServerLevel level) {
        if (level == null) return;
        level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        ModNetwork.sendToTrackingChunk(level, this.worldPosition,
                new SyncComputerScreenPacket(this.worldPosition, isPowered(),
                        loggedInUser, activeAppId, windowTitle, previewSnippet, wallpaperColor));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("LoggedInUser", loggedInUser);
        tag.putString("ActiveApp", activeAppId);
        tag.putString("WindowTitle", windowTitle);
        tag.putString("PreviewSnippet", previewSnippet);
        tag.putInt("WallpaperColor", wallpaperColor);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.loggedInUser = tag.getString("LoggedInUser");
        this.activeAppId = tag.contains("ActiveApp") ? tag.getString("ActiveApp") : "login";
        this.windowTitle = tag.contains("WindowTitle") ? tag.getString("WindowTitle") : "Xotic OS Login";
        this.previewSnippet = tag.getString("PreviewSnippet");
        if (tag.contains("WallpaperColor")) {
            this.wallpaperColor = tag.getInt("WallpaperColor");
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
