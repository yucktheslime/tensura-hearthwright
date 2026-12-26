package dev.yucktheslime.tensurahearthwright.modules.shadow.tensura;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeForm;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Both unique skills of the Shadow Slime: Background Character while it hides, Eminence of the Shadow Slime once it is whole. What can be used
 * follows from the player's own state, so a copied skill does nothing for anybody else.
 */
public final class ShadowSkill extends Skill {
    static final int ARMS = 0, ATOMIC = 1, FORM = 2, ALL_RANGE = 3, UNSEALED = 4, MODES = 5;
    private final boolean quiet;

    public ShadowSkill(boolean quiet) {
        super(SkillType.UNIQUE);
        this.quiet = quiet;
    }

    @Override
    public ResourceLocation getSkillIcon() {
        return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/skill/" + (quiet ? "background_character" : "shadow_eminence") + ".png");
    }

    @Override
    public MutableComponent getColoredName() {
        MutableComponent name = getName();
        return name == null ? null : name.withStyle(quiet ? ChatFormatting.GRAY : ChatFormatting.DARK_PURPLE);
    }

    /** It wakes by itself or not at all. */
    @Override
    public boolean checkAcquiringRequirement(Player player, double magicules) { return false; }

    @Override
    public int getModes(ManasSkillInstance skill) { return MODES; }

    private static Strike strike(LivingEntity e, int mode) {
        return switch (mode) {
            case ATOMIC -> ShadowSlime.of(e).path() == ShadowState.Path.SUPPRESSED && ShadowSlime.of(e).growth() <= ShadowRules.QUIET ? Strike.QUIET : Strike.ATOMIC;
            case ALL_RANGE -> Strike.ALL_RANGE;
            case UNSEALED -> Strike.UNSEALED;
            default -> null;
        };
    }

    /** Asked on both sides: the client knows its own state too. */
    private static boolean open(LivingEntity e, int mode) {
        ShadowState s = ShadowSlime.of(e);
        return switch (mode) {
            case ARMS -> s.has(ShadowRules.BLADE);
            case ATOMIC -> s.has(s.path() == ShadowState.Path.FULL ? ShadowRules.ATOMIC : ShadowRules.QUIET);
            case FORM -> s.awake();
            case ALL_RANGE -> s.has(ShadowRules.WHOLE);
            case UNSEALED -> s.has(ShadowRules.WHOLE) && s.unsealed();
            default -> false;
        };
    }

    @Override
    public boolean canBeSlotted(ManasSkillInstance skill, LivingEntity e, int mode) { return open(e, mode); }

    @Override
    public int nextMode(LivingEntity e, ManasSkillInstance skill, int mode, boolean reverse) {
        for (int i = 1; i <= MODES; i++) {
            int next = Math.floorMod(mode + (reverse ? -i : i), MODES);
            if (open(e, next)) return next;
        }
        return FORM;
    }

    @Override
    public String getModeId(ManasSkillInstance skill, int mode) {
        LivingEntity e = skill.hasOwningStorage() ? skill.getOwningStorage().getOwner() : null;
        return switch (mode) {
            case ARMS -> "shadow_slime.arms";
            case ATOMIC -> e != null && strike(e, ATOMIC) == Strike.QUIET ? "shadow_slime.quiet" : "shadow_slime.atomic";
            case FORM -> "shadow_slime.form";
            case ALL_RANGE -> "shadow_slime.all_range";
            case UNSEALED -> "shadow_slime.unsealed";
            default -> super.getModeId(skill, mode);
        };
    }

    @Override
    public double getMagiculeCost(LivingEntity e, ManasSkillInstance skill, int mode) {
        Strike strike = strike(e, mode);
        return strike == null ? 0 : EnergyHelper.getMaxMagicule(e) * strike.cost;
    }

    private static boolean shows(ServerPlayer p, int mode) {
        if (open(p, mode)) return true;
        p.displayClientMessage(Component.translatable("shadow.tensura_hearthwright.sleeps").withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    @Override
    public void onPressed(ManasSkillInstance skill, LivingEntity e, int key, int mode) {
        if (!(e instanceof ServerPlayer p) || !shows(p, mode)) return;
        if (mode == FORM) {
            if (SlimeForm.toggle(p)) skill.setCoolDown(2, mode);
        } else if (mode == ARMS) {
            if (ShadowSlime.of(p).armed()) ShadowArms.dismiss(p, true);
            else if (ShadowArms.summon(p)) addMasteryPoint(skill, e);
        }
    }

    @Override
    public boolean onHeld(ManasSkillInstance skill, LivingEntity e, int held, int mode) {
        Strike strike = strike(e, mode);
        return strike != null && (!(e instanceof ServerPlayer p) || Atomic.charge(p, strike, held));
    }

    @Override
    public void onRelease(ManasSkillInstance skill, LivingEntity e, int held, int key, int mode) {
        Strike strike = strike(e, mode);
        if (strike == null || !(e instanceof ServerPlayer p) || !Atomic.may(p, strike) || ShadowSlime.of(p).slime()) return;
        double charged = ShadowRules.charged(strike, held);
        if (charged <= 0 || p.isShiftKeyDown()) { // let go too early, or taken back on purpose
            p.displayClientMessage(Component.translatable("shadow.tensura_hearthwright.calm").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (EnergyHelper.isOutOfEnergy(e, skill, mode)) return;
        Atomic.release(p, strike, charged);
        skill.setCoolDown(strike.rest, mode);
        addMasteryPoint(skill, e);
    }
}
