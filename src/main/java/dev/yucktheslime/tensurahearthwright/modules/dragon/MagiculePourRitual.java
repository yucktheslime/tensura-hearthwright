package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationRules.Aptitude;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationRules.Ascension;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

/**
 * Using the Empty Soul Vessel on a dragon that trusts you pours your magicules into it.
 * Stage 5 wyvern: a try at becoming a True Dragon. True Dragon that needs a vessel: opens the Soul Corridor and binds the vessel.
 */
final class MagiculePourRitual {
    private static final String POURED = "pouredMagicules", COST = "pourCost", GOAL = "pourGoal", BY = "pourBy", TRIES = "pourTries";

    private MagiculePourRitual() {}

    static void use(LivingEntity dragon, ServerPlayer player, InteractionHand hand) {
        if (!DragonHumanizationService.canPerformRitual(dragon, player)) {
            say(player, "This dragon has to be yours and trust you first.", ChatFormatting.GRAY);
            return;
        }
        boolean wyvern = IafWyvernAscension.isIafWyvern(dragon) && !IafWyvernAscension.permanentlyAscended(dragon);
        if (wyvern) ascend(dragon, player); else humanForm(dragon, player, hand);
    }

    private static void ascend(LivingEntity dragon, ServerPlayer player) {
        if (IafSoftAccess.stage(dragon) < 5) { say(player, "This wyvern has to reach Stage 5 first.", ChatFormatting.GRAY); return; }
        Ascension state = DragonState.ascension(dragon);
        if (state == Ascension.CHOSEN) { say(player, "It is already changing. Give it room and let it stand on the ground.", ChatFormatting.GOLD); return; }
        if (state == Ascension.UNROLLED) { say(player, "Its own fate isn't decided yet. Try again in a moment.", ChatFormatting.GRAY); return; }
        int tries = DragonState.read(dragon).getInt(TRIES);
        if (tries >= MagiculePourRules.maxTries()) { say(player, "All three tries are used. It will stay a wyvern.", ChatFormatting.GRAY); return; }
        if (!pour(dragon, player, "ascend")) return;

        double chance = MagiculePourRules.ascensionChance(tries);
        boolean won = dragon.getRandom().nextDouble() < chance;
        CompoundTag d = DragonState.read(dragon);
        d.putInt(TRIES, tries + 1);
        if (won) d.putString("ascension", Ascension.CHOSEN.name());
        DragonState.write(dragon, d);
        if (won) {
            IafWyvernAscension.tryCommitAscension(dragon); // if there's no room yet, the existing check keeps trying
            say(player, "The magicules take hold. It is becoming a True Dragon!", ChatFormatting.GOLD);
            effect(dragon, SoundEvents.ENDER_DRAGON_GROWL, 200);
            return;
        }
        int left = MagiculePourRules.maxTries() - tries - 1;
        say(player, left == 0 ? "The last try failed. It will stay a wyvern."
            : "It didn't take. Tries left: " + left + ". Next chance: " + Math.round(MagiculePourRules.ascensionChance(tries + 1) * 100) + "%", ChatFormatting.GRAY);
    }

