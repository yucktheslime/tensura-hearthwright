package dev.yucktheslime.tensurahearthwright.modules.procreation;

import dev.yucktheslime.tensurahearthwright.modules.family.BossFamily;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.VillagerFactory;
import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ai.relationship.AgeState;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.item.BabyItem;
import net.conczin.mca.item.components.BabyParentsComponent;
import net.conczin.mca.registry.DataComponentsMCA;
import net.conczin.mca.registry.ItemsMCA;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** MCA 7.7.36 requires two VillagerLike parents in BabyItem.createItem. Luminous is not one.
 * Use its real child template format, without creating or claiming a fake parent/proxy UUID.
 * Missing MCA appearance genes use native randomized child defaults, never asserted as boss genes.
 * Real external power/race inheritance is separately captured by Hearthwright's existing service. */
final class LuminousBabyTemplate {
    private LuminousBabyTemplate() {}
    static ItemStack create(Entity mother, ServerPlayer father) {
        if(!BossFamily.naturalBirthAllowed(mother) || !BossFamily.allowed(father,mother))return ItemStack.EMPTY;
        long seed=mother.level().getRandom().nextLong();
        VillagerLike<?> maternal=VillagerLike.toVillager(mother), paternal=VillagerLike.toVillager(father);
        if(maternal!=null && paternal!=null)return BabyItem.createItem(mother,father,seed);
        Gender gender=Gender.getRandom();
        VillagerEntityMCA child=VillagerFactory.newVillager(mother.level()).withPosition(mother.position())
            .withGender(gender).withAge(-AgeState.getMaxAge()).build();
        if(child==null)return ItemStack.EMPTY;
        // Native baseline for unavailable appearances. A genuine MCA parent's genes can still contribute.
        // The detached child is only the same kind of serialization template BabyItem itself uses.
        var genes=child.getGenetics();genes.randomize();
        if(maternal!=null || paternal!=null) {
            genes.combine(maternal==null?genes:maternal.getGenetics(),paternal==null?genes:paternal.getGenetics(),seed);
            if(maternal!=null)child.getTraits().inherit(maternal.getTraits(),seed);
            if(paternal!=null)child.getTraits().inherit(paternal.getTraits(),seed);
        }
        CompoundTag nbt=new CompoundTag();
        if(!child.save(nbt))return ItemStack.EMPTY;
        ItemStack stack=(gender.binary()==Gender.MALE?ItemsMCA.BABY_BOY:ItemsMCA.BABY_GIRL).getDefaultInstance();
        stack.set(DataComponentsMCA.BABY_NBT,CustomData.of(nbt));
        stack.set(DataComponentsMCA.BABY_AGE,0);
        stack.set(DataComponentsMCA.BABY_PARENTS,new BabyParentsComponent(mother.getUUID(),father.getUUID(),
            mother.getName().getString(),father.getName().getString()));
        return stack;
    }
}
