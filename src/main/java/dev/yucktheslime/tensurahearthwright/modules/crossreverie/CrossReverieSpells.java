package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Server-owned spell charges and actual native damage/effects. Flight intentionally remains closed
 * until its native racial and other-mod flight coexistence can be tested; no fake slow-fall flight.
 */
public final class CrossReverieSpells {
    private CrossReverieSpells(){}
    private static final ResourceKey<DamageType> DAMAGE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_spell"));
    private record Charge(Page page,ServerLevel level,long start,int nonce){}
    private record Aim(Vec3 at,LivingEntity focused){}
    private record Impact(Page page,ServerLevel level,Vec3 at,UUID target,double damage,long start,int delay,int nonce){}
    private static final Map<ServerPlayer,Charge> CHARGES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Impact> IMPACTS=new WeakHashMap<>();
    static boolean implemented(Page page){return page!=null&&page!=Page.FLIGHT;}
    private static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    static boolean available(ServerPlayer p,Page page){
        return implemented(page)&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!CrossReverieChoice.protectedNow(p)
            &&CrossReverieAuthority.current(p).filter(s->s.hasPage(page)).isPresent();
    }
    static void press(ServerPlayer p,Page page){
        if(!available(p,page)||CrossReverieSavedData.get(p).remaining(p.getUUID(),page,now(p))>0||IMPACTS.containsKey(p))return;
        if(CHARGES.containsKey(p))return;
        Charge c=new Charge(page,p.serverLevel(),now(p),p.getRandom().nextInt());
        CHARGES.put(p,c);
        CrossReverieCue.send(p,page,c.nonce(),CrossReverieCue.CHARGE,p.position(),Math.min(200,page.chargeTicks+100),0);
    }
    static boolean held(ServerPlayer p,Page page) {
        Charge c=CHARGES.get(p);
        return c!=null&&c.page()==page&&c.level()==p.serverLevel()&&now(p)-c.start()<page.chargeTicks+100&&available(p,page);
    }
    static boolean release(ServerPlayer p,Page page){
        Charge c=CHARGES.remove(p);
        if(c==null)return false;
        CrossReverieCue.send(p,c.page(),c.nonce(),CrossReverieCue.STOP,p.position(),0,0);
        if(c.page()!=page||c.level()!=p.serverLevel()||!available(p,page)||p.isShiftKeyDown()
            ||now(p)-c.start()<page.chargeTicks||now(p)-c.start()>page.chargeTicks+100)return false;
        var data=CrossReverieSavedData.get(p);var progress=data.progress(p.getUUID()).orElse(null);
        long time=now(p);
        if(progress==null||data.remaining(p.getUUID(),page,time)!=0)return false;
        // Native EP read live, never stored peak/current magicules for damage. Own Curios EP modifiers
        // are not enabled in this candidate, so no self-granted EP amplification.
        double ep=TensuraBridge.getEp(p).orElse(Double.NaN),cost=magiculeCost(page,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
        double damage=damage(page,progress.route(),progress.tier(),ep);
        if(!Double.isFinite(cost)||cost<=0||!Double.isFinite(damage)||damage<=0)return false;
        Aim aim=aim(p,page);
        if(aim==null)return false;
        // One authoritative native debit; Skill.getMagiculeCost returns zero for these pages to
        // avoid double spending through unrelated native activation paths.
        if(!TensuraBridge.spendMagicules(p,cost)||!data.commitCast(p.getUUID(),page,time))return false;
        int delay=page==Page.WHITE_NOVA?36:page==Page.ANNIHILATION_SPHERE?24:page==Page.INFINITY_DETONATION?18:0;
        var hit=new Impact(page,p.serverLevel(),aim.at(),aim.focused()==null?null:aim.focused().getUUID(),damage,time,delay,c.nonce());
        if(delay>0){
            IMPACTS.put(p,hit);
            CrossReverieCue.send(p,page,c.nonce(),CrossReverieCue.DESCENT,aim.at(),delay,0);
        }else impact(p,hit);
        return true;
    }
    private static boolean focused(Page page){return page==Page.DARK_ARC_SEEK||page==Page.BLACK_HOLE_ARROW||page==Page.SHINING_LANCE||page==Page.DARKNESS_LANCE||page==Page.ANNIHILATION_SPHERE;}
    private static Aim aim(ServerPlayer p,Page page){
        Vec3 eye=p.getEyePosition(),dir=p.getLookAngle();
        double range=page==Page.WHITE_NOVA?64:page==Page.ANNIHILATION_SPHERE?48:28;
        Vec3 end=eye;
        // Clip only through already loaded chunks; no remote locate or forceful chunk request.
        for(double n=.5;n<=range;n+=.5){
            Vec3 next=eye.add(dir.scale(n));
            if(!p.serverLevel().hasChunkAt(BlockPos.containing(next.x,next.y,next.z)))break;
            end=next;
        }
        if(end.distanceToSqr(eye)<4)return null;
        var wall=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(wall.getType()!=HitResult.Type.MISS)end=wall.getLocation();
        var entity=ProjectileUtil.getEntityHitResult(p.level(),p,eye,end,new AABB(eye,end).inflate(1),
            e->e instanceof LivingEntity l&&enemy(p,l),0.4f);
        LivingEntity target=entity!=null&&entity.getEntity() instanceof LivingEntity l?l:null;
        if(target!=null&&wall.getType()!=HitResult.Type.MISS&&entity.getLocation().distanceToSqr(eye)>=wall.getLocation().distanceToSqr(eye))target=null;
        if(focused(page)&&target==null)return null;
        return new Aim(target==null?end:target.position(),target);
    }
    private static boolean enemy(ServerPlayer p,LivingEntity e){return e.isAlive()&&!e.isInvulnerable()&&WeaponTraitHandler.eligibleEnemy(p,e);}
    private static double radius(Page p){return switch(p){
        case WHITE_NOVA->64;case INFINITY_DETONATION->16;case GRAVITY_ABYSS->10;case FLARE_BURST,ABSOLUTE_ZERO->7;
        case BLACK_HOLE_ARROW->4;default->0;
    };}
    private static SimpleParticleType particle(Page p){return switch(p){
        case ABSOLUTE_ZERO->ParticleTypes.SNOWFLAKE;case FLARE_BURST,INFINITY_DETONATION->ParticleTypes.FLAME;
        case GRAVITY_ABYSS,BLACK_HOLE_ARROW->ParticleTypes.REVERSE_PORTAL;
        case DARK_ARC_SEEK,DARKNESS_LANCE->ParticleTypes.SOUL_FIRE_FLAME;default->ParticleTypes.END_ROD;
    };}
    private static void impact(ServerPlayer p,Impact hit){
        if(p.serverLevel()!=hit.level()||!p.isAlive()||!available(p,hit.page())||!hit.level().hasChunkAt(BlockPos.containing(hit.at().x,hit.at().y,hit.at().z)))return;
        DamageSource source=new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE),p,p);
        Page page=hit.page();double r=radius(page);
        if(focused(page)&&hit.target()!=null&&hit.level().getEntity(hit.target()) instanceof LivingEntity e&&enemy(p,e)
            &&e.position().distanceToSqr(hit.at())<=16*16){
            apply(p,e,source,page,hit.damage(),hit.at());
        }
        if(r>0){
            List<LivingEntity> foes=hit.level().getEntitiesOfClass(LivingEntity.class,new AABB(hit.at(),hit.at()).inflate(r),
                e->enemy(p,e)&&!e.getUUID().equals(hit.target())&&e.position().distanceToSqr(hit.at())<=r*r);
            foes.sort(Comparator.comparingDouble(e->e.distanceToSqr(hit.at())));
            // bounded damage/knockback work each cast; no PvP, owners or villagers.
            int budget=page==Page.WHITE_NOVA?128:48;
            for(LivingEntity e:foes){if(budget--<=0)break;double factor=1-.45*Math.min(1,e.position().distanceTo(hit.at())/r);
                apply(p,e,source,page,hit.damage()*factor,hit.at());}
            // A region-targeted spell whose aimed mob is within range must still hit the aimed mob.
            if(!focused(page)&&hit.target()!=null&&hit.level().getEntity(hit.target()) instanceof LivingEntity e&&enemy(p,e)
                &&e.position().distanceToSqr(hit.at())<=r*r)apply(p,e,source,page,hit.damage(),hit.at());
        }
        hit.level().sendParticles(particle(page),hit.at().x,hit.at().y+1,hit.at().z,Math.min(96,20+(int)r),Math.max(.4,r/5),1,Math.max(.4,r/5),.08);
        CrossReverieCue.send(p,page,hit.nonce(),CrossReverieCue.IMPACT,hit.at(),page.grand?36:16,(float)r);
        if(page==Page.WHITE_NOVA)CrossReverieTerrain.start(p,hit.at(),(int)r);
    }
    private static void apply(ServerPlayer p,LivingEntity e,DamageSource source,Page page,double damage,Vec3 at){
        if(!e.hurt(source,(float)Math.min(Float.MAX_VALUE,damage)))return;
        switch(page){
            case ABSOLUTE_ZERO->{e.setTicksFrozen(Math.max(e.getTicksFrozen(),e.getTicksRequiredToFreeze()+80));e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,3));}
            case FLARE_BURST,INFINITY_DETONATION->e.igniteForSeconds(5);
            case GRAVITY_ABYSS,BLACK_HOLE_ARROW->{Vec3 pull=at.subtract(e.position()).multiply(1,0,1).normalize();e.push(pull.x*.9,.2,pull.z*.9);e.hurtMarked=true;}
            case DARKNESS_LANCE->e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,60,1));
            case SHINING_LANCE->e.addEffect(new MobEffectInstance(MobEffects.GLOWING,60,0));
            case WHITE_NOVA->{Vec3 away=e.position().subtract(at).multiply(1,0,1).normalize();e.push(away.x*1.1,.4,away.z*1.1);e.hurtMarked=true;}
            default->{}
        }
    }
    private static void cancel(ServerPlayer p){
        Charge c=CHARGES.remove(p);if(c!=null)CrossReverieCue.send(p,c.page(),c.nonce(),CrossReverieCue.STOP,p.position(),0,0);
        Impact hit=IMPACTS.remove(p);if(hit!=null)CrossReverieCue.send(p,hit.page(),hit.nonce(),CrossReverieCue.STOP,hit.at(),0,0);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        Charge c=CHARGES.get(p);if(c!=null&&!held(p,c.page()))cancel(p);
        Impact hit=IMPACTS.get(p);
        if(hit!=null){
            if(!available(p,hit.page())||p.serverLevel()!=hit.level()){cancel(p);return;}
            long age=now(p)-hit.start();
            if(age>=hit.delay()){IMPACTS.remove(p);impact(p,hit);}
            else if(hit.page()==Page.WHITE_NOVA&&age%3==0){
                double y=hit.at().y+18*(1-age/(double)hit.delay());
                hit.level().sendParticles(ParticleTypes.END_ROD,hit.at().x,y,hit.at().z,2,.04,.04,.04,0);
            }
        }
        CrossReverieTerrain.tick(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer p){cancel(p);CrossReverieTerrain.clear(p);}}
    @SubscribeEvent public static void death(LivingDeathEvent event){if(event.getEntity() instanceof ServerPlayer p){cancel(p);CrossReverieTerrain.clear(p);}}
}
