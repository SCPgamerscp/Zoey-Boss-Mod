package com.zoeyboss.registry;

import com.zoeyboss.ZoeyBossMod;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

/**
 * 『葬る者のポーション』登録＆醸造レシピ管理。
 * - 通常（5分 / 6000t）: 奇妙なポーション + 葬送の朽眼
 * - 延長（12分 / 14400t）: 葬る者のポーション + レッドストーン
 * - 通常・スプラッシュ・残留・効能付きの矢すべてに自動対応。
 */
public final class ModPotions {
    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(ForgeRegistries.POTIONS, ZoeyBossMod.MOD_ID);

    public static final RegistryObject<Potion> UNDERTAKER = POTIONS.register("undertaker",
            () -> new Potion("undertaker",
                    new MobEffectInstance(ModEffects.UNDERTAKER_BLESSING.get(), 6000, 0))); // 5 min

    public static final RegistryObject<Potion> LONG_UNDERTAKER = POTIONS.register("long_undertaker",
            () -> new Potion("undertaker",
                    new MobEffectInstance(ModEffects.UNDERTAKER_BLESSING.get(), 14400, 0))); // 12 min

    public static void registerBrewingRecipes() {
        // Awkward Potion + Decayed Burial Eye -> Potion of the Undertaker (5 min)
        BrewingRecipeRegistry.addRecipe(new PotionMixRecipe(
                () -> Potions.AWKWARD,
                ModItems.DECAYED_BURIAL_EYE,
                UNDERTAKER));
        // Potion of the Undertaker (5 min) + Redstone -> Long Potion of the Undertaker (12 min)
        BrewingRecipeRegistry.addRecipe(new PotionMixRecipe(
                UNDERTAKER,
                () -> Items.REDSTONE,
                LONG_UNDERTAKER));
    }

    /**
     * NBTのポーション種別を厳密判定し、通常・スプラッシュ・残留ボトルの形状を維持したまま醸造するレシピ実装。
     */
    private static final class PotionMixRecipe implements IBrewingRecipe {
        private final Supplier<Potion> inputPotion;
        private final Supplier<Item> ingredient;
        private final Supplier<Potion> outputPotion;

        private PotionMixRecipe(Supplier<Potion> inputPotion, Supplier<Item> ingredient, Supplier<Potion> outputPotion) {
            this.inputPotion = inputPotion;
            this.ingredient = ingredient;
            this.outputPotion = outputPotion;
        }

        private static boolean isPotionBottle(ItemStack stack) {
            return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
        }

        @Override
        public boolean isInput(ItemStack input) {
            return isPotionBottle(input) && PotionUtils.getPotion(input) == this.inputPotion.get();
        }

        @Override
        public boolean isIngredient(ItemStack stack) {
            return stack.is(this.ingredient.get());
        }

        @Override
        public ItemStack getOutput(ItemStack input, ItemStack stack) {
            if (!isInput(input) || !isIngredient(stack)) {
                return ItemStack.EMPTY;
            }
            ItemStack out = new ItemStack(input.getItem());
            PotionUtils.setPotion(out, this.outputPotion.get());
            return out;
        }
    }

    private ModPotions() {}
}
