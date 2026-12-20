package ru.ruscraft;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

public class RusCraft implements ModInitializer {
    public static final String MOD_ID = "ruscraft";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModItems.init();
        Furniture.init();
        ModData.init();
        RusCommands.init();
        RusEvents.init();
        Casino.init();
        Npcs.init();
    }
}
