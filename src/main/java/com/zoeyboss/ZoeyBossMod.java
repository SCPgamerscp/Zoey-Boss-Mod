package com.zoeyboss;

import com.zoeyboss.entity.ZoeyEntity;
import com.zoeyboss.registry.ModBlocks;
import com.zoeyboss.registry.ModCreativeTabs;
import com.zoeyboss.registry.ModEffects;
import com.zoeyboss.registry.ModEntities;
import com.zoeyboss.registry.ModItems;
import com.zoeyboss.registry.ModPotions;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import software.bernie.geckolib.GeckoLib;

import java.lang.reflect.Field;

@Mod(ZoeyBossMod.MOD_ID)
public class ZoeyBossMod {
    public static final String MOD_ID = "zoey_boss";

    public ZoeyBossMod() {
        GeckoLib.initialize();
        raiseArmorCap();
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.BLOCKS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModEffects.MOB_EFFECTS.register(modEventBus);
        ModPotions.POTIONS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::registerAttributes);
        modEventBus.addListener(this::commonSetup);
    }

    /**
     * バニラForge 1.20.1の Attributes.ARMOR 上限(30)を拡張し、ゾーイの防御力200が
     * サーバー計算・分析MOD（Jade/WTHIT等）の双方でそのまま200として扱われるようにする。
     */
    public static void raiseArmorCap() {
        if (Attributes.ARMOR instanceof RangedAttribute ranged && ranged.getMaxValue() < 2048.0D) {
            try {
                Field maxField = ObfuscationReflectionHelper.findField(RangedAttribute.class, "f_22308_");
                maxField.setAccessible(true);
                maxField.setDouble(ranged, 2048.0D);
            } catch (Exception ignored) {
                try {
                    Field maxField = RangedAttribute.class.getDeclaredField("maxValue");
                    maxField.setAccessible(true);
                    maxField.setDouble(ranged, 2048.0D);
                } catch (Exception ignoredAgain) {
                    // Fallback silently if another mod already replaced/locked the attribute
                }
            }
        }
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        raiseArmorCap();
        event.put(ModEntities.ZOEY.get(), ZoeyEntity.createAttributes().build());
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            raiseArmorCap();
            ModPotions.registerBrewingRecipes();
        });
    }
}
