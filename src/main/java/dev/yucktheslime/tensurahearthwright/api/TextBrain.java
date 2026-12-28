package dev.yucktheslime.tensurahearthwright.api;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Lets an add-on (Trade of Immersion) answer what a player types by himself in the text window. Without one, or in Generic mode, the native Social Expansion message buttons work without a provider.
 * Register with {@code Texts.setBrain}; answers may come later, on the server thread, through {@code Texts.reply}. The add-on keeps its own memory.
 */
public interface TextBrain {
    /** Whether this player may type freely to this person now. */
    boolean ready(ServerPlayer player, UUID contact);

    /** A typed message, already shown in the window. False when nobody will answer it. */
    boolean typed(ServerPlayer player, UUID contact, String text);

    default boolean requestCorrelated() { return false; }
    default int timeoutTicks() { return 600; }

    /** Optional request-correlated entry point. New add-ons should use Texts.reply(player, contact, request, name, text).
     * The default preserves binary/source compatibility with legacy TOI integrations.
     */
    default boolean typed(ServerPlayer player, UUID contact, String text, UUID request) {
        return typed(player, contact, text);
    }
}
