package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossAction;
import dev.yucktheslime.tensurahearthwright.modules.boss.BossPhase;
import dev.yucktheslime.tensurahearthwright.modules.boss.BreathAttackMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Damage no armor, enchantment or potion softens. Only a cornered True Dragon has it, in its last phase, and only for two moves that can be seen
 * coming: the narrow breath ray and the ultimate roar. The Stardust Nova always has it, and so has everything the Chaos Dragon does.
 */
public final class TrueDamage {
    private static final ResourceKey<DamageType> KEY = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "true_dragon"));

    static final ResourceKey<DamageType> CHAOS = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "chaos_dragon"));

    private TrueDamage() {}

    static boolean chaos(TrueDragonEntity dragon) { return "chaos".equals(dragon.getSpecies()) && SuperPatchConfig.CHAOS_TRUE_DAMAGE.get(); }

    /** The same blow again, as damage nothing softens. False when the type is not there. */
    static boolean chaosBlow(TrueDragonEntity dragon, net.minecraft.world.entity.Entity direct, LivingEntity victim, float amount) {
        var type = dragon.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(CHAOS).orElse(null);
        if (type == null) return false;
        victim.hurt(new DamageSource(type, direct, dragon), amount);
        return true;
    }

    private static boolean dragon(LivingEntity caster) {
        return caster instanceof TrueDragonEntity d && !d.isHumanoidForm() && SuperPatchConfig.TRUE_DRAGON_TRUE_DAMAGE.get();
    }

    public static boolean breath(LivingEntity caster, BreathAttackMode mode) {
        return dragon(caster) && (mode == BreathAttackMode.STARDUST_NOVA
            || mode == BreathAttackMode.FOCUSED_DISCHARGE && ((TrueDragonEntity) caster).getTacticalBrain().currentPhase() == BossPhase.CATASTROPHE);
    }

    public static boolean action(LivingEntity caster, BossAction action, BossPhase phase) {
        return dragon(caster) && action == BossAction.ULTIMATE_ROAR_CAST && phase == BossPhase.CATASTROPHE;
    }

    /** The move's own damage plus a share of the victim's full health, so it stays dangerous for strong players. */
    static float amount(double base, float fullHealth, double share) { return (float) (base + Math.min(fullHealth, 2000f) * share); }

    public static boolean hurt(LivingEntity caster, LivingEntity victim, double base) {
        var type = caster.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(KEY).orElse(null);
        DamageSource source = type == null ? caster.damageSources().magic() : new DamageSource(type, caster);
        // two dragons fighting would melt each other, so the share only counts against others
        double share = victim instanceof TrueDragonEntity ? 0 : SuperPatchConfig.TRUE_DAMAGE_HEALTH_SHARE.get();
        return victim.hurt(source, amount(base, victim.getMaxHealth(), share));
    }
}
