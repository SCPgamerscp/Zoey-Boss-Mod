package com.zoeyboss.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.CrimsonThreadEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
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
 * 3D発光する赤い糸レーザー斬撃レンダラー（スレッド・ラビリンス用）。
 * 予告フェーズは細く脈動する紅のレーザー糸、斬撃瞬間は白熱する極太閃光ビームとして描画する。
 */
public class CrimsonThreadRenderer extends EntityRenderer<CrimsonThreadEntity> {
    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/glow_orb.png");

    public CrimsonThreadRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(CrimsonThreadEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return true; // Long laser beam should stay visible even when origin is slightly off-screen
    }

    @Override
    public void render(CrimsonThreadEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Vec3 delta = entity.getEndPos().subtract(entity.position());
        float len = (float) delta.length();
        if (len < 0.05F) return;

        Vec3 dir = delta.scale(1.0 / len);
        float age = entity.getThreadAge() + partialTick;
        float delay = Math.max(1.0F, entity.getSlashDelay());

        float coreW, haloW;
        int cr, cg, cb, ca, hr, hg, hb, ha;

        if (age < delay) {
            float prog = age / delay;
            float pulse = 0.85F + 0.25F * (float) Math.sin(age * 1.4F);
            coreW = (0.025F + 0.025F * prog) * pulse;
            haloW = (0.065F + 0.055F * prog) * pulse;
            cr = 255; cg = (int) (140 + 115 * prog); cb = (int) (160 + 95 * prog); ca = 235;
            hr = 255; hg = 22; hb = 54; ha = (int) (110 + 95 * prog);
        } else {
            float slashProg = Math.min(1.0F, (age - delay) / 7.0F);
            float inv = 1.0F - slashProg;
            coreW = 0.24F * inv;
            haloW = 0.48F * inv;
            cr = 255; cg = 255; cb = 255; ca = (int) (255 * inv);
            hr = 255; hg = 28; hb = 68; ha = (int) (210 * inv);
        }

        if (ca <= 2 && ha <= 2) return;

        poseStack.pushPose();
        Quaternionf rot = new Quaternionf().rotationTo(
                new Vector3f(0.0F, 1.0F, 0.0F),
                new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
        poseStack.mulPose(rot);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();

        // Crossed double-sided quads for core and outer halo (visible from every angle)
        drawCrossBeam(vc, m, n, haloW, len, hr, hg, hb, ha);
        drawCrossBeam(vc, m, n, coreW, len, cr, cg, cb, ca);

        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void drawCrossBeam(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                      float w, float len, int r, int g, int b, int a) {
        // Plane X
        quadDouble(vc, m, n, -w, 0, 0, w, 0, 0, w, len, 0, -w, len, 0, r, g, b, a);
        // Plane Z
        quadDouble(vc, m, n, 0, 0, -w, 0, 0, w, 0, len, w, 0, len, -w, r, g, b, a);
    }

    private static void quadDouble(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                   float x1, float y1, float z1, float x2, float y2, float z2,
                                   float x3, float y3, float z3, float x4, float y4, float z4,
                                   int r, int g, int b, int a) {
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x2, y2, z2).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x3, y3, z3).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x4, y4, z4).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();

        vc.vertex(m, x4, y4, z4).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x3, y3, z3).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x2, y2, z2).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(CrimsonThreadEntity entity) {
        return WHITE_TEX;
    }
}
