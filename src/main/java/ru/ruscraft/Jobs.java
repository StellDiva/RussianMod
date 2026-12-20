package ru.ruscraft;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Работы, смены, секретные должности и указы. */
public final class Jobs {
    public enum Job {
        NONE("none", "Безработный", 0, 0, 0, false),
        TEACHER("uchitel", "Учитель", 250, 450, 0, false),
        FACTORY("zavod", "Заводчанин", 500, 850, 0, false),
        COURIER("kurier", "Курьер", 400, 900, 0, false),
        CASHIER("kassir", "Кассир в Шестёрочке", 350, 650, 0, false),
        TAXI("taxi", "Таксист", 450, 1000, 5, false),
        OIL("neftebaza", "Работник нефтебазы", 1300, 2200, 15, false),
        MAYOR("mayor", "Мэр города", 4000, 7000, 30, true),
        PRESIDENT("president", "Президент", 15000, 25000, 0, true);

        public final String key;
        public final String title;
        public final int min;
        public final int max;
        public final int reqShifts;
        public final boolean secret;

        Job(String key, String title, int min, int max, int reqShifts, boolean secret) {
            this.key = key;
            this.title = title;
            this.min = min;
            this.max = max;
            this.reqShifts = reqShifts;
            this.secret = secret;
        }
    }

    private static final long SHIFT_COOLDOWN_MS = 20_000L;
    private static final long UKAZ_COOLDOWN_MS = 60_000L;
    private static final int MAYOR_FEE = 100_000;
    private static final Map<UUID, Long> SHIFT_CD = new HashMap<>();
    private static final Map<UUID, Long> UKAZ_CD = new HashMap<>();

    private Jobs() {
    }

    public static Job current(ServerPlayer p) {
        int i = ModData.get(p, ModData.JOB);
        Job[] all = Job.values();
        return i >= 0 && i < all.length ? all[i] : Job.NONE;
    }

    private static String[] lines(Job j) {
        return switch (j) {
            case TEACHER -> new String[]{
                    "Проверил 40 тетрадей и заполнил отчёт, который никто не прочитает.",
                    "Провёл классный час. Класс провёл тебя.",
                    "Заполнил электронный журнал. Журнал не ответил.",
                    "Раздал домашку. Родители в чате ответили за детей."};
            case FACTORY -> new String[]{
                    "Отстоял смену у станка. Начальник цеха сказал «молодец» (в чате).",
                    "Сдал план. План сдал тебя.",
                    "Обед в столовой: гречка с котлетой. Классика.",
                    "Спина — ничего, зарплата — тоже ничего."};
            case OIL -> new String[]{
                    "Сменил задвижку на нефтебазе. Пахнет деньгами (и бензином).",
                    "Принял цистерну. Не пролил. Почти.",
                    "Вахта на нефтебазе: зарплата есть, солнца нет.",
                    "Перекурил с мужиками, обсудили курс."};
            case COURIER -> new String[]{
                    "Донёс пиццу в -25. Клиент: «Могли бы и быстрее».",
                    "Заблудился в новостройке на 40 подъездов.",
                    "Лифт не работает. 22-й этаж. Классика."};
            case CASHIER -> new String[]{
                    "«Пакет нужен? Пять рублей». Пробил 200 покупателей.",
                    "Бабушка пересчитывала мелочь 7 минут. Очередь пережила.",
                    "Акция на кефир закончилась. На кефир тоже."};
            case TAXI -> new String[]{
                    "Довёз пассажира до вокзала. Он оставил отзыв в одну звезду.",
                    "Пробки. Радио. Философия.",
                    "Пассажир рассказал про свою жизнь. Ты — про ипотеку."};
            case MAYOR -> new String[]{
                    "Перерезал ленточку. Ленточка была дороже ремонта.",
                    "Утвердил смету. Смета утвердила себя сама.",
                    "Заседание. Фото. Заседание. Фото."};
            case PRESIDENT -> new String[]{
                    "Подписал указ. Мир не заметил, кому надо — заметили.",
                    "Выступил с обращением. Все смотрели на часы.",
                    "Провёл совещание по важным вопросам (завтрак)."};
            default -> new String[]{"..."};
        };
    }

