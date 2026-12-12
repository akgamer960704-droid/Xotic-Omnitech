package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.entity.XoticDroneEntity;

public class XoticDroneRenderer extends EntityRenderer<XoticDroneEntity> {
    private static final ResourceLocation DRONE_TEX =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/entity/xotic_drone.png");
    private static final ResourceLocation PKG_TEX =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/entity/xotic_drone_package.png");

    public XoticDroneRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.85F;
    }

    @Override
    public void render(XoticDroneEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entityYaw));

        // Slight forward cruise tilt during approach/depart
        if (entity.getPhase() == 0 || entity.getPhase() == 3) {
            poseStack.mulPose(Axis.XP.rotationDegrees(6.0F));
        }

        // Fullbright boost so horizon drone LEDs & thruster rings stay visible at night
        int renderLight = Math.max(packedLight, LightTexture.FULL_BRIGHT);
        VertexConsumer droneVc = buffers.getBuffer(RenderType.entityCutoutNoCull(DRONE_TEX));

        // Unaltered drone fuselage
        ObjEntityMesh.get("xotic_drone_body").render(poseStack, droneVc, renderLight);

        // Counter-rotating 4 ducted fans at exact Blockbench pivots (pixels / 16)
        float spin = (entity.rotorAngle + partialTick * 48.0F) % 360.0F;
        renderRotor(poseStack, droneVc, renderLight, "xotic_drone_rotor_fl", 0.65F, 0.521875F, -0.55F, spin);
        renderRotor(poseStack, droneVc, renderLight, "xotic_drone_rotor_fr", -0.65F, 0.521875F, -0.55F, -spin);
        renderRotor(poseStack, droneVc, renderLight, "xotic_drone_rotor_bl", 0.65F, 0.521875F, 0.55F, -spin);
        renderRotor(poseStack, droneVc, renderLight, "xotic_drone_rotor_br", -0.65F, 0.521875F, 0.55F, spin);

        // Docked Passcode Package seated flush at local (0, 0, 0) in cargo_lock_bay
        if (entity.isCarryingPackage()) {
            VertexConsumer pkgVc = buffers.getBuffer(RenderType.entityCutoutNoCull(PKG_TEX));
            ObjEntityMesh.get("xotic_drone_package_body").render(poseStack, pkgVc, packedLight);
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.2625F, 0.325F);
            ObjEntityMesh.get("xotic_drone_package_lid").render(poseStack, pkgVc, packedLight);
            poseStack.popPose();
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    private static void renderRotor(PoseStack ps, VertexConsumer vc, int light, String mesh,
                                    float px, float py, float pz, float angle) {
        ps.pushPose();
        ps.translate(px, py, pz);
        ps.mulPose(Axis.YP.rotationDegrees(angle));
        ObjEntityMesh.get(mesh).render(ps, vc, light);
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(XoticDroneEntity entity) {
        return DRONE_TEX;
    }
}
