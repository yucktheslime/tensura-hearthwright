package dev.yucktheslime.tensurahearthwright.api;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Lets an add-on (Trade of Immersion) answer what a player types by himself in the text window. Without one the window only has buttons.
 * Register with {@code Texts.setBrain}; answers may come later, on the server thread, through {@code Texts.reply}. The add-on keeps its own memory.
 */
public interface TextBrain {
    /** Whether this player may type freely to this person now. */
    boolean ready(ServerPlayer player, UUID contact);

    /** A typed message, already shown in the window. False when nobody will answer it. */
    boolean typed(ServerPlayer player, UUID contact, String text);
}