    private static String rank(int shifts) {
        if (shifts < 5) {
            return "стажёр";
        } else if (shifts < 15) {
            return "специалист";
        } else if (shifts < 30) {
            return "старший специалист";
        }
        return "начальник";
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> take = Commands.literal("take");
        for (Job j : Job.values()) {
            if (j == Job.NONE) {
                continue;
            }
            take.then(Commands.literal(j.key)
                    .executes(c -> take(c.getSource().getPlayerOrException(), j)));
        }
        d.register(Commands.literal("job")
                .executes(c -> list(c.getSource().getPlayerOrException()))
                .then(Commands.literal("list").executes(c -> list(c.getSource().getPlayerOrException())))
                .then(Commands.literal("status").executes(c -> status(c.getSource().getPlayerOrException())))
                .then(Commands.literal("work").executes(c -> work(c.getSource().getPlayerOrException())))
                .then(Commands.literal("quit").executes(c -> quit(c.getSource().getPlayerOrException())))
                .then(take));
        d.register(Commands.literal("ukaz").executes(c -> ukaz(c.getSource().getPlayerOrException())));
    }

    public static int list(ServerPlayer p) {
        Msg.say(p, "=== Биржа труда ===", ChatFormatting.GOLD);
        for (Job j : Job.values()) {
            if (j == Job.NONE || j.secret) {
                continue;
            }
            Msg.say(p, j.title + " (/job take " + j.key + "): " + j.min + "-" + j.max + " ₽ за смену"
                    + (j.reqShifts > 0 ? ", стаж " + j.reqShifts + " смен" : ""), ChatFormatting.YELLOW);
        }
        Msg.say(p, "Работать: /job work. Уволиться: /job quit. Ходят слухи о секретных должностях...", ChatFormatting.GRAY);
        return 1;
    }

    public static int status(ServerPlayer p) {
        Job j = current(p);
        int shifts = ModData.get(p, ModData.SHIFTS);
        Msg.say(p, "Работа: " + j.title + ". Смен всего: " + shifts + " (" + rank(shifts) + ").", ChatFormatting.AQUA);
        return 1;
    }

    private static int quit(ServerPlayer p) {
        ModData.set(p, ModData.JOB, Job.NONE.ordinal());
        Msg.say(p, "Ты уволился. Заявление «по собственному» подписано. Трудовая — в печь.", ChatFormatting.GRAY);
        return 1;
    }

    private static int take(ServerPlayer p, Job j) {
        Job cur = current(p);
        int shifts = ModData.get(p, ModData.SHIFTS);
        if (cur == j) {
            Msg.say(p, "Ты и так тут работаешь.", ChatFormatting.GRAY);
            return 0;
        }
        if (shifts < j.reqShifts) {
            Msg.say(p, "Нужен стаж: " + j.reqShifts + " смен (у тебя " + shifts + "). Опыт «работал в Excel» не засчитан.", ChatFormatting.RED);
            return 0;
        }
        if (j == Job.MAYOR) {
            if (ModData.get(p, ModData.QSTAGE) < Quests.ALL.length) {
                Msg.say(p, "Мэром не становятся без репутации: выполни все задания Бабы Вали (/quest).", ChatFormatting.RED);
                return 0;
            }
            if (ModData.get(p, ModData.RUBLES) < MAYOR_FEE) {
                Msg.say(p, "Для «избирательной кампании» нужно " + Msg.rub(MAYOR_FEE) + ". Откуда — не спрашиваем.", ChatFormatting.RED);
                return 0;
            }
            ModData.add(p, ModData.RUBLES, -MAYOR_FEE);
            Msg.say(p, "Ты выиграл выборы с результатом 99,9%. Все удивлены. Ты — нет.", ChatFormatting.GOLD);
        }
        if (j == Job.PRESIDENT) {
            if (cur != Job.MAYOR) {
                Msg.say(p, "Президентами становятся только мэры.", ChatFormatting.RED);
                return 0;
            }
            if (ModData.get(p, ModData.BOSSWON) == 0) {
                Msg.say(p, "Сначала победи Верховного Батю на дебатах. Поговори с Секретарём Избиркома.", ChatFormatting.RED);
                return 0;
            }
            Msg.say(p, "ПОЗДРАВЛЯЕМ! Ты стал Президентом. Работать: /job work, указы: /ukaz.", ChatFormatting.GOLD);
        }
        ModData.set(p, ModData.JOB, j.ordinal());
        Msg.say(p, "Ты устроился: " + j.title + ". Смена — /job work.", ChatFormatting.GREEN);
        return 1;
    }

