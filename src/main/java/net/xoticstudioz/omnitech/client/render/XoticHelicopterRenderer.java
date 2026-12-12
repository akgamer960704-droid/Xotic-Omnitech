package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.entity.XoticHelicopterEntity;

public class XoticHelicopterRenderer extends EntityRenderer<XoticHelicopterEntity> {
    private static final ResourceLocation HELI_TEX =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/entity/xotic_helicopter.png");
    private static final ResourceLocation CONTAINER_TEX =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/entity/xotic_helicopter_container.png");
    private static final ResourceLocation CAGE_TEX =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/entity/xotic_helicopter_cage_large.png");

    // Exact 4 Helicopter belly grapple clamp coordinates (pixels / 16)
    private static final float[][] BELLY_CLAMPS = new float[][]{
            { 0.225F, 0.5959F, -0.575F}, // LF
            {-0.225F, 0.5959F, -0.575F}, // RF
            { 0.225F, 0.5959F,  0.575F}, // LR
            {-0.225F, 0.5959F,  0.575F}  // RR
    };

    // Exact 4 Item Container top grapple bars (vertical alignment)
    private static final float[][] CONTAINER_BARS = new float[][]{
            { 0.225F, 0.57625F, -0.575F},
            {-0.225F, 0.57625F, -0.575F},
            { 0.225F, 0.57625F,  0.575F},
            {-0.225F, 0.57625F,  0.575F}
    };

    // Exact 4 Creature Cage corner hoist shackles (angled bridle alignment)
    private static final float[][] CAGE_SHACKLES = new float[][]{
            { 0.63825F, 1.51656F, -1.15575F},
            {-0.63825F, 1.51656F, -1.15575F},
            { 0.63825F, 1.51656F,  1.15575F},
            {-0.63825F, 1.51656F,  1.15575F}
    };

    public XoticHelicopterRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 2.0F;
    }

    @Override
    public boolean shouldRender(XoticHelicopterEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        // Always render when in view distance so long build-height winch chains & hanging cargo never frustum-cull
        return true;
    }

    @Override
    public void render(XoticHelicopterEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entityYaw));

        int light = Math.max(packedLight, LightTexture.FULL_BRIGHT);
        VertexConsumer heliVc = buffers.getBuffer(RenderType.entityCutoutNoCull(HELI_TEX));

        // 1. Unaltered Helicopter fuselage
        ObjEntityMesh.get("xotic_helicopter_body").render(poseStack, heliVc, light);

        // 2. Main Rotor spinning around [0, 32.4, -1.2] -> (0, 2.025, -0.075)
        float mainAngle = (entity.mainRotorAngle + partialTick * 34.0F) % 360.0F;
        poseStack.pushPose();
        poseStack.translate(0.0F, 2.025F, -0.075F);
        poseStack.mulPose(Axis.YP.rotationDegrees(mainAngle));
        ObjEntityMesh.get("xotic_helicopter_main_rotor").render(poseStack, heliVc, light);
        poseStack.popPose();

        // 3. Tail Rotor spinning around [0, 22.4, 47.4] -> (0, 1.40, 2.9625)
        float tailAngle = (entity.tailRotorAngle + partialTick * 62.0F) % 360.0F;
        poseStack.pushPose();
        poseStack.translate(0.0F, 1.40F, 2.9625F);
        poseStack.mulPose(Axis.XP.rotationDegrees(tailAngle));
        ObjEntityMesh.get("xotic_helicopter_tail_rotor").render(poseStack, heliVc, light);
        poseStack.popPose();

        // 4. Custom 3D Steel Winch Chains & Suspended Cargo Container / Creature Cage
        float winchLen = entity.getWinchLength();
        boolean isCage = entity.isCreatureCage();
        if (winchLen > 0.1F) {
            float cargoAttachY = isCage ? 1.51656F : 0.57625F;
            float cargoBaseY = 0.5959F - winchLen - cargoAttachY;
            float[][] lowerAnchors = isCage ? CAGE_SHACKLES : CONTAINER_BARS;

            for (int i = 0; i < 4; i++) {
                float[] top = BELLY_CLAMPS[i];
                float lx = entity.isCarryingCargo() ? lowerAnchors[i][0] : top[0];
                float ly = entity.isCarryingCargo() ? (cargoBaseY + lowerAnchors[i][1]) : (0.5959F - winchLen);
                float lz = entity.isCarryingCargo() ? lowerAnchors[i][2] : top[2];

                WinchChainRenderer.renderChain(poseStack, buffers, light,
                        top[0], top[1], top[2],
                        lx, ly, lz);
            }

            if (entity.isCarryingCargo()) {
                poseStack.pushPose();
                poseStack.translate(0.0F, cargoBaseY, 0.0F);
                if (isCage) {
                    VertexConsumer cageVc = buffers.getBuffer(RenderType.entityCutoutNoCull(CAGE_TEX));
                    ObjEntityMesh.get("xotic_helicopter_cage_large").render(poseStack, cageVc, light);
                } else {
                    VertexConsumer contVc = buffers.getBuffer(RenderType.entityCutoutNoCull(CONTAINER_TEX));
                    ObjEntityMesh.get("xotic_helicopter_container").render(poseStack, contVc, light);
                }
                poseStack.popPose();
            }
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(XoticHelicopterEntity entity) {
        return HELI_TEX;
    }
}
