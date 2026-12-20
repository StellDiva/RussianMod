package ru.ruscraft;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Авторская интерактивная мебель РусКрафта. */
public final class Furniture {
    public static final Block SOFA = register("sofa", 2.0f, SoundType.WOOL);
    public static final Block ARMCHAIR = register("armchair", 2.0f, SoundType.WOOL);
    public static final Block FRIDGE = register("fridge", 3.0f, SoundType.METAL);
    public static final Block STOVE = register("stove", 3.0f, SoundType.METAL);
    public static final Block TV = register("tv", 2.0f, SoundType.METAL);
    public static final Block WASHER = register("washer", 3.0f, SoundType.METAL);
    public static final Block WARDROBE = register("wardrobe", 2.5f, SoundType.WOOD);
    public static final Block DRESSER = register("dresser", 2.0f, SoundType.WOOD);
    public static final Block TABLE = register("table", 2.0f, SoundType.WOOD);
    public static final Block CHAIR = register("chair", 2.0f, SoundType.WOOD);
    public static final Block COMPUTER = register("computer", 2.0f, SoundType.METAL);
    private static final Map<UUID, Integer> TV_CHANNEL = new HashMap<>();
    private static final Map<UUID, Long> FRIDGE_COOLDOWN = new HashMap<>();
    private static final Map<UUID, Boolean> WASHER_RUNNING = new HashMap<>();

    private Furniture() {}

    private static Block register(String name, float strength, SoundType sound) {
        ResourceKey<Block> bk = ResourceKey.create(Registries.BLOCK, RusCraft.id(name));
        Block block = new Block(BlockBehaviour.Properties.of().setId(bk).strength(strength).sound(sound));
        Registry.register(BuiltInRegistries.BLOCK, bk, block);
        ResourceKey<Item> ik = ResourceKey.create(Registries.ITEM, RusCraft.id(name));
        Registry.register(BuiltInRegistries.ITEM, ik, new BlockItem(block, new Item.Properties().setId(ik).useBlockDescriptionPrefix()));
        return block;
    }

    public static void init() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            Block block = level.getBlockState(hit.getBlockPos()).getBlock();
            if (block == SOFA) Msg.say(p, "[Диван] Ты уселся на диван. Комфорт +100, вставать теперь лень.", ChatFormatting.GOLD);
            else if (block == ARMCHAIR) Msg.say(p, "[Кресло] Кресло скрипнуло. Где-то заиграла заставка вечерних новостей.", ChatFormatting.YELLOW);
            else if (block == FRIDGE) fridge(p);
            else if (block == STOVE) stove(p);
            else if (block == TV) tv(p);
            else if (block == WASHER) washer(p);
            else if (block == WARDROBE) Msg.say(p, "[Шкаф] Гардероб открыт. Тут хранятся куртка на выход, тапочки и пакет с пакетами.", ChatFormatting.AQUA);
            else if (block == DRESSER) Msg.say(p, "[Комод] Ящик открыт: носки, документы и загадочная кнопка от телевизора.", ChatFormatting.GRAY);
            else if (block == TABLE) Msg.say(p, "[Стол] На столе лежит квитанция ЖКХ. Настроение -20.", ChatFormatting.RED);
            else if (block == CHAIR) Msg.say(p, "[Стул] Ты присел. Стул выдержал проверку ГОСТа.", ChatFormatting.GREEN);
            else if (block == COMPUTER) computer(p);
            else return InteractionResult.PASS;
            return InteractionResult.SUCCESS;
        });
    }

    private static void fridge(ServerPlayer p) {
        long now = p.level().getGameTime();
        long ready = FRIDGE_COOLDOWN.getOrDefault(p.getUUID(), 0L);
        if (now < ready) {
            Msg.say(p, "[Холодильник] Там только свет и вчерашняя кастрюля. Загляни попозже.", ChatFormatting.GRAY);
            return;
        }
        int balance = ModData.get(p, ModData.RUBLES);
        if (balance < 25) {
            Msg.say(p, "[Холодильник] Купи продукты хотя бы на 25 ₽. Магазин за углом.", ChatFormatting.RED);
            return;
        }
        ModData.add(p, ModData.RUBLES, -25);
        p.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.SHAURMA, 1));
        FRIDGE_COOLDOWN.put(p.getUUID(), now + 1200);
        Msg.say(p, "[Холодильник] Ты купил шаурму из морозилки за 25 ₽. Срок годности: не спрашивай.", ChatFormatting.GREEN);
    }

    private static void stove(ServerPlayer p) {
        int price = 50;
        int balance = ModData.get(p, ModData.RUBLES);
        if (balance < price) {
            Msg.say(p, "[Плита] Для готовки нужны продукты на 50 ₽. Зарплата сама себя не заработает.", ChatFormatting.RED);
            return;
        }
        ModData.add(p, ModData.RUBLES, -price);
        p.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.SHAURMA, 1));
        Msg.say(p, "[Плита] Шаурма готова! -50 ₽. Шеф-повар: ты. СанПиН: не спрашивай.", ChatFormatting.GOLD);
    }

    private static void tv(ServerPlayer p) {
        int channel = TV_CHANNEL.merge(p.getUUID(), 1, (oldValue, one) -> oldValue % 5 + 1);
        String[] shows = {"Новости: цены снова удивили", "Реклама шаурмы — 15 минут без перерыва", "Ток-шоу «Кто съел котлеты?»", "Мемы района: кот в панельке", "Срочно: сосед опять сверлит"};
        Msg.say(p, "[Телевизор, канал " + channel + "] " + shows[channel - 1], ChatFormatting.LIGHT_PURPLE);
    }

    private static void washer(ServerPlayer p) {
        boolean running = !WASHER_RUNNING.getOrDefault(p.getUUID(), false);
        WASHER_RUNNING.put(p.getUUID(), running);
        Msg.say(p, running ? "[Стиралка] Стирка запущена. Режим: «Быстро, пока никто не видит»." : "[Стиралка] Стирка остановлена. Носок снова один.", ChatFormatting.AQUA);
    }

    private static void computer(ServerPlayer p) {
        Msg.say(p, "[Компьютер] Рабочий стол: Банк / Магазин / Биржа труда / Мемы. Баланс: " + Msg.rub(ModData.get(p, ModData.RUBLES)) + ". Команды: /bank, /shop, /job list.", ChatFormatting.GREEN);
    }
}
