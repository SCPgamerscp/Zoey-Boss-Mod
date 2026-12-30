package com.zoeyboss.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.StoneCoffinEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 落下して残留するゴシック石棺（コフィン・ドロップ）の3Dボックスレンダラー。
 */
public class StoneCoffinRenderer extends EntityRenderer<StoneCoffinEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/stone_coffin.png");

    public StoneCoffinRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.9F;
    }

    @Override
    public void render(StoneCoffinEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        // Slight shake right before collapse explosion (last 20 ticks of 100)
        if (entity.isLanded() && entity.getStayTicks() > 80) {
            float shake = (float) Math.sin((entity.tickCount + partialTick) * 1.8F) * 0.06F;
            poseStack.translate(shake, 0, -shake);
        }
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // Main heavy gothic coffin monolith (1.5 x 2.2 x 1.1) + lid overhang
        drawBox(poseStack, vc, -0.72F, 0.0F, -0.52F, 0.72F, 2.05F, 0.52F, packedLight);
        drawBox(poseStack, vc, -0.80F, 2.05F, -0.60F, 0.80F, 2.30F, 0.60F, packedLight);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void drawBox(PoseStack stack, VertexConsumer vc,
                                float x1, float y1, float z1, float x2, float y2, float z2, int light) {
        PoseStack.Pose pose = stack.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        // North (-Z)
        quad(vc, m, n, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 0, 0, -1, light);
        // South (+Z)
        quad(vc, m, n, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 0, 0, 1, light);
        // West (-X)
        quad(vc, m, n, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, -1, 0, 0, light);
        // East (+X)
        quad(vc, m, n, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1, 0, 0, light);
        // Up (+Y)
        quad(vc, m, n, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, 0, 1, 0, light);
        // Down (-Y)
        quad(vc, m, n, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 0, -1, 0, light);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float nx, float ny, float nz, int light) {
        vc.vertex(m, x1, y1, z1).color(255, 255, 255, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x2, y2, z2).color(255, 255, 255, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x3, y3, z3).color(255, 255, 255, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x4, y4, z4).color(255, 255, 255, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(StoneCoffinEntity entity) {
        return TEXTURE;
    }
}
