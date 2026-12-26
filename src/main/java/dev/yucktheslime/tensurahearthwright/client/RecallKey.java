package dev.yucktheslime.tensurahearthwright.client;

import dev.yucktheslime.tensurahearthwright.network.RecallPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** One key calls every companion back out of a fight. */
public final class RecallKey {
    private static final KeyMapping KEY = new KeyMapping("key.tensura_hearthwright.recall", GLFW.GLFW_KEY_O, "key.categories.tensura_hearthwright");

    private RecallKey() {}

    public static void register(RegisterKeyMappingsEvent event) { event.register(KEY); }

    public static void tick(ClientTickEvent.Post event) {
        boolean pressed = false;
        while (KEY.consumeClick()) pressed = true;
        if (pressed && Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new RecallPayload());
    }
}
