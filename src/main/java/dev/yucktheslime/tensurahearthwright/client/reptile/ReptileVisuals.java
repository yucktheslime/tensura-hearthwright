package dev.yucktheslime.tensurahearthwright.client.reptile;

import dev.yucktheslime.tensurahearthwright.client.McaPlayerAppearanceGate;
import dev.yucktheslime.tensurahearthwright.client.RaceVisualHooks;
import dev.yucktheslime.tensurahearthwright.client.RaceVisualState;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ReptileEyePlacement;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Same resolved MCA race and customization on both NPCs and the Villager-mode player. */
public final class ReptileVisuals {
    private ReptileVisuals(){}
    public enum Kind{NONE,FULL_REPTILE,HUMAN_DRAGONEWT}
    public record Look(Kind kind,int rgb,String pattern,int eyeRgb,ReptileEyePlacement eyePlacement){
        public Look {if(eyePlacement==null)eyePlacement=ReptileEyePlacement.SIDE;}
        public Look(Kind kind,int rgb,String pattern,int eyeRgb){this(kind,rgb,pattern,eyeRgb,ReptileEyePlacement.SIDE);}
        /** Preserve the earlier constructor for other model consumers. */
        public Look(Kind kind,int rgb,String pattern){this(kind,rgb,pattern,0xF2B705);}
    }
    public static final Look NONE=new Look(Kind.NONE,0,"scales_fine");
    public static Look look(LivingEntity e){
        if(e==null||!RaceVisualHooks.isVisualsEnabled())return NONE;
        RaceVisualState state;
        if(e instanceof Player p){if(!McaPlayerAppearanceGate.villagerMode(p))return NONE;state=RaceVisualState.resolveForPlayer(p);}
        else if(e.hasData(ModAttachments.DESCENDANT_TENSURA.get()))state=RaceVisualState.resolveForDescendant(e,e.getData(ModAttachments.DESCENDANT_TENSURA.get()));
        else return NONE;
        if(state==null||!state.humanoidForm()||state.appearance()==null)return NONE;
        String sub=state.subtypeId();
        boolean lizard="lizardman:scaled".equals(sub),dragon=sub!=null&&sub.startsWith("dragonewt:");
        if(!lizard&&!dragon)return NONE;
        String gender=McaModularAppearanceBridge.genderName(e);
        if(e instanceof Player){
            try{
                var common=Class.forName("net.conczin.mca.client.model.CommonVillagerModel");
                Object v=common.getMethod("getVillager",net.minecraft.world.entity.Entity.class).invoke(null,e);
                Object g=v.getClass().getMethod("getGenetics").invoke(v);
                gender=String.valueOf(g.getClass().getMethod("getGender").invoke(g)).toUpperCase(java.util.Locale.ROOT);
            }catch(ReflectiveOperationException|RuntimeException ignored){}
        }
        Kind kind=lizard||"MALE".equals(gender)?Kind.FULL_REPTILE:Kind.HUMAN_DRAGONEWT;
        var a=state.appearance();long seed=e.getUUID().getMostSignificantBits()^e.getUUID().getLeastSignificantBits();
        var stored=e.getData(ModAttachments.MODULAR_APPEARANCE.get());
        ModularAppearance m=stored.seeded()?stored.appearance():ModularAppearance.defaults(state.raceId(),sub,state.secondarySubtypeId(),true,seed,a.hairColorRgb(),a.accentColorRgb());
        String pattern=m.selected().getOrDefault("scale_pattern",((seed&1L)==0?"scales_fine":"scales_ridged"));
        if(!java.util.Set.of("scales_fine","scales_ridged","scales_diamond").contains(pattern))pattern="scales_fine";
        return new Look(kind,m.scaleRgb()&0xffffff,pattern,a.eyeColorRgb()&0xffffff,ReptileEyePlacement.fromId(m.selected().get(ReptileEyePlacement.SLOT)));
    }
    public static boolean full(LivingEntity e){return look(e).kind()==Kind.FULL_REPTILE;}
    public static boolean nativeSkin(LivingEntity e){return look(e).kind()!=Kind.NONE;}
}