    private static void humanForm(LivingEntity dragon, ServerPlayer player, InteractionHand hand) {
        if (IafWyvernAscension.isIafWyvern(dragon) && !DragonHumanizationService.hasIafProjection(dragon)) {
            say(player, "Ice and Fire dragons can't take human form yet.", ChatFormatting.GRAY); // never charge for something that can't happen
            return;
        }
        if (DragonHumanizationService.mayEnterHumanoid(dragon)) { // it already knows how
            say(player, DragonHumanizationService.requestForm(dragon, player, true).success() ? "It takes human form." : "It stays as it is.", ChatFormatting.GOLD);
            return;
        }
        if (DragonHumanizationService.ensureAptitude(dragon) != Aptitude.VESSEL_BOUND || DragonHumanizationService.hasBoundVessel(dragon)) {
            say(player, "This dragon can't take human form right now.", ChatFormatting.GRAY);
            return;
        }
        if (!pour(dragon, player, "human")) return;
        var corridor = DragonHumanizationService.establishSoulCorridor(dragon, player, true); // trust was checked above
        var bound = corridor == DragonHumanizationService.RitualResult.SUCCESS
            ? DragonHumanizationService.bindEmptyVessel(dragon, player, hand) : corridor;
        if (bound != DragonHumanizationService.RitualResult.SUCCESS) {
            // Paid but not finished: keep the magicules in the dragon so the next use only needs the missing condition.
            CompoundTag d = DragonState.read(dragon);
            d.putString(GOAL, "human"); d.putUUID(BY, player.getUUID()); d.putDouble(COST, 1); d.putDouble(POURED, 1);
            DragonState.write(dragon, d);
            say(player, "The Soul Corridor isn't ready: " + bound.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' '), ChatFormatting.GRAY);
            return;
        }
        boolean human = DragonHumanizationService.requestForm(dragon, player, true).success();
        say(player, human ? "The Soul Corridor opens. It takes human form!" : "The Soul Corridor is open.", ChatFormatting.GOLD);
        effect(dragon, SoundEvents.BEACON_ACTIVATE, 120);
    }

    /** Moves magicules from the player into the dragon. True once the whole cost is paid; the price is fixed at the first pour. */
    private static boolean pour(LivingEntity dragon, ServerPlayer player, String goal) {
        double playerMax = TensuraBridge.getMaxMagicules(player).orElse(0);
        if (playerMax <= 0) { say(player, "You have no magicules to give.", ChatFormatting.GRAY); return false; }
        CompoundTag d = DragonState.read(dragon);
        boolean ongoing = goal.equals(d.getString(GOAL)) && d.hasUUID(BY) && player.getUUID().equals(d.getUUID(BY)) && d.getDouble(COST) > 0;
        double dragonMax = TensuraBridge.getMaxMagicules(dragon).orElse(0);
        if (dragonMax <= 0) dragonMax = Double.MAX_VALUE; // no known magicules: treat it as stronger, never as a cheap one
        double cost = ongoing ? d.getDouble(COST) : MagiculePourRules.cost(playerMax, dragonMax);
        double poured = ongoing ? d.getDouble(POURED) : 0;
        double now = TensuraBridge.getMagicules(player).orElse(0);
        double take = MagiculePourRules.take(now, playerMax, cost - poured);
        if (poured + take + 1e-6 < cost && take < 1) {
            say(player, "You're too drained. Recover some magicules first.", ChatFormatting.GRAY);
            return false;
        }
        if (take > 0 && !TensuraBridge.spendMagicules(player, take)) { say(player, "Your magicules don't respond.", ChatFormatting.GRAY); return false; }
        poured += take;
        boolean done = poured + 1e-6 >= cost;
        if (done) { d.remove(GOAL); d.remove(BY); d.remove(COST); d.remove(POURED); }
        else { d.putString(GOAL, goal); d.putUUID(BY, player.getUUID()); d.putDouble(COST, cost); d.putDouble(POURED, poured); }
        DragonState.write(dragon, d);
        effect(dragon, SoundEvents.AMETHYST_BLOCK_RESONATE, 40);
        if (!done) say(player, String.format(java.util.Locale.ROOT, "Magicules poured: %,.0f / %,.0f. Recover, then pour the rest.", poured, cost), ChatFormatting.AQUA);
        return done;
    }

    private static void effect(LivingEntity dragon, net.minecraft.sounds.SoundEvent sound, int particles) {
        if (!(dragon.level() instanceof ServerLevel level)) return;
        level.playSound(null, dragon.blockPosition(), sound, SoundSource.NEUTRAL, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.END_ROD, dragon.getX(), dragon.getY() + dragon.getBbHeight() * 0.5, dragon.getZ(), particles,
            dragon.getBbWidth() * 0.4, dragon.getBbHeight() * 0.3, dragon.getBbWidth() * 0.4, 0.05);
    }

    private static void say(ServerPlayer player, String text, ChatFormatting color) {
        player.displayClientMessage(Component.literal(text).withStyle(color), true);
    }
}
