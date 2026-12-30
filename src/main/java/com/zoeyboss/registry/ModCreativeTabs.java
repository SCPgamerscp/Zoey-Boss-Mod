package com.zoeyboss.registry;

import com.zoeyboss.ZoeyBossMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ZoeyBossMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> ZOEY_TAB = CREATIVE_MODE_TABS.register("zoey_boss_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.zoey_boss"))
                    .icon(() -> new ItemStack(ModItems.OLD_SEWING_NEEDLE.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.ZOEY_SPAWN_EGG.get());
                        output.accept(ModItems.CHAPEL_ALTAR.get());
                        output.accept(ModItems.OLD_SEWING_NEEDLE.get());
                        output.accept(ModItems.SOULFLAME_SILVER_NEEDLE.get());
                        output.accept(ModItems.PRINCESS_BANDAGE.get());
                        output.accept(ModItems.RUINED_CHAPEL_CORE.get());
                        output.accept(ModItems.GOLDEN_ROTTEN_FLESH.get());
                        output.accept(ModItems.DECAYED_BURIAL_EYE.get());
                        output.accept(PotionUtils.setPotion(new ItemStack(Items.POTION), ModPotions.UNDERTAKER.get()));
                        output.accept(PotionUtils.setPotion(new ItemStack(Items.POTION), ModPotions.LONG_UNDERTAKER.get()));
                        output.accept(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), ModPotions.UNDERTAKER.get()));
                        output.accept(PotionUtils.setPotion(new ItemStack(Items.LINGERING_POTION), ModPotions.UNDERTAKER.get()));
                    })
                    .build());

    private ModCreativeTabs() {}
}
