package ru.ruscraft;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** Цепочка заданий Бабы Вали. Выполняются по порядку. */
public final class Quests {
    public enum Type { WORK, KILL_GOPNIK, KILL_COLLECTOR, BUY, DEPOSIT, PAY_DEBT }

    public record Quest(String title, String desc, Type type, int goal, int reward) {
    }

    public static final Quest[] ALL = {
            new Quest("Первый рабочий день", "Отработай 3 смены (/job work).", Type.WORK, 3, 500),
            new Quest("Район не прощает", "Победи 5 гопников.", Type.KILL_GOPNIK, 5, 1500),
            new Quest("Семечки по-соседски", "Купи 10 товаров в Шестёрочке (/shop).", Type.BUY, 10, 1000),
            new Quest("Финансовая грамотность", "Положи на вклад 5 000 ₽ (/bank deposit).", Type.DEPOSIT, 5000, 2000),
            new Quest("Коллекторам — бой", "Победи 3 коллекторов.", Type.KILL_COLLECTOR, 3, 3000),
            new Quest("Закрой гештальт (и долг)", "Погаси 10 000 ₽ долгов (/ipoteka pay, /mfo pay).", Type.PAY_DEBT, 10000, 8000),
            new Quest("Трудовая биография", "Отработай ещё 20 смен.", Type.WORK, 20, 10000)
    };

    private Quests() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("quest").executes(c -> show(c.getSource().getPlayerOrException())));
    }

    public static int show(ServerPlayer p) {
        int stage = ModData.get(p, ModData.QSTAGE);
        if (stage >= ALL.length) {
            Msg.say(p, "Баба Валя: «Все задания выполнены, ты легенда района! Если хочешь большего — ищи секретные должности.»", ChatFormatting.GOLD);
            return 1;
        }
        Quest q = ALL[stage];
        Msg.say(p, "=== Задание " + (stage + 1) + "/" + ALL.length + ": " + q.title() + " ===", ChatFormatting.GOLD);
        Msg.say(p, q.desc() + " Прогресс: " + ModData.get(p, ModData.QPROG) + "/" + q.goal()
                + ". Награда: " + Msg.rub(q.reward()), ChatFormatting.YELLOW);
        Msg.say(p, "Баба Валя: «" + Memes.pick(Memes.VALYA) + "»", ChatFormatting.GRAY);
        return 1;
    }

    public static void event(ServerPlayer p, Type type, int amount) {
        int stage = ModData.get(p, ModData.QSTAGE);
        if (stage >= ALL.length) {
            return;
        }
        Quest q = ALL[stage];
        if (q.type() != type) {
            return;
        }
        int prog = ModData.get(p, ModData.QPROG) + amount;
        if (prog >= q.goal()) {
            ModData.add(p, ModData.RUBLES, q.reward());
            ModData.set(p, ModData.QSTAGE, stage + 1);
            ModData.set(p, ModData.QPROG, 0);
            Msg.say(p, "ЗАДАНИЕ ВЫПОЛНЕНО: «" + q.title() + "»! Награда: " + Msg.rub(q.reward()), ChatFormatting.GOLD);
            if (stage + 1 < ALL.length) {
                Msg.say(p, "Следующее задание: «" + ALL[stage + 1].title() + "» (/quest)", ChatFormatting.GRAY);
            } else {
                Msg.say(p, "Это было последнее задание! Теперь тебе доступны секретные должности...", ChatFormatting.LIGHT_PURPLE);
            }
        } else {
            ModData.set(p, ModData.QPROG, prog);
        }
    }
}
