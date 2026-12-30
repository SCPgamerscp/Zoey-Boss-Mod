package com.zoeyboss.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.BloodNeedleEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 巨大な深紅の縫い針用 3D発光レンダラー（ブラッドニードル・レイン用）。
 * 鋭利な針先・金属質の軸・針穴と赤い糸のオーラを進行方向へ回転して描画する。
 */
public class BloodNeedleRenderer extends EntityRenderer<BloodNeedleEntity> {
    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/glow_orb.png");

    public BloodNeedleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(BloodNeedleEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Vec3 dir = entity.isLaunched() ? entity.getDeltaMovement() : entity.getAimVec();
        if (dir.lengthSqr() < 1e-5) {
            dir = new Vec3(0, -1, 0);
        } else {
            dir = dir.normalize();
        }

        poseStack.pushPose();
        poseStack.translate(0.0, 0.3, 0.0);

        Quaternionf rot = new Quaternionf().rotationTo(
                new Vector3f(0.0F, 1.0F, 0.0F),
                new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
        poseStack.mulPose(rot);

        // Spin gently around the needle's length axis
        float spin = (entity.tickCount + partialTick) * 16.0F;
        poseStack.mulPose(new Quaternionf().rotationY((float) Math.toRadians(spin)));

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();

        // Sharp needle tip pyramid: y from +0.55 to +1.35 (pointing toward target)
        drawTaperedPrism(vc, m, n, 0.10F, 0.0F, 0.55F, 1.35F, 255, 220, 230, 250);
        // Main glowing crimson shaft: y from -0.85 to +0.55
        drawTaperedPrism(vc, m, n, 0.095F, 0.10F, -0.85F, 0.55F, 240, 26, 56, 240);
        // Outer crimson aura sheath
        drawTaperedPrism(vc, m, n, 0.15F, 0.02F, -0.95F, 1.40F, 255, 32, 68, 95);
        // Needle eye pommel ring at -0.85..-1.20
        drawTaperedPrism(vc, m, n, 0.16F, 0.11F, -1.20F, -0.85F, 255, 70, 95, 220);

        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void drawTaperedPrism(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                         float rBot, float rTop, float yBot, float yTop,
                                         int r, int g, int b, int a) {
        // 4-sided diamond cross-section prism (lightweight & razor sharp)
        float[] bx = { rBot, 0, -rBot, 0 };
        float[] bz = { 0, rBot, 0, -rBot };
        float[] tx = { rTop, 0, -rTop, 0 };
        float[] tz = { 0, rTop, 0, -rTop };
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            vc.vertex(m, bx[i], yBot, bz[i]).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, bx[j], yBot, bz[j]).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, tx[j], yTop, tz[j]).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, tx[i], yTop, tz[i]).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(BloodNeedleEntity entity) {
        return WHITE_TEX;
    }
}
