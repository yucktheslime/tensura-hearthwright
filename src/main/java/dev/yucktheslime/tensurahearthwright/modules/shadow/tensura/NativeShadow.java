package dev.yucktheslime.tensurahearthwright.modules.shadow.tensura;

import dev.architectury.event.EventResult;
import dev.architectury.registry.registries.RegistrySupplier;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowLink;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import io.github.manasmods.manascore.race.api.ManasRace;
import io.github.manasmods.manascore.race.api.RaceAPI;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.race.TensuraRaces;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The race and the two skills, registered with Tensura like its own. Only loaded when Tensura is installed. */
public final class NativeShadow extends ShadowLink {
    public static RegistrySupplier<ManasRace> RACE;
    public static RegistrySupplier<ManasSkill> BACKGROUND, EMINENCE;

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, path); }

    /** From the start of the mod, while everybody still registers. */
    public static void register() {
        BACKGROUND = SkillAPI.getSkillRegistry().register(id("background_character"), () -> new ShadowSkill(true));
        EMINENCE = SkillAPI.getSkillRegistry().register(id("shadow_eminence"), () -> new ShadowSkill(false));
        RACE = RaceAPI.getRaceRegistry().register(id("shadow_slime"), ShadowSlimeRace::new);
        SkillEvents.ACTIVATE_SKILL.register((skill, who, key, mode) -> who instanceof Player && ShadowSlime.of(who).choosing() ? EventResult.interruptFalse() : EventResult.pass());
        ShadowLink.set(new NativeShadow());
    }

    @Override
    public double[] energy(ServerPlayer p) {
        IExistence e = TensuraStorages.getExistenceFrom(p);
        return new double[] {e.getSpiritualHealth(), e.getMagicule(), e.getAura()};
    }

    @Override
    public void hold(ServerPlayer p, double[] least) {
        IExistence e = TensuraStorages.getExistenceFrom(p);
        boolean less = false;
        if (e.getSpiritualHealth() < least[0]) { e.setSpiritualHealth(least[0]); less = true; }
        if (e.getMagicule() < least[1]) { e.setMagicule(least[1]); less = true; }
        if (e.getAura() < least[2]) { e.setAura(least[2]); less = true; }
        if (less) e.markDirty();
    }

    @Override
    public void refill(ServerPlayer p) {
        IExistence e = TensuraStorages.getExistenceFrom(p);
        e.setSpiritualHealth(Math.max(e.getSpiritualHealth(), p.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH)));
        e.setMagicule(Math.max(e.getMagicule(), EnergyHelper.getMaxMagicule(p)));
        e.setAura(Math.max(e.getAura(), EnergyHelper.getMaxAura(p)));
        e.markDirty();
    }

    /** Tensura takes magicules for every new unique skill and refuses the ones a player can't pay. This one is a gift. */
    private static boolean give(ServerPlayer p, ManasSkill skill) {
        var gift = skill.createDefaultInstance();
        gift.getOrCreateTag().putBoolean("NoMagiculeCost", true);
        return SkillHelper.learnSkill(p, gift);
    }

    @Override
    public boolean awaken(ServerPlayer p, boolean whole) {
        var skills = SkillAPI.getSkillsFrom(p);
        if (!whole) return give(p, BACKGROUND.get());
        var races = RaceAPI.getRaceFrom(p);
        ManasRace now = races.getRace().map(r -> r.getRace()).orElse(null);
        // Demon and God Slimes are already more than this. They keep what they are and only gain the skill.
        boolean changed = (now == TensuraRaces.SLIME.get() || now == TensuraRaces.METAL_SLIME.get()) && races.evolveRace(RACE.get());
        skills.forgetSkill(BACKGROUND.get());
        return give(p, EMINENCE.get()) | changed;
    }

    @Override
    public void forget(ServerPlayer p) {
        var skills = SkillAPI.getSkillsFrom(p);
        skills.forgetSkill(BACKGROUND.get());
        skills.forgetSkill(EMINENCE.get());
    }

    @Override
    public boolean rebirth(ServerPlayer p) {
        ShadowSlime.reset(p);
        return RaceAPI.getRaceFrom(p).setRace(TensuraRaces.SLIME.get(), true);
    }
}
