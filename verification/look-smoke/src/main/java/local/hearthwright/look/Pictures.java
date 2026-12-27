package local.hearthwright.look;

import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.Worthy;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.YieldTalk;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonTalk;
import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookChoice;
import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Opens a new world, puts dragons in human form in a row and takes pictures of them and of our windows. */
@Mod("hearthwright_look")
public final class Pictures {
    private static final String[] KINDS = {"storm", "frost", "scorch", "chaos", "elemental_wind", "elemental_water"};
    /** quests: only the Quests tab and the quest book. all: everything else, 14 minutes. */
    private static final String PART = "shadow";
    private int phase, at, ticks;
    private final List<Integer> ids = new ArrayList<>();
    private volatile int villager = -1;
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

    private void stand(Minecraft mc, double dx, double dz, float yaw, float pitch) { server(mc, p -> p.teleportTo(p.serverLevel(), x + dx, y, z + dz, yaw, pitch)); }

    private void turn(Minecraft mc, float yaw) {
        server(mc, p -> { for (int id : ids) if (p.level().getEntity(id) instanceof LivingEntity e) { e.moveTo(e.getX(), e.getY(), e.getZ(), yaw, 0); e.setYBodyRot(yaw); e.setYHeadRot(yaw); } });
    }

    private void press(Minecraft mc, String label) {
        for (var c : new ArrayList<>(mc.screen.children())) if (c instanceof Button b && b.active && b.getMessage().getString().equals(label)) { b.onPress(); return; }
        System.out.println("[LOOK] WRONG no button " + label);
    }

