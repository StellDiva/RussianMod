package ru.ruscraft;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Магазин «Шестёрочка». */
public final class Shop {
    private static final int BAG_PRICE = 5;

    private record Good(String key, String id, int price, String title) {
    }

    private static final Good[] GOODS = {
            new Good("hleb", "minecraft:bread", 25, "Хлеб «Бородинский»"),
            new Good("kolbasa", "minecraft:cooked_porkchop", 60, "Колбаса «Докторская»"),
            new Good("semki", "ruscraft:semki", 30, "Семки"),
            new Good("pivas", "ruscraft:pivas", 80, "Пивас «Жигулёвское»"),
            new Good("shaurma", "ruscraft:shaurma", 150, "Шаурма «У Ашота»"),
            new Good("bich", "minecraft:mushroom_stew", 40, "Бич-пакет (лапша)")
    };

    private static String saleKey = "";
    private static int salePct = 0;

    private Shop() {
    }

    public static void rollSale() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        saleKey = GOODS[r.nextInt(GOODS.length)].key();
        salePct = r.nextInt(10, 41);
    }

    public static String saleText() {
        for (Good g : GOODS) {
            if (g.key().equals(saleKey)) {
                return "Акция в Шестёрочке: " + g.title() + " -" + salePct + "%! (по карте, которой у тебя нет)";
            }
        }
        return "";
    }

    private static int priceOf(Good g) {
        return g.key().equals(saleKey) ? Math.max(1, g.price() * (100 - salePct) / 100) : g.price();
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> buy = Commands.literal("buy");
        for (Good g : GOODS) {
            buy.then(Commands.literal(g.key())
                    .then(Commands.argument("kol", IntegerArgumentType.integer(1, 64))
                            .executes(c -> buy(c.getSource().getPlayerOrException(), g,
                                    IntegerArgumentType.getInteger(c, "kol")))));
        }
        d.register(Commands.literal("shop")
                .executes(c -> showList(c.getSource().getPlayerOrException()))
                .then(buy));
    }

    public static int showList(ServerPlayer p) {
        Msg.say(p, "=== Шестёрочка: «Ваш район — наши цены» ===", ChatFormatting.GOLD);
        for (Good g : GOODS) {
            Msg.say(p, g.title() + " — " + Msg.rub(priceOf(g)) + "   (/shop buy " + g.key() + " <кол-во>)", ChatFormatting.YELLOW);
        }
        String sale = saleText();
        if (!sale.isEmpty()) {
            Msg.say(p, sale, ChatFormatting.RED);
        }
        Msg.say(p, "Кассир: «" + Memes.pick(Memes.CASHIER) + "» (пакет +" + Msg.rub(BAG_PRICE) + ")", ChatFormatting.GRAY);
        return 1;
    }

    private static int buy(ServerPlayer p, Good g, int qty) {
        int total = priceOf(g) * qty + BAG_PRICE;
        int bal = ModData.get(p, ModData.RUBLES);
        if (bal < total) {
            Msg.say(p, "Нужно " + Msg.rub(total) + ", у тебя " + Msg.rub(bal) + ". Положи обратно. И не смотри на кассира.", ChatFormatting.RED);
            return 0;
        }
        if (!(p.level() instanceof ServerLevel level)) {
            return 0;
        }
        ModData.set(p, ModData.RUBLES, bal - total);
        RusEvents.runCommand(level, p.position(), "give " + p.getStringUUID() + " " + g.id() + " " + qty);
        Msg.say(p, "Купил: " + g.title() + " x" + qty + " за " + Msg.rub(total) + " (с пакетом). Спасибо, что выбрали нас!", ChatFormatting.GREEN);
        Quests.event(p, Quests.Type.BUY, qty);
        return 1;
    }
}
