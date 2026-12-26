package dev.yucktheslime.tensurahearthwright.modules.social;

import com.mojang.logging.LogUtils;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEvents;
import dev.yucktheslime.tensurahearthwright.compat.learned.SpellTeachingTalk;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

/**
 * Hears about naming and taming from Tensura: Reincarnated 2.0.1.x. Those are Architectury events in TensuraEntityEvents, not NeoForge ones, so
 * they are reached by name. Tensura tells listeners about a naming before it has checked the cost, and it can still be refused. So this only
 * notes it down, answers "pass", and looks at Tensura's own record one tick later. It never sets a name, an owner or magicules itself.
 * The one thing it refuses is a new name or master for somebody who stands in a story camp right now; nothing has been paid yet at that moment.
 */
public final class TensuraSocialCallbackBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String EVENTS = "io.github.manasmods.tensura.event.TensuraEntityEvents";
    private static boolean hooksRegistered = false;

    /** What Tensura has on record: the magical name and the permanent owner. */
    record Bond(String name, UUID owner) {
        boolean by(UUID player) { return name != null && !name.isBlank() && player.equals(owner); }
    }

    private record Naming(LivingEntity who, UUID player, Bond before, Object candidate, double namerPower, double targetPower) {}

    private static final Queue<Naming> WAITING = new ArrayDeque<>();

    private TensuraSocialCallbackBridge() {}

    public static void registerOptionalHooks() {
        if (hooksRegistered || !ModCompat.isTensuraLoaded()) return;
        hooksRegistered = true;
        List<String> bound = new ArrayList<>();
        if (listen("NAMING_EVENT", "NamingEvent", a -> a[0] instanceof LivingEntity who && a[1] instanceof Player by && StoryDirector.refusesName(who, by), TensuraSocialCallbackBridge::onNaming)) bound.add("naming");
        if (listen("POST_TAME_EVENT", "PostTameEvent", a -> false, TensuraSocialCallbackBridge::onTamed)) bound.add("taming");
        if (bound.size() == 2) LOGGER.info("[Tensura Hearthwright] Listening to Tensura: {}", bound);
        else LOGGER.warn("[Tensura Hearthwright] Only found these Tensura events: {}. Named monsters won't join in socially.", bound);
        listen("FORCE_TAME_EVENT", "ForceTameEvent", a -> a[0] instanceof LivingEntity who && StoryDirector.refusesMaster(who), a -> {});
    }

    private interface Listener { void hear(Object[] args) throws Throwable; }
    private interface Veto { boolean refuses(Object[] args) throws Throwable; }

    private static boolean listen(String field, String type, Veto veto, Listener listener) {
        try {
            ClassLoader loader = TensuraSocialCallbackBridge.class.getClassLoader();
            Object event = Class.forName(EVENTS, true, loader).getField(field).get(null);
            Class<?> shape = Class.forName(EVENTS + "$" + type, false, loader);
            Class<?> result = Class.forName("dev.architectury.event.EventResult", true, loader);
            Object pass = result.getMethod("pass").invoke(null), no = result.getMethod("interruptFalse").invoke(null);
            InvocationHandler handler = (proxy, method, args) -> {
                if (method.getDeclaringClass() == Object.class) return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "Hearthwright " + type;
                };
                try {
                    if (veto.refuses(args)) return no;
                    listener.hear(args);
                } catch (Throwable t) { LOGGER.debug("[Tensura Hearthwright] {} ignored: {}", type, t.toString()); }
                return method.getReturnType().isInstance(pass) ? pass : null;
            };
            Object proxy = Proxy.newProxyInstance(shape.getClassLoader(), new Class<?>[] {shape}, handler);
            Class.forName("dev.architectury.event.Event", false, loader).getMethod("register", Object.class).invoke(event, proxy);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOGGER.warn("[Tensura Hearthwright] Tensura's {} is not there: {}", field, e.toString());
            return false;
        }
    }

    /** name(LivingEntity, Player, Changeable, Changeable, Changeable, Changeable of the name) */
    private static void onNaming(Object[] args) {
        if (args == null || args.length < 3 || !(args[0] instanceof LivingEntity who) || !(args[1] instanceof Player player) || who.level().isClientSide) return;
        synchronized (WAITING) { WAITING.add(new Naming(who, player.getUUID(), bond(who), args[args.length - 1],
            TensuraBridge.getMaxMagicules(player).orElse(Double.NaN), TensuraBridge.getMaxMagicules(who).orElse(Double.NaN))); }
    }

    private static void onTamed(Object[] args) {
        if (args != null && args.length > 0 && args[0] instanceof LivingEntity who && !who.level().isClientSide) HumanoidSocialGate.recordSubordination(who, true);
    }

    /** Both sides of a naming are known here: what was there before, what was asked for, and what Tensura really wrote down. */
    static boolean committed(Bond before, Bond after, String asked, UUID player) {
        return before != null && after != null && after.by(player) && asked != null && !asked.isBlank()
            && after.name().equals(asked) && !after.equals(before);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        List<Naming> now;
        synchronized (WAITING) {
            if (WAITING.isEmpty()) return;
            now = new ArrayList<>(WAITING);
            WAITING.clear();
        }
        Set<UUID> done = new HashSet<>(); // Tensura may announce one naming more than once
        for (Naming n : now) {
            if (!n.who().isAlive() || !(n.who().level() instanceof ServerLevel level)) continue;
            Bond after = bond(n.who());
            if (!committed(n.before(), after, text(n.candidate()), n.player()) || !done.add(n.who().getUUID())) continue;
            remember(n.who(), after);
            thank(level, n.who(), n.player(), after.name());
            if (level.getServer().getPlayerList().getPlayer(n.player()) instanceof ServerPlayer master) {
                NamedEvolution.named(level, n.who(), master, n.namerPower(), n.targetPower());
                StoryDirector.named(n.who(), master, after.name());
                dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb.deed(master, "named");
            }
        }
    }

    /** Writes the bond down everywhere it counts: for social things and for learning spells. */
    private static void remember(LivingEntity who, Bond bond) {
        // Tensura has more monsters than our lists know. Without this, naming one of those would be forgotten right away.
        if (!HumanoidSocialGate.canUseHumanoidSocial(who)) HumanoidSocialGate.markMonsterOrigin(who);
        HumanoidSocialGate.recordSubordination(who, true);
        HumanoidSocialGate.recordMagicalNaming(who, bond.name());
        if(SpellLearningEvents.recordMagicalNamer(who,bond.name(),bond.owner())) ready(who);
        else LOGGER.warn("[Tensura Hearthwright] Native namer record could not be verified for {}",who.getUUID());
    }

    /** Monsters can study once they are grown up. MCA villagers are handled by the spell side itself. */
    private static void ready(LivingEntity who) {
        SpellTeachingTalk.refreshNativeSocialAdapter(who);
    }

    /**
     * Catches up on everyone Tensura already has a name and a master for: those named before this worked, and babies that have grown up since.
     * It covers all of Tensura's monsters and all MCA villagers, whatever their race.
     */
    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob who) || (who.tickCount + who.getId()) % 200 != 0 || who.level().isClientSide || !ModCompat.isTensuraLoaded() || !who.isAlive()) return;
        if (!McaBridge.isMcaVillager(who) && !BuiltInRegistries.ENTITY_TYPE.getKey(who.getType()).getNamespace().equals("tensura")) return;
        if (SpellLearningEvents.rememberedNamerOf(who) != null) { ready(who); return; }
        Bond bond = bond(who);
        if (bond != null && bond.owner() != null && bond.by(bond.owner())) remember(who, bond);
    }

    /** It knows who named it, says so, and from now on takes part like other people do. */
    private static void thank(ServerLevel level, LivingEntity who, UUID player, String name) {
        if (!HumanoidSocialGate.canUseHumanoidSocial(who)) return;
        level.sendParticles(ParticleTypes.HEART, who.getX(), who.getY() + who.getBbHeight() + 0.3, who.getZ(), 6, 0.3, 0.2, 0.3, 0.02);
        if (level.getServer().getPlayerList().getPlayer(player) instanceof ServerPlayer master) {
            master.sendSystemMessage(Component.empty().append(who.getDisplayName()).append(": ")
                .append(Component.translatable("naming.tensura_hearthwright.thanks", name).withStyle(ChatFormatting.GOLD)));
        }
    }

    /** Tensura's own record. Null when it can't be read. */
    /** Whom somebody belongs to by Tensura's own record, or null. */
    public static UUID permanentOwner(LivingEntity who) {
        Bond bond = bond(who);
        return bond == null ? null : bond.owner();
    }

    static Bond bond(LivingEntity who) {
        try {
            Object state = Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getExistenceFrom", LivingEntity.class).invoke(null, who);
            if (state == null) return null;
            Class<?> shape = Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
            return new Bond(shape.getMethod("getName").invoke(state) instanceof String s ? s : null,
                shape.getMethod("getPermanentOwner").invoke(state) instanceof UUID u ? u : null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) { return null; }
    }

    /** The name inside a Changeable, after every listener had its say. */
    private static String text(Object changeable) {
        if (changeable == null) return null;
        try {
            Method get = changeable.getClass().getMethod("get");
            get.setAccessible(true);
            return get.invoke(changeable) instanceof String s ? s : null;
        } catch (ReflectiveOperationException | RuntimeException e) { return null; }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity e = event.getEntity();
        if (e instanceof LivingEntity living && living instanceof OwnableEntity own && own.getOwnerUUID() != null) HumanoidSocialGate.recordSubordination(living, true);
    }
}
