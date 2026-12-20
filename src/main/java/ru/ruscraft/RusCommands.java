package ru.ruscraft;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class RusCommands {
    private static final long WORK_COOLDOWN_MS = 30_000L;
    private static final Map<UUID, Long> WORK_CD = new HashMap<>();

    private static final String[] JOBS = {
            "Раздавал листовки у метро",
            "Таксовал на ведре с болтами",
            "Грузил фуры на рынке",
            "Перепродал гараж, которого у тебя нет",
            "Работал курьером в -30",
            "Сделал «небольшую доработку» за ТЗ на 200 страниц",
            "Продавал огурцы с дачи у обочины",
            "Починил Дяде Вите «Жигули» за обещание"
    };

    private RusCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("rub")
                    .executes(c -> status(c.getSource().getPlayerOrException()))
                    .then(Commands.literal("shabashka")
                            .executes(c -> shabashka(c.getSource().getPlayerOrException()))));

            Jobs.register(dispatcher);
            Bank.register(dispatcher);
            Shop.register(dispatcher);
            Quests.register(dispatcher);
            Npcs.register(dispatcher);
            BossFight.register(dispatcher);
            CrimeAndPrison.register(dispatcher);

            dispatcher.register(loan("ipoteka", true));
            dispatcher.register(loan("mfo", false));

            LiteralArgumentBuilder<CommandSourceStack> rul = Commands.literal("ruletka");
            for (String color : new String[]{"krasnoe", "chernoe", "zero"}) {
                rul.then(Commands.literal(color)
                        .then(Commands.argument("stavka", IntegerArgumentType.integer(10, 1_000_000))
                                .executes(c -> Casino.roulette(
                                        c.getSource().getPlayerOrException(),
                                        color,
                                        IntegerArgumentType.getInteger(c, "stavka")))));
            }
            dispatcher.register(Commands.literal("kazino").then(rul));
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> loan(String name, boolean mortgage) {
        int min = mortgage ? 10_000 : 500;
        int max = mortgage ? 500_000 : 20_000;
        return Commands.literal(name)
                .executes(c -> status(c.getSource().getPlayerOrException()))
                .then(Commands.literal("status")
                        .executes(c -> status(c.getSource().getPlayerOrException())))
                .then(Commands.literal("take")
                        .then(Commands.argument("summa", IntegerArgumentType.integer(min, max))
                                .executes(c -> take(
                                        c.getSource().getPlayerOrException(),
                                        mortgage,
                                        IntegerArgumentType.getInteger(c, "summa")))))
                .then(Commands.literal("pay")
                        .then(Commands.argument("summa", IntegerArgumentType.integer(1))
                                .executes(c -> pay(
                                        c.getSource().getPlayerOrException(),
                                        mortgage,
                                        IntegerArgumentType.getInteger(c, "summa")))));
    }

    static int status(ServerPlayer p) {
        Msg.say(p, "=== Твоя финансовая реальность ===", ChatFormatting.GOLD);
        Msg.say(p, "Наличные: " + Msg.rub(ModData.get(p, ModData.RUBLES)), ChatFormatting.GREEN);
        Msg.say(p, "Ипотека: " + Msg.rub(ModData.get(p, ModData.MORTGAGE))
                + " (просрочек: " + ModData.get(p, ModData.MISSED) + ")", ChatFormatting.RED);
        Msg.say(p, "МФО: " + Msg.rub(ModData.get(p, ModData.MFO)), ChatFormatting.DARK_RED);
        Msg.say(p, "Вклад в банке: " + Msg.rub(ModData.get(p, ModData.BANK)), ChatFormatting.AQUA);
        Msg.say(p, "Работа: " + Jobs.current(p).title + ", смен: " + ModData.get(p, ModData.SHIFTS), ChatFormatting.AQUA);
        Msg.say(p, "Ключевая ставка: " + RusEvents.keyRate + "%", ChatFormatting.GRAY);
        return 1;
    }

    private static int shabashka(ServerPlayer p) {
        long now = System.currentTimeMillis();
        long last = WORK_CD.getOrDefault(p.getUUID(), 0L);
        if (now - last < WORK_COOLDOWN_MS) {
            long left = (WORK_COOLDOWN_MS - (now - last)) / 1000 + 1;
            Msg.say(p, "Ты не железный. Отдохни ещё " + left + " сек.", ChatFormatting.GRAY);
            return 0;
        }
        WORK_CD.put(p.getUUID(), now);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int pay = r.nextInt(200, 901);
        ModData.add(p, ModData.RUBLES, pay);
        Msg.say(p, JOBS[r.nextInt(JOBS.length)] + ". Заработал " + Msg.rub(pay) + ".", ChatFormatting.GREEN);
        return 1;
    }

    private static int take(ServerPlayer p, boolean mortgage, int amount) {
        AttachmentType<Integer> type = mortgage ? ModData.MORTGAGE : ModData.MFO;
        int debt = ModData.get(p, type);
        if (mortgage) {
            if (debt > 0) {
                Msg.say(p, "Ипотека у тебя уже есть. Одна ипотека в одни руки.", ChatFormatting.RED);
                return 0;
            }
            ModData.add(p, ModData.RUBLES, amount);
            ModData.add(p, type, amount);
            Msg.say(p, "Банк одобрил ипотеку: +" + Msg.rub(amount) + " на руки. Платёж раз в сутки (20 минут), ставка плавает.", ChatFormatting.YELLOW);
            Msg.say(p, "Мелким шрифтом: переплата - как две таких квартиры.", ChatFormatting.GRAY);
        } else {
            if (debt + amount > 30_000) {
                Msg.say(p, "Даже МФО больше 30 000 ₽ в долг не даст. Тебе страшно, им тоже.", ChatFormatting.RED);
                return 0;
            }
            ModData.add(p, ModData.RUBLES, amount);
            ModData.add(p, type, amount);
            Msg.say(p, "МФО «Деньги до зарплаты»: +" + Msg.rub(amount) + ". Процент: +10% в сутки. Это нормально.", ChatFormatting.YELLOW);
        }
        return 1;
    }

    private static int pay(ServerPlayer p, boolean mortgage, int amount) {
        AttachmentType<Integer> type = mortgage ? ModData.MORTGAGE : ModData.MFO;
        int debt = ModData.get(p, type);
        if (debt <= 0) {
            Msg.say(p, "Долгов нет. Ты чудо в этой стране.", ChatFormatting.GREEN);
            return 0;
        }
        int bal = ModData.get(p, ModData.RUBLES);
        int pay = Math.min(amount, Math.min(debt, bal));
        if (pay <= 0) {
            Msg.say(p, "Денег нет, но вы держитесь!", ChatFormatting.GRAY);
            return 0;
        }
        ModData.add(p, ModData.RUBLES, -pay);
        ModData.add(p, type, -pay);
        Quests.event(p, Quests.Type.PAY_DEBT, pay);
        if (ModData.get(p, type) == 0) {
            if (mortgage) {
                ModData.set(p, ModData.MISSED, 0);
            }
            Msg.say(p, (mortgage ? "Ипотека" : "Займ") + " закрыт(а)! Можно выдохнуть. Минут на пять.", ChatFormatting.GOLD);
        } else {
            Msg.say(p, "Погашено " + Msg.rub(pay) + ". Остаток долга: " + Msg.rub(ModData.get(p, type)) + ".", ChatFormatting.YELLOW);
        }
        return 1;
    }
}
