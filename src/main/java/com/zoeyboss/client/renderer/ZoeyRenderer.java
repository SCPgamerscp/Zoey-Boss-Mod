package com.zoeyboss.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.client.model.ZoeyModel;
import com.zoeyboss.entity.ZoeyEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class ZoeyRenderer extends GeoEntityRenderer<ZoeyEntity> {
    private static final ResourceLocation GLOW_TEX =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/glow_orb.png");

    public ZoeyRenderer(EntityRendererProvider.Context context) {
        super(context, new ZoeyModel());
        this.shadowRadius = 0.55F;

        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, ZoeyEntity animatable, BakedGeoModel bakedModel,
                               RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                               float partialTick, int packedLight, int packedOverlay) {
                if (animatable.isStunned()) {
                    return;
                }
                super.render(poseStack, animatable, bakedModel, renderType, bufferSource, buffer,
                        partialTick, packedLight, packedOverlay);
            }
        });
    }

    @Override
    public void render(ZoeyEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);

        // Render glowing translucent 3D phantom bell hovering above Zoey during 『デス・ベル』
        if (entity.isRingingBell() && entity.isAlive() && !entity.isStunned()) {
            renderPhantomBell(entity, partialTick, poseStack, bufferSource);
        }
    }

    private static void renderPhantomBell(ZoeyEntity entity, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource) {
        float t = entity.tickCount + partialTick;
        float swing = (float) Math.sin(t * 0.55F) * 22.0F;

        poseStack.pushPose();
        poseStack.translate(0.0, 3.35 + Math.sin(t * 0.2F) * 0.12, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(t * 3.5F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(swing));

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEX));
        Matrix4f m = poseStack.last().pose();
        Matrix3f n = poseStack.last().normal();

        // Gothic bell dome & flared skirt (8-sided hollow glowing cyan-purple silhouette)
        drawBellRing(vc, m, n, 0.18F, 0.42F, 0.55F, 0.88F, 120, 225, 255, 195);
        drawBellRing(vc, m, n, 0.42F, 0.62F, 0.05F, 0.55F, 90, 200, 255, 175);
        drawBellRing(vc, m, n, 0.62F, 0.82F, -0.35F, 0.05F, 185, 80, 255, 195);
        // Crimson clapper inside the bell
        drawBellRing(vc, m, n, 0.12F, 0.06F, -0.55F, -0.15F, 255, 45, 85, 240);

        poseStack.popPose();
    }

    private static void drawBellRing(VertexConsumer vc, Matrix4f m, Matrix3f n,
                                     float rTop, float rBot, float yBot, float yTop,
                                     int r, int g, int b, int a) {
        int segs = 8;
        for (int i = 0; i < segs; i++) {
            double a0 = Math.PI * 2.0 * i / segs;
            double a1 = Math.PI * 2.0 * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            // Outer face
            vc.vertex(m, c0 * rBot, yBot, s0 * rBot).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c0, 0, s0).endVertex();
            vc.vertex(m, c1 * rBot, yBot, s1 * rBot).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c1, 0, s1).endVertex();
            vc.vertex(m, c1 * rTop, yTop, s1 * rTop).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c1, 0, s1).endVertex();
            vc.vertex(m, c0 * rTop, yTop, s0 * rTop).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, c0, 0, s0).endVertex();
            // Inner face
            vc.vertex(m, c0 * rTop, yTop, s0 * rTop).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c0, 0, -s0).endVertex();
            vc.vertex(m, c1 * rTop, yTop, s1 * rTop).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c1, 0, -s1).endVertex();
            vc.vertex(m, c1 * rBot, yBot, s1 * rBot).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c1, 0, -s1).endVertex();
            vc.vertex(m, c0 * rBot, yBot, s0 * rBot).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(n, -c0, 0, -s0).endVertex();
        }
    }

    @Override
    protected float getDeathMaxRotation(ZoeyEntity animatable) {
        return 0.0F;
    }
}
