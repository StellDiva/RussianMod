package ru.ruscraft;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

/** Данные игрока, которые сохраняются в мире: рубли, долги, просрочки. */
public final class ModData {
    /** Подъёмные на старте: 5000 ₽. */
    public static final AttachmentType<Integer> RUBLES = AttachmentRegistry.create(
            RusCraft.id("rubles"),
            b -> b.initializer(() -> 5000).persistent(Codec.INT).copyOnDeath());

    public static final AttachmentType<Integer> MORTGAGE = intType("mortgage");
    public static final AttachmentType<Integer> MFO = intType("mfo");
    public static final AttachmentType<Integer> MISSED = intType("missed");
    public static final AttachmentType<Integer> BANK = intType("bank");
    public static final AttachmentType<Integer> JOB = intType("job");
    public static final AttachmentType<Integer> SHIFTS = intType("shifts");
    public static final AttachmentType<Integer> QSTAGE = intType("qstage");
    public static final AttachmentType<Integer> QPROG = intType("qprog");
    public static final AttachmentType<Integer> BOSSWON = intType("bosswon");
    public static final AttachmentType<Integer> WANTED = intType("wanted");
    public static final AttachmentType<Integer> JAIL_TICKS = intType("jail_ticks");
    public static final AttachmentType<Integer> ESCAPE_STAGE = intType("escape_stage");
    public static final AttachmentType<Integer> JAIL_X = intType("jail_x");
    public static final AttachmentType<Integer> JAIL_Y = intType("jail_y");
    public static final AttachmentType<Integer> JAIL_Z = intType("jail_z");

    private static AttachmentType<Integer> intType(String name) {
        return AttachmentRegistry.create(
                RusCraft.id(name),
                b -> b.initializer(() -> 0).persistent(Codec.INT).copyOnDeath());
    }

    public static int get(ServerPlayer p, AttachmentType<Integer> type) {
        Integer v = p.getAttachedOrCreate(type);
        return v == null ? 0 : v;
    }

    public static void set(ServerPlayer p, AttachmentType<Integer> type, int value) {
        p.setAttached(type, Math.max(0, value));
    }

    public static void setSigned(ServerPlayer p, AttachmentType<Integer> type, int value) {
        p.setAttached(type, value);
    }

    public static void add(ServerPlayer p, AttachmentType<Integer> type, int delta) {
        set(p, type, get(p, type) + delta);
    }

    public static void init() {
    }
}
