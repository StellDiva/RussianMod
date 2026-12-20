package ru.ruscraft;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class Bank {
    private static final int CAP = 1_000_000_000;

    private Bank() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("bank")
                .executes(c -> status(c.getSource().getPlayerOrException()))
                .then(Commands.literal("deposit")
                        .then(Commands.argument("summa", IntegerArgumentType.integer(1))
                                .executes(c -> deposit(c.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(c, "summa")))))
                .then(Commands.literal("withdraw")
                        .then(Commands.argument("summa", IntegerArgumentType.integer(1))
                                .executes(c -> withdraw(c.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(c, "summa"))))));
    }

    public static int status(ServerPlayer p) {
        Msg.say(p, "=== Банк «Надёжный-Плюс» ===", ChatFormatting.GOLD);
        Msg.say(p, "Твой вклад: " + Msg.rub(ModData.get(p, ModData.BANK)), ChatFormatting.GREEN);
        Msg.say(p, "Доходность вклада: около " + String.format("%.2f", RusEvents.keyRate * 0.03) + "% в сутки.", ChatFormatting.GRAY);
        Msg.say(p, "/bank deposit <сумма>, /bank withdraw <сумма>", ChatFormatting.GRAY);
        Msg.say(p, "Банкир: «" + Memes.pick(Memes.BANKER) + "»", ChatFormatting.YELLOW);
        return 1;
    }

    private static int deposit(ServerPlayer p, int n) {
        int bal = ModData.get(p, ModData.RUBLES);
        if (n > bal) {
            Msg.say(p, "У тебя только " + Msg.rub(bal) + ". Банк не принимает «в долг положить».", ChatFormatting.RED);
            return 0;
        }
        long total = (long) ModData.get(p, ModData.BANK) + n;
        if (total > CAP) {
            Msg.say(p, "Банк больше не вмещает твоё богатство.", ChatFormatting.RED);
            return 0;
        }
        ModData.set(p, ModData.RUBLES, bal - n);
        ModData.set(p, ModData.BANK, (int) total);
        Msg.say(p, "Положил на вклад " + Msg.rub(n) + ". Теперь деньги работают. Лучше тебя.", ChatFormatting.GREEN);
        Quests.event(p, Quests.Type.DEPOSIT, n);
        return 1;
    }

    private static int withdraw(ServerPlayer p, int n) {
        int dep = ModData.get(p, ModData.BANK);
        if (n > dep) {
            Msg.say(p, "На вкладе только " + Msg.rub(dep) + ".", ChatFormatting.RED);
            return 0;
        }
        ModData.set(p, ModData.BANK, dep - n);
        ModData.add(p, ModData.RUBLES, n);
        Msg.say(p, "Снял " + Msg.rub(n) + ". Комиссия за снятие: 0 ₽ (сегодня).", ChatFormatting.YELLOW);
        return 1;
    }

    /** Начисление процентов раз в сутки. */
    public static void interest(ServerPlayer p) {
        int dep = ModData.get(p, ModData.BANK);
        if (dep <= 0) {
            return;
        }
        int gain = (int) Math.ceil(dep * RusEvents.keyRate * 0.0003);
        ModData.set(p, ModData.BANK, (int) Math.min((long) CAP, (long) dep + gain));
        Msg.say(p, "Банк начислил проценты по вкладу: +" + Msg.rub(gain) + ".", ChatFormatting.GREEN);
    }
}
