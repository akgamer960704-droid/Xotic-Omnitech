package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Renders 3D interlocking steel winch chains with dual crossed chain-link planes
 * between two arbitrary 3D attachment points in helicopter local space:
 * - Item Container: 4 straight vertical steel winch chains
 * - Creature Cage: 4 angled steel bridle winch chains fanning out to the corner hoist shackles
 */
public final class WinchChainRenderer {
    // Uses vanilla industrial iron chain texture so chain links render crisp with zero missing textures
    private static final ResourceLocation CHAIN_TEXTURE = new ResourceLocation("minecraft", "textures/block/chain.png");

    private WinchChainRenderer() {}

    public static void renderChain(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                                   float x1, float y1, float z1,
                                   float x2, float y2, float z2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.05F) return;

        Vector3f axis = new Vector3f(dx / length, dy / length, dz / length);
        Vector3f upRef = Math.abs(axis.y) > 0.95F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f sideA = new Vector3f(axis).cross(upRef).normalize();
        Vector3f sideB = new Vector3f(axis).cross(sideA).normalize();

        float halfW = 0.085F; // Crisp industrial steel link width
        float vRepeat = Math.max(1.0F, length * 1.4F);

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(CHAIN_TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f nrm = pose.normal();

        // Cross-plane 1 (along sideA)
        emitRibbon(vc, mat, nrm, packedLight, x1, y1, z1, x2, y2, z2, sideA, sideB, halfW, vRepeat);
        // Cross-plane 2 (orthogonal along sideB for true 3D interlocking link appearance)
        emitRibbon(vc, mat, nrm, packedLight, x1, y1, z1, x2, y2, z2, sideB, sideA, halfW, vRepeat);
    }

    private static void emitRibbon(VertexConsumer vc, Matrix4f mat, Matrix3f nrm, int light,
                                   float x1, float y1, float z1, float x2, float y2, float z2,
                                   Vector3f span, Vector3f normal, float halfW, float vMax) {
        float sx = span.x * halfW;
        float sy = span.y * halfW;
        float sz = span.z * halfW;

        float uMin = 0.0F;
        float uMax = 0.1875F; // First 3px iron chain strip from vanilla chain.png

        vc.vertex(mat, x1 - sx, y1 - sy, z1 - sz).color(220, 232, 240, 255).uv(uMin, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, normal.x, normal.y, normal.z).endVertex();
        vc.vertex(mat, x1 + sx, y1 + sy, z1 + sz).color(220, 232, 240, 255).uv(uMax, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, normal.x, normal.y, normal.z).endVertex();
        vc.vertex(mat, x2 + sx, y2 + sy, z2 + sz).color(220, 232, 240, 255).uv(uMax, vMax)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, normal.x, normal.y, normal.z).endVertex();
        vc.vertex(mat, x2 - sx, y2 - sy, z2 - sz).color(220, 232, 240, 255).uv(uMin, vMax)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nrm, normal.x, normal.y, normal.z).endVertex();
    }
}
