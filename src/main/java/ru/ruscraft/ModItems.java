package ru.ruscraft;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModItems {
    public static final Item SEMKI = food("semki", 2, 0.1f, false);
    public static final Item SHAURMA = food("shaurma", 8, 0.8f, false);
    public static final Item PIVAS = food("pivas", 3, 0.2f, true);
    public static final Block KAZINO = block("kazino");

    private static Item food(String name, int nutrition, float saturation, boolean alwaysEdible) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RusCraft.id(name));
        FoodProperties.Builder food = new FoodProperties.Builder()
                .nutrition(nutrition)
                .saturationModifier(saturation);
        if (alwaysEdible) {
            food.alwaysEdible();
        }
        Item item = new Item(new Item.Properties().setId(key).food(food.build()));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    private static Block block(String name) {
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, RusCraft.id(name));
        Block block = new Block(BlockBehaviour.Properties.of()
                .setId(blockKey)
                .strength(3.0f)
                .sound(SoundType.METAL)
                .lightLevel(state -> 7));
        Registry.register(BuiltInRegistries.BLOCK, blockKey, block);

        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, RusCraft.id(name));
        Registry.register(BuiltInRegistries.ITEM, itemKey,
                new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        return block;
    }

    /** Вызов нужен, чтобы статические поля загрузились и всё зарегистрировалось. */
    public static void init() {
    }
}
