package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity storing MissingPersonData on a placed Missing Person Poster.
 */
public class MissingPersonPosterBlockEntity extends BlockEntity {
    private MissingPersonData missingPerson = MissingPersonData.EMPTY;

    public MissingPersonPosterBlockEntity(BlockPos pos, BlockState state) {
        super(GoblinSocietyRegistry.MISSING_PERSON_POSTER_BE.get(), pos, state);
    }

    public MissingPersonData getMissingPerson() {
        return missingPerson;
    }

    public void setMissingPerson(MissingPersonData data) {
        this.missingPerson = data == null ? MissingPersonData.EMPTY : data;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (missingPerson != null && missingPerson.isValid()) {
            tag.put("MissingPerson", missingPerson.toTag());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("MissingPerson")) {
            this.missingPerson = MissingPersonData.fromTag(tag.getCompound("MissingPerson"));
        }
    }
}
