package ru.ruscraft;

import com.mojang.brigadier.CommandDispatcher;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Игровые преступления, розыск, мебель и тюрьма. Все действия существуют только внутри Minecraft. */
public final class CrimeAndPrison {
    private static final int JAIL_LENGTH = 20 * 60 * 3;
    private static int tickCounter;

    private CrimeAndPrison() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("ograblenie")
                .executes(c -> rob(c.getSource().getPlayerOrException())));
        d.register(Commands.literal("rozysk")
                .executes(c -> wantedStatus(c.getSource().getPlayerOrException())));

        d.register(Commands.literal("mebel")
                .then(Commands.literal("list").executes(c -> furnitureList(c.getSource().getPlayerOrException())))
                .then(Commands.literal("stul").executes(c -> placeChair(c.getSource().getPlayerOrException())))
                .then(Commands.literal("divan").executes(c -> placeSofa(c.getSource().getPlayerOrException())))
                .then(Commands.literal("stol").executes(c -> placeTable(c.getSource().getPlayerOrException())))
                .then(Commands.literal("shkaf").executes(c -> placeFurniture(c.getSource().getPlayerOrException(), "minecraft:barrel", "Шкафчик готов. ПКМ — хранить вещи.")))
                .then(Commands.literal("holodilnik").executes(c -> placeFurniture(c.getSource().getPlayerOrException(), "minecraft:iron_block", "Холодильник. Надеемся, свет не отключат.")))
                .then(Commands.literal("plita").executes(c -> placeFurniture(c.getSource().getPlayerOrException(), "minecraft:smoker", "Плита готова. В ней можно готовить еду.")))
                .then(Commands.literal("lampa").executes(c -> placeFurniture(c.getSource().getPlayerOrException(), "minecraft:lantern", "Лампа освещает квартиру.")))
                .then(Commands.literal("krovat").executes(c -> placeFurniture(c.getSource().getPlayerOrException(), "minecraft:white_bed", "Кровать готова. На ней можно спать."))));

        d.register(Commands.literal("tyurma")
                .then(Commands.literal("build").executes(c -> buildPrison(c.getSource().getPlayerOrException())))
                .then(Commands.literal("sit").executes(c -> sentence(c.getSource().getPlayerOrException())))
                .then(Commands.literal("status").executes(c -> jailStatus(c.getSource().getPlayerOrException())))
                .then(Commands.literal("escape")
                        .then(Commands.literal("osmotret").executes(c -> escapeStep(c.getSource().getPlayerOrException(), 0)))
                        .then(Commands.literal("otvlech").executes(c -> escapeStep(c.getSource().getPlayerOrException(), 1)))
                        .then(Commands.literal("vyhod").executes(c -> escapeStep(c.getSource().getPlayerOrException(), 2)))));
    }

    private static int rob(ServerPlayer p) {
        if (ModData.get(p, ModData.JAIL_TICKS) > 0) {
            Msg.say(p, "Из камеры не пограбишь. Сначала разберись с тюремным сроком.", ChatFormatting.RED);
            return 0;
        }
        if (!(p.level() instanceof ServerLevel level)
                || level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,
                p.getBoundingBox().inflate(24)).isEmpty()) {
            Msg.say(p, "Рядом нет жилого района NPC. Сначала засели город командой /npc gorod.", ChatFormatting.RED);
            return 0;
        }
        int loot = ThreadLocalRandom.current().nextInt(250, 1201);
        ModData.add(p, ModData.RUBLES, loot);
        ModData.set(p, ModData.WANTED, Math.min(5, ModData.get(p, ModData.WANTED) + 2));
        Msg.say(p, "Ты обчистил игровой дом NPC и нашёл " + Msg.rub(loot) + ". Розыск вырос!", ChatFormatting.YELLOW);
        startPolice(p);
        Msg.say(p, "Полиция уже получила ориентировку. Это игровая механика, не инструкция для реальной жизни.", ChatFormatting.GRAY);
        return 1;
    }

    private static int wantedStatus(ServerPlayer p) {
        Msg.say(p, "Уровень розыска: " + ModData.get(p, ModData.WANTED) + "/5", ChatFormatting.RED);
        Msg.say(p, "Полицейские теряют след после 30 блоков и прекращают погоню на 45.", ChatFormatting.GRAY);
        return 1;
    }

    private static int furnitureList(ServerPlayer p) {
        Msg.say(p, "МЕБЕЛЬ: /mebel stul, divan, stol, shkaf, holodilnik, plita, lampa, krovat", ChatFormatting.GOLD);
        Msg.say(p, "Кресло можно оседлать; диван — декор; шкаф — бочка для хранения; плита — коптильня; кровать — для сна.", ChatFormatting.GRAY);
        Msg.say(p, "Поставь блок перед собой. Для мебели используются ванильные блоки Minecraft.", ChatFormatting.GRAY);
        return 1;
    }

    private static int placeFurniture(ServerPlayer p, String block, String message) {
        if (!(p.level() instanceof ServerLevel level)) return 0;
        String safeBlock = block.replace(" ", "");
        RusEvents.runCommand(level, p.position(), "setblock ~1 ~ ~ " + safeBlock + " replace");
        Msg.say(p, message, ChatFormatting.GREEN);
        return 1;
    }

    private static int placeChair(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return 0;
        RusEvents.runCommand(level, p.position(), "summon minecraft:oak_boat ~1 ~ ~ {CustomName:'\"Кресло\"',CustomNameVisible:1b,Invulnerable:1b,PersistenceRequired:1b}");
        Msg.say(p, "Кресло поставлено. ПКМ по нему — можно сесть.", ChatFormatting.GREEN);
        return 1;
    }

    private static int placeSofa(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return 0;
        RusEvents.runCommand(level, p.position(), "setblock ~1 ~ ~ minecraft:oak_stairs[facing=north] replace");
        RusEvents.runCommand(level, p.position(), "setblock ~2 ~ ~ minecraft:oak_stairs[facing=north] replace");
        RusEvents.runCommand(level, p.position(), "setblock ~1 ~1 ~ minecraft:red_carpet replace");
        RusEvents.runCommand(level, p.position(), "setblock ~2 ~1 ~ minecraft:red_carpet replace");
        Msg.say(p, "Диван готов. Садись, включай телевизор и говори: «Я на пять минут».", ChatFormatting.GREEN);
        return 1;
    }

    private static int placeTable(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return 0;
        RusEvents.runCommand(level, p.position(), "setblock ~1 ~ ~ minecraft:oak_fence replace");
        RusEvents.runCommand(level, p.position(), "setblock ~1 ~1 ~ minecraft:oak_pressure_plate replace");
        Msg.say(p, "Стол готов. Самое время поставить на него чай и печенье.", ChatFormatting.GREEN);
        return 1;
    }

    private static int buildPrison(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return 0;
        RusEvents.runCommand(level, p.position(), "fill ~-12 ~-1 ~-12 ~12 ~7 ~12 minecraft:stone_bricks hollow");
        RusEvents.runCommand(level, p.position(), "fill ~-11 ~ ~-11 ~11 ~ ~11 minecraft:polished_andesite");
        RusEvents.runCommand(level, p.position(), "fill ~-8 ~ ~-3 ~-8 ~4 ~3 minecraft:iron_bars");
        RusEvents.runCommand(level, p.position(), "fill ~-3 ~ ~-3 ~-3 ~4 ~3 minecraft:iron_bars");
        RusEvents.runCommand(level, p.position(), "fill ~2 ~ ~-3 ~2 ~4 ~3 minecraft:iron_bars");
        RusEvents.runCommand(level, p.position(), "fill ~7 ~ ~-3 ~7 ~4 ~3 minecraft:iron_bars");
        RusEvents.runCommand(level, p.position(), "setblock ~-10 ~ ~-9 minecraft:barrel");
        RusEvents.runCommand(level, p.position(), "setblock ~10 ~ ~-9 minecraft:barrel");
        RusEvents.runCommand(level, p.position(), "setblock ~-10 ~ ~9 minecraft:lantern");
        RusEvents.runCommand(level, p.position(), "setblock ~10 ~ ~9 minecraft:lantern");
        RusEvents.runCommand(level, p.position(), "summon minecraft:villager ~-5 ~ ~ {CustomName:'\"Сокамерник Петрович\"',CustomNameVisible:1b,NoAI:1b,Invulnerable:1b,PersistenceRequired:1b}");
        RusEvents.runCommand(level, p.position(), "summon minecraft:villager ~5 ~ ~ {CustomName:'\"Сокамерник Коля\"',CustomNameVisible:1b,NoAI:1b,Invulnerable:1b,PersistenceRequired:1b}");
        RusEvents.runCommand(level, p.position(), "summon minecraft:villager ~ ~ ~5 {CustomName:'\"Сокамерник Дед\"',CustomNameVisible:1b,NoAI:1b,Invulnerable:1b,PersistenceRequired:1b}");
        Msg.say(p, "Тюрьма построена: большой корпус, коридор, камеры и сокамерники.", ChatFormatting.GOLD);
        Msg.say(p, "Для заселения сокамерников используй /tyurma sit — они появятся как мемные сообщения в чате.", ChatFormatting.GRAY);
        return 1;
    }

    private static int sentence(ServerPlayer p) {
        ModData.set(p, ModData.JAIL_TICKS, JAIL_LENGTH);
        ModData.set(p, ModData.ESCAPE_STAGE, 0);
        ModData.setSigned(p, ModData.JAIL_X, p.blockPosition().getX());
        ModData.setSigned(p, ModData.JAIL_Y, p.blockPosition().getY());
        ModData.setSigned(p, ModData.JAIL_Z, p.blockPosition().getZ());
        Msg.say(p, "Суд вынес приговор: 3 минуты игрового времени. Добро пожаловать в корпус № 6.", ChatFormatting.RED);
        Msg.say(p, "Сокамерник: «Новенький? Тут главное — не занимать чужую табуретку».", ChatFormatting.YELLOW);
        Msg.say(p, "Попробуй /tyurma escape osmotret, затем otvlech, затем vyhod.", ChatFormatting.GRAY);
        return 1;
    }

    private static int jailStatus(ServerPlayer p) {
        int ticks = ModData.get(p, ModData.JAIL_TICKS);
        Msg.say(p, ticks <= 0 ? "Ты свободен. Не забудь забрать свои вещи." : "До освобождения: " + ((ticks + 19) / 20) + " секунд.", ChatFormatting.GOLD);
        return 1;
    }

    private static int escapeStep(ServerPlayer p, int step) {
        int remaining = ModData.get(p, ModData.JAIL_TICKS);
        if (remaining <= 0) {
            Msg.say(p, "Ты уже на свободе. Гуляй, но без новых приключений.", ChatFormatting.GREEN);
            return 0;
        }
        int expected = ModData.get(p, ModData.ESCAPE_STAGE);
        if (step != expected) {
            Msg.say(p, "Сокамерник шепчет: «Не торопись. Делай задания по порядку». Прогресс: " + expected + "/3.", ChatFormatting.RED);
            return 0;
        }
        ModData.add(p, ModData.ESCAPE_STAGE, 1);
        if (step == 0) Msg.say(p, "Ты осмотрелся. Сокамерник: «Главное — делай вид, что так и задумано». Следующий шаг: /tyurma escape otvlech", ChatFormatting.YELLOW);
        if (step == 1) Msg.say(p, "Охрана отвлеклась на спор о цене шаурмы. Следующий шаг: /tyurma escape vyhod", ChatFormatting.YELLOW);
        if (step == 2) {
            ModData.set(p, ModData.JAIL_TICKS, 0);
            ModData.set(p, ModData.ESCAPE_STAGE, 0);
            if (p.level() instanceof ServerLevel level) {
                var spawn = level.getSharedSpawnPos();
                p.connection.teleport(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, p.getYRot(), p.getXRot());
            }
            Msg.say(p, "Побег удался! Сокамерник: «Передавай привет свободе и не забудь тапочки».", ChatFormatting.GREEN);
        }
        return 1;
    }

    public static void tick(MinecraftServer server) {
        tickCounter++;
        if (tickCounter % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int jail = ModData.get(p, ModData.JAIL_TICKS);
            if (jail > 0) {
                int jailX = ModData.get(p, ModData.JAIL_X);
                int jailY = ModData.get(p, ModData.JAIL_Y);
                int jailZ = ModData.get(p, ModData.JAIL_Z);
                if (Math.abs(p.getX() - (jailX + 0.5)) > 12 || Math.abs(p.getY() - jailY) > 8
                        || Math.abs(p.getZ() - (jailZ + 0.5)) > 12) {
                    p.connection.teleport(jailX + 0.5, jailY, jailZ + 0.5, p.getYRot(), p.getXRot());
                    Msg.say(p, "Охрана вернула тебя в корпус. До свободы ещё немного!", ChatFormatting.RED);
                }
                jail--;
                ModData.set(p, ModData.JAIL_TICKS, jail);
                if (jail == 1200 || jail == 600 || jail == 200) {
                    Msg.say(p, "Тюремные часы тикают. Осталось " + (jail / 20) + " сек.", ChatFormatting.GRAY);
                }
                if (jail == 0) {
                    if (p.level() instanceof ServerLevel level) {
                        var spawn = level.getSharedSpawnPos();
                        p.connection.teleport(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, p.getYRot(), p.getXRot());
                    }
                    Msg.say(p, "Срок окончен. Свободен! Сокамерник: «Не теряйся, заходи в гости. Хотя нет, не надо». ", ChatFormatting.GREEN);
                }
            }
            int wanted = ModData.get(p, ModData.WANTED);
            if (wanted <= 0 || !(p.level() instanceof ServerLevel level)) continue;
            if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) continue;
            double nearest = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    p.getBoundingBox().inflate(60), e -> "Полицейский".equals(e.getCustomName() == null ? "" : e.getCustomName().getString()))
                    .stream().mapToDouble(e -> e.distanceTo(p)).min().orElse(999.0);
            if (nearest <= 2.5) {
                buildPrison(p);
                sentence(p);
                ModData.set(p, ModData.WANTED, 0);
                level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(60),
                        e -> "Полицейский".equals(e.getCustomName() == null ? "" : e.getCustomName().getString())).forEach(e -> e.discard());
                continue;
            }
            if (nearest >= 45) {
                level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(60),
                        e -> "Полицейский".equals(e.getCustomName() == null ? "" : e.getCustomName().getString())).forEach(e -> e.discard());
                ModData.set(p, ModData.WANTED, 0);
                Msg.say(p, "Полиция потеряла след на расстоянии 45 блоков. Розыск снят.", ChatFormatting.GREEN);
            } else if (nearest >= 30) {
                if (tickCounter % 100 == 0) {
                    ModData.add(p, ModData.WANTED, -1);
                    Msg.say(p, "Полицейские теряют твой след...", ChatFormatting.YELLOW);
                    if (ModData.get(p, ModData.WANTED) <= 0) {
                        level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(45),
                                e -> "Полицейский".equals(e.getCustomName() == null ? "" : e.getCustomName().getString())).forEach(e -> e.discard());
                        Msg.say(p, "Розыск снят: патруль потерял ориентировку.", ChatFormatting.GREEN);
                    }
                }
            } else if (nearest > 60 && tickCounter % 100 == 0) {
                spawnPolice(level, p);
            }
        }
    }

    public static void startPolice(ServerPlayer p) {
        if (p.level() instanceof ServerLevel level) spawnPolice(level, p);
    }

    private static void spawnPolice(ServerLevel level, ServerPlayer p) {
        int wanted = ModData.get(p, ModData.WANTED);
        if (wanted <= 0) return;
        int count = Math.min(3, wanted);
        for (int i = 0; i < count; i++) {
            int dx = (i + 3) * (i % 2 == 0 ? 1 : -1);
            RusEvents.runCommand(level, p.position(), "summon minecraft:zombie ~" + dx + " ~ ~2 {CustomName:'\"Полицейский\"',CustomNameVisible:1b,PersistenceRequired:1b,Tags:[\"ruspolice\"]}");
        }
        Msg.say(p, "Сирена! Полиция выехала на вызов. «Гражданин, остановитесь!»", ChatFormatting.RED);
    }
}
