package com.zoeyboss.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.CrimsonStitchZoneEntity;
import com.zoeyboss.entity.StainedShardProjectileEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 鬼火（二重発光核）・彩硝子弾（鋭利な3D結晶ダイヤモンド）・流星・ゴシック魔法陣用の軽量3D発光レンダラー。
 * すべて影描画オフ(shadowRadius=0)で大量弾幕時でも高FPSを維持する。
 */
public class SimpleOrbRenderer<T extends Entity> extends EntityRenderer<T> {
    public enum Shape {
        DUAL_ORB,
        CRYSTAL_SHARD,
        GOTHIC_CIRCLE
    }

    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/glow_orb.png");
    private static final ResourceLocation CIRCLE_TEX =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/gothic_circle.png");

    private final float scale;
    private final int r, g, b;
    private final Shape shape;

    public SimpleOrbRenderer(EntityRendererProvider.Context context, float scale, int r, int g, int b, Shape shape) {
        super(context);
        this.scale = scale;
        this.r = r;
        this.g = g;
        this.b = b;
        this.shape = shape;
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        int cr = this.r, cg = this.g, cb = this.b;
        if (entity instanceof StainedShardProjectileEntity shard) {
            Vector3f rgb = shard.getRgb();
            cr = (int) (rgb.x * 255);
            cg = (int) (rgb.y * 255);
            cb = (int) (rgb.z * 255);
        } else if (entity instanceof CrimsonStitchZoneEntity zone) {
            if (zone.getMode() == 1) {
                cr = 75; cg = 228; cb = 255; // Soul-flame restitch bomb
            } else if (zone.getMode() == 2) {
                // Shifting stained-glass hues for Stained Cathedral portals
                float h = ((entity.tickCount + partialTick) * 0.08F) % 3.0F;
                if (h < 1.0F) { cr = 185; cg = 65; cb = 250; }
                else if (h < 2.0F) { cr = 65; cg = 155; cb = 255; }
                else { cr = 250; cg = 45; cb = 80; }
            }
        }

        poseStack.pushPose();
        float t = entity.tickCount + partialTick;

        switch (this.shape) {
            case GOTHIC_CIRCLE -> renderGothicCircle(entity, t, poseStack, buffer, cr, cg, cb);
            case CRYSTAL_SHARD -> renderCrystalShard(entity, t, poseStack, buffer, cr, cg, cb);
            case DUAL_ORB -> renderDualOrb(t, poseStack, buffer, cr, cg, cb);
        }

        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    private void renderGothicCircle(T entity, float t, PoseStack poseStack, MultiBufferSource buffer,
                                    int cr, int cg, int cb) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(CIRCLE_TEX));
        boolean verticalPortal = entity instanceof CrimsonStitchZoneEntity z && z.getMode() == 2;

        if (verticalPortal) {
            CrimsonStitchZoneEntity zone = (CrimsonStitchZoneEntity) entity;
            Vec3 aim = zone.getAimTarget().subtract(zone.position());
            if (aim.lengthSqr() > 1e-4) {
                Vec3 dir = aim.normalize();
                Quaternionf q = new Quaternionf().rotationTo(
                        new Vector3f(0.0F, 1.0F, 0.0F),
                        new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
                poseStack.mulPose(q);
            }
            float s = 1.9F * (0.92F + 0.1F * (float) Math.sin(t * 0.6F));
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 9.0F));
            drawDoubleDisc(vc, poseStack.last().pose(), poseStack.last().normal(), s, cr, cg, cb, 220);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-t * 14.0F));
            drawDoubleDisc(vc, poseStack.last().pose(), poseStack.last().normal(), s * 0.62F, 255, 235, 255, 210);
            poseStack.popPose();
        } else {
            float pulse = this.scale * (0.92F + 0.1F * (float) Math.sin(t * 0.55F));
            poseStack.translate(0.0, 0.07, 0.0);

            // Outer rotating gothic ring
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(t * 6.5F));
            drawDoubleDisc(vc, poseStack.last().pose(), poseStack.last().normal(), pulse, cr, cg, cb, 225);
            poseStack.popPose();

            // Inner counter-rotating bright core ring
            poseStack.pushPose();
            poseStack.translate(0.0, 0.03, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(-t * 11.0F));
            drawDoubleDisc(vc, poseStack.last().pose(), poseStack.last().normal(), pulse * 0.58F,
                    Math.min(255, cr + 60), Math.min(255, cg + 60), Math.min(255, cb + 60), 210);
            poseStack.popPose();
        }
    }

    private void renderCrystalShard(T entity, float t, PoseStack poseStack, MultiBufferSource buffer,
                                    int cr, int cg, int cb) {
        Vec3 mov = entity.getDeltaMovement();
        poseStack.translate(0.0, 0.2, 0.0);
        if (mov.lengthSqr() > 1e-4) {
            Vec3 dir = mov.normalize();
            Quaternionf rot = new Quaternionf().rotationTo(
                    new Vector3f(0.0F, 1.0F, 0.0F),
                    new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
            poseStack.mulPose(rot);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(t * 22.0F));

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        Matrix4f m = poseStack.last().pose();
        Matrix3f n = poseStack.last().normal();

        float w = this.scale * 0.42F;
        float lFront = this.scale * 1.45F;
        float lBack = this.scale * 0.85F;
        // Colored outer diamond crystal
        drawDiamond(vc, m, n, w, lFront, lBack, cr, cg, cb, 230);
        // Bright white inner core
        drawDiamond(vc, m, n, w * 0.45F, lFront * 0.72F, lBack * 0.65F, 255, 255, 255, 240);
    }

    private void renderDualOrb(float t, PoseStack poseStack, MultiBufferSource buffer, int cr, int cg, int cb) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        poseStack.translate(0.0, this.scale * 0.6, 0.0);

        // Inner bright white-tinted spinning diamond core
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(t * 18.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(t * 11.0F));
        float inner = this.scale * 0.32F;
        drawDiamond(vc, poseStack.last().pose(), poseStack.last().normal(), inner, inner * 1.3F, inner * 1.3F,
                235, 252, 255, 245);
        poseStack.popPose();

        // Outer translucent colored glowing halo
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-t * 12.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(t * 9.0F));
        float outer = this.scale * 0.54F;
        drawDiamond(vc, poseStack.last().pose(), poseStack.last().normal(), outer, outer * 1.15F, outer * 1.15F,
                cr, cg, cb, 155);
        poseStack.popPose();
    }

    private static void drawDoubleDisc(VertexConsumer vc, Matrix4f m, Matrix3f n, float s,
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

    private static void drawDiamond(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                    float w, float yTop, float yBot, int r, int g, int b, int a) {
        float[] px = { w, 0, -w, 0 };
        float[] pz = { 0, w, 0, -w };
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            // Upper pyramid face (degenerate quad with apex repeated)
            vc.vertex(m, px[i], 0, pz[i]).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, px[j], 0, pz[j]).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, 0, yTop, 0).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, 0, yTop, 0).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            // Lower pyramid face
            vc.vertex(m, px[j], 0, pz[j]).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
            vc.vertex(m, px[i], 0, pz[i]).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
            vc.vertex(m, 0, -yBot, 0).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
            vc.vertex(m, 0, -yBot, 0).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, 0, -1, 0).endVertex();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return this.shape == Shape.GOTHIC_CIRCLE ? CIRCLE_TEX : WHITE_TEX;
    }
}
