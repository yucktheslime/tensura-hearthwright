package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import io.github.manasmods.tensura.ability.magic.summon.SummonOtherworlderMagic;
import net.minecraft.resources.ResourceLocation;

/** A distinct native Summoning magic, not an alternate result of the ordinary Otherworlder spell. */
public final class HerSummonMagic extends SummonOtherworlderMagic {
    @Override public ResourceLocation getSkillIcon(){
        return ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/magic/summoning/her_summon.png");
    }
}
