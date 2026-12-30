package com.zoeyboss.client.model;

import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.entity.ZoeyEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

public class ZoeyModel extends DefaultedEntityGeoModel<ZoeyEntity> {
    private static final ResourceLocation TEX_PHASE1 =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/zoey_undead_princess.png");
    private static final ResourceLocation TEX_PHASE2 =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/zoey_undead_princess_phase2.png");
    private static final ResourceLocation TEX_STUNNED =
            new ResourceLocation(ZoeyBossMod.MOD_ID, "textures/entity/zoey_undead_princess_stunned.png");

    public ZoeyModel() {
        super(new ResourceLocation(ZoeyBossMod.MOD_ID, "zoey_undead_princess"), true);
    }

    @Override
    public ResourceLocation getTextureResource(ZoeyEntity animatable) {
        if (animatable.isStunned()) {
            return TEX_STUNNED;
        }
        if (animatable.isPhase2()) {
            return TEX_PHASE2;
        }
        return TEX_PHASE1;
    }
}
