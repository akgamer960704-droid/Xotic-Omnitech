package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.xoticstudioz.omnitech.network.packet.SyncApexStatePacket;
import net.xoticstudioz.omnitech.nexus.ClientXoticState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renders animated orbiting golden stars above any knocked-out Apex creature
 * (auto-scaled to entity.getBbHeight() so it works cleanly on small & giant modded mobs),
 * plus a clear DNA extraction status / spawn-stun countdown tag.
 */
public class ApexStarHaloRenderer {
    private static final ResourceLocation STAR_TEX =
            new ResourceLocation("minecraft", "textures/item/nether_star.png");

    @SubscribeEvent
    public void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        ClientXoticState.ApexVisualState st = ClientXoticState.getApexVisualState(entity.getId());
        if (st == null || st.state() == SyncApexStatePacket.STATE_NONE) return;

        PoseStack ps = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        float partial = event.getPartialTick();
        float height = entity.getBbHeight() + 0.45F;
        float radius = Math.max(0.42F, entity.getBbWidth() * 0.55F);
        float time = (entity.tickCount + partial) * 0.14F;

        ps.pushPose();
        ps.translate(0.0F, height, 0.0F);

        if (st.state() == SyncApexStatePacket.STATE_KNOCKOUT) {
            // 5 orbiting golden stars spinning smoothly around the creature's head
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(STAR_TEX));
            for (int i = 0; i < 5; i++) {
                double ang = time + (i * Math.PI * 2.0 / 5.0);
                float sx = (float) (Math.cos(ang) * radius);
                float sz = (float) (Math.sin(ang) * radius);
                float sy = (float) (Math.sin(time * 2.0F + i) * 0.06F);

                ps.pushPose();
                ps.translate(sx, sy, sz);
                ps.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
                ps.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partial) * 12.0F + i * 72.0F));
                emitGoldenStarQuad(ps, vc, 0.17F);
                ps.popPose();
            }

            // Floating HUD prompt showing knockout seconds & DNA bottles collected (x/15)
            int secs = Math.max(0, st.ticksRemaining() / 20);
            String label = "KNOCKED OUT (" + secs + "s)  |  DNA: " + st.dnaExtracted() + "/15 [Use Glass Bottle]";
            drawBillboardText(ps, buffers, label, 0.32F, 0xFFFFE066);
        } else if (st.state() == SyncApexStatePacket.STATE_SPAWN_STUN) {
            int secs = Math.max(0, (st.ticksRemaining() + 19) / 20);
            String label = "APEX STUNNED — BACK AWAY (" + secs + "s)";
            drawBillboardText(ps, buffers, label, 0.25F, 0xFF77E9FA);
        }

        ps.popPose();
    }

    private static void emitGoldenStarQuad(PoseStack ps, VertexConsumer vc, float s) {
        PoseStack.Pose pose = ps.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        int light = LightTexture.FULL_BRIGHT;
        vc.vertex(m, -s, -s, 0).color(255, 224, 64, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m,  s, -s, 0).color(255, 224, 64, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m,  s,  s, 0).color(255, 245, 130, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, -s,  s, 0).color(255, 245, 130, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
    }

    private static void drawBillboardText(PoseStack ps, MultiBufferSource buffers, String text, float yOff, int color) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        ps.pushPose();
        ps.translate(0.0F, yOff, 0.0F);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.022F, -0.022F, 0.022F);
        float halfW = -font.width(text) / 2.0F;
        font.drawInBatch(text, halfW, 0, color, false, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0x88101820, LightTexture.FULL_BRIGHT);
        ps.popPose();
    }
}
