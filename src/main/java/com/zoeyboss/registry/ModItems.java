package com.zoeyboss.registry;

import com.zoeyboss.ZoeyBossMod;
import com.zoeyboss.item.DecayedBurialEyeItem;
import com.zoeyboss.item.GoldenRottenFleshItem;
import com.zoeyboss.item.OldSewingNeedleItem;
import com.zoeyboss.item.PrincessBandageItem;
import com.zoeyboss.item.RuinedChapelCoreItem;
import com.zoeyboss.item.SoulflameSilverNeedleItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ZoeyBossMod.MOD_ID);

    public static final RegistryObject<Item> CHAPEL_ALTAR = ITEMS.register("chapel_altar",
            () -> new BlockItem(ModBlocks.CHAPEL_ALTAR.get(), new Item.Properties().rarity(Rarity.RARE).fireResistant()));

    public static final RegistryObject<Item> DECAYED_BURIAL_EYE = ITEMS.register("decayed_burial_eye",
            () -> new DecayedBurialEyeItem(new Item.Properties().stacksTo(64).rarity(Rarity.RARE)));

    public static final RegistryObject<Item> GOLDEN_ROTTEN_FLESH = ITEMS.register("golden_rotten_flesh",
            () -> new GoldenRottenFleshItem(new Item.Properties().stacksTo(64).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> OLD_SEWING_NEEDLE = ITEMS.register("old_sewing_needle",
            () -> new OldSewingNeedleItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final RegistryObject<Item> PRINCESS_BANDAGE = ITEMS.register("princess_bandage",
            () -> new PrincessBandageItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<Item> SOULFLAME_SILVER_NEEDLE = ITEMS.register("soulflame_silver_needle",
            () -> new SoulflameSilverNeedleItem(new Item.Properties().durability(3200).rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<Item> RUINED_CHAPEL_CORE = ITEMS.register("ruined_chapel_core",
            () -> new RuinedChapelCoreItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<Item> ZOEY_SPAWN_EGG = ITEMS.register("zoey_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ZOEY, 0xCED4DE, 0xCC1C2C, new Item.Properties()));

    private ModItems() {}
}
