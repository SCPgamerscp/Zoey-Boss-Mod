package com.zoeyboss.client;

import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.client.renderer.BloodNeedleRenderer;
import com.zoeyboss.client.renderer.CrimsonThreadRenderer;
import com.zoeyboss.client.renderer.SimpleOrbRenderer;
import com.zoeyboss.client.renderer.SoulPillarRenderer;
import com.zoeyboss.client.renderer.StoneCoffinRenderer;
import com.zoeyboss.client.renderer.ZoeyAfterimageRenderer;
import com.zoeyboss.client.renderer.ZoeyRenderer;
import com.zoeyboss.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ZoeyBossMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ZOEY.get(), ZoeyRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_WISP.get(),
                ctx -> new SimpleOrbRenderer<>(ctx, 0.52F, 90, 232, 255, SimpleOrbRenderer.Shape.DUAL_ORB));
        event.registerEntityRenderer(ModEntities.STAINED_SHARD.get(),
                ctx -> new SimpleOrbRenderer<>(ctx, 0.44F, 185, 85, 248, SimpleOrbRenderer.Shape.CRYSTAL_SHARD));
        event.registerEntityRenderer(ModEntities.STONE_COFFIN.get(), StoneCoffinRenderer::new);
        event.registerEntityRenderer(ModEntities.CRIMSON_STITCH_ZONE.get(),
                ctx -> new SimpleOrbRenderer<>(ctx, 2.7F, 245, 24, 58, SimpleOrbRenderer.Shape.GOTHIC_CIRCLE));
        event.registerEntityRenderer(ModEntities.REQUIEM_METEOR.get(),
                ctx -> new SimpleOrbRenderer<>(ctx, 0.92F, 85, 222, 255, SimpleOrbRenderer.Shape.DUAL_ORB));

        // v2.0.0 dedicated 3D VFX renderers
        event.registerEntityRenderer(ModEntities.BLOOD_NEEDLE.get(), BloodNeedleRenderer::new);
        event.registerEntityRenderer(ModEntities.CRIMSON_THREAD.get(), CrimsonThreadRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_PILLAR.get(), SoulPillarRenderer::new);
        event.registerEntityRenderer(ModEntities.ZOEY_AFTERIMAGE.get(), ZoeyAfterimageRenderer::new);
    }

    private ClientSetup() {}
}
