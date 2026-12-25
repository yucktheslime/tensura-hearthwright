package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity for StrawCradleBlock persisting whether an adoptable Goblin Baby is present.
 */
public class StrawCradleBlockEntity extends BlockEntity {
    private boolean hasGoblinBaby = true;

    public StrawCradleBlockEntity(BlockPos pos, BlockState state) {
        super(GoblinSocietyRegistry.STRAW_CRADLE_BE.get(), pos, state);
    }

    public boolean hasGoblinBaby() {
        return hasGoblinBaby;
    }

    public void setHasGoblinBaby(boolean hasGoblinBaby) {
        this.hasGoblinBaby = hasGoblinBaby;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("HasGoblinBaby", hasGoblinBaby);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.hasGoblinBaby = !tag.contains("HasGoblinBaby") || tag.getBoolean("HasGoblinBaby");
    }
}
