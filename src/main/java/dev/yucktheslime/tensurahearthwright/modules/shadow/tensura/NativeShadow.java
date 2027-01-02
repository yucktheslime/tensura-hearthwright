package dev.yucktheslime.tensurahearthwright.modules.shadow.tensura;

import dev.architectury.event.EventResult;
import dev.architectury.registry.registries.RegistrySupplier;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.Move;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowLink;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowRules;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/** The three skills, registered with Tensura like its own. Only loaded when Tensura is installed. */
public final class NativeShadow extends ShadowLink {
    public static RegistrySupplier<ManasSkill> LIGHT, BODY, MIND;

    private static RegistrySupplier<ManasSkill> skill(String name, List<Move> moves) {
        return SkillAPI.getSkillRegistry().register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, name), () -> new ShadowSkill(name, moves));
    }

    /** From the start of the mod, while everybody still registers. */
    public static void register() {
        LIGHT = skill("shadow_eminence", Move.LIGHT);
        BODY = skill("shadow_body", Move.SLIME);
        MIND = skill("background_character", Move.MIND);
        SkillEvents.ACTIVATE_SKILL.register((skill, who, key, mode) -> who instanceof Player && ShadowSlime.of(who).choosing() ? EventResult.interruptFalse() : EventResult.pass());
        SkillEvents.UNLOCK_SKILL.register((instance, who, message) -> {
            var skill=instance.getSkill();
            if(!(skill instanceof ShadowSkill)) return EventResult.pass();
            if(!(who instanceof ServerPlayer p) || !ShadowSlime.owner(p)) return EventResult.interruptFalse();
            if(skill==MIND.get()) return EventResult.pass();
            return ShadowSlime.of(p).awake() ? EventResult.pass() : EventResult.interruptFalse();
        });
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

    /** Tensura takes magicules for every new unique skill and refuses the ones a player can't pay. These are a gift. */
    private static void give(ServerPlayer p, ManasSkill skill) {
        if (SkillAPI.getSkillsFrom(p).getSkill(skill).isPresent()) return;
        var gift = skill.createDefaultInstance();
        gift.getOrCreateTag().putBoolean("NoMagiculeCost", true);
        SkillHelper.learnSkill(p, gift);
    }

    @Override
    public void teach(ServerPlayer p) {
        ShadowState s = ShadowSlime.of(p);
        if(!ShadowSlime.owner(p) || s.color()!=ShadowRules.BLACK) return;
        give(p,MIND.get()); // ordinary visible cover, with no unlocked modes before awakening
        for (var one : List.of(BODY, MIND, LIGHT)) if (one.get() instanceof ShadowSkill skill && skill.moves().stream().anyMatch(m -> m.open(s))) give(p, skill);
    }

    @Override
    public void forget(ServerPlayer p) {
        var skills = SkillAPI.getSkillsFrom(p);
        for (var one : List.of(BODY, MIND, LIGHT)) skills.forgetSkill(one.get());
    }

    @Override
    public void mend(LivingEntity e) {
        IExistence x = TensuraStorages.getExistenceFrom(e);
        double most = e.getAttributes().hasAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH) ? e.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH) : 0;
        if (x == null || x.getSpiritualHealth() >= most) return;
        x.setSpiritualHealth(most);
        x.markDirty();
    }

    @Override
    public boolean rebirth(ServerPlayer p) {
        ShadowSlime.reset(p);
        return RaceAPI.getRaceFrom(p).setRace(TensuraRaces.SLIME.get(), true);
    }

    @Override
    public boolean spirits(LivingEntity e) {
        var spirits = TensuraStorages.getSpiritFrom(e);
        if (spirits == null) return false;
        for (var element : io.github.manasmods.tensura.ability.magic.Element.getCommonElemental()) if (spirits.getSpiritLevel(element) == null) return false;
        return true;
    }
}
