package ru.ruscraft;

import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Дебаты за кресло Президента: босс «Верховный Батя» (вымышленный персонаж). */
public final class BossFight {
    public static final String BOSS_NAME = "Верховный Батя";
    private static final String BAR = "ruscraft:boss";
    private static final int FEE = 50_000;
    private static final int MAX_HP = 400;
    private static final int RANGE = 100;

    private record Scheduled(int atTick, Runnable action) {
    }

    private static UUID bossId;
    private static ServerLevel bossLevel;
    private static int phase;
    private static int fightTicks;
    private static int missingSeconds;
    private static int lonelySeconds;
    private static Vec3 lastPos = Vec3.ZERO;
    private static final List<Scheduled> QUEUE = new ArrayList<>();
    private static final Map<UUID, Long> CONFIRM = new HashMap<>();

    private BossFight() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("vybory").executes(c -> {
            interact(c.getSource().getPlayerOrException());
            return 1;
        }));
    }

    public static boolean isBoss(Entity e) {
        return bossId != null && e.getUUID().equals(bossId);
    }

    // ------------------------------------------------------------ вход в бой

    public static void interact(ServerPlayer p) {
        Jobs.Job job = Jobs.current(p);
        if (ModData.get(p, ModData.BOSSWON) == 1) {
            if (job == Jobs.Job.PRESIDENT) {
                Msg.say(p, "Секретарь: «Господин Президент, дебаты вам больше не нужны.»", ChatFormatting.GOLD);
            } else {
                Msg.say(p, "Секретарь: «Ты победил Батю! Бери должность: /job take president»", ChatFormatting.GOLD);
            }
            return;
        }
        if (job != Jobs.Job.MAYOR) {
            Msg.say(p, "Секретарь: «Дебаты только для мэров. Стань мэром — это секретная должность, но слухи ходят.»", ChatFormatting.GRAY);
            return;
        }
        if (bossId != null) {
            Msg.say(p, "Дебаты уже идут! Найди Батю по полоске здоровья.", ChatFormatting.RED);
            return;
        }
        long now = System.currentTimeMillis();
        Long first = CONFIRM.get(p.getUUID());
        if (first == null || now - first > 10_000L) {
            CONFIRM.put(p.getUUID(), now);
            Msg.say(p, "Секретарь: «Регистрационный взнос " + Msg.rub(FEE) + ". Бой очень сложный: бери броню, зелья и друзей.»", ChatFormatting.YELLOW);
            Msg.say(p, "Если готов — нажми ещё раз (или /vybory) в течение 10 секунд.", ChatFormatting.GRAY);
            return;
        }
        CONFIRM.remove(p.getUUID());
        int bal = ModData.get(p, ModData.RUBLES);
        if (bal < FEE) {
            Msg.say(p, "Не хватает " + Msg.rub(FEE - bal) + " на взнос. Избирком не принимает расписки.", ChatFormatting.RED);
            return;
        }
        if (!(p.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            Msg.say(p, "Дебаты проводятся только в Верхнем мире.", ChatFormatting.RED);
            return;
        }
        ModData.set(p, ModData.RUBLES, bal - FEE);
        start(level, p);
    }

    private static void start(ServerLevel level, ServerPlayer p) {
        UUID id = UUID.randomUUID();
        bossId = id;
        bossLevel = level;
        phase = 1;
        fightTicks = 0;
        missingSeconds = 0;
        lonelySeconds = 0;
        QUEUE.clear();

        Vec3 pos = p.position();
        lastPos = pos;
        RusEvents.runCommand(level, pos, "bossbar remove " + BAR);
        RusEvents.runCommand(level, pos, "bossbar add " + BAR + " \"" + BOSS_NAME + "\"");
        RusEvents.runCommand(level, pos, "bossbar set " + BAR + " max " + MAX_HP);
        RusEvents.runCommand(level, pos, "bossbar set " + BAR + " value " + MAX_HP);
        RusEvents.runCommand(level, pos, "bossbar set " + BAR + " color red");
        RusEvents.runCommand(level, pos, "bossbar set " + BAR + " style notched_10");
        RusEvents.runCommand(level, pos, "bossbar set " + BAR + " players @a[distance=.." + RANGE + "]");

        long msb = id.getMostSignificantBits();
        long lsb = id.getLeastSignificantBits();
        String uuidNbt = "[I;" + (int) (msb >>> 32) + "," + (int) msb + "," + (int) (lsb >>> 32) + "," + (int) lsb + "]";
        RusEvents.runCommand(level, pos, "summon minecraft:vindicator ~8 ~1 ~0 {UUID:" + uuidNbt
                + ",CustomName:\"" + BOSS_NAME + "\",CustomNameVisible:1b,PersistenceRequired:1b,Glowing:1b,"
                + "Health:" + MAX_HP + "f,attributes:["
                + "{id:\"minecraft:max_health\",base:" + MAX_HP + ".0d},"
                + "{id:\"minecraft:attack_damage\",base:4.0d},"
                + "{id:\"minecraft:movement_speed\",base:0.33d},"
                + "{id:\"minecraft:knockback_resistance\",base:0.9d},"
                + "{id:\"minecraft:follow_range\",base:64.0d}],"
                + "equipment:{head:{id:\"minecraft:diamond_helmet\",count:1},"
                + "chest:{id:\"minecraft:diamond_chestplate\",count:1},"
                + "legs:{id:\"minecraft:diamond_leggings\",count:1},"
                + "feet:{id:\"minecraft:diamond_boots\",count:1},"
                + "mainhand:{id:\"minecraft:diamond_axe\",count:1}}}");

        shout(level, pos, "ДЕБАТЫ НАЧАЛИСЬ! Против тебя — " + BOSS_NAME + ". 400 здоровья, три фазы, охрана и молнии.", ChatFormatting.DARK_RED);
        shout(level, pos, BOSS_NAME + ": «" + Memes.pick(Memes.BOSS) + "»", ChatFormatting.RED);
    }

    // ------------------------------------------------------------ ход боя

    public static void tick(MinecraftServer server) {
        if (bossId == null || bossLevel == null) {
            return;
        }
        fightTicks++;

        if (!QUEUE.isEmpty()) {
            List<Scheduled> due = new ArrayList<>();
            for (Iterator<Scheduled> it = QUEUE.iterator(); it.hasNext(); ) {
                Scheduled s = it.next();
                if (fightTicks >= s.atTick()) {
                    due.add(s);
                    it.remove();
                }
            }
            for (Scheduled s : due) {
                s.action().run();
            }
        }
        if (fightTicks % 20 != 0) {
            return;
        }

        Entity e = bossLevel.getEntity(bossId);
        if (!(e instanceof LivingEntity boss) || !boss.isAlive()) {
            missingSeconds++;
            if (missingSeconds > 30) {
                end(server, false);
            }
            return;
        }
        missingSeconds = 0;
        Vec3 pos = boss.position();
        lastPos = pos;
        List<ServerPlayer> near = nearby(server, boss, RANGE);
        if (near.isEmpty()) {
            lonelySeconds++;
            if (lonelySeconds > 60) {
                RusEvents.runCommand(bossLevel, pos, "kill " + bossId);
                end(server, false);
                return;
            }
        } else {
            lonelySeconds = 0;
        }

        RusEvents.runCommand(bossLevel, pos, "bossbar set " + BAR + " value " + (int) Math.ceil(boss.getHealth()));
        RusEvents.runCommand(bossLevel, pos, "bossbar set " + BAR + " players @a[distance=.." + RANGE + "]");

        float ratio = boss.getHealth() / boss.getMaxHealth();
        if (phase == 1 && ratio <= 0.66f) {
            phase = 2;
            shout(bossLevel, pos, "ФАЗА 2! " + BOSS_NAME + ": «Охрана! Тут оппозиция шумит!»", ChatFormatting.DARK_RED);
            summonGuards(pos, 3);
        } else if (phase == 2 && ratio <= 0.33f) {
            phase = 3;
            shout(bossLevel, pos, "ФАЗА 3! " + BOSS_NAME + ": «Всё, я в режиме скуфа. ЖЁСТКО!»", ChatFormatting.DARK_RED);
            summonGuards(pos, 4);
            RusEvents.runCommand(bossLevel, pos, "effect give " + bossId + " minecraft:speed infinite 1 true");
            RusEvents.runCommand(bossLevel, pos, "effect give " + bossId + " minecraft:strength infinite 1 true");
        }

        int seconds = fightTicks / 20;
        int interval = phase == 1 ? 8 : phase == 2 ? 6 : 4;
        if (seconds % interval == 0) {
            attack(server, boss, near);
        }
        if (seconds % 12 == 5) {
            shout(bossLevel, pos, BOSS_NAME + ": «" + Memes.pick(Memes.BOSS) + "»", ChatFormatting.RED);
        }
    }

    private static void attack(MinecraftServer server, LivingEntity boss, List<ServerPlayer> near) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 pos = boss.position();
        ServerLevel lvl = bossLevel;
        int move = r.nextInt(phase >= 2 ? 5 : 4);
        switch (move) {
            case 0 -> {
                shout(lvl, pos, "Санкции! Пакет №" + r.nextInt(1, 99) + " (слабость и усталость).", ChatFormatting.GOLD);
                for (ServerPlayer t : near) {
                    RusEvents.runCommand(lvl, pos, "effect give " + t.getStringUUID() + " minecraft:weakness 12 1 true");
                    RusEvents.runCommand(lvl, pos, "effect give " + t.getStringUUID() + " minecraft:mining_fatigue 12 0 true");
                }
            }
            case 1 -> {
                shout(lvl, pos, "Налог на воздух! (голод)", ChatFormatting.GOLD);
                for (ServerPlayer t : near) {
                    RusEvents.runCommand(lvl, pos, "effect give " + t.getStringUUID() + " minecraft:hunger 10 4 true");
                }
            }
            case 2 -> {
                shout(lvl, pos, "Инфляция! Всё дорожает, а ты — замедляешься.", ChatFormatting.GOLD);
                for (ServerPlayer t : near) {
                    RusEvents.runCommand(lvl, pos, "effect give " + t.getStringUUID() + " minecraft:slowness 8 2 true");
                }
            }
            case 3 -> {
                for (ServerPlayer t : near) {
                    Vec3 target = t.position();
                    Msg.say(t, "Молния оппозиции! Через 2 секунды ударит туда, где ты стоишь. БЕГИ!", ChatFormatting.YELLOW);
                    QUEUE.add(new Scheduled(fightTicks + 40, () -> {
                        if (bossLevel == lvl) {
                            RusEvents.runCommand(lvl, target, "summon minecraft:lightning_bolt ~ ~ ~");
                        }
                    }));
                }
            }
            default -> {
                shout(lvl, pos, "Подкрепление! Охрана на выход!", ChatFormatting.GOLD);
                summonGuards(pos, 2);
            }
        }
    }

    private static void summonGuards(Vec3 pos, int count) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            int dx = r.nextInt(3, 7) * (r.nextBoolean() ? 1 : -1);
            int dz = r.nextInt(3, 7) * (r.nextBoolean() ? 1 : -1);
            RusEvents.runCommand(bossLevel, pos, "summon minecraft:vindicator ~" + dx + " ~1 ~" + dz
                    + " {CustomName:\"Охранник\",CustomNameVisible:1b,PersistenceRequired:1b,"
                    + "equipment:{head:{id:\"minecraft:iron_helmet\",count:1},"
                    + "chest:{id:\"minecraft:iron_chestplate\",count:1},"
                    + "mainhand:{id:\"minecraft:iron_axe\",count:1}}}");
        }
    }

    // ------------------------------------------------------------ конец боя

    public static void onBossDeath(ServerLevel level, LivingEntity boss) {
        MinecraftServer server = level.getServer();
        Vec3 pos = boss.position();
        for (ServerPlayer p : nearby(server, boss, 80)) {
            ModData.set(p, ModData.BOSSWON, 1);
            ModData.add(p, ModData.RUBLES, 50_000);
            Msg.say(p, "ПОБЕДА! " + BOSS_NAME + " повержен. +" + Msg.rub(50_000) + ".", ChatFormatting.GOLD);
            Msg.say(p, "Теперь можно стать Президентом: /job take president (ты должен быть мэром).", ChatFormatting.GOLD);
        }
        RusEvents.runCommand(level, pos, "kill @e[type=minecraft:vindicator,name=\"Охранник\"]");
        end(server, true);
    }

    private static void end(MinecraftServer server, boolean won) {
        if (bossLevel != null) {
            Vec3 where = lastPos;
            RusEvents.runCommand(bossLevel, where, "bossbar remove " + BAR);
            if (!won) {
                RusEvents.runCommand(bossLevel, where, "kill @e[type=minecraft:vindicator,name=\"Охранник\"]");
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    Msg.say(p, "Дебаты сорваны: Батя ушёл на пресс-конференцию. Взнос не возвращается.", ChatFormatting.GRAY);
                }
            }
        }
        bossId = null;
        bossLevel = null;
        QUEUE.clear();
    }

    // ------------------------------------------------------------ утилиты

    private static List<ServerPlayer> nearby(MinecraftServer server, Entity center, int radius) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() == center.level() && p.distanceToSqr(center) <= (double) radius * radius) {
                list.add(p);
            }
        }
        return list;
    }

    private static void shout(ServerLevel level, Vec3 pos, String text, ChatFormatting color) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p.level() == level && p.position().distanceToSqr(pos) <= (double) RANGE * RANGE) {
                Msg.say(p, text, color);
            }
        }
    }
}