    private static Object star(String method, Class<?> type, Object with) {
        try {
            var m = Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StarKing").getDeclaredMethod(method, type);
            m.setAccessible(true);
            return m.invoke(null, with);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static Object fallen(ServerPlayer p) { return star("fallen", net.minecraft.server.MinecraftServer.class, p.server); }

    private static void slay(ServerPlayer p) {
        try {
            Object data = Class.forName("com.github.wal_bos.veldanava.boss.FightData").getMethod("get", net.minecraft.server.MinecraftServer.class).invoke(null, p.server);
            var m = data.getClass().getDeclaredMethod("markSlain");
            m.setAccessible(true);
            m.invoke(data);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static Object live(ServerPlayer p) throws ReflectiveOperationException {
        Class<?> c = Class.forName("dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StorySavedData");
        var get = c.getDeclaredMethod("get", net.minecraft.server.level.ServerLevel.class); get.setAccessible(true);
        var live = c.getDeclaredMethod("live"); live.setAccessible(true);
        return ((java.util.Collection<?>) live.invoke(get.invoke(null, p.serverLevel()))).iterator().next();
    }

    private static Object part(ServerPlayer p, String name) {
        try { Object r = live(p); var f = r.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(r); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static BlockPos camp(ServerPlayer p) { return (BlockPos) part(p, "camp"); }

    /** Turns towards the camp. */
    private static void look(ServerPlayer p) {
        p.teleportTo(p.serverLevel(), p.getX() - 6, p.getY(), p.getZ() - 4, 0, 0);
        BlockPos c = camp(p);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new net.minecraft.world.phys.Vec3(c.getX(), p.getEyeY(), c.getZ()));
        System.out.println("[LOOK] the camp is at " + c);
    }

    private static void strike(ServerPlayer p) {
        if (!(p.serverLevel().getEntity((java.util.UUID) part(p, "leader")) instanceof LivingEntity e)) { System.out.println("[LOOK] WRONG no leader"); return; }
        for (int i = 0; i < 50 && e.isAlive(); i++) { e.invulnerableTime = 0; e.hurt(p.damageSources().playerAttack(p), 1000); }
        System.out.println("[LOOK] the leader is alive " + e.isAlive());
    }

    /** What MCA: Quests has put on the maps. */
    private static void markers(String when) throws ReflectiveOperationException {
        System.out.println("[LOOK] markers, " + when + ": " + Class.forName("dev.otectus.mcaquests.client.QuestWaypointSync").getMethod("lastReport").invoke(null));
        for (Object b : (Iterable<?>) Class.forName("dev.otectus.mcaquests.client.map.ClientMapWaypointRegistry").getMethod("backends").invoke(null))
            System.out.println("[LOOK] markers, " + when + ", " + b.getClass().getMethod("id").invoke(b) + ": " + b.getClass().getMethod("appliedKeys").invoke(b));
    }

    /** Every step to Xaero's own store of markers, and what it says. */
    private static void xaero() {
        Object o = null; String at = "";
        try {
            for (String[] c : new String[][] {{"xaero.common.XaeroMinimapSession", "getCurrentSession"}, {null, "getWaypointsManager"}, {null, "getWorldState"}, {null, "getAutoRootContainerPath"}}) {
                at = c[1];
                o = c[0] != null ? Class.forName(c[0]).getMethod(c[1]).invoke(null) : o.getClass().getMethod(c[1]).invoke(o);
                System.out.println("[LOOK] xaero " + at + " = " + o);
                if (o == null) break;
                if (at.equals("getWorldState")) for (String more : List.of("getAutoWorldPath", "getAutoContainerPathIgnoreCaseCache")) System.out.println("[LOOK] xaero " + more + " = " + o.getClass().getMethod(more).invoke(o));
            }
            Object w = Class.forName("xaero.map.WorldMapSession").getMethod("getCurrentSession").invoke(null);
            System.out.println("[LOOK] xaero world map session = " + w);
            if (w != null) {
                Object m = w.getClass().getMethod("getMapProcessor").invoke(w);
                for (String q : List.of("getMapWorld", "getCurrentWorldId", "getCurrentDimId", "getCurrentMWId", "isMapWorldUsable")) try { System.out.println("[LOOK] xaero map " + q + " = " + m.getClass().getMethod(q).invoke(m)); } catch (NoSuchMethodException e) { System.out.println("[LOOK] xaero map has no " + q); }
            }
        } catch (ReflectiveOperationException | RuntimeException e) { System.out.println("[LOOK] xaero stopped at " + at + ": " + e + " " + e.getCause()); }
    }

    private static void key(String name) {
        for (var k : Minecraft.getInstance().options.keyMappings) if (k.getName().contains(name)) { System.out.println("[LOOK] key " + k.getName()); net.minecraft.client.KeyMapping.click(k.getKey()); }
    }

    private BlockPos home;

    /** A small house of planks with a bed and a door, which MCA knows as a village. */
    private void village(ServerPlayer p) {
        var level = p.serverLevel();
        for (String c : List.of("gamemode creative", "time set 1000", "weather clear", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "difficulty normal",
            "forceload add ~-112 ~-112 ~112 ~112")) p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c);
        home = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.blockPosition()).offset(6, -1, 6);
        for (int i = 1; i <= 7; i++) for (int j = 1; j <= 7; j++) for (int k = 0; k <= 4; k++)
            level.setBlockAndUpdate(home.offset(i, k, j), (k == 0 || k == 4 || i == 1 || i == 7 || j == 1 || j == 7 ? Blocks.OAK_PLANKS : Blocks.AIR).defaultBlockState());
        var door = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.NORTH);
        level.setBlockAndUpdate(home.offset(4, 1, 1), door);
        level.setBlockAndUpdate(home.offset(4, 2, 1), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        var bed = Blocks.WHITE_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.EAST);
        level.setBlockAndUpdate(home.offset(3, 1, 4), bed);
        level.setBlockAndUpdate(home.offset(4, 1, 4), bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
    }

    private void resident(ServerPlayer p) {
        var level = p.serverLevel();
        try {
            var manager = Class.forName("net.conczin.mca.server.world.data.VillageManager");
            Object result = manager.getMethod("processBuilding", BlockPos.class).invoke(manager.getMethod("get", net.minecraft.server.level.ServerLevel.class).invoke(null, level), home.offset(3, 1, 4));
            var npc = (net.minecraft.world.entity.AgeableMob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:female_villager")).create(level);
            npc.setAge(0);
            npc.moveTo(home.getX() + 4.5, home.getY() + 1, home.getZ() - 1.5, 180, 0);
            npc.setCustomName(Component.literal("Anna"));
            level.addFreshEntity(npc);
            npc.getBrain().setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME, net.minecraft.core.GlobalPos.of(level.dimension(), home.offset(4, 1, 4)));
            Object residency = npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            npc.setNoAi(true);
            villager = npc.getId();
            say("building " + result + ", home " + residency.getClass().getMethod("getHomeVillage").invoke(residency));
            p.teleportTo(level, npc.getX(), npc.getY(), npc.getZ() - 2.5, 0, 0);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** Opens the Quests tab, and one of our folders in it. */
    private void tab(Minecraft mc, String folder) throws ReflectiveOperationException {
        for (var f : mc.screen.getClass().getDeclaredFields()) if (f.getType().getSimpleName().equals("CinematicDialogueGui")) {
            f.setAccessible(true);
            var g = f.get(mc.screen).getClass().getDeclaredField("selectedCategoryId");
            g.setAccessible(true);
            g.set(f.get(mc.screen), "quests");
            System.out.println("[LOOK] quests tab opened, folder " + folder);
        }
        if (folder == null) return;
        var f = Class.forName("dev.yucktheslime.tensurahearthwright.client.story.StoryBoardRows").getDeclaredField("folder");
        f.setAccessible(true);
        for (Object o : f.getType().getEnumConstants()) if (o.toString().equals(folder)) f.set(null, o);
    }

    private static void book(long id) throws ReflectiveOperationException {
        Class.forName("dev.ftb.mods.ftbquests.client.ClientQuestFile").getMethod("openBookToQuestObject", long.class).invoke(null, id);
    }

    private LivingEntity foe;
    private int milim;
    private volatile boolean given;

    private static void say(String what) { System.out.println("[LOOK] yield: " + what); }

    private static Object rejection(ServerPlayer p) {
        try { return Class.forName("dev.tensurablade.DragonEligibility").getMethod("rejection", net.minecraft.world.entity.player.Player.class).invoke(null, p); }
        catch (ReflectiveOperationException e) { return e; }
    }

    /** Sends a message of MCA Social Expansion like its own screens do. */
    private static void social(String name, Object... with) {
        try { net.neoforged.neoforge.network.PacketDistributor.sendToServer((net.minecraft.network.protocol.common.custom.CustomPacketPayload) java.util.Arrays.stream(Class.forName("com.joelj.mcasocial.network." + name).getConstructors())
            .filter(c -> c.getParameterCount() == with.length && c.getParameterTypes()[0] == java.util.UUID.class).findFirst().orElseThrow().newInstance(with)); }
        catch (ReflectiveOperationException e) { System.out.println("[LOOK] WRONG " + name + " " + e); }
    }

    private void arrive(ServerPlayer p, String who) {
        given = false;
        Mob e = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(who)).create(p.serverLevel());
        e.moveTo(x, y, z - 4, 0, 0);
        e.finalizeSpawn(p.serverLevel(), p.serverLevel().getCurrentDifficultyAt(e.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null);
        say(who + " arrived " + p.serverLevel().addFreshEntity(e) + " with " + e.getHealth());
        villager = e.getId();
    }

    /** Hits until he gives in. */
    private boolean beaten(Minecraft mc, String name) {
        if (given) return true;
        server(mc, p -> {
            if (given || !(p.level().getEntity(villager) instanceof Mob e)) return;
            for (int i = 0; i < 20 && !BossYield.yielded(e) && e.isAlive(); i++) { e.invulnerableTime = 0; e.hurt(p.damageSources().playerAttack(p), 100000); }
            if (ticks % 40 == 0) say(name + " has " + e.getHealth() + " alive " + e.isAlive());
            if (BossYield.yielded(e)) { given = true; say(name + " gave in, health " + e.getHealth() + "/" + e.getMaxHealth() + ", worthy " + Worthy.is(p)); }
        });
        return false;
    }

    private void click(Minecraft mc) {
        if (mc.screen != null) return;
        var e = mc.level.getEntity(villager);
        if (e != null) mc.gameMode.interact(mc.player, e, InteractionHand.MAIN_HAND);
    }

    private void after(ServerPlayer p, String name) {
        LivingEntity e = (LivingEntity) p.level().getEntity(villager);
        say(name + " ten seconds later: " + (e == null ? "missing" : "alive " + e.isAlive() + " health " + e.getHealth() + " target " + ((Mob) e).getTarget() + " pose " + e.getPose()));
    }

    private boolean waited(int n) { return ticks - at >= n; }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (mc.screen != null && List.of("DestinyScreen", "ReincarnationScreen").contains(mc.screen.getClass().getSimpleName())) mc.setScreen(null);
        try { step(mc); } catch (Throwable t) { System.out.println("[LOOK] WRONG " + t); t.printStackTrace(); next(); }
        if (phase > 0 && waited(2400)) { picture(mc, "stuck-in-phase-" + phase); System.out.println("[LOOK] FINISHED stuck"); Runtime.getRuntime().halt(1); }
    }

    private void step(Minecraft mc) throws ReflectiveOperationException {
        switch (phase) {
            case 0 -> { if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) { mc.options.pauseOnLostFocus = false; CreateWorldScreen.openFresh(mc, mc.screen); next(); } }
            case 1 -> {
                if (!PART.equals("all") && mc.screen instanceof CreateWorldScreen c && mc.getOverlay() == null)
                    for (var type : c.getUiState().getNormalPresetList()) if (type.preset() != null && type.preset().is(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT)) c.getUiState().setWorldType(type);
                if (mc.screen instanceof CreateWorldScreen && mc.getOverlay() == null) for (var c : mc.screen.children())
                    if (c instanceof Button b && b.active && b.getMessage().getContents() instanceof TranslatableContents t && t.getKey().equals("selectWorld.create")) { b.onPress(); next(); return; }
            }
            case 2 -> {
                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || (mc.screen != null && !waited(200))) return;
                if (mc.screen != null) { System.out.println("[LOOK] closing " + mc.screen.getClass()); mc.setScreen(null); }
                next();
                if (PART.equals("shadow")) { phase = 110; at = ticks; return; }
                if (!PART.equals("all")) { phase = 50; server(mc, this::village); return; }
                server(mc, p -> {
                    var commands = p.server.getCommands();
                    for (String c : List.of("gamemode creative", "time set 6000", "weather clear", "gamerule doDaylightCycle false", "gamerule doMobSpawning false")) commands.performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c);
                    x = Math.floor(p.getX()) + 0.5; z = Math.floor(p.getZ()) + 0.5; y = 180;
                    for (int i = -14; i <= 14; i++) for (int j = -14; j <= 14; j++) p.serverLevel().setBlockAndUpdate(BlockPos.containing(x + i, y - 1, z + j), Blocks.GRASS_BLOCK.defaultBlockState());
                    p.teleportTo(p.serverLevel(), x, y, z, 0, 5);
                    for (int i = 0; i < KINDS.length; i++) {
                        TrueDragonEntity d = ModEntities.TRUE_DRAGON.get().create(p.serverLevel());
                        d.configureSpecies(KINDS[i], false);
                        d.setHumanoidForm(true);
                        d.setNoAi(true);
                        d.moveTo(x + (2.5 - i) * 1.6, y, z + 5, 180, 0);
                        d.setYBodyRot(180); d.setYHeadRot(180);
                        if (!p.serverLevel().addFreshEntity(d)) System.out.println("[LOOK] WRONG no " + KINDS[i]);
                        ids.add(d.getId());
                    }
                    Mob v = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:female_villager")).create(p.serverLevel());
                    v.moveTo(x, y, z - 4, 0, 0); v.setNoAi(true); v.setCustomName(Component.literal("Anna"));
                    p.serverLevel().addFreshEntity(v);
                    villager = v.getId();
                });
            }
            case 3 -> { if (waited(160)) { mc.setScreen(null); picture(mc, "1-born"); next(); } }
            case 4 -> {
                DragonLookChoice c = new DragonLookChoice(true, "female/15", "female/cleric/2", -1, -1, 0, -1, 100, 100, 40);
                for (int i = 0; i < ids.size(); i++) if (mc.level.getEntity(ids.get(i)) instanceof LivingEntity e)
                    DragonLookChoice.write(e, i < 5 ? c.build(i) : new DragonLookChoice(false, "male/1", "male/guard/0", -1, -1, 0, -1, 100, 100, 40).build(3));
                next();
            }
            case 5 -> { if (waited(20)) { picture(mc, "2-body-types-front"); turn(mc, 100); next(); } }
            case 6 -> { if (waited(60)) { picture(mc, "3-body-types-side"); turn(mc, 180); next(); } }
            case 7 -> { if (waited(40)) { server(mc, p -> { var e = (LivingEntity) p.level().getEntity(ids.get(2)); p.teleportTo(p.serverLevel(), e.getX(), y, e.getZ() - 3, 0, 0); }); next(); } }
            case 8 -> { if (waited(30)) { server(mc, p -> DragonTalk.open(p, (LivingEntity) p.level().getEntity(ids.get(2)))); next(); } }
            case 9 -> { if (waited(50)) { picture(mc, "4-talk"); mc.setScreen(null); next(); } }
            case 10 -> { if (waited(30)) { server(mc, p -> DragonLookHandler.open(p, (LivingEntity) p.level().getEntity(ids.get(2)))); next(); } }
            case 11 -> { if (waited(30)) { picture(mc, "5-look-body"); press(mc, "Style"); next(); } }
            case 12 -> { if (waited(20)) { picture(mc, "6-look-style"); mc.setScreen(null); server(mc, p -> p.teleportTo(p.serverLevel(), x, y, z - 1, 180, 0)); next(); } }
            case 13 -> {
                if (!waited(40)) return;
                var v = mc.level.getEntity(villager);
                mc.gameMode.interactAt(mc.player, v, new EntityHitResult(v, v.position().add(0, 1, 0)), InteractionHand.MAIN_HAND);
                next();
            }
            case 14 -> {
                if (!waited(100)) return;
                picture(mc, "7-mca-to-compare"); mc.setScreen(null); next();
                server(mc, p -> {
                    if (p.level().getEntity(villager) != null) p.level().getEntity(villager).discard();
                    Mob her = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("tensura_neb:luminous_valentine")).create(p.serverLevel());
                    her.moveTo(x, y, z - 4, 0, 0); her.setNoAi(true);
                    p.serverLevel().addFreshEntity(her); villager = her.getId();
                });
            }
            case 15 -> {
                if (!waited(60)) return;
                var her = mc.level.getEntity(villager);
                System.out.println("[LOOK] clicked " + her);
                mc.gameMode.interact(mc.player, her, InteractionHand.MAIN_HAND); next();
            }
            case 16 -> { if (waited(50)) { picture(mc, "8-luminous"); mc.screen.keyPressed('1', 0, 0); next(); } }
            case 17 -> { if (waited(40)) { picture(mc, "9-luminous-worship"); server(mc, p -> {
                System.out.println("[LOOK] faith " + dev.yucktheslime.tensurahearthwright.modules.luminous.Faith.of(p) + " effects " + p.getActiveEffects());
                System.out.println("[LOOK] FINISHED"); }); next(); } }
            case 18 -> { if (waited(40)) { mc.setScreen(null); next(); } }
            case 19 -> { if (waited(30)) { mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); next(); } }
            case 20 -> { if (waited(30)) { picture(mc, "10-protection"); mc.setScreen(null); next(); server(mc, p -> { p.level().getEntity(villager).discard(); arrive(p, "tensura_blade:reinhard_challenge_boss"); say("rejected before: " + rejection(p)); }); } }
            case 21 -> { if (beaten(mc, "Reinhard")) next(); }
            case 22 -> { if (waited(40)) { click(mc); next(); } }
            case 23 -> { if (waited(50)) { picture(mc, "11-reinhard-talk"); press(mc, "Relationships"); next(); } }
            case 24 -> { if (waited(30)) { picture(mc, "12-reinhard-relationships"); press(mc, "You're pretty strong. You should join me."); next(); } }
            case 25 -> { if (waited(30)) { picture(mc, "13-reinhard-joined"); mc.setScreen(null); next(); server(mc, p -> {
                say("owner is the player " + p.getUUID().equals(BossYield.owner(p.level().getEntity(villager))) + ", rejected now: " + rejection(p));
                p.teleportTo(p.serverLevel(), x, y, z + 11, 180, 0);
                Mob husk = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                husk.moveTo(x + 3, y, z + 8, 0, 0); husk.setPersistenceRequired();
                p.serverLevel().addFreshEntity(husk); foe = husk;
                p.setLastHurtMob(husk);
            }); } }
            case 26 -> { if (waited(160)) { picture(mc, "14-at-your-side"); next(); server(mc, p -> {
                var e = p.level().getEntity(villager);
                say("follower is " + Math.round(e.distanceTo(p)) + " blocks away, the husk is " + (foe.isAlive() ? "alive with " + foe.getHealth() : "dead"));
                p.getInventory().clearContent();
                p.teleportTo(p.serverLevel(), e.getX(), e.getY(), e.getZ() + 2, 180, 0);
                YieldTalk.answer(p, "yield:" + e.getId(), "leave");
                YieldTalk.answer(p, "yield:" + e.getId(), "go");
                say("gone " + e.isRemoved() + ", sword " + p.getInventory().items.stream().filter(i -> !i.isEmpty()).toList());
                var sword = p.getInventory().items.stream().filter(i -> !i.isEmpty()).findFirst();
                p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "hearthwright worthy @s false");
                say("after the command false: " + rejection(p));
                p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "hearthwright worthy");
                say("after the command: " + rejection(p));
                p.teleportTo(p.serverLevel(), x, y, z, 180, 0);
                arrive(p, "foxboss_leon_cromwell:leon_cromwell");
            }); } }
            case 27 -> { if (waited(20) && beaten(mc, "Leon")) { next(); } }
            case 28 -> { if (waited(200)) { click(mc); if (waited(230)) { picture(mc, "15-leon"); mc.setScreen(null); next(); server(mc, p -> { after(p, "Leon"); p.level().getEntity(villager).discard(); arrive(p, "foxboss:milim"); }); } } }
            case 29 -> { if (waited(20) && beaten(mc, "Milim")) { milim = ticks; phase = 40; at = ticks; } }
            case 40 -> { if (waited(200)) { click(mc); if (waited(230)) { picture(mc, "16-milim"); mc.setScreen(null); phase = 30; at = ticks; server(mc, p -> { after(p, "Milim"); p.level().getEntity(villager).discard(); });
                server(mc, p -> {
                System.out.println("[LOOK] star king: mod seen " + star("loaded", String.class, "tensura_veldanava") + ", fallen in a new world " + fallen(p));
                slay(p);
                System.out.println("[LOOK] star king: fallen after his defeat " + fallen(p));
                x = p.getX(); y = p.getY(); z = p.getZ();
                System.out.println("[LOOK] star king: the way opens " + star("go", ServerPlayer.class, p) + ", fallen now " + fallen(p) + ", player in " + p.level().dimension().location() + " at " + p.blockPosition());
            }); } } }
            case 30 -> { if (waited(200)) { picture(mc, "21-star-king"); next(); } }
            case 31 -> { if (waited(300)) { picture(mc, "22-star-king-fight"); next(); server(mc, p -> {
                int there = 0;
                for (var e : p.serverLevel().getAllEntities()) if (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("tensura_veldanava")) { there++; System.out.println("[LOOK] star king: there " + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())); }
                System.out.println("[LOOK] star king: " + there + " of his, player in " + p.level().dimension().location() + " alive " + p.isAlive() + ", fallen " + fallen(p));
                p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "veldanava boss status");
                p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "hearthwright_story web");
            }); } }
            case 32 -> { if (waited(60)) { mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen("")); next(); } }
            case 33 -> { if (waited(20)) { picture(mc, "23-progress"); Runtime.getRuntime().halt(0); } }
            case 50 -> { if (waited(300)) { server(mc, p -> resident(p)); next(); if (PART.equals("texts")) phase = 80; } }
            case 80 -> { if (waited(200)) { next(); server(mc, p -> p.setItemInHand(InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mcasocial:smartphone"))))); } }
            case 81 -> { if (waited(40)) { var v = mc.level.getEntity(villager); mc.gameMode.interactAt(mc.player, v, new EntityHitResult(v, v.position().add(0, 1, 0)), InteractionHand.MAIN_HAND); next(); } }
            case 82 -> { if (waited(60)) { picture(mc, "61-in-person"); mc.setScreen(null); social("RequestOpenContactPacket", mc.level.getEntity(villager).getUUID(), 0); next(); } }
            case 83 -> { if (waited(60)) { picture(mc, "62-messages-empty"); press(mc, "Hello"); next(); } }
            case 84 -> { if (waited(200)) { picture(mc, "63-first-answer"); press(mc, "Their day"); next(); } }
            case 85 -> { if (waited(200)) { press(mc, "Joke"); next(); } }
            case 86 -> { if (waited(200)) { picture(mc, "64-three-answers"); press(mc, "More..."); next(); } }
            case 87 -> { if (waited(30)) { picture(mc, "65-more"); mc.setScreen(null); social("ContactInteractPacket", mc.level.getEntity(villager).getUUID(), "chismear", 0); next(); } }
            case 88 -> { if (waited(60)) { picture(mc, "66-toast"); next(); server(mc, p -> dev.yucktheslime.tensurahearthwright.modules.text.Texts.setBrain(new dev.yucktheslime.tensurahearthwright.api.TextBrain() {
                public boolean ready(ServerPlayer player, java.util.UUID contact) { return true; }
                public boolean typed(ServerPlayer player, java.util.UUID contact, String text) { dev.yucktheslime.tensurahearthwright.modules.text.Texts.reply(player, contact, "", "You wrote: " + text); return true; }
            })); social("RequestOpenContactPacket", mc.level.getEntity(villager).getUUID(), 1); } }
            case 89 -> { if (waited(60)) {
                for (var c : mc.screen.children()) if (c instanceof net.minecraft.client.gui.components.EditBox b) b.setValue("Are you coming to the market tomorrow?");
                press(mc, "Send"); next(); } }
            case 90 -> { if (waited(40)) { picture(mc, "67-letter-typed"); social("RequestOpenContactPacket", mc.level.getEntity(villager).getUUID(), 2); phase = 97; at = ticks; } }
            case 97, 98 -> { if (waited(40)) { picture(mc, phase == 97 ? "67-crystal" : "67-mirror"); if (phase == 97) mc.setScreen(null);
                if (phase == 98) server(mc, p -> { dev.yucktheslime.tensurahearthwright.modules.text.Texts.setBrain(null); say("about " + dev.yucktheslime.tensurahearthwright.modules.text.Texts.about(p, p.level().getEntity(villager).getUUID())); });
                social("RequestOpenContactPacket", mc.level.getEntity(villager).getUUID(), phase == 97 ? 3 : 4); next(); } }
            case 99 -> { if (waited(60)) { picture(mc, "67-book"); mc.setScreen(null); phase = 90; next(); server(mc, p -> { p.level().getEntity(villager).discard(); p.setItemInHand(InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND)); x = p.getX(); y = p.getY(); z = p.getZ() + 7; arrive(p, "tensura_neb:luminous_valentine"); ((Mob) p.level().getEntity(villager)).setNoAi(true); }); } }
            case 91 -> { if (waited(40)) { server(mc, p -> dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.open(p, p.level().getEntity(villager), net.minecraft.world.item.ItemStack.EMPTY)); next(); } }
            case 92 -> { if (waited(60)) { picture(mc, "68-luminous-menu"); press(mc, "Give her: Diamond"); next(); } }
            case 93 -> { if (waited(40)) { picture(mc, "69-luminous-gift"); press(mc, "Travel with me. (locked)"); next(); } }
            case 94 -> { if (waited(40)) { picture(mc, "70-luminous-locked"); press(mc, "Tell a joke"); next(); } }
            case 95 -> { if (waited(40)) { picture(mc, "71-luminous-joke"); say("connected " + (mc.getConnection() != null)); next(); } }
            case 96 -> { if (waited(20)) Runtime.getRuntime().halt(0); }
            case 51 -> { if (waited(200)) { var v = mc.level.getEntity(villager); mc.gameMode.interactAt(mc.player, v, new EntityHitResult(v, v.position().add(0, 1, 0)), InteractionHand.MAIN_HAND); next(); } }
            case 52 -> { if (waited(100)) { picture(mc, "31-talk"); tab(mc, null); next(); } }
            case 53 -> { if (waited(100)) { picture(mc, "32-quests-tab"); tab(mc, "SIDE"); next(); } }
            case 54 -> { if (waited(30)) { picture(mc, "33-side-quests"); tab(mc, "WORLD"); next(); } }
            case 55 -> { if (waited(30)) { picture(mc, "34-world-quests"); tab(mc, "EVERYDAY"); next(); } }
            case 56 -> { if (waited(30)) { picture(mc, "35-everyday"); next();
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new dev.yucktheslime.tensurahearthwright.network.StoryBoardPayload.Ask(mc.level.getEntity(villager).getUUID(), "goblin_names")); } }
            case 57 -> { if (waited(60)) { picture(mc, "36-the-villager-asks"); if (mc.screen != null) press(mc, "I'll do it."); next(); } }
            case 58 -> { if (waited(40)) { picture(mc, "37-taken"); mc.setScreen(null); next(); } }
            case 59 -> { if (waited(300)) { next(); server(mc, p -> {
                for (String c : List.of("hearthwright_story status", "hearthwright_story web", "advancement grant @s only tensura_hearthwright:story/two_houses_one_letter"))
                    p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c);
            }); } }
            case 60 -> { if (waited(60)) { mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen("")); next(); } }
            case 61 -> { if (waited(20)) { picture(mc, "38-status"); mc.setScreen(null); phase = 70; at = ticks; server(mc, p -> look(p)); } }
            case 70 -> { if (waited(60)) { markers("taken"); xaero(); picture(mc, "50-marker"); key("open_map"); next(); } }
            case 71 -> { if (waited(100)) { picture(mc, "51-world-map"); mc.setScreen(null); next(); server(mc, p -> { var c = camp(p); p.teleportTo(p.serverLevel(), c.getX() + 3, c.getY(), c.getZ() + 3, 0, 0); }); } }
            case 72 -> { if (waited(200)) { mc.setScreen(null); markers("at the camp"); picture(mc, "52-camp"); next(); server(mc, p -> strike(p)); } }
            case 73 -> { if (waited(200)) { mc.setScreen(null); markers("the leader is down"); picture(mc, "53-go-back"); next(); server(mc, p -> {
                var anna = p.serverLevel().getEntity(villager);
                p.teleportTo(p.serverLevel(), anna.getX(), anna.getY(), anna.getZ() - 2.5, 0, 0);
            }); } }
            case 74 -> { if (waited(100)) { next(); server(mc, p -> {
                try {
                    System.out.println("[LOOK] handed in " + Class.forName("dev.otectus.mcaquests.quest.QuestManager").getMethod("turnIn", ServerPlayer.class, net.minecraft.world.entity.Entity.class, ResourceLocation.class)
                        .invoke(null, p, p.serverLevel().getEntity(villager), ResourceLocation.parse("tensura_hearthwright:goblin_names")));
                } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
            }); } }
            case 75 -> { if (waited(200)) { mc.setScreen(null); markers("finished"); picture(mc, "54-finished"); phase = 62; at = ticks; } }
            case 62 -> { if (waited(200)) { book(5212731749534749055L); next(); } }
            case 63 -> { if (waited(40)) { picture(mc, "39-book-side"); book(5212821985989645410L); next(); } }
            case 64 -> { if (waited(40)) { picture(mc, "40-book-world"); book(5212640297236569759L); next(); } }
            case 65 -> { if (waited(40)) { picture(mc, "41-book-star-king"); System.out.println("[LOOK] FINISHED"); Runtime.getRuntime().halt(0); } }
            default -> { if (phase >= 110) shadow(mc); }
        }
    }

    // ---------------------------------------------------------------- the Shadow Slime
    private static final String SHADOW = "hearthwright shadow ";

    private static void commands(ServerPlayer p, String... all) { for (String c : all) p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c); }

    private static void view(Minecraft mc, net.minecraft.client.CameraType type) { mc.options.setCameraType(type); mc.options.hideGui = true; }

    /** A film: one picture per tick, while the game runs so slowly that the machine can keep up. */
    private String film;
    private int filmed, drawn;

    private void film(Minecraft mc, String name, float ticksPerSecond) {
        film = name; filmed = 0; drawn = 0;
        server(mc, p -> commands(p, "tick rate " + (ticksPerSecond <= 0 ? 20 : ticksPerSecond)));
        try { if (name != null) Files.createDirectories(Path.of("pictures", name)); } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    private void roll(Minecraft mc) {
        if (film == null) return;
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(Path.of("pictures", film, String.format("%04d.png", filmed++))); }
        catch (java.io.IOException e) { System.out.println("[LOOK] WRONG film " + e); }
        if (filmed % 50 == 0) System.out.println("[LOOK] film " + film + " " + filmed + " ticks, " + drawn + " frames drawn, at " + mc.player.position() + " camera " + mc.gameRenderer.getMainCamera().getPosition());
    }

    private static double top(ServerPlayer p, double x, double z) {
        p.serverLevel().getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        return p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    private static void stands(ServerPlayer p, String type, double x, double z, double yaw) { commands(p, String.format(java.util.Locale.ROOT, "summon %s %.1f %.1f %.1f {NoAI:1b,PersistenceRequired:1b,Rotation:[%.0ff,0f]}", type, x, top(p, x, z), z, yaw)); }

    private void shadow(Minecraft mc) {
        var back = net.minecraft.client.CameraType.THIRD_PERSON_BACK; var own = net.minecraft.client.CameraType.FIRST_PERSON;
        int t = ticks - at;
        roll(mc);
        switch (phase) {
            case 110 -> { if (waited(100)) { mc.setScreen(null); NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Post.class, e -> drawn++); mc.options.renderDistance().set(8); server(mc, p -> {
                commands(p, "gamemode creative", "time set 13000", "weather clear", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "kill @e[type=!player]", SHADOW + "slime");
                // dry land with some trees, if there is any near
                var found = p.serverLevel().findClosestBiome3d(k -> k.is(net.minecraft.world.level.biome.Biomes.PLAINS) || k.is(net.minecraft.world.level.biome.Biomes.FOREST) || k.is(net.minecraft.world.level.biome.Biomes.SAVANNA), p.blockPosition(), 3000, 48, 64);
                x = found == null ? p.getX() : found.getFirst().getX() + 40.5; z = found == null ? p.getZ() : found.getFirst().getZ() + 40.5; y = top(p, x, z);
                say("place " + x + " " + y + " " + z + " " + (found == null ? "nothing found" : found.getSecond().getRegisteredName()));
                commands(p, "gamemode creative"); p.getAbilities().flying = false; p.onUpdateAbilities(); p.teleportTo(p.serverLevel(), x, y, z, 0, 14);
                dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime.set(p, dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState.NEW.withColor(1).withSlime(true)); body(p);
                commands(p, SHADOW + "awaken"); say("chosen " + dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime.choose(p, false));
                for (int i = 0; i < 5; i++) commands(p, SHADOW + "grow");
                say("whole " + dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime.of(p) + " skills " + skillsOf(p));
            }); next(); } }
            // the slime itself, hopping in a circle
            case 111 -> { if (mc.screen != null) mc.setScreen(null); if (waited(220)) { view(mc, back); server(mc, p -> { p.removeAllEffects(); say("slime form " + dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeForm.toggle(p)); }); next(); } }
            case 112 -> { if (waited(60)) { film(mc, "slime", 6); next(); } }
            case 113 -> { mc.options.keyUp.setDown(t < 90); mc.options.keyJump.setDown(t < 90 && t % 14 < 2); mc.player.setYRot(mc.player.getYRot() + 3.2f); mc.player.setXRot(16);
                if (t > 110) { film(mc, null, 0); server(mc, p -> say("human form " + dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeForm.toggle(p))); next(); } }
            // Atomic, through his own eyes
            case 114 -> { if (waited(60)) { view(mc, own); mc.options.hideGui = false; server(mc, p -> {
                p.teleportTo(p.serverLevel(), x, top(p, x, z), z, 0, 6); dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.summon(p);
                stands(p, "minecraft:husk", x, z + 17, 180); stands(p, "minecraft:zombie", x - 3, z + 19, 170); stands(p, "minecraft:skeleton", x + 3, z + 18, 190); stands(p, "minecraft:cow", x + 6, z + 14, 90);
            }); next(); } }
            case 115 -> { if (waited(60)) { film(mc, "atomic", 3); next(); } }
            case 116 -> { server(mc, p -> { if (!dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic.charge(p, dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike.ATOMIC, t)) say("WRONG no charge at " + t); });
                if (t >= 56) { server(mc, p -> dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic.release(p, dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike.ATOMIC, 1)); next(); } }
            case 117 -> { if (t > 150) { film(mc, null, 0); server(mc, p -> say("cows alive " + alive(p, "cow") + ", husks alive " + alive(p, "husk"))); next(); } }
            // the full release, next to a village
            case 118 -> { if (waited(20)) { mc.options.renderDistance().set(12); server(mc, p -> { x += 260; y = top(p, x, z); p.teleportTo(p.serverLevel(), x, y, z, 30, 6); }); next(); } }
            case 119 -> { if (waited(700)) { server(mc, p -> {
                y = top(p, x, z); p.teleportTo(p.serverLevel(), x, y, z, 30, 6);
                commands(p, String.format(java.util.Locale.ROOT, "execute in minecraft:overworld run place structure minecraft:village_plains %d ~ %d", (int) x - 70, (int) z + 10));
                for (int i = 0; i < 8; i++) { double a = i * 0.785 + 0.3; stands(p, i % 2 == 0 ? "minecraft:husk" : "minecraft:skeleton", x + Math.cos(a) * (12 + 3 * i), z + Math.sin(a) * (12 + 3 * i), 0); }
                stands(p, "minecraft:cow", x + 7, z - 6, 40); stands(p, "minecraft:cow", x - 20, z - 16, 40);
            }); next(); } }
            case 120 -> { if (waited(200)) { server(mc, p -> say("before: villagers " + alive(p, "villager") + ", enemies " + (alive(p, "husk") + alive(p, "skeleton")) + ", cows " + alive(p, "cow"))); view(mc, back); film(mc, "release", 2); next(); } }
            case 121 -> { server(mc, p -> { if (!dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic.charge(p, dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike.BIOME, t)) say("WRONG no charge at " + t); });
                if (t >= 84) { mc.options.hideGui = false; server(mc, p -> dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic.release(p, dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike.BIOME, 1)); next(); } }
            case 122 -> { if (t > 450) { film(mc, null, 0); server(mc, p -> {
                say("after: villagers " + alive(p, "villager") + ", enemies " + (alive(p, "husk") + alive(p, "skeleton")) + ", cows " + alive(p, "cow") + ", he is at " + p.position() + " in " + p.getActiveEffects());
                p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(p.serverLevel(), x - 95, y + 62, z - 95, -45, 32);
            }); mc.options.hideGui = true; view(mc, own); next(); } }
            case 123 -> { if (waited(160)) { picture(mc, "crater-above"); server(mc, p -> { double low = top(p, x + 6, z + 6); p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(p.serverLevel(), x + 6, low + 3, z + 6, 120, -4); commands(p, "time set 6000"); }); next(); } }
            case 124 -> { if (waited(120)) { picture(mc, "crater-inside"); server(mc, p -> { p.teleportTo(p.serverLevel(), x - 95, y + 62, z - 95, -45, 32); }); next(); } }
            case 125 -> { if (waited(120)) { picture(mc, "crater-day"); say("FINISHED connected " + (mc.getConnection() != null)); Runtime.getRuntime().halt(0); } }
            default -> { }
        }
    }

    private static long alive(ServerPlayer p, String type) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(160), e -> e.isAlive() && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().contains(type)).size();
    }

    /** Nobody chose a new life here, so Tensura still holds the player for a spirit, half seen through. */
    private static void body(ServerPlayer p) {
        try {
            Object e = Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getExistenceFrom", LivingEntity.class).invoke(null, p);
            Class<?> c = Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
            say("spirit " + c.getMethod("isSpiritualForm").invoke(e) + " invisible " + p.isInvisible() + " effects " + p.getActiveEffects());
            c.getMethod("setSpiritualForm", boolean.class).invoke(e, false); c.getMethod("markDirty").invoke(e); p.removeAllEffects(); p.setInvisible(false);
            say("now invisible " + p.isInvisible());
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static String skillsOf(ServerPlayer p) { return dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.getPermanentLearnedSkillIds(p, true) + " race " + dev.yucktheslime.tensurahearthwright.compat.TensuraBridge.getRaceId(p); }
}
