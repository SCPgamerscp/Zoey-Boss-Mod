package com.zoeyboss.client.renderer;

import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.ZoeyAfterimageEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 蒼い半透明ホログラム残像（アンデッド・ワルツ）用 GeckoLib レンダラー。
 * ゾーイ本体のハイポリモデルを蒼発光ホログラムとして描画する。
 */
public class ZoeyAfterimageRenderer extends GeoEntityRenderer<ZoeyAfterimageEntity> {
    private static final ResourceLocation MODEL_RES =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "geo/entity/zoey_undead_princess.geo.json");
    private static final ResourceLocation TEX_RES =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/zoey_undead_princess_phase2.png");
    private static final ResourceLocation ANIM_RES =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "animations/entity/zoey_undead_princess.animation.json");

    public ZoeyAfterimageRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(ZoeyAfterimageEntity animatable) {
                return MODEL_RES;
            }

            @Override
            public ResourceLocation getTextureResource(ZoeyAfterimageEntity animatable) {
                return TEX_RES;
            }

            @Override
            public ResourceLocation getAnimationResource(ZoeyAfterimageEntity animatable) {
                return ANIM_RES;
            }
        });
        this.shadowRadius = 0.0F;
    }

    @Override
    public RenderType getRenderType(ZoeyAfterimageEntity animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucentEmissive(texture);
    }

    @Override
    public Color getRenderColor(ZoeyAfterimageEntity animatable, float partialTick, int packedLight) {
        float age = animatable.getCloneAge() + partialTick;
        float maxLife = Math.max(10.0F, animatable.getMaxLife());
        float alpha = 0.62F;
        if (age < 6.0F) {
            alpha *= (age / 6.0F);
        } else if (age > maxLife - 8.0F) {
            alpha *= Math.max(0.0F, (maxLife - age) / 8.0F);
        }
        return Color.ofRGBA(0.35F, 0.90F, 1.0F, Math.max(0.05F, alpha));
    }
}
