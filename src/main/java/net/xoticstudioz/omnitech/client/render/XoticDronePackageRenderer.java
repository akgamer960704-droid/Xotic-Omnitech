package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.entity.XoticDronePackageEntity;

public class XoticDronePackageRenderer extends EntityRenderer<XoticDronePackageEntity> {
    private static final ResourceLocation PKG_TEX =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/entity/xotic_drone_package.png");

    public XoticDronePackageRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.45F;
    }

    @Override
    public void render(XoticDronePackageEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entityYaw));

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(PKG_TEX));
        ObjEntityMesh.get("xotic_drone_package_body").render(poseStack, vc, packedLight);

        // Hinged lid opening around exact Blockbench origin [0, 4.2, 5.2] -> (0, 0.2625, 0.325)
        float openProgress = entity.isOpening() ? Mth.clamp((entity.getLidTicks() + partialTick) / 14.0F, 0.0F, 1.0F) : 0.0F;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.2625F, 0.325F);
        poseStack.mulPose(Axis.XP.rotationDegrees(openProgress * 105.0F));
        ObjEntityMesh.get("xotic_drone_package_lid").render(poseStack, vc, packedLight);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(XoticDronePackageEntity entity) {
        return PKG_TEX;
    }
}
