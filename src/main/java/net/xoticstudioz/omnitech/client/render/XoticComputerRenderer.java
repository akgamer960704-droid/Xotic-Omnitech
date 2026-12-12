package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.xoticstudioz.omnitech.block.XoticComputerBlock;
import net.xoticstudioz.omnitech.blockentity.XoticComputerBlockEntity;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;
import org.joml.Matrix4f;

/**
 * Renders the live in-world CRT screen preview directly onto crt_display_glass
 * (matching monitor_head's exact 13-degree tilt) whenever POWERED == true.
 * Anyone walking up to an awake computer sees what was last left open without
 * needing to open the GUI. When shut down (POWERED == false), nothing draws so
 * the dark unlit xotic_computer_off.png glass texture shows cleanly.
 */
public class XoticComputerRenderer implements BlockEntityRenderer<XoticComputerBlockEntity> {
    public XoticComputerRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(XoticComputerBlockEntity be, float partialTick, PoseStack ps,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(XoticComputerBlock.POWERED) || !state.getValue(XoticComputerBlock.POWERED)) {
            return;
        }

        // Prefer live synced client snapshot, falling back to BlockEntity NBT
        ClientXoticState.ComputerPreviewSnapshot snap = ClientXoticState.getComputerPreview(be.getBlockPos());
        String user = snap != null ? snap.loggedInUser() : be.getLoggedInUser();
        String appId = snap != null ? snap.activeAppId() : be.getActiveAppId();
        String title = snap != null ? snap.windowTitle() : be.getWindowTitle();
        String snippet = snap != null ? snap.previewSnippet() : be.getPreviewSnippet();
        int accent = snap != null ? snap.wallpaperColor() : be.getWallpaperColor();

        Direction facing = state.hasProperty(XoticComputerBlock.FACING)
                ? state.getValue(XoticComputerBlock.FACING)
                : Direction.NORTH;

        ps.pushPose();
        ps.translate(0.5D, 0.0D, 0.5D);
        float yRot = switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
        ps.mulPose(Axis.YP.rotationDegrees(yRot));

        // Exact center of crt_display_glass front plane in xotic_computer.obj,
        // nudged 0.0055 blocks outward along the screen normal (0, +0.225, -0.974)
        ps.translate(0.0F, 0.5534F + 0.0012F, -0.1589F - 0.0054F);
        // Flip to face viewer standing on -Z (North) side, tilted back 13 degrees
        ps.mulPose(Axis.YP.rotationDegrees(180.0F));
        ps.mulPose(Axis.XP.rotationDegrees(-13.0F));

        // Virtual 160x88 CRT pixel canvas scaled to fit strictly inside the 0.525 x 0.285 glass bezel
        float scale = 0.00322F;
        ps.scale(scale, -scale, scale);
        ps.translate(-80.0F, -44.0F, 0.0F);

        int bgR = Math.max(12, ((accent >> 16) & 0xFF) / 4);
        int bgG = Math.max(24, ((accent >> 8) & 0xFF) / 4);
        int bgB = Math.max(36, (accent & 0xFF) / 3);
        int bgColor = 0xFF000000 | (bgR << 16) | (bgG << 8) | bgB;

        VertexConsumer vc = buffers.getBuffer(RenderType.gui());
        Matrix4f mat = ps.last().pose();

        // 1. Live CRT wallpaper backdrop
        fillRect(vc, mat, 0, 0, 160, 88, bgColor, 0.0F);
        // Subtle cyan scanline top highlight
        fillRect(vc, mat, 0, 0, 160, 2, 0xFF56E4F8, -0.02F);

        Font font = Minecraft.getInstance().font;
        if (user == null || user.isEmpty() || "login".equals(appId)) {
            // Login screen preview on physical CRT
            fillRect(vc, mat, 28, 16, 132, 72, 0xEE0E1822, -0.04F);
            fillRect(vc, mat, 28, 16, 132, 18, 0xFF56E4F8, -0.06F);
            fillRect(vc, mat, 42, 38, 118, 46, 0xFF1A2D3C, -0.06F);
            fillRect(vc, mat, 42, 50, 118, 58, 0xFF1A2D3C, -0.06F);
            drawText(font, ps, buffers, "XOTIC OS", 58, 22, 0xFF77E9FA);
            drawText(font, ps, buffers, "LOGIN REQUIRED", 41, 61, 0xFFB0F5FE);
        } else {
            // Desktop taskbar at bottom
            fillRect(vc, mat, 0, 76, 160, 88, 0xFF0D1821, -0.04F);
            fillRect(vc, mat, 2, 78, 26, 86, 0xFF2288A8, -0.06F);
            drawText(font, ps, buffers, "X", 11, 78, 0xFFEAFBFF);
            String shortUser = user.length() > 11 ? user.substring(0, 10) + "." : user;
            drawText(font, ps, buffers, shortUser, 98, 78, 0xFF77E9FA);

            if ("desktop".equals(appId)) {
                // Miniature desktop app icon grid
                int[] iconColors = {0xFF38D9F5, 0xFF52E5A8, 0xFFF5C242, 0xFF8C7BFF, 0xFFFF6B6B, 0xFF4ECDC4};
                for (int i = 0; i < 6; i++) {
                    int ix = 10 + (i % 3) * 24;
                    int iy = 10 + (i / 3) * 24;
                    fillRect(vc, mat, ix, iy, ix + 14, iy + 14, iconColors[i], -0.04F);
                }
                drawText(font, ps, buffers, "XOTIC DESKTOP", 82, 14, 0xFFEAFBFF);
                drawText(font, ps, buffers, "AWAKE", 82, 26, 0xFF56E4F8);
            } else {
                // Active open app window preview
                fillRect(vc, mat, 10, 8, 150, 72, 0xF0111E29, -0.04F);
                fillRect(vc, mat, 10, 8, 150, 20, 0xFF1E6680, -0.06F);
                fillRect(vc, mat, 138, 10, 147, 18, 0xFFD0404B, -0.08F);

                String wTitle = title.length() > 20 ? title.substring(0, 19) + "." : title;
                drawText(font, ps, buffers, wTitle, 14, 10, 0xFFEAFBFF);

                // Show snippet lines from whatever app was last open (Notepad, Paint, Nexus, XoticBay, etc.)
                String clean = snippet == null ? "" : snippet.replace("\r", "");
                String[] lines = clean.split("\n");
                for (int i = 0; i < Math.min(4, lines.length); i++) {
                    String ln = lines[i];
                    if (ln.length() > 22) ln = ln.substring(0, 21) + ".";
                    drawText(font, ps, buffers, ln, 15, 25 + i * 11, 0xFFBDF4FF);
                }
            }
        }

        ps.popPose();
    }

    private static void fillRect(VertexConsumer vc, Matrix4f mat, float x1, float y1, float x2, float y2, int argb, float z) {
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        vc.vertex(mat, x1, y2, z).color(r, g, b, a).endVertex();
        vc.vertex(mat, x2, y2, z).color(r, g, b, a).endVertex();
        vc.vertex(mat, x2, y1, z).color(r, g, b, a).endVertex();
        vc.vertex(mat, x1, y1, z).color(r, g, b, a).endVertex();
    }

    private static void drawText(Font font, PoseStack ps, MultiBufferSource buffers, String text, float x, float y, int color) {
        ps.pushPose();
        ps.translate(0.0F, 0.0F, -0.10F);
        font.drawInBatch(text, x, y, color, false, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        ps.popPose();
    }
}
