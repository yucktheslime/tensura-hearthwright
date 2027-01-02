package local.hearthwright.look;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Opens a new flat world and films Diablo's spells in the real game, one picture per tick. The cues are the ones the server sends for a real cast. */
@Mod("hearthwright_look")
public final class Pictures {
    private int phase, at, ticks, drawn;
    private double x, y, z;

    public Pictures() { NeoForge.EVENT_BUS.addListener(this::tick); }

    private void next() { phase++; at = ticks; System.out.println("[LOOK] phase " + phase); }

    private static ServerPlayer player(Minecraft mc) { return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()); }

    private void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> what) {
        mc.getSingleplayerServer().execute(() -> { try { what.accept(player(mc)); } catch (Throwable t) { System.out.println("[LOOK] WRONG " + t); t.printStackTrace(); } });
    }

    private static void picture(Minecraft mc, String name) {
        try {
            Files.createDirectories(Path.of("pictures"));
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(Path.of("pictures", name + ".png")); }
            System.out.println("[LOOK] picture " + name + " screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()));
        } catch (Exception e) { System.out.println("[LOOK] WRONG picture " + e); }
    }

    private static void say(String what) { System.out.println("[LOOK] " + what); }
    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (mc.screen != null && List.of("DestinyScreen", "ReincarnationScreen").contains(mc.screen.getClass().getSimpleName())) mc.setScreen(null);
        try { step(mc); } catch (Throwable t) { System.out.println("[LOOK] WRONG " + t); t.printStackTrace(); next(); }
        if (phase > 0 && ticks - at > 2600) { picture(mc, "stuck-in-phase-" + phase); System.out.println("[LOOK] FINISHED stuck"); Runtime.getRuntime().halt(1); }
    }

    private static void commands(ServerPlayer p, String... all) { for (String c : all) p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c); }

    private static void view(Minecraft mc, net.minecraft.client.CameraType type) { mc.options.setCameraType(type); mc.options.hideGui = true; }

    /** A film: one picture per tick, while the game runs so slowly that the machine can keep up. */
    private String film;
    private int filmed;

    private void film(Minecraft mc, String name, float ticksPerSecond) {
        film = name; filmed = 0; drawn = 0;
        server(mc, p -> commands(p, "tick rate " + (ticksPerSecond <= 0 ? 20 : ticksPerSecond)));
        try { if (name != null) Files.createDirectories(Path.of("pictures", name)); } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    private void roll(Minecraft mc) {
        if (film == null) return;
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(Path.of("pictures", film, String.format("%04d.png", filmed++))); }
        catch (java.io.IOException e) { System.out.println("[LOOK] WRONG film " + e); }
        if (filmed % 50 == 0) System.out.println("[LOOK] film " + film + " " + filmed + " ticks, " + drawn + " frames drawn, " + mc.levelRenderer.getSectionStatistics() + " fog " + com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart() + ".." + com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd() + ", at " + mc.player.position() + " camera " + mc.gameRenderer.getMainCamera().getPosition());
    }

    private static double top(ServerPlayer p, double x, double z) {
        p.serverLevel().getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        return p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    private static void stands(ServerPlayer p, String type, double x, double z, double yaw) { commands(p, String.format(java.util.Locale.ROOT, "summon %s %.1f %.1f %.1f {NoAI:1b,PersistenceRequired:1b,Rotation:[%.0ff,0f]}", type, x, top(p, x, z), z, yaw)); }

    /** One cast: how long it charges, flies and stays, where it goes and how wide it is. */
    private record Cast(String name, Page page, int charge, int fly, int stay, double far, float wide) {}
    private static final List<Cast> CASTS = List.of(new Cast("annihilation", Page.ANNIHILATION_SPHERE, 30, 80, 60, 15, 0), new Cast("throne", Page.ABYSSAL_THRONE, 40, 200, 84, 0, 48), new Cast("gravity", Page.GRAVITY_ABYSS, 84, 144, 130, 16, 8), new Cast("nova", Page.WHITE_NOVA, 50, 64, 96, 20, 64));
    private int cast; private boolean shown;

    /** Every sigil by itself, as the caster sees it while he charges. */
    private static final List<Page> SIGILS = List.of(Page.DARK_ARC_SEEK, Page.SHINING_LANCE, Page.ABSOLUTE_ZERO, Page.FLARE_BURST, Page.FLIGHT, Page.NARAKU, Page.INFINITY_DETONATION, Page.LIGHTNING_BULLET, Page.AERO_SHREDDER, Page.MAGIC_MINE, Page.DARK_BULLET, Page.HEAVENS_FALL);
    private static int held(Page p) { return p == Page.DARK_ARC_SEEK || p == Page.SHINING_LANCE ? 88 : p == Page.LIGHTNING_BULLET ? 16 : 34; }
    private boolean sigils(Minecraft mc, int t) {
        int from = 0; for (int i = 0; i < SIGILS.size(); i++) { Page p = SIGILS.get(i); int n = i; if (t == from) server(mc, q -> PacketDistributor.sendToPlayer(q, new CrossReverieCue(q.getId(), 900 + n, p, p.rapid() ? 2 : 0, x, top(q, x, z + 12) + (p.rapid() ? 1.4 : 0), z + 12, 120, p == Page.DARK_ARC_SEEK ? 4 : 0))); if (t == from + held(p)) server(mc, q -> PacketDistributor.sendToPlayer(q, new CrossReverieCue(q.getId(), 900 + n, p, 1, x, y, z, 0, 0))); from += held(p) + 8; }
        return t > from;
    }

    private void cue(Minecraft mc, Cast c, int phase, int ticks) { server(mc, p -> PacketDistributor.sendToPlayer(p, new CrossReverieCue(p.getId(), 700 + cast, c.page == Page.GRAVITY_ABYSS && phase == 0 ? Page.DARK_ARC_SEEK : c.page, phase, x, top(p, x, z + c.far) + (c.page == Page.GRAVITY_ABYSS ? 1.35 : 0), z + c.far, ticks, c.page == Page.GRAVITY_ABYSS && phase == 0 ? 4 : c.wide))); }

    /** The land White Nova leaves, made by the mod's own code. */
    private static void scar(ServerPlayer p, net.minecraft.world.phys.Vec3 at, int wide) {
        try { var m = Class.forName("dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieTerrain").getDeclaredMethod("start", ServerPlayer.class, net.minecraft.world.phys.Vec3.class, int.class); m.setAccessible(true); m.invoke(null, p, at, wide); say("scar started in " + p.gameMode.getGameModeForPlayer()); }
        catch (ReflectiveOperationException e) { say("WRONG scar " + e); }
    }

    /** Only the newest film; the older ones are on claude/look-out of the commits that made them. */
    private static final boolean ONLY_ALMIGHTY = true, ALMIGHTY_ONLY_HIS = true;
    /** Whether the mod sees that a spirit of every element is there, and that one is missing. */
    private static void spirits(ServerPlayer p) {
        try {
            var link = Class.forName("dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowLink").getDeclaredField("now"); link.setAccessible(true); Object now = link.get(null); var asks = now.getClass().getMethod("spirits", net.minecraft.world.entity.LivingEntity.class);
            Class<?> element = Class.forName("io.github.manasmods.tensura.ability.magic.Element"), level = Class.forName("io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic$SpiritLevel"); Object store = Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getSpiritFrom", net.minecraft.world.entity.LivingEntity.class).invoke(null, p);
            var set = Class.forName("io.github.manasmods.tensura.storage.spirit.ISpiritWielder").getMethod("setSpiritLevel", element, level); var out = new StringBuilder("SPIRITS none: " + asks.invoke(now, p));
            for (Object e : (List<?>) element.getMethod("getCommonElemental").invoke(null)) { set.invoke(store, e, level.getMethod("byId", int.class).invoke(null, 1)); out.append(", with ").append(e).append(": ").append(asks.invoke(now, p)); } say(out.toString());
        } catch (Exception e) { say("WRONG spirits " + e); }
    }
    private void count(Minecraft mc, String when) {
        server(mc, p -> { var all = new StringBuilder(); for (var e : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(130), v -> v != p)) all.append(' ').append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()).append('=').append(Math.round(e.getHealth())).append('/').append(Math.round(e.getMaxHealth())); say("ALMIGHTY " + when + ": ground " + top(p, x, z) + " at the middle, " + top(p, x + 60, z) + " at 60 blocks;" + all); });
    }

    private void step(Minecraft mc) {
        int t = ticks - at; roll(mc);
        switch (phase) {
            case 0 -> { if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) { mc.options.pauseOnLostFocus = false; CreateWorldScreen.openFresh(mc, mc.screen); next(); } }
            case 1 -> {
                if (!(mc.screen instanceof CreateWorldScreen c) || mc.getOverlay() != null) return;
                for (var type : c.getUiState().getNormalPresetList()) if (type.preset() != null && type.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT)) c.getUiState().setWorldType(type);
                for (var b0 : c.children()) if (b0 instanceof Button b && b.active && b.getMessage().getContents() instanceof TranslatableContents k && k.getKey().equals("selectWorld.create")) { b.onPress(); next(); return; }
            }
            case 2 -> { if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || t < 200) return; mc.setScreen(null); NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Post.class, e -> drawn++); mc.options.renderDistance().set(12); next(); }
            case 3 -> { if (t < 60) return; if (mc.screen != null) mc.setScreen(null); server(mc, p -> {
                commands(p, "gamemode creative", "time set 13000", "weather clear", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "kill @e[type=!player]"); x = p.getX() + 300; z = p.getZ(); y = top(p, x, z); p.getAbilities().flying = false; p.onUpdateAbilities(); p.teleportTo(p.serverLevel(), x, y, z, 0, 8);
            }); next(); }
            case 4 -> { if (t < 300) return; server(mc, p -> { // hills of real earth, the flat world is only three blocks deep
                var l = p.serverLevel(); int cx = (int) x, cz = (int) z + 10, low = (int) top(p, x, z); var at = new net.minecraft.core.BlockPos.MutableBlockPos(); long count = 0;
                for (int i = -128; i <= 128; i++) for (int j = -128; j <= 128; j++) { double d = Math.hypot(i, j) / 128; if (d >= 1) continue; double edge = Math.min(1, (1 - d) * 3.2), high = (11 + 2.2 * Math.sin(i * .05) * Math.cos(j * .043) + 3.5 * Math.max(0, Math.hypot(i, j) - 45) / 60 * (1 + Math.sin(i * .09 + j * .07))) * edge * edge * (3 - 2 * edge); int n = (int) Math.round(high);
                    for (int k = 0; k < n; k++) { l.setBlock(at.set(cx + i, low + k, cz + j), (k == n - 1 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : k > n - 4 ? net.minecraft.world.level.block.Blocks.DIRT : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState(), 2 | 16); count++; } }
                y = top(p, x, z); p.teleportTo(p.serverLevel(), x, y, z, 0, 8); say("hills " + count);
                for (int i = 0; i < 70; i++) { double g = i * 2.4, d = 20 + i * 1.35, tx = x + Math.cos(g) * d, tz = z + 10 + Math.sin(g) * d; commands(p, String.format(java.util.Locale.ROOT, "place feature minecraft:%s %d %d %d", i % 3 == 0 ? "birch" : "oak", (int) Math.floor(tx), (int) top(p, tx, tz), (int) Math.floor(tz))); } }); next(); }
            case 5 -> { if (t < 400) return; if (ONLY_ALMIGHTY) { phase = 19; next(); return; } Cast c = CASTS.get(cast); server(mc, p -> { commands(p, "gamemode creative", "kill @e[type=!player]"); p.removeAllEffects(); p.getAbilities().flying = false; p.onUpdateAbilities(); p.teleportTo(p.serverLevel(), x, y, z, 0, 4);
                if (c.far > 0) { stands(p, "minecraft:iron_golem", x, z + c.far, 180); for (int i = 0; i < 6; i++) stands(p, i % 2 == 0 ? "minecraft:husk" : "minecraft:skeleton", x + Math.cos(i) * (7 + i), z + c.far + Math.abs(Math.sin(i)) * (7 + i), 180); } else for (int i = 0; i < 7; i++) stands(p, i % 2 == 0 ? "minecraft:husk" : "minecraft:skeleton", x + (i - 3) * 2.4, z + 9 + 2.4 * (i % 3), 180);
            }); view(mc, CASTS.get(cast).page == Page.GRAVITY_ABYSS ? net.minecraft.client.CameraType.FIRST_PERSON : net.minecraft.client.CameraType.FIRST_PERSON); mc.options.hideGui = CASTS.get(cast).page == Page.GRAVITY_ABYSS; next(); }
            case 6 -> { if (t < 60) return; film(mc, CASTS.get(cast).name, 4); next(); }
            case 7 -> { Cast c = CASTS.get(cast); if (t == 4) cue(mc, c, 0, c.charge + 40); if (t == 4 + c.charge) { cue(mc, c, 1, 0); cue(mc, c, 2, c.fly); } if (t == 4 + c.charge + c.fly) { cue(mc, c, 3, c.stay); if (c.page == Page.WHITE_NOVA) server(mc, p -> { commands(p, "gamemode survival"); scar(p, new net.minecraft.world.phys.Vec3(x, top(p, x, z + c.far), z + c.far), (int) c.wide); }); }
                if (c.page == Page.GRAVITY_ABYSS && t == 4 + c.charge + 100) server(mc, p -> { int n = 0; for (var e : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(40), v -> v != p)) if (Math.abs(e.getX() - x) < 2.6 && n++ < 6) PacketDistributor.sendToPlayer(p, new dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieHitCue(p.getId(), 700 + cast, c.page, e.getId(), e.getUUID(), e.getX(), e.getY(), e.getZ(), e.getBbWidth(), e.getBbHeight(), true, 0)); });
                if (c.page == Page.WHITE_NOVA && t == 4 + c.charge + c.fly + 12) server(mc, p -> commands(p, "kill @e[type=!player]")); // the real spell deals at least 247 damage at the rim
                if (c.page == Page.ABYSSAL_THRONE && t == 4 + c.charge + 176) server(mc, p -> commands(p, "kill @e[type=!player]")); // what the spell does to them at this moment
                if (t > 10 + c.charge + c.fly + c.stay) { film(mc, null, 0); say(c.name + " camera is " + mc.options.getCameraType() + ", " + filmed + " pictures"); next(); } }
            case 8 -> { if (t < 60) return; if (cast == 0 && !shown) { if (t == 60) { server(mc, p -> { commands(p, "kill @e[type=!player]"); p.teleportTo(p.serverLevel(), x, y, z, 0, -4); }); mc.options.hideGui = true; } if (t < 90) return; if (t == 90) film(mc, "sigils", 8); if (!sigils(mc, t - 92)) return; film(mc, null, 0); shown = true; say("sigils filmed " + filmed); at = ticks; return; } if (++cast < CASTS.size()) { phase = 5; at = ticks; return; } say("FINISHED"); Runtime.getRuntime().halt(0); }
            // the world buster of the Shadow Slime: first as somebody else sees it, 85 blocks away, then really let go by the player
            case 20 -> { if (ALMIGHTY_ONLY_HIS) { next(); return; } if (t == 1) { server(mc, p -> { commands(p, "gamemode creative", "kill @e[type=!player]"); p.getAbilities().flying = false; p.onUpdateAbilities(); commands(p, String.format(java.util.Locale.ROOT, "setblock %d %d %d minecraft:stone", (int) x, (int) top(p, x, z - 85) + 3, (int) z - 85)); p.teleportTo(p.serverLevel(), x, top(p, x, z - 85) + 4, z - 85, 0, -16); stands(p, "minecraft:husk", x, z, 180); }); view(mc, net.minecraft.client.CameraType.FIRST_PERSON); }
                if (t == 100) film(mc, "bystander", 5);
                if (t == 104) server(mc, p -> { var who = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(160)).get(0); PacketDistributor.sendToPlayer(p, new dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload(new dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue("shadow_world", 0, who.getId(), -1, who.getX(), who.getY(), who.getZ(), 1.8f, who.getX(), who.getY(), who.getZ(), dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.WORLD_OPENS, .6f, 60, 90, 4242, new double[0]))); });
                if (t == 104 + 575) { film(mc, null, 0); say("bystander filmed " + filmed); next(); } }
            case 21 -> { if (t == 3) server(mc, Pictures::spirits); if (t == 1) server(mc, p -> { commands(p, "kill @e[type=!player]", "gamemode survival", "effect give @s minecraft:resistance 600 4 true"); p.teleportTo(p.serverLevel(), x, y, z, 0, 4); });
                if (t == 60) { mc.options.hideGui = false; server(mc, p -> { for (int i = 0; i < 9; i++) stands(p, i % 2 == 0 ? "minecraft:husk" : "minecraft:skeleton", x + Math.cos(i * 2.4) * (7 + 3 * i), z + Math.sin(i * 2.4) * (7 + 3 * i), 180); stands(p, "minecraft:warden", x + 12, z + 14, 180); stands(p, "minecraft:cow", x - 10, z + 8, 0); stands(p, "minecraft:villager", x + 9, z - 7, 0); }); }
                if (t == 90) { count(mc, "before"); film(mc, "almighty", 4); }
                if (t == 94) server(mc, p -> { dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic.release(p, dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike.GALAXY, 1);
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(p.level().getGameTime() - 6, p.level().getDayTime(), true)); say("the clock was set back"); }); // as a slow server does
                if (t == 94 + 300) count(mc, "while he speaks"); if (t == 94 + 880) { count(mc, "after"); film(mc, null, 0); say("almighty filmed " + filmed + ", camera is " + mc.options.getCameraType()); }
                if (t == 94 + 950) { say("he is at " + mc.player.position() + " health " + mc.player.getHealth()); picture(mc, "almighty-after"); say("FINISHED"); Runtime.getRuntime().halt(0); } }
            default -> { }
        }
    }
}
