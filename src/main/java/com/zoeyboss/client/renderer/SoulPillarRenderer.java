package com.zoeyboss.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.SoulPillarEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 蒼炎の火柱（ソウル・ノヴァ・チェイン）3Dレンダラー。
 * 足元の回転ゴシック魔法陣と、噴出時の二重回転蒼炎柱（高さ12m）を描画する。
 */
public class SoulPillarRenderer extends EntityRenderer<SoulPillarEntity> {
    private static final ResourceLocation CIRCLE_TEX =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/gothic_circle.png");
    private static final ResourceLocation ORB_TEX =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/glow_orb.png");

    public SoulPillarRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(SoulPillarEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(SoulPillarEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        float age = entity.getPillarAge() + partialTick;
        float delay = Math.max(1.0F, entity.getEruptDelay());
        float radius = entity.getRadius();

        float alphaFade = 1.0F;
        if (age > delay + 14.0F) {
            alphaFade = Math.max(0.0F, 1.0F - (age - (delay + 14.0F)) / 6.0F);
        }
        if (alphaFade <= 0.02F) return;

        // 1. Rotating gothic magic circle on the ground
        poseStack.pushPose();
        poseStack.translate(0.0, 0.08, 0.0);
        float circleScale = age < delay ? radius * (0.45F + 0.65F * (age / delay)) : radius * 1.15F;
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 9.0F));
        VertexConsumer cvc = buffer.getBuffer(RenderType.entityTranslucentEmissive(CIRCLE_TEX));
        PoseStack.Pose cPose = poseStack.last();
        Matrix4f cm = cPose.pose();
        Matrix3f cn = cPose.normal();
        int ca = (int) (230 * alphaFade);
        drawFlatDisc(cvc, cm, cn, circleScale, 85, 232, 255, ca);
        poseStack.popPose();

        // 2. Erupting twin rotating octagonal soul-flame pillar (height up to 12 blocks)
        if (age >= delay) {
            float eruptProg = Math.min(1.0F, (age - delay) / 3.0F);
            float height = 12.0F * eruptProg;
            float outerR = radius * 0.88F * (0.85F + 0.15F * (float) Math.sin(age * 0.8F));
            float innerR = radius * 0.44F;

            VertexConsumer pvc = buffer.getBuffer(RenderType.entityTranslucentEmissive(ORB_TEX));

            // Outer translucent cyan flame sheath
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(age * 16.0F));
            drawCylinder(pvc, poseStack.last().pose(), poseStack.last().normal(),
                    outerR, outerR * 0.65F, height, 8, 65, 215, 255, (int) (140 * alphaFade));
            poseStack.popPose();

            // Inner bright white-cyan core
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-age * 24.0F));
            drawCylinder(pvc, poseStack.last().pose(), poseStack.last().normal(),
                    innerR, innerR * 0.5F, height * 1.05F, 6, 210, 252, 255, (int) (220 * alphaFade));
            poseStack.popPose();
        }

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void drawFlatDisc(VertexConsumer vc, Matrix4f m, Matrix3f n, float s,
                                     int r, int g, int b, int a) {
        vc.vertex(m, -s, 0, -s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, -s, 0,  s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m,  s, 0,  s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m,  s, 0, -s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();

        vc.vertex(m,  s, 0, -s).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
        vc.vertex(m,  s, 0,  s).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
        vc.vertex(m, -s, 0,  s).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
        vc.vertex(m, -s, 0, -s).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
    }

    private static void drawCylinder(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                     float rBot, float rTop, float h, int segs,
                                     int r, int g, int b, int a) {
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2.0 * i / segs;
            double a1 = Math.PI * 2.0 * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            // Outside
            vc.vertex(m, c0 * rBot, 0, s0 * rBot).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c0, 0, s0).endVertex();
            vc.vertex(m, c1 * rBot, 0, s1 * rBot).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c1, 0, s1).endVertex();
            vc.vertex(m, c1 * rTop, h, s1 * rTop).color(r, g, b, a / 2).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c1, 0, s1).endVertex();
            vc.vertex(m, c0 * rTop, h, s0 * rTop).color(r, g, b, a / 2).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c0, 0, s0).endVertex();
            // Inside
            vc.vertex(m, c0 * rTop, h, s0 * rTop).color(r, g, b, a / 2).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c0, 0, -s0).endVertex();
            vc.vertex(m, c1 * rTop, h, s1 * rTop).color(r, g, b, a / 2).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c1, 0, -s1).endVertex();
            vc.vertex(m, c1 * rBot, 0, s1 * rBot).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c1, 0, -s1).endVertex();
            vc.vertex(m, c0 * rBot, 0, s0 * rBot).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c0, 0, -s0).endVertex();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(SoulPillarEntity entity) {
        return CIRCLE_TEX;
    }
}
