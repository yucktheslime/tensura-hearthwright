package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.common.NeoForgeMod;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Tier 1 Flight for Human holders on either route. A transient toggle; nothing is saved. */
final class CrossReverieFlight {
    private CrossReverieFlight(){}
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_flight");
    static boolean allowed(ServerPlayer p){
        return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!CrossReverieChoice.protectedNow(p)
            &&CrossReverieAuthority.current(p).filter(s->s.origin()==Origin.HUMAN&&s.hasPage(Page.FLIGHT)).isPresent();
    }
    private static boolean on(ServerPlayer p){var a=p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);return a!=null&&a.hasModifier(ID);}
    static boolean toggle(ServerPlayer p){
        if(!allowed(p))return false;
        if(on(p)){stop(p);return true;}
        var data=CrossReverieSavedData.get(p);
        long now=p.serverLevel().getServer().overworld().getGameTime();
        if(data.remaining(p.getUUID(),Page.FLIGHT,now)!=0)return false;
        var a=p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        double cost=magiculeCost(Page.FLIGHT,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
        if(a==null||!Double.isFinite(cost)||!TensuraBridge.spendMagicules(p,cost)||!data.commitCast(p.getUUID(),Page.FLIGHT,now))return false;
        a.addTransientModifier(new AttributeModifier(ID,1,AttributeModifier.Operation.ADD_VALUE));
        CrossReverieCue.send(p,Page.FLIGHT,p.getRandom().nextInt(),CrossReverieCue.IMPACT,p.position(),20,1);
        return true;
    }
    static void stop(ServerPlayer p){
        var a=p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if(a!=null&&a.hasModifier(ID)){
            a.removeModifier(ID);
            if(!p.onGround())p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING,100,0,false,false,true));
        }
    }
    static void tick(ServerPlayer p){
        if(!on(p))return;
        if(!allowed(p)){stop(p);return;}
        if(p.tickCount%20==0&&p.getAbilities().flying){
            double upkeep=TensuraBridge.getMaxMagicules(p).orElse(Double.NaN)*.002;
            if(!Double.isFinite(upkeep)||!TensuraBridge.spendMagicules(p,upkeep))stop(p);
        }
    }
}
