package ru.ruscraft;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

/** Жители города: банкир, кассир, Баба Валя, биржа труда, секретарь избиркома. */
public final class Npcs {
    public static final String BANKER = "Банкир Эдуард";
    public static final String CASHIER = "Кассир Шестёрочки";
    public static final String VALYA = "Баба Валя";
    public static final String BIRZHA = "Биржа труда";
    public static final String SECRETARY = "Секретарь Избиркома";

    private Npcs() {
    }

    private static boolean isNpc(String name) {
        return name.equals(BANKER) || name.equals(CASHIER) || name.equals(VALYA)
                || name.equals(BIRZHA) || name.equals(SECRETARY) || name.startsWith("Сокамерник ");
    }

    public static void init() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }
            Component custom = entity.getCustomName();
            if (custom == null || !isNpc(custom.getString())) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer sp) {
                interact(sp, custom.getString());
            }
            return InteractionResult.SUCCESS;
        });
    }

    private static void interact(ServerPlayer p, String name) {
        switch (name) {
            case BANKER -> Bank.status(p);
            case CASHIER -> Shop.showList(p);
            case VALYA -> Quests.show(p);
            case BIRZHA -> Jobs.list(p);
            case SECRETARY -> BossFight.interact(p);
            default -> {
                String[] lines = {
                        "Сокамерник: «Тут Wi-Fi ловит только если встать на табуретку».",
                        "Сокамерник: «Я вообще-то по ошибке сюда попал. Уже третий год».",
                        "Сокамерник: «На ужин опять макароны. Это уже макаронная мафия».",
                        "Сокамерник: «Не грусти. Зато коммуналку тут не присылают».
                };
                Msg.say(p, lines[java.util.concurrent.ThreadLocalRandom.current().nextInt(lines.length)], ChatFormatting.YELLOW);
            }
        }
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> spawn = Commands.literal("spawn");
        String[][] kinds = {
                {"banker", BANKER}, {"kassir", CASHIER}, {"valya", VALYA}, {"birzha", BIRZHA}, {"sekretar", SECRETARY}
        };
        for (String[] k : kinds) {
            spawn.then(Commands.literal(k[0]).executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                if (p.level() instanceof ServerLevel level) {
                    summon(level, p, k[1], 2, 2);
                }
                return 1;
            }));
        }
        d.register(Commands.literal("npc")
                .then(spawn)
                .then(Commands.literal("gorod").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (p.level() instanceof ServerLevel level) {
                        int dx = -6;
                        for (String[] k : kinds) {
                            summon(level, p, k[1], dx, 3);
                            dx += 3;
                        }
                        Msg.say(p, "Район заселён: банкир, кассир, Баба Валя, биржа труда и секретарь избиркома. Жми на них ПКМ.", ChatFormatting.GOLD);
                    }
                    return 1;
                }))
                .then(Commands.literal("clear").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (p.level() instanceof ServerLevel level) {
                        RusEvents.runCommand(level, p.position(), "kill @e[type=minecraft:villager,tag=rusnpc,distance=..12]");
                        Msg.say(p, "Жители рядом уехали в другой район.", ChatFormatting.GRAY);
                    }
                    return 1;
                })));
    }

    private static void summon(ServerLevel level, ServerPlayer p, String name, int dx, int dz) {
        RusEvents.runCommand(level, p.position(), "summon minecraft:villager ~" + dx + " ~ ~" + dz
                + " {CustomName:\"" + name + "\",CustomNameVisible:1b,NoAI:1b,Invulnerable:1b,"
                + "Silent:1b,PersistenceRequired:1b,Tags:[\"rusnpc\"]}");
    }
}
