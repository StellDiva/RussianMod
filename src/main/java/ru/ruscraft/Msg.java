package ru.ruscraft;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class Msg {
    private Msg() {
    }

    public static void say(ServerPlayer p, String text, ChatFormatting color) {
        p.sendSystemMessage(Component.literal(text).withStyle(color));
    }

    public static String rub(int amount) {
        return String.format(Locale.ROOT, "%,d", amount).replace(',', ' ') + " ₽";
    }
}