    private static int work(ServerPlayer p) {
        Job j = current(p);
        if (j == Job.NONE) {
            Msg.say(p, "Ты безработный. Выбери работу: /job list.", ChatFormatting.GRAY);
            return 0;
        }
        long now = System.currentTimeMillis();
        long last = SHIFT_CD.getOrDefault(p.getUUID(), 0L);
        if (now - last < SHIFT_COOLDOWN_MS) {
            long left = (SHIFT_COOLDOWN_MS - (now - last)) / 1000 + 1;
            Msg.say(p, "Смена ещё не началась. Подожди " + left + " сек.", ChatFormatting.GRAY);
            return 0;
        }
        SHIFT_CD.put(p.getUUID(), now);

        ThreadLocalRandom r = ThreadLocalRandom.current();
        int shifts = ModData.get(p, ModData.SHIFTS);
        double mult = 1.0 + Math.min(shifts, 50) / 100.0;
        int pay = (int) (r.nextInt(j.min, j.max + 1) * mult);
        String extra = "";
        int roll = r.nextInt(100);
        if (roll < 15) {
            pay = (int) (pay * 1.3);
            extra = " Премия +30%!";
        } else if (roll < 25) {
            pay = (int) (pay * 0.8);
            extra = " Штраф -20% (за что — не объяснили).";
        }
        ModData.add(p, ModData.RUBLES, pay);
        ModData.set(p, ModData.SHIFTS, shifts + 1);
        String[] ls = lines(j);
        Msg.say(p, "[" + j.title + "] " + ls[r.nextInt(ls.length)] + " +" + Msg.rub(pay) + "." + extra
                + " (" + rank(shifts + 1) + ", смен: " + (shifts + 1) + ")", ChatFormatting.GREEN);
        Quests.event(p, Quests.Type.WORK, 1);
        return 1;
    }

    /** Указы президента (раз в минуту). */
    private static int ukaz(ServerPlayer p) {
        if (current(p) != Job.PRESIDENT) {
            Msg.say(p, "Указы подписывает только Президент. Ты пока даже не мэр.", ChatFormatting.GRAY);
            return 0;
        }
        long now = System.currentTimeMillis();
        long last = UKAZ_CD.getOrDefault(p.getUUID(), 0L);
        if (now - last < UKAZ_COOLDOWN_MS) {
            Msg.say(p, "Ручка в ремонте. Подожди ещё немного.", ChatFormatting.GRAY);
            return 0;
        }
        UKAZ_CD.put(p.getUUID(), now);
        if (!(p.level() instanceof ServerLevel level)) {
            return 0;
        }
        MinecraftServer server = level.getServer();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        switch (r.nextInt(5)) {
            case 0 -> {
                RusEvents.runCommand(level, p.position(), "weather clear");
                broadcast(server, "УКАЗ: отменить дождь. Метеорологи в панике.");
            }
            case 1 -> {
                for (ServerPlayer t : server.getPlayerList().getPlayers()) {
                    ModData.add(t, ModData.RUBLES, 1000);
                }
                broadcast(server, "УКАЗ: налоговые каникулы. Всем по 1 000 ₽ (из воздуха, как обычно).");
            }
            case 2 -> {
                ModData.add(p, ModData.RUBLES, 5000);
                broadcast(server, "УКАЗ: индексация. Бюджет Президента вырос на 5 000 ₽.");
            }
            case 3 -> {
                for (ServerPlayer t : server.getPlayerList().getPlayers()) {
                    ModData.set(t, ModData.MFO, 0);
                }
                broadcast(server, "УКАЗ: амнистия долгов МФО. МФО ещё не в курсе.");
            }
            default -> {
                RusEvents.runCommand(level, p.position(), "give " + p.getStringUUID() + " minecraft:golden_apple 2");
                broadcast(server, "УКАЗ: «всем по яблоку». Президенту — два.");
            }
        }
        return 1;
    }

    private static void broadcast(MinecraftServer server, String text) {
        for (ServerPlayer t : server.getPlayerList().getPlayers()) {
            Msg.say(t, text, ChatFormatting.GOLD);
        }
    }
}
