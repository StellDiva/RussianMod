package ru.ruscraft;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

public final class Casino {
    private static final int SLOT_BET = 100;
    private static final String[] SYMBOLS = {"СЕМКИ", "ПИВО", "ШАВА", "ИПОТЕКА", "777"};
    private static final int IPOTEKA = 3;
    private static final int SEVEN = 4;

    private static final Set<Integer> RED = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);
    private static final Map<UUID, Integer> LOSE_STREAK = new HashMap<>();

    private static final String[] LOSE_QUOTES = {
            "Казино всегда в плюсе. А ты — в минусе.",
            "Ничего, главное — не останавливаться. Так делают все миллионеры (нет).",
            "Это не проигрыш, это инвестиция в чужую яхту.",
            "Ещё раз и отыграюсь — классика жанра.",
            "Дядя Витя на районе так же начинал."
    };

    private Casino() {
    }

    public static void init() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            if (!level.getBlockState(hit.getBlockPos()).is(ModItems.KAZINO)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
                spin(sp, sl, hit.getBlockPos());
            }
            return InteractionResult.SUCCESS;
        });
    }

    private static void sound(ServerLevel level, BlockPos pos, SoundEvent ev) {
        level.playSound(null, pos, ev, SoundSource.BLOCKS, 1.0f, 1.0f);
    }

    /** Игровой автомат: ставка 100 ₽. */
    private static void spin(ServerPlayer p, ServerLevel level, BlockPos pos) {
        int bal = ModData.get(p, ModData.RUBLES);
        if (bal < SLOT_BET) {
            Msg.say(p, "[Казино] Ставка " + Msg.rub(SLOT_BET) + ", а у тебя " + Msg.rub(bal)
                    + ". Займи в МФО: /mfo take 5000. Они всегда рады.", ChatFormatting.RED);
            sound(level, pos, SoundEvents.VILLAGER_NO);
            return;
        }
        ModData.set(p, ModData.RUBLES, bal - SLOT_BET);

        ThreadLocalRandom r = ThreadLocalRandom.current();
        int a = r.nextInt(SYMBOLS.length);
        int b = r.nextInt(SYMBOLS.length);
        int c = r.nextInt(SYMBOLS.length);
        String line = "[ " + SYMBOLS[a] + " | " + SYMBOLS[b] + " | " + SYMBOLS[c] + " ]";
        Msg.say(p, "[Казино] " + line, ChatFormatting.YELLOW);

        UUID id = p.getUUID();
        if (a == b && b == c) {
            if (a == SEVEN) {
                int win = SLOT_BET * 30;
                ModData.add(p, ModData.RUBLES, win);
                Msg.say(p, "ДЖЕКПОТ!!! +" + Msg.rub(win) + ". Хватит на первоначальный взнос (почти).", ChatFormatting.GOLD);
                sound(level, pos, SoundEvents.PLAYER_LEVELUP);
                LOSE_STREAK.remove(id);
            } else if (a == IPOTEKA) {
                ModData.add(p, ModData.RUBLES, -SLOT_BET);
                Msg.say(p, "Три ИПОТЕКИ! Автомат списал ещё " + Msg.rub(SLOT_BET) + ". Так даже реалистичнее.", ChatFormatting.DARK_RED);
                sound(level, pos, SoundEvents.VILLAGER_NO);
                lose(p);
            } else {
                int win = SLOT_BET * 6;
                ModData.add(p, ModData.RUBLES, win);
                Msg.say(p, "Три в ряд! +" + Msg.rub(win) + ". Сегодня твой день.", ChatFormatting.GREEN);
                sound(level, pos, SoundEvents.EXPERIENCE_ORB_PICKUP);
                LOSE_STREAK.remove(id);
            }
        } else if (a == b || b == c || a == c) {
            ModData.add(p, ModData.RUBLES, SLOT_BET);
            Msg.say(p, "Почти! Ставка вернулась. Это называется «разогрев».", ChatFormatting.AQUA);
            sound(level, pos, SoundEvents.EXPERIENCE_ORB_PICKUP);
        } else {
            Msg.say(p, "Мимо. " + LOSE_QUOTES[r.nextInt(LOSE_QUOTES.length)], ChatFormatting.GRAY);
            sound(level, pos, SoundEvents.VILLAGER_NO);
            lose(p);
        }
    }

    private static void lose(ServerPlayer p) {
        int streak = LOSE_STREAK.merge(p.getUUID(), 1, Integer::sum);
        if (streak == 5) {
            Msg.say(p, "[Казино] 5 проигрышей подряд. Но ты же чувствуешь: следующий — точно твой!", ChatFormatting.DARK_PURPLE);
        } else if (streak == 10) {
            Msg.say(p, "[Казино] 10 проигрышей подряд. Рекомендуем позвонить маме. И не брать МФО.", ChatFormatting.DARK_PURPLE);
        }
    }

    /** Рулетка: /kazino ruletka krasnoe|chernoe|zero <ставка>. */
    public static int roulette(ServerPlayer p, String pick, int stake) {
        int bal = ModData.get(p, ModData.RUBLES);
        if (stake > bal) {
            Msg.say(p, "[Рулетка] У тебя " + Msg.rub(bal) + ", а ставишь " + Msg.rub(stake) + ". Сначала займи, потом ставь.", ChatFormatting.RED);
            return 0;
        }
        ModData.set(p, ModData.RUBLES, bal - stake);

        int n = ThreadLocalRandom.current().nextInt(37);
        String color = n == 0 ? "zero" : RED.contains(n) ? "krasnoe" : "chernoe";
        String colorName = switch (color) {
            case "zero" -> "ЗЕРО (зелёное)";
            case "krasnoe" -> "красное";
            default -> "чёрное";
        };
        Msg.say(p, "[Рулетка] Выпало " + n + ", " + colorName + ".", ChatFormatting.YELLOW);

        if (color.equals(pick)) {
            int payout = stake * (pick.equals("zero") ? 36 : 2);
            ModData.add(p, ModData.RUBLES, payout);
            Msg.say(p, "Выиграл! +" + Msg.rub(payout - stake) + ". Деньги уже не твои, но пока подержи.", ChatFormatting.GREEN);
            LOSE_STREAK.remove(p.getUUID());
        } else {
            Msg.say(p, "Проиграл " + Msg.rub(stake) + ". Зато адреналин бесплатный.", ChatFormatting.GRAY);
            lose(p);
        }
        return 1;
    }
}
