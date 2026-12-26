package dev.yucktheslime.tensurahearthwright.modules.family;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield;
import dev.yucktheslime.tensurahearthwright.modules.luminous.Faith;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.UUID;

/** Entry points for the existing boss conversation windows, not a second family ledger.
 * The native MCA implementation is loaded only when its optional dependency is present. */
public final class BossFamily {
    private BossFamily() {}
    public static String character(Entity e) {
        if (e == null) return "";
        return switch (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()) {
            case "tensura_neb:luminous_valentine" -> "luminous";
            case "foxboss:milim" -> "milim";
            default -> "";
        };
    }
    public static boolean allowed(ServerPlayer p, Entity e) {
        if (!ModCompat.isMcaLoaded() || p == null || e == null || !p.isAlive() || !e.isAlive()
            || p.isSpectator() || p.level() != e.level() || p.distanceToSqr(e) > 64) return false;
        if (e instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() != null && mob.getTarget().isAlive()) return false;
        // A companion still makes an independent relationship decision; defeating a boss is not marriage.
        return switch (character(e)) {
            case "luminous" -> p.getUUID().equals(LuminousTalk.with(e)) && Faith.of(p) >= Faith.CHOSEN;
            case "milim" -> BossYield.yielded(e) && p.getUUID().equals(BossYield.owner(e));
            default -> false;
        };
    }
    public static boolean naturalBirthAllowed(Entity e) { return "luminous".equals(character(e)); }
    public static void add(List<Answer> rows, ServerPlayer p, Entity e) {
        if (!allowed(p,e)) return;
        try { NativeBossFamily.add(rows,p,e); }
        catch (LinkageError | RuntimeException ex) { TensuraHearthwrightMod.LOGGER.debug("[BossFamily] native family unavailable: {}", ex.toString()); }
    }
    public static Component answer(ServerPlayer p, Entity e, String action) {
        if (!action.startsWith("family:")) return null;
        if (!allowed(p,e)) return Component.literal("Not now.");
        try { return NativeBossFamily.answer(p,e,action); }
        catch (LinkageError | RuntimeException ex) {
            TensuraHearthwrightMod.LOGGER.warn("[BossFamily] native family action failed",ex);
            return Component.literal("The native family records are unavailable.");
        }
    }
}
