package dev.yucktheslime.tensurahearthwright.mixin.client;

import dev.yucktheslime.tensurahearthwright.client.CultivationEyeClient;
import dev.yucktheslime.tensurahearthwright.client.RaceVisualHooks;
import dev.yucktheslime.tensurahearthwright.data.CultivationEyeEffects;
import dev.yucktheslime.tensurahearthwright.network.SyncCultivationEyeEffectPayload;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.VillagerLike;
import net.conczin.mca.entity.ai.Genetics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.UUID;

/** One additional selector directly beneath MCA's existing FACE selector in Character > Eyes.
 * Original shape, color, brightness and heterochromia controls remain native. Same native Done workflow. */
@Pseudo @Mixin(targets="net.conczin.mca.client.gui.VillagerEditorScreen",remap=false)
public abstract class McaCultivationEyeEditorMixin extends Screen {
    @Shadow @Final protected VillagerEntityMCA villager;
    @Shadow @Final protected VillagerEntityMCA villagerVisualization;
    @Shadow @Final UUID villagerUUID;
    @Shadow @Final UUID playerUUID;
    @Shadow protected abstract VillagerLike.PlayerModel getSelectedPlayerModel();
    @Unique private String hearthwright$draftEffect;
    @Unique private boolean hearthwright$effectDirty;
    private McaCultivationEyeEditorMixin(Component title){super(title);}

    @Unique private LivingEntity hearthwright$eyeSource(){
        if(villagerUUID==null)return null;
        var mc=Minecraft.getInstance();
        if(villagerUUID.equals(playerUUID))return mc.player;
        if(mc.level!=null)for(Entity e:mc.level.entitiesForRendering())
            if(villagerUUID.equals(e.getUUID())&&e instanceof LivingEntity living)return living;
        return null;
    }
    @Unique private boolean hearthwright$eyeEligible(){
        if(!RaceVisualHooks.isVisualsEnabled()||villager==null||villagerUUID==null)return false;
        if(villagerUUID.equals(playerUUID)&&getSelectedPlayerModel()!=VillagerLike.PlayerModel.VILLAGER)return false;
        return CultivationEyeClient.eligibleRace(hearthwright$eyeSource());
    }
    @Unique private void hearthwright$eyePreview(){
        String effect="none";
        if(hearthwright$eyeEligible()){
            if(hearthwright$draftEffect==null)hearthwright$draftEffect=CultivationEyeClient.saved(hearthwright$eyeSource());
            effect=hearthwright$draftEffect;
        }
        CultivationEyeClient.preview(villager,effect);CultivationEyeClient.preview(villagerVisualization,effect);
    }
    @Unique private Component hearthwright$effectLabel(){
        return Component.literal("Iris effect: "+CultivationEyeEffects.style(hearthwright$draftEffect).label());
    }
    @Inject(method="setPage(Ljava/lang/String;)V",at=@At("TAIL"),remap=false)
    private void hearthwright$refreshEyes(String page,CallbackInfo ci){hearthwright$eyePreview();}
    @Inject(method="geneChanger(ILnet/conczin/mca/entity/ai/Genetics$GeneType;I)I",at=@At("RETURN"),cancellable=true,remap=false)
    private void hearthwright$extraEyeRow(int y,Genetics.GeneType type,int nativeCount,CallbackInfoReturnable<Integer> cir){
        if(type!=Genetics.FACE||!hearthwright$eyeEligible())return;
        hearthwright$eyePreview();
        int row=cir.getReturnValue(), x=this.width/2;
        Button label=Button.builder(hearthwright$effectLabel(),b->{
            hearthwright$draftEffect=CultivationEyeEffects.cycle(hearthwright$draftEffect,1);
            hearthwright$effectDirty=true;hearthwright$eyePreview();b.setMessage(hearthwright$effectLabel());
        }).bounds(x+22,row,131,20).tooltip(Tooltip.create(Component.literal("Only affects the selected native iris pixels. Click to cycle."))).build();
        addRenderableWidget(Button.builder(Component.literal("<"),b->{
            hearthwright$draftEffect=CultivationEyeEffects.cycle(hearthwright$draftEffect,-1);
            hearthwright$effectDirty=true;hearthwright$eyePreview();label.setMessage(hearthwright$effectLabel());
        }).bounds(x,row,22,20).build());
        addRenderableWidget(label);
        addRenderableWidget(Button.builder(Component.literal(">"),b->{
            hearthwright$draftEffect=CultivationEyeEffects.cycle(hearthwright$draftEffect,1);
            hearthwright$effectDirty=true;hearthwright$eyePreview();label.setMessage(hearthwright$effectLabel());
        }).bounds(x+153,row,22,20).build());
        cir.setReturnValue(row+22);
    }
    @Inject(method="syncVillagerData()V",at=@At("TAIL"),remap=false)
    private void hearthwright$saveEyeEffect(CallbackInfo ci){
        if(!hearthwright$effectDirty||!hearthwright$eyeEligible())return;
        LivingEntity source=hearthwright$eyeSource();
        if(source!=null&&CultivationEyeEffects.valid(hearthwright$draftEffect)){
            PacketDistributor.sendToServer(new SyncCultivationEyeEffectPayload(source.getId(),hearthwright$draftEffect));
            hearthwright$effectDirty=false;
        }
    }
}
