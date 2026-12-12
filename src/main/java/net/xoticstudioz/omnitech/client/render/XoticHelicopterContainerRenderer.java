package net.xoticstudioz.omnitech.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.xoticstudioz.omnitech.XoticOmnitechMod;
import net.xoticstudioz.omnitech.entity.XoticHelicopterContainerEntity;

public class XoticHelicopterContainerRenderer extends EntityRenderer<XoticHelicopterContainerEntity> {
    private static final ResourceLocation TEX =
            new ResourceLocation(XoticOmnitechMod.MOD_ID, "textures/entity/xotic_helicopter_container.png");

    public XoticHelicopterContainerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 1.1F;
    }

    @Override
    public void render(XoticHelicopterContainerEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        ObjEntityMesh.get("xotic_helicopter_container").render(poseStack, vc, packedLight);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(XoticHelicopterContainerEntity entity) {
        return TEX;
    }
}
