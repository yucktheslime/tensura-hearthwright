package dev.yucktheslime.tensurahearthwright.modules.shadow.tensura;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic;
import dev.yucktheslime.tensurahearthwright.modules.shadow.BackgroundSupport;
import dev.yucktheslime.tensurahearthwright.modules.shadow.Move;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowMoves;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules.Strike;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import dev.yucktheslime.tensurahearthwright.modules.shadow.SlimeForm;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * The unique skills of an awakened black slime: its light, its body and its mind, each with the moves of one list in {@link Move}. What can be used
 * follows from the player's own state, so a copied skill does nothing for anybody else.
 */
public final class ShadowSkill extends Skill {
    private final String icon;
    private final List<Move> moves;

    public ShadowSkill(String icon, List<Move> moves) {
        super(SkillType.UNIQUE);
        this.icon = icon;
        this.moves = moves;
    }

    public List<Move> moves() { return moves; }

    @Override
    public ResourceLocation getSkillIcon() { return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/skill/" + icon + ".png"); }

    @Override
    public MutableComponent getColoredName() {
        MutableComponent name = getName();
        return name == null ? null : name.withStyle(icon.equals("background_character") ? ChatFormatting.GRAY : ChatFormatting.DARK_PURPLE);
    }

    /** It wakes by itself or not at all. */
    @Override
    public boolean checkAcquiringRequirement(Player player, double magicules) { return false; }

    @Override
    public int getModes(ManasSkillInstance skill) { return concealed(skill) ? 1 : moves.size() + (background() ? 1 : 0); }

    private boolean background() { return icon.equals("background_character"); }

    private boolean concealed(ManasSkillInstance skill) {
        return icon.equals("background_character") && (!skill.hasOwningStorage()
                || !ShadowSlime.of(skill.getOwningStorage().getOwner()).awake());
    }

    private Move move(int mode) { return mode >= 0 && mode < moves.size() ? moves.get(mode) : null; }

    private boolean supportMode(LivingEntity e, int mode) {
        return background() && mode == (ShadowSlime.of(e).awake() ? moves.size() : 0);
    }
    private boolean supportOpen(LivingEntity e) {
        if (e instanceof ServerPlayer p) return BackgroundSupport.canGrant(p);
        ShadowState s=ShadowSlime.of(e);
        return s.color()==ShadowRules.BLACK && !s.choosing();
    }

    /** Asked on both sides: the client knows its own state too. */
    private boolean open(LivingEntity e, int mode) { return supportMode(e,mode) ? supportOpen(e) : move(mode) != null && move(mode).open(ShadowSlime.of(e)); }

    private int firstOpen(LivingEntity e) {
        for (int i = 0; i < moves.size() + (background() ? 1 : 0); i++) if (open(e, i)) return i;
        return -1;
    }

    /**
     * Tensura 2.0.1.5 checks mode zero before equipping any skill, even when its packet
     * requests another mode. On the suppressed path Body's FORM opens before ARMS (mode zero).
     * This one preflight therefore means "has an available mode"; the native equip hook below
     * normalizes the default selection and strictly checks the actual requested mode.
     */
    @Override
    public boolean canBeSlotted(ManasSkillInstance skill, LivingEntity e, int mode) {
        return mode == 0 ? firstOpen(e) >= 0 : open(e, mode);
    }

    @Override
    public boolean onAbilityEquipped(Player player, Changeable<ManasSkillInstance> skill,
                                     Changeable<Integer> mode, Changeable<Integer> slot,
                                     Changeable<Integer> preset) {
        int selected = mode.get();
        // Zero is the native UI's initial-selection sentinel. Do not reorder mode indices:
        // existing presets and per-mode cooldowns must keep their saved meaning.
        if (selected == 0 && !open(player, 0)) selected = firstOpen(player);
        if (!open(player, selected)) return false;
        mode.set(selected);
        return super.onAbilityEquipped(player, skill, mode, slot, preset);
    }

    /** The native slot/activation machinery and cooldown remain in force; never execute
     * a locked mode even if it arrived from a stale saved preset or forged packet. */
    @Override
    public boolean canActivateSkill(ManasSkillInstance skill, LivingEntity e, int mode) {
        return open(e, mode) && super.canActivateSkill(skill, e, mode);
    }

    @Override
    public int nextMode(LivingEntity e, ManasSkillInstance skill, int mode, boolean reverse) {
        int count=getModes(skill);
        for (int i = 1; i <= count; i++) {
            int next = Math.floorMod(mode + (reverse ? -i : i), count);
            if (open(e, next)) return next;
        }
        return mode;
    }

    @Override
    public String getModeId(ManasSkillInstance skill, int mode) {
        if(concealed(skill) || background() && mode==moves.size()) return "shadow_slime.background_passive";
        Move move = move(mode);
        if (move == null) return super.getModeId(skill, mode);
        LivingEntity e = skill.hasOwningStorage() ? skill.getOwningStorage().getOwner() : null;
        if(e!=null&&!open(e,mode))return "shadow_slime.locked";
        return "shadow_slime." + (e != null && move.strike(ShadowSlime.of(e)) == Strike.QUIET ? "quiet" : move.id);
    }

    @Override
    public double getMagiculeCost(LivingEntity e, ManasSkillInstance skill, int mode) {
        if (supportMode(e,mode)) return 0; // explicit free target selection, no cooldown
        Move move = move(mode);
        if (move == null) return 0;
        Strike strike = move.strike(ShadowSlime.of(e));
        return EnergyHelper.getMaxMagicule(e) * (strike == null ? move.cost : strike.cost);
    }

    private boolean shows(ServerPlayer p, int mode) {
        if (open(p, mode)) {
            if (move(mode) != Move.WORLD_BUSTER || Atomic.spirits(p)) return true;
            p.displayClientMessage(Component.translatable("shadow.tensura_hearthwright.needs_spirits").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return false;
        }
        ShadowState s = ShadowSlime.of(p);
        boolean never = s.path() == ShadowState.Path.FULL && move(mode) != null && move(mode).step == ShadowRules.WHOLE;
        p.displayClientMessage(Component.translatable("shadow.tensura_hearthwright." + (never ? "never" : "sleeps")).withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    @Override
    public void onPressed(ManasSkillInstance skill, LivingEntity e, int key, int mode) {
        if (!(e instanceof ServerPlayer p) || !shows(p, mode)) return;
        if (supportMode(e,mode)) { BackgroundSupport.select(p); return; }
        Move move = move(mode);
        ShadowState s = ShadowSlime.of(p);
        switch (move) {
            case FORM -> { if (SlimeForm.toggle(p)) skill.setCoolDown(move.rest, mode); }
            case ARMS -> {
                if (s.armed()) ShadowArms.dismiss(p, true);
                else if (ShadowArms.summon(p)) addMasteryPoint(skill, e);
            }
            case WINGS -> {
                if (s.slime()) { p.displayClientMessage(ShadowSlime.text("no_hands"), true); return; }
                ShadowMoves.wings(p, !s.wings());
                skill.setCoolDown(move.rest, mode);
            }
            default -> {
                if (move.strike != null || move == Move.BULLETS) return; // while it is held, below
                Runnable now = ShadowMoves.plan(p, move);
                if (now == null || EnergyHelper.isOutOfEnergy(e, skill, mode)) return;
                now.run();
                skill.setCoolDown(move.rest, mode);
                addMasteryPoint(skill, e);
            }
        }
    }

    @Override
    public boolean onHeld(ManasSkillInstance skill, LivingEntity e, int held, int mode) {
        if (supportMode(e,mode)) return false;
        Move move = move(mode);
        if (move == null || !open(e, mode)) return false;
        if (move == Move.BULLETS) {
            if (!(e instanceof ServerPlayer p)) return true;
            if (ShadowSlime.of(p).slime()) return false;
            if (held % 4 != 0) return true;
            if (EnergyHelper.isOutOfEnergy(e, skill, mode)) return false;
            ShadowMoves.bullet(p);
            if (held % 40 == 0) addMasteryPoint(skill, e);
            return true;
        }
        Strike strike = move.strike(ShadowSlime.of(e));
        return strike != null && (!(e instanceof ServerPlayer p) || Atomic.charge(p, strike, held));
    }

    @Override
    public void onRelease(ManasSkillInstance skill, LivingEntity e, int held, int key, int mode) {
        if (!(e instanceof ServerPlayer p) || supportMode(e,mode) || !open(e, mode) || ShadowSlime.of(p).slime()) return;
        Strike strike = move(mode).strike(ShadowSlime.of(p));
        if (strike == null || !Atomic.may(p, strike)) return;
        double charged = ShadowRules.charged(strike, held);
        if (charged <= 0 || p.isShiftKeyDown()) { // let go too early, or taken back on purpose
            Atomic.calm(p);
            p.displayClientMessage(Component.translatable("shadow.tensura_hearthwright.calm").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (EnergyHelper.isOutOfEnergy(e, skill, mode)) { Atomic.calm(p); return; }
        Atomic.release(p, strike, charged);
        skill.setCoolDown(strike.rest, mode);
        addMasteryPoint(skill, e);
    }
}
