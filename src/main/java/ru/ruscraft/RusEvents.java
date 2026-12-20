package ru.ruscraft;

import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class RusEvents {
    /** Ключевая ставка ЦБ (меняется раз в сутки, в мире не сохраняется). */
    public static int keyRate = 16;

    private static final int GOPNIK_CHECK_TICKS = 1200;   // раз в минуту
    private static final int RANDOM_EVENT_TICKS = 3600;   // раз в 3 минуты
    private static final int DAY_TICKS = 24000;           // «месяц» = 20 минут реального времени

    private static final String[] GOPNIK_SPEECH = {
            "Э, слышь, пацан, есть чё?",
            "Закурить не найдётся? А если найду?",
            "Ты чё такой нарядный? Район наш, понял?",
            "Семки есть? А если проверю?",
            "Пацаны, глянь, фраер идёт!"
    };

    private RusEvents() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(RusEvents::onTick);
        ServerLivingEntityEvents.AFTER_DEATH.register(RusEvents::onDeath);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.getPlayer();
            Msg.say(p, "Добро пожаловать в РусКрафт. Подъёмные: 5 000 ₽.", ChatFormatting.GOLD);
            Msg.say(p, "Начни с /npc gorod — он заселит район жителями. Потом /quest, /job list, /shop, /bank.", ChatFormatting.GRAY);
            Msg.say(p, "Игровой автомат «Фортуна» (ПКМ) крафтится из железа, золота и редстоуна.", ChatFormatting.GRAY);
        });
    }

    private static void onTick(MinecraftServer server) {
        BossFight.tick(server);
        CrimeAndPrison.tick(server);
        int t = server.getTickCount();
        if (t <= 0) {
            return;
        }
        if (t % GOPNIK_CHECK_TICKS == 0) {
            gopniksCheck(server);
        }
        if (t % RANDOM_EVENT_TICKS == 0) {
            randomEvents(server);
        }
        if (t % DAY_TICKS == 0) {
            dailyBilling(server);
        }
    }

    // ---------------------------------------------------------------- гопники

    private static void gopniksCheck(MinecraftServer server) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p.level() instanceof ServerLevel level)) {
                continue;
            }
            if (level.dimension() != Level.OVERWORLD || !level.canSeeSky(p.blockPosition())) {
                continue; // гопники водятся только «у подъезда», то есть на открытом воздухе
            }
            if (r.nextInt(100) >= 20) {
                continue;
            }
            int n = r.nextInt(2, 4);
            for (int i = 0; i < n; i++) {
                summonGopnik(level, p.position(), r.nextInt(6, 11) * (r.nextBoolean() ? 1 : -1),
                        r.nextInt(6, 11) * (r.nextBoolean() ? 1 : -1));
            }
            Msg.say(p, "Гопник: «" + GOPNIK_SPEECH[r.nextInt(GOPNIK_SPEECH.length)] + "»", ChatFormatting.YELLOW);
        }
    }

    private static void summonGopnik(ServerLevel level, Vec3 pos, int dx, int dz) {
        runCommand(level, pos, "summon minecraft:zombie ~" + dx + " ~1 ~" + dz
                + " {CustomName:\"Гопник\",CustomNameVisible:1b,"
                + "equipment:{head:{id:\"minecraft:leather_helmet\",count:1},"
                + "legs:{id:\"minecraft:leather_leggings\",count:1},"
                + "mainhand:{id:\"minecraft:glass_bottle\",count:1}}}");
    }

    private static void summonCollectors(ServerLevel level, Vec3 pos, int count) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            int dx = r.nextInt(4, 8) * (r.nextBoolean() ? 1 : -1);
            int dz = r.nextInt(4, 8) * (r.nextBoolean() ? 1 : -1);
            runCommand(level, pos, "summon minecraft:vindicator ~" + dx + " ~1 ~" + dz
                    + " {CustomName:\"Коллектор\",CustomNameVisible:1b,"
                    + "equipment:{head:{id:\"minecraft:iron_helmet\",count:1},"
                    + "mainhand:{id:\"minecraft:iron_axe\",count:1}}}");
        }
    }

    /** Команды через строку: так мы не зависим от внутренних API спавна, которые часто меняются. */
    static void runCommand(ServerLevel level, Vec3 pos, String command) {
        MinecraftServer server = level.getServer();
        CommandSourceStack src = server.createCommandSourceStack()
                .withLevel(level)
                .withPosition(pos)
                .withSuppressedOutput();
        server.getCommands().performPrefixedCommand(src, command);
    }

    // ---------------------------------------------------------------- смерти

    private static void onDeath(LivingEntity entity, DamageSource source) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (BossFight.isBoss(entity)) {
            BossFight.onBossDeath(level, entity);
            return;
        }
        if (!(source.getEntity() instanceof ServerPlayer killer)) {
            return;
        }
        Component custom = entity.getCustomName();
        if (custom == null) {
            return;
        }
        String name = custom.getString();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (name.equals("Гопник")) {
            int loot = r.nextInt(50, 251);
            ModData.add(killer, ModData.RUBLES, loot);
            Msg.say(killer, "У гопника в трениках нашлось " + Msg.rub(loot) + ".", ChatFormatting.GREEN);
            if (r.nextBoolean()) {
                runCommand(level, killer.position(), "give " + killer.getStringUUID() + " ruscraft:semki " + r.nextInt(1, 4));
            }
            Quests.event(killer, Quests.Type.KILL_GOPNIK, 1);
        } else if (name.equals("Коллектор")) {
            int loot = r.nextInt(300, 1001);
            ModData.add(killer, ModData.RUBLES, loot);
            Msg.say(killer, "Коллектор повержен: +" + Msg.rub(loot) + ". Долг, к сожалению, остался.", ChatFormatting.GREEN);
            Quests.event(killer, Quests.Type.KILL_COLLECTOR, 1);
        }
    }

    // ---------------------------------------------------------------- случайные приколы

    private static void randomEvents(MinecraftServer server) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (r.nextInt(100) >= 45 || !(p.level() instanceof ServerLevel level)) {
                continue;
            }
            String uuid = p.getStringUUID();
            int bal = ModData.get(p, ModData.RUBLES);
            switch (r.nextInt(10)) {
                case 0 -> {
                    runCommand(level, p.position(), "give " + uuid + " minecraft:bread 2");
                    Msg.say(p, "Бабка у подъезда: «Деточка, возьми пирожок!» (+2 хлеба)", ChatFormatting.GREEN);
                }
                case 1 -> {
                    runCommand(level, p.position(), "give " + uuid + " minecraft:cod 3");
                    Msg.say(p, "Скуф с рыбалки поделился уловом. «Это база, брат.» (+3 рыбы)", ChatFormatting.GREEN);
                }
                case 2 -> {
                    int fee = Math.min(bal, 300);
                    ModData.add(p, ModData.RUBLES, -fee);
                    Msg.say(p, "Звонок: «Ваша карта заблокирована, назовите код». Ты бросил трубку, но -" + Msg.rub(fee) + " всё равно ушло.", ChatFormatting.RED);
                }
                case 3 -> {
                    int fee = Math.min(bal, 200);
                    ModData.add(p, ModData.RUBLES, -fee);
                    Msg.say(p, "Пришла платёжка за ЖКХ. Свет, вода, воздух. -" + Msg.rub(fee) + ".", ChatFormatting.RED);
                }
                case 4 -> {
                    ModData.add(p, ModData.RUBLES, 500);
                    Msg.say(p, "Нашёл 500 ₽ в старой куртке. Жиза!", ChatFormatting.GREEN);
                }
                case 5 -> {
                    ModData.add(p, ModData.RUBLES, 1000);
                    Msg.say(p, "Твоё видео залетело в рекомендации! Реклама принесла 1 000 ₽. Лайк, подписка!", ChatFormatting.GREEN);
                }
                case 6 -> {
                    runCommand(level, p.position(), "give " + uuid + " ruscraft:shaurma 1");
                    Msg.say(p, "Курьер перепутал адрес и оставил шаурму. Это кринж, но вкусный.", ChatFormatting.GREEN);
                }
                case 7 -> {
                    int fee = Math.min(bal, 300);
                    ModData.add(p, ModData.RUBLES, -fee);
                    Msg.say(p, "Сосед сверху затопил. Ремонт, как всегда, за твой счёт: -" + Msg.rub(fee) + ".", ChatFormatting.RED);
                }
                case 8 -> Msg.say(p, "Мама в чате: «Ты поел? Шапку надел?» (бафф: стыдно, но тепло)", ChatFormatting.GRAY);
                default -> Msg.say(p, "Из окна кричат: «Ауф!» Ты тоже хотел.", ChatFormatting.GRAY);
            }
        }
    }

    // ---------------------------------------------------------------- ежедневные платежи

    private static void dailyBilling(MinecraftServer server) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        keyRate = Math.max(8, Math.min(21, keyRate + r.nextInt(-2, 4)));
        Shop.rollSale();

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Msg.say(p, "Банк России изменил ключевую ставку: " + keyRate + "%. Эксперты в шоке (нет).", ChatFormatting.GRAY);
            Msg.say(p, Shop.saleText(), ChatFormatting.RED);
            Bank.interest(p);
            billMortgage(p, r);
            billMfo(p, r);
        }
    }

    private static void billMortgage(ServerPlayer p, ThreadLocalRandom r) {
        int debt = ModData.get(p, ModData.MORTGAGE);
        if (debt <= 0) {
            return;
        }
        // 16% ключевой ~ 0.8% в сутки
        debt += (int) Math.ceil(debt * keyRate * 0.0005);
        int payment = Math.min(debt, Math.max(500, (int) Math.ceil(debt * 0.05)));
        int bal = ModData.get(p, ModData.RUBLES);

        if (bal >= payment) {
            ModData.set(p, ModData.RUBLES, bal - payment);
            debt -= payment;
            ModData.set(p, ModData.MISSED, 0);
            Msg.say(p, "Списан платёж по ипотеке: " + Msg.rub(payment) + ". Остаток: " + Msg.rub(debt) + ".", ChatFormatting.YELLOW);
            if (debt <= 0) {
                Msg.say(p, "Ипотека закрыта! Ключи твои. Можно строить дом.", ChatFormatting.GOLD);
            }
        } else {
            int missed = ModData.get(p, ModData.MISSED) + 1;
            ModData.set(p, ModData.MISSED, missed);
            debt += (int) Math.ceil(debt * 0.03);
            Msg.say(p, "Просрочка по ипотеке (" + missed + "). Нужно " + Msg.rub(payment)
                    + ", а у тебя " + Msg.rub(bal) + ". Штраф +3% к долгу.", ChatFormatting.RED);
            if (missed >= 3 && p.level() instanceof ServerLevel level) {
                Msg.say(p, "Банк передал дело коллекторам. Они уже у твоего порога.", ChatFormatting.DARK_RED);
                summonCollectors(level, p.position(), r.nextInt(2, 4));
                ModData.set(p, ModData.MISSED, 1);
            }
        }
        ModData.set(p, ModData.MORTGAGE, debt);
    }

    private static void billMfo(ServerPlayer p, ThreadLocalRandom r) {
        int debt = ModData.get(p, ModData.MFO);
        if (debt <= 0) {
            return;
        }
        debt = (int) Math.min(100_000_000L, Math.ceil(debt * 1.10));
        ModData.set(p, ModData.MFO, debt);
        Msg.say(p, "МФО «Деньги до зарплаты» начислило 10%. Твой долг: " + Msg.rub(debt) + ".", ChatFormatting.RED);
        if (r.nextInt(100) < 40 && p.level() instanceof ServerLevel level) {
            Msg.say(p, "К тебе пришёл «специалист по взысканию».", ChatFormatting.DARK_RED);
            summonCollectors(level, p.position(), 1);
        }
    }
}
