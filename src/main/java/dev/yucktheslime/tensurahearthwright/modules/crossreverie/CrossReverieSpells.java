package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.*;

/** Native server-thread spell choreography. Projectiles are bounded tick-owned magic traces
 * with actual entity/block collision (not client particles pretending to damage). All hurt
 * calls still use the original registered DamageType; no cap, immunity or True Dragon override.
 * Only the server owns aim, magicule debit, target selection, damage and terrain permission. */
public final class CrossReverieSpells {
    private CrossReverieSpells(){}
    private static final ResourceKey<DamageType> DAMAGE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_spell"));
    // Grand attacks match Atomic's ordinary armor/resistance tags, not invulnerability/cooldown.
    private static final ResourceKey<DamageType> VOID_DAMAGE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_void"));
    private static final ResourceKey<DamageType> ULTIMATE_DAMAGE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_ultimate"));
    private record Charge(Page page,ServerLevel level,long start,int nonce){}
    // One server-owned burst session. No client projectile/position/attack data.
    // The native Manas held callback advances it; PlayerTick only expires abandoned sessions.
    private static final class BulletBurst {
        final Page page;final ServerLevel level;final long started;long lastHeld,lastAttempt=Long.MIN_VALUE;boolean fired;
        BulletBurst(ServerPlayer p,Page page,long tick){this.page=page;level=p.serverLevel();started=tick;lastHeld=tick;}
    }
    private static final int BULLET_HOLD_LIMIT=1200,BULLET_HEARTBEAT=5;
    private static final Map<ServerPlayer,BulletBurst> BULLETS=new WeakHashMap<>();
    private record Ray(Vec3 point,LivingEntity victim,boolean wall,boolean unloaded){}
    private record Aim(Vec3 point,Vec3 center,UUID target){}
    private enum Stage { RISE, PROJECTILE, FIELD, DESCENT, WAVE }
    private static final class Active {
        final Page page; final Profile profile; final ServerLevel level; final UUID target;
        final double damage; final int nonce; final Set<UUID> attempted=new HashSet<>(),pulseAttempted=new HashSet<>();
        Stage stage; Vec3 at,pos,dir; int elapsed,life,hitVisuals; double remaining;
        Active(ServerPlayer p,Page page,Profile chosen,Aim aim,double damage,int nonce){
            this.page=page;profile=chosen;level=p.serverLevel();target=aim.target();
            this.damage=damage;this.nonce=nonce;at=aim.center();pos=p.getEyePosition().add(0,page==Page.MULTIPLEX_MAGIC?COMBO_ORIGIN_ELEVATION:0,0);
            dir=aim.point().subtract(pos).normalize(); remaining=profile.range();
        }
        final Map<UUID,Vec3> lifted=new LinkedHashMap<>();
        
        void begin(Stage next){stage=next;elapsed=0;}
    }
    private static final Map<ServerPlayer,Charge> CHARGES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Active> ACTIVE=new WeakHashMap<>();
    private static final Map<ServerPlayer,BowGate> BOW_GATES=new WeakHashMap<>();
    private static final Map<ServerPlayer,List<Wound>> ABYSS_WOUNDS=new WeakHashMap<>();
    private record BowBonus(UUID target,long due,int nonce,int remaining){}
    private static final class BowGate {
        final ServerLevel level;final Vec3 at,normal,heading,targetPoint;final UUID target;final double damage;final long opened;final int nonce;
        final Set<UUID> crossed=new HashSet<>(),consumed=new HashSet<>();final Map<UUID,UUID> outputs=new HashMap<>();final List<BowBonus> bonuses=new ArrayList<>();
        int accepted,applied,copies;boolean stopped;UUID arc;long arcAt=ARC_LAUNCH;Runnable settle;
        BowGate(ServerPlayer p,Aim aim,double damage,int nonce){level=p.serverLevel();at=aim.center();heading=horizontalForward(p);normal=heading.scale(BOW_NORMAL_FORWARD).add(0,BOW_NORMAL_UP,0).normalize();targetPoint=aim.point();target=aim.target();this.damage=damage;this.nonce=nonce;opened=now(p);}
    }
    private record Wound(Active cast,UUID victim,long starts){}
    private static final ResourceKey<DamageType> BLEED_DAMAGE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_bleed"));
    private static final class MineField {
        final List<Active> wards=new ArrayList<>();
        final Set<UUID> attempted=new HashSet<>();
    }
    private static final Map<ServerPlayer,MineField> MINES=new WeakHashMap<>();
    private static final ResourceKey<DamageType> LIGHTNING_DAMAGE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cross_reverie_lightning"));
    static ResourceKey<DamageType> damageType(Page page){return (page==Page.MATOI_IZUNA||page==Page.LIGHTNING_BULLET)?LIGHTNING_DAMAGE:page==Page.NARAKU||darkFamily(page)?VOID_DAMAGE:page!=null&&page.grand?ULTIMATE_DAMAGE:DAMAGE;}
    static boolean implemented(Page page){return CrossReverieAttackProfiles.of(page)!=null;}
    private static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    private static boolean serverThread(ServerPlayer p){return p.serverLevel().getServer().isSameThread();}
    static boolean available(ServerPlayer p,Page page){
        return implemented(page)&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!CrossReverieChoice.protectedNow(p)
            &&CrossReverieAuthority.current(p).filter(s->s.hasPage(page)).isPresent()
            &&(page!=Page.ABYSSAL_THRONE||NativeCrossReverie.demonLord(p));
    }
    static void press(ServerPlayer p,Page page){
        if(!serverThread(p))return;
        if(page!=null&&page.rapid()){beginBullet(p,page);return;}
        // Pressing a different page stops automatic fire even if a release was interrupted.
        BULLETS.remove(p);
        if(!serverThread(p)||!available(p,page)||CrossReverieSavedData.get(p).remaining(p.getUUID(),page,now(p))>0&&feedGate(p,page)==null&&portalFor(p,page)==null
            ||ACTIVE.containsKey(p)||CHARGES.containsKey(p)||page==Page.MAGIC_MINE&&MINES.containsKey(p))return;
        Charge c=new Charge(page,p.serverLevel(),now(p),p.getRandom().nextInt());
        CHARGES.put(p,c);
        int cap=(feedGate(p,page)!=null||portalFor(p,page)!=null)&&page==Page.DARK_ARC_SEEK?2:CrossReverieAuthority.current(p).map(s->holdCap(page,s::hasPage)).orElse(0);
        CrossReverieCue.send(p,page,c.nonce(),CrossReverieCue.CHARGE,p.position(),Math.min(200,maxHoldTicks(page)),cap);
    }
    static boolean held(ServerPlayer p,Page page){
        if(page!=null&&page.rapid()){
            if(!serverThread(p))return false;
            BulletBurst burst=BULLETS.get(p);
            if(burst!=null&&burst.page!=page)return false;
            if(!validBurst(p,burst)){BULLETS.remove(p);return false;}
            burst.lastHeld=now(p);
            if(!fireBullet(p,burst)){BULLETS.remove(p);return false;}
            return true;
        }
        Charge c=CHARGES.get(p);
        return c!=null&&c.page()==page&&c.level()==p.serverLevel()&&now(p)>=c.start()
            &&now(p)-c.start()<maxHoldTicks(page)&&available(p,page);
    }
    static boolean release(ServerPlayer p,Page page){
        if(!serverThread(p))return false;
        BulletBurst burst=BULLETS.remove(p);
        if(page!=null&&page.rapid())return burst!=null&&burst.page==page&&burst.fired;
        Charge c=CHARGES.remove(p);
        if(c==null)return false;
        CrossReverieCue.send(p,c.page(),c.nonce(),CrossReverieCue.STOP,p.position(),0,0);
        if(c.page()!=page||c.level()!=p.serverLevel()||!available(p,page)||p.isShiftKeyDown()||ACTIVE.containsKey(p)
            ||page==Page.MAGIC_MINE&&MINES.containsKey(p)||now(p)-c.start()<page.chargeTicks||now(p)-c.start()>maxHoldTicks(page))return false;
        var data=CrossReverieSavedData.get(p);var progress=data.progress(p.getUUID()).orElse(null);
        long time=now(p);
        if(progress==null)return false;
        Portal open=portalFor(p,page);
        if(open!=null)return (page==Page.BLACK_HOLE_ARROW||time-c.start()>=DARK_ARROW_HOLD)&&feedArrow(p,open,progress,c.nonce(),time);
        if(data.remaining(p.getUUID(),page,time)!=0){
            BowGate gate=feedGate(p,page);
            return gate!=null&&(page==Page.BLACK_HOLE_ARROW||time-c.start()>=DARK_ARROW_HOLD)&&feedChain(p,gate,data,progress,c.nonce(),time);
        }
        // Preserve the original native EP curve, one live max-magicule debit and persisted cooldown.
        long held=time-c.start();
        Page resolved=unlockedForm(page,chargedPage(page,held),progress::hasPage);
        if(page==Page.SHINING_LANCE){
            // Step down the ladder when a higher stage is locked or still cooling down.
            if(resolved==Page.ANNIHILATION_SPHERE&&(!available(p,resolved)||data.remaining(p.getUUID(),resolved,time)!=0))resolved=Page.DARKNESS_LANCE;
            if(resolved==Page.DARKNESS_LANCE&&(!available(p,resolved)||data.remaining(p.getUUID(),resolved,time)!=0))resolved=Page.SHINING_LANCE;
        }
        boolean wideFreeze=freezia(resolved,held);
        Aim ranged=page==Page.FREEZE_ZONE&&!wideFreeze?aim(p,of(page),page):null;
        Page actual=iceForm(resolved,held,ranged!=null&&ranged.target()!=null&&closeFreeze(p.getEyePosition().distanceToSqr(ranged.point())));
        Profile profile=page==Page.SHINING_LANCE?of(actual):forCast(actual,held);
        if(actual==Page.ABYSSAL_THRONE){int r=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_RADIUS.get();profile=new Profile(Motion.THRONE_DOMAIN,r,r,0,THRONE_DURATION,0,profile.targetBudget(),false);}
        if(!available(p,actual)||data.remaining(p.getUUID(),actual,time)!=0)return false;
        double ep=TensuraBridge.getEp(p).orElse(Double.NaN),cost=castCost(actual,page==Page.SHINING_LANCE?0:held,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
        if(actual==Page.ABYSSAL_THRONE){cost=TensuraBridge.getMaxMagicules(p).orElse(Double.NaN)*dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_COST.get();CrossReverieCooldowns.throneCooldown=20L*dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_COOLDOWN.get();}
        double amount=damage(actual,progress.route(),progress.tier(),ep);
        if(!Double.isFinite(cost)||cost<=0||!Double.isFinite(amount)||amount<=0)return false;
        Aim aim=actual==Page.ABYSSAL_THRONE?new Aim(p.position(),p.position(),null):wideFreeze&&loaded(p.serverLevel(),p.position())?new Aim(p.position(),p.position(),null):wideFreeze?null:
            actual==Page.CROSS_BLIZZARD?blizzardAim(p,profile):actual==Page.DARK_ARC_SEEK?bowAim(p):actual==Page.FREEZE_ZONE?ranged:aim(p,profile,actual);
        if(aim==null)return false;
        if(actual==Page.GRAVITY_ABYSS){aim=comboAim(p,aim);if(aim==null)return false;}
        List<Aim> mines=actual==Page.MAGIC_MINE?mineAims(p,profile,aim,held):List.of();
        if(actual==Page.MAGIC_MINE&&mines.size()<(superMine(held)?2:1))return false;
        if(!TensuraBridge.spendMagicules(p,cost)||!data.commitCast(p.getUUID(),actual,time))return false;
        if(actual==Page.DARK_ARC_SEEK){
            cancelBow(p);
            BowGate gate=new BowGate(p,aim,amount,c.nonce());BOW_GATES.put(p,gate);
            CrossReverieCue.send(p,actual,gate.nonce,CrossReverieCue.DESCENT,gate.at,BOW_GATE_TICKS,(float)BOW_GATE_RADIUS);return true;
        }
        if(actual==Page.MAGIC_MINE){
            MineField field=new MineField();
            for(int i=0;i<mines.size();i++){
                Active ward=new Active(p,actual,profile,mines.get(i),amount,c.nonce()+i);
                field.wards.add(ward);
                CrossReverieCue.send(p,actual,ward.nonce,CrossReverieCue.DESCENT,ward.at,profile.delayTicks(),(float)profile.radius());
            }
            MINES.put(p,field);return true;
        }
        Active spell=new Active(p,actual,profile,aim,amount,c.nonce());
        if(actual==Page.MULTIPLEX_MAGIC){
            Portal portal=new Portal(p,spell,cost,time,portalWait(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.multiplexWait()));
            PORTALS.put(p,portal);
            CrossReverieCue.send(p,actual,spell.nonce,CrossReverieCue.DESCENT,spell.at,portal.wait,(float)profile.radius());
            return true;
        }
        ACTIVE.put(p,spell);
        if(profile.projectile()){
            if(actual==Page.BLACK_HOLE_ARROW){Vec3 start=spell.pos.add(spell.dir.scale(.8));if(clearLine(p,spell.pos,start)){spell.pos=start;spell.remaining=Math.max(0,spell.remaining-.8);}spell.begin(Stage.RISE);}
            else spell.begin(Stage.PROJECTILE);
            int visualTicks=Math.max(2,Math.min(profile.flightTicks(),(int)Math.ceil(spell.pos.distanceTo(aim.point())/profile.speed())));
            if(actual==Page.BLACK_HOLE_ARROW)visualTicks+=profile.delayTicks();
            CrossReverieCue.send(p,actual,spell.nonce,CrossReverieCue.DESCENT,aim.point(),visualTicks,0);
        }else if(profile.motion()==Motion.FIELD){
            spell.begin(Stage.FIELD);
            CrossReverieCue.send(p,actual,spell.nonce,CrossReverieCue.DESCENT,spell.at,profile.delayTicks(),(float)profile.radius());
        }else if(profile.motion()==Motion.WAVE&&profile.delayTicks()==0){
            beginWave(p,spell);
        }else{
            spell.begin(Stage.DESCENT);
            float cueRadius=(float)profile.radius();
            // Visual-only marker: the locked target was shielded, so the client shows the barrier shattering.
            if(actual==Page.ANNIHILATION_SPHERE&&shielded(locked(p,spell)))cueRadius=1;
            CrossReverieCue.send(p,actual,spell.nonce,CrossReverieCue.DESCENT,spell.at,profile.delayTicks(),cueRadius);
        }
        return true;
    }

    /** An open gate that a Black Hole Arrow may still feed into the full gravity chain. */
    private static BowGate feedGate(ServerPlayer p,Page page){
        if(page!=Page.DARK_ARC_SEEK&&page!=Page.BLACK_HOLE_ARROW)return null;
        BowGate gate=BOW_GATES.get(p);
        if(gate==null||gate.stopped||gate.level!=p.serverLevel()||now(p)-gate.opened>=BOW_GATE_TICKS
            ||!available(p,Page.BLACK_HOLE_ARROW)||!available(p,Page.GRAVITY_ABYSS))return null;
        return gate;
    }
    static boolean deferGateCooldown(ServerPlayer p,Runnable settle){
        BowGate gate=feedGate(p,Page.DARK_ARC_SEEK);if(gate==null||gate.settle!=null)return false;
        gate.settle=settle;return true;
    }
    private static void settleGate(BowGate gate){Runnable r=gate.settle;gate.settle=null;if(r!=null)r.run();}
    /** Black Hole Arrow shot into the open gate: the gate fires the cube and the chain runs from here. */
    private static boolean feedChain(ServerPlayer p,BowGate gate,CrossReverieSavedData data,CrossReverieProgress progress,int nonce,long time){
        Vec3 eye=p.getEyePosition(),look=p.getLookAngle();
        if(!chainFeed(eye.x,eye.y,eye.z,look.x,look.y,look.z,gate.at.x,gate.at.y,gate.at.z,gate.normal.x,gate.normal.y,gate.normal.z)||!clearLine(p,eye,gate.at))return false;
        LivingEntity t=gate.target!=null&&gate.level.getEntity(gate.target) instanceof LivingEntity l&&enemy(p,l)?l:null;
        Aim aim=t==null?null:comboAim(p,new Aim(middle(t),middle(t),t.getUUID()));
        if(aim==null){
            double best=Double.MAX_VALUE;
            for(LivingEntity e:gate.level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(40),e->enemy(p,e))){
                Vec3 d=middle(e).subtract(eye);double len=d.length();
                if(len<.5||len>=best||d.multiply(1,0,1).normalize().dot(gate.heading)<.6)continue;
                Aim next=comboAim(p,new Aim(middle(e),middle(e),e.getUUID()));if(next==null)continue;
                best=len;aim=next;
            }
        }
        if(aim==null)return false;
        double max=TensuraBridge.getMaxMagicules(p).orElse(Double.NaN);
        double cost=castCost(Page.GRAVITY_ABYSS,0,max)-castCost(Page.DARK_ARC_SEEK,0,max);
        double amount=damage(Page.GRAVITY_ABYSS,progress.route(),progress.tier(),TensuraBridge.getEp(p).orElse(Double.NaN));
        if(!Double.isFinite(cost)||cost<=0||!Double.isFinite(amount)||amount<=0)return false;
        if(!TensuraBridge.spendMagicules(p,cost)||!data.chainCast(p.getUUID(),time))return false;
        cancelBow(p);
        Vec3 d=aim.center().subtract(eye);
        float yaw=(float)(Math.toDegrees(Math.atan2(d.z,d.x))-90),pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z)));
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),yaw,pitch);
        Profile profile=of(Page.GRAVITY_ABYSS);
        Active spell=new Active(p,Page.GRAVITY_ABYSS,profile,aim,amount,nonce);
        ACTIVE.put(p,spell);spell.begin(Stage.DESCENT);
        CrossReverieCue.send(p,Page.GRAVITY_ABYSS,spell.nonce,CrossReverieCue.DESCENT,spell.at,profile.delayTicks(),(float)profile.radius());
        return true;
    }

    private static boolean validBurst(ServerPlayer p,BulletBurst burst){
        long time=now(p);
        return burst!=null&&burst.level==p.serverLevel()&&!p.isShiftKeyDown()&&available(p,burst.page)
            &&time>=burst.started&&time-burst.started<BULLET_HOLD_LIMIT&&time-burst.lastHeld<=BULLET_HEARTBEAT;
    }
    private static void beginBullet(ServerPlayer p,Page page){
        if(!available(p,page)||p.isShiftKeyDown()||CHARGES.containsKey(p)||BULLETS.containsKey(p))return;
        Active old=ACTIVE.get(p);if(old!=null&&old.page!=page)return;
        BulletBurst burst=new BulletBurst(p,page,now(p));BULLETS.put(p,burst);
        if(!fireBullet(p,burst))BULLETS.remove(p);
    }
    /** True means continue the authenticated hold, false means stop (invalid cost/insufficient mana).
     * Cadence is a saved tick deadline across key taps, not a disposable client timer. */
    private static boolean fireBullet(ServerPlayer p,BulletBurst burst){
        if(!validBurst(p,burst))return false;
        long time=now(p);
        if(ACTIVE.containsKey(p)||burst.lastAttempt==time)return true;
        var data=CrossReverieSavedData.get(p);
        if(data.remaining(p.getUUID(),burst.page,time)>0)return true;
        burst.lastAttempt=time;
        var progress=data.progress(p.getUUID()).orElse(null);if(progress==null)return false;
        Profile profile=CrossReverieAttackProfiles.of(burst.page);
        // No target lock, no teleport to pre-aimed target. Trace again on every server flight tick.
        Aim destination=aim(p,profile);if(destination==null)return true;
        double ep=TensuraBridge.getEp(p).orElse(Double.NaN);
        double cost=magiculeCost(burst.page,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
        double amount=damage(burst.page,progress.route(),progress.tier(),ep);
        if(!Double.isFinite(cost)||cost<=0||!Double.isFinite(amount)||amount<=0)return false;
        if(!TensuraBridge.spendMagicules(p,cost)||!data.commitCast(p.getUUID(),burst.page,time))return false;
        Active shot=new Active(p,burst.page,profile,destination,amount,p.getRandom().nextInt());
        float visualOffset=0;
        if(burst.page==Page.HEAVENS_FALL){
            Vec3 flat=p.getLookAngle().multiply(1,0,1).normalize();
            double side=(shot.nonce&1)==0?1.15:-1.15;
            Vec3 offset=new Vec3(-flat.z*side,0,flat.x*side);
            Vec3 from=shot.pos.add(offset);
            if(flat.lengthSqr()>.1&&loaded(shot.level,from)&&shot.level.noCollision(p,new AABB(from,from).inflate(.42))){
                shot.pos=from;shot.dir=destination.point().subtract(from).normalize();visualOffset=1;
            }
        }
        shot.begin(burst.page==Page.HEAVENS_FALL?Stage.RISE:Stage.PROJECTILE);ACTIVE.put(p,shot);burst.fired=true;
        int visualTicks=Math.max(1,Math.min(profile.flightTicks(),(int)Math.ceil(shot.pos.distanceTo(destination.point())/profile.speed())));
        CrossReverieCue.send(p,shot.page,shot.nonce,CrossReverieCue.DESCENT,destination.point(),visualTicks+profile.delayTicks(),visualOffset);
        return true;
    }
    private static boolean enemy(ServerPlayer p,LivingEntity e){
        return e.level()==p.serverLevel()&&e.isAlive()&&!e.isInvulnerable()&&WeaponTraitHandler.eligibleEnemy(p,e);
    }
    /** Ice alone supports native legal PvP; other pages keep their established hostile-only gate. */
    private static boolean enemy(ServerPlayer p,LivingEntity e,Page page){
        if(enemy(p,e))return true;
        if(page==Page.ABYSSAL_THRONE){if(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_PROTECT_PLAYERS))return false;}
        else if(!iceFamily(page)&&page!=Page.CROSS_BLIZZARD)return false;
        if(!(e instanceof ServerPlayer other)||other==p||other.level()!=p.level()||!other.isAlive()||other.isRemoved()
            ||other.isInvulnerable()||other.isCreative()||other.isSpectator()||CrossReverieChoice.protectedNow(other))return false;
        return p.serverLevel().getServer().isPvpAllowed()&&p.canHarmPlayer(other)&&other.canHarmPlayer(p)
            &&!p.isAlliedTo(other)&&!other.isAlliedTo(p)&&(p.getTeam()==null||p.getTeam()!=other.getTeam())
            &&p.serverLevel().mayInteract(p,other.blockPosition());
    }
    /** Native multipart hitboxes are resolved to their single eligible living parent.
     * The parent's ordinary hurt pathway remains responsible for its protection/cap. */
    private static LivingEntity victim(ServerPlayer p,Entity e,Page page){
        LivingEntity living=e instanceof LivingEntity l?l:e instanceof PartEntity<?> part&&part.getParent() instanceof LivingEntity l?l:null;
        return living!=null&&enemy(p,living,page)?living:null;
    }
    private static LivingEntity locked(ServerPlayer p,Active a){
        return a.target!=null&&a.level.getEntity(a.target) instanceof LivingEntity l&&enemy(p,l,a.page)?l:null;
    }
    private static Vec3 middle(LivingEntity e){return e.position().add(0,e.getBbHeight()*.5,0);}
    /** Do not invoke block raycasts across an unloaded chunk or its one-block edge.
     * This deliberately fails closed near a chunk boundary instead of forcing generation. */
    private static boolean loaded(ServerLevel level,Vec3 point){
        if(!Double.isFinite(point.x)||!Double.isFinite(point.y)||!Double.isFinite(point.z))return false;
        if(!level.getWorldBorder().isWithinBounds(BlockPos.containing(point.x,point.y,point.z)))return false;
        for(int dx=-1;dx<=1;dx+=2)for(int dz=-1;dz<=1;dz+=2){
            BlockPos corner=BlockPos.containing(point.x+dx,point.y,point.z+dz);
            if(level.getChunkSource().getChunkNow(corner.getX()>>4,corner.getZ()>>4)==null)return false;
        }
        return true;
    }
    private static Vec3 loadedEnd(ServerLevel level,Vec3 start,Vec3 end){
        if(!loaded(level,start))return start;
        double length=start.distanceTo(end);
        int n=Math.max(1,(int)Math.ceil(length*2));
        Vec3 safe=start;
        for(int i=1;i<=n;i++){
            Vec3 next=start.add(end.subtract(start).scale(i/(double)n));
            if(!loaded(level,next))break;
            safe=next;
        }
        return safe;
    }
    /** Entity hit cutoff is the actual nearest intersecting hitbox, not the previous 0.4-distance
     * ProjectileUtil overload argument. Wall distance is computed first, preventing through-wall aim. */
    private static Ray trace(ServerPlayer p,Vec3 from,Vec3 desired){return trace(p,from,desired,.25,null);}
    private static Ray trace(ServerPlayer p,Vec3 from,Vec3 desired,double hitPadding,Page page){
        ServerLevel level=p.serverLevel();
        Vec3 safe=loadedEnd(level,from,desired);
        boolean unloaded=safe.distanceToSqr(desired)>1e-6;
        if(safe.distanceToSqr(from)<1e-8)return new Ray(from,null,false,unloaded);
        HitResult block=level.clip(new ClipContext(from,safe,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        boolean wall=block.getType()!=HitResult.Type.MISS;
        Vec3 end=wall?block.getLocation():safe, nearest=end;
        double closest=from.distanceToSqr(end);
        LivingEntity found=null;
        for(Entity e:level.getEntities(p,new AABB(from,end).inflate(1),candidate->victim(p,candidate,page)!=null)){
            LivingEntity candidate=victim(p,e,page);if(candidate==null)continue;
            AABB box=e.getBoundingBox().inflate(hitPadding);
            Vec3 contact=box.contains(from)?from:box.clip(from,end).orElse(null);
            if(contact==null)continue;
            double distance=from.distanceToSqr(contact);
            if(distance<closest-1e-7||!wall&&found==null&&distance<=closest+1e-7){
                closest=distance;nearest=contact;found=candidate;
            }
        }
        return new Ray(nearest,found,found==null&&wall,found==null&&!wall&&unloaded);
    }
    private static Aim aim(ServerPlayer p,Profile profile){return aim(p,profile,null);}
    private static Aim aim(ServerPlayer p,Profile profile,Page page){
        Vec3 eye=p.getEyePosition(), desired=eye.add(p.getLookAngle().scale(profile.range()));
        Ray ray=trace(p,eye,desired,.25,page);
        if(profile.focused()&&ray.victim()==null)return null;
        if(ray.victim()==null&&eye.distanceToSqr(ray.point())<4)return null;
        Vec3 center=ray.victim()==null?ray.point():ray.victim().position();
        if(ray.wall())center=center.subtract(p.getLookAngle().scale(.15));
        if(!loaded(p.serverLevel(),center))return null;
        return new Aim(ray.point(),center,ray.victim()==null?null:ray.victim().getUUID());
    }
    private static List<Aim> mineAims(ServerPlayer p,Profile profile,Aim raw,long held){
        List<Aim> found=new ArrayList<>();
        int max=mineLimit(held);
        for(MineOffset offset:mineOffsets(held,p.getRandom().nextLong())){
            if(found.size()>=max)break;
            Vec3 center=raw.center().add(offset.x(),0,offset.z());
            Vec3 above=center.add(0,1.25,0),below=center.add(0,-4,0);
            if(!loaded(p.serverLevel(),above)||loadedEnd(p.serverLevel(),above,below).distanceToSqr(below)>1e-6)continue;
            BlockHitResult floor=p.serverLevel().clip(new ClipContext(above,below,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(floor.getType()==HitResult.Type.MISS||floor.getDirection()!=net.minecraft.core.Direction.UP)continue;
            Vec3 at=floor.getLocation().add(0,.045,0);
            if(!loaded(p.serverLevel(),at)||at.distanceToSqr(p.getEyePosition())>profile.range()*profile.range()
                ||!p.serverLevel().mayInteract(p,floor.getBlockPos())||!clearLine(p,p.getEyePosition(),at.add(0,.12,0)))continue;
            if(found.stream().noneMatch(other->other.center().distanceToSqr(at)<4))found.add(new Aim(at,at,null));
        }
        return found;
    }
    // Read-only snapshot used by native fixture; no client input or gameplay mutation.
    static List<Vec3> minePositions(ServerPlayer p){
        MineField field=MINES.get(p);
        return field==null?List.of():field.wards.stream().map(ward->ward.at).toList();
    }
    private static Vec3 horizontalForward(ServerPlayer p){
        Vec3 flat=p.getLookAngle().multiply(1,0,1);
        if(flat.lengthSqr()<1e-6){double yaw=Math.toRadians(p.getYRot());return new Vec3(-Math.sin(yaw),0,Math.cos(yaw));}
        return flat.normalize();
    }
    private static Aim bowAim(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),heading=horizontalForward(p),at=eye.add(heading.scale(BOW_FORWARD)).add(0,BOW_VERTICAL,0);
        if(!loaded(p.serverLevel(),at)||!clearLine(p,eye,at)||!p.serverLevel().mayInteract(p,BlockPos.containing(at)))return null;
        Ray target=trace(p,eye,eye.add(heading.scale(28)),.25,Page.DARK_ARC_SEEK);
        Vec3 destination=target.victim()!=null?middle(target.victim()):eye.add(heading.scale(28));
        return new Aim(destination,at,target.victim()!=null?target.victim().getUUID():null);
    }
    private static Aim comboAim(ServerPlayer p,Aim raw){
        if(raw.target()==null||!(p.serverLevel().getEntity(raw.target()) instanceof LivingEntity victim)||!enemy(p,victim))return null;
        Vec3 body=middle(victim),origin=p.getEyePosition();
        if(body.distanceToSqr(origin)>40*40||!clearLine(p,origin,body))return null;
        return new Aim(body,body,raw.target());
    }
    private static boolean clearLine(ServerPlayer p,Vec3 from,Vec3 to){
        if(!loaded(p.serverLevel(),from)||loadedEnd(p.serverLevel(),from,to).distanceToSqr(to)>1e-6)return false;
        return p.serverLevel().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private static SimpleParticleType particle(Page page){
        return switch(page){
            case MATOI_IZUNA,LIGHTNING_BULLET -> ParticleTypes.ELECTRIC_SPARK;
            case AERO_SHREDDER -> ParticleTypes.CLOUD;
            case HEAVENS_FALL -> ParticleTypes.ASH;
            case ABSOLUTE_ZERO,FREEZE_ZONE,CROSS_BLIZZARD -> ParticleTypes.SNOWFLAKE;
            case FLARE_BURST -> ParticleTypes.FLAME;
            case INFINITY_DETONATION -> ParticleTypes.FLAME;
            case DARK_BULLET,GRAVITY_ABYSS,BLACK_WELL,BLACK_HOLE_ARROW,NARAKU,DARK_PRESS -> ParticleTypes.REVERSE_PORTAL;
            case DARK_ARC_SEEK,APOCALYPSE_ABYSS -> ParticleTypes.SOUL_FIRE_FLAME;
            case DARKNESS_LANCE -> ParticleTypes.WITCH;
            case ANNIHILATION_SPHERE,SHINING_LANCE -> ParticleTypes.WAX_ON;
            case MULTIPLEX_MAGIC -> ParticleTypes.REVERSE_PORTAL;
            default -> ParticleTypes.END_ROD;
        };
    }
    private static void point(Active a,SimpleParticleType type,Vec3 at,int count,double spread,double speed){
        if(!loaded(a.level,at))return;
        a.level.sendParticles(type,at.x,at.y,at.z,Math.min(24,count),spread,spread,spread,speed);
    }
    private static void trail(Active a,Vec3 from,Vec3 to){
        int count=a.page.rapid()?2:darkFamily(a.page)?Math.min(4,Math.max(1,(int)Math.ceil(from.distanceTo(to)))):Math.min(8,Math.max(2,(int)Math.ceil(from.distanceTo(to)*1.4)));
        Vec3 segment=to.subtract(from);
        for(int i=1;i<=count;i++){
            Vec3 point=from.add(segment.scale(i/(double)count));
            point(a,particle(a.page),point,1,a.page==Page.BLACK_HOLE_ARROW?.08:.035,0);
            if(a.page==Page.DARK_ARC_SEEK&&i%2==0)point(a,ParticleTypes.REVERSE_PORTAL,point,1,.06,.02);
            if(a.page==Page.SHINING_LANCE&&i%3==0)point(a,ParticleTypes.CRIT,point,1,.03,.01);
        }
    }
    private static void ring(Active a,double radius,boolean inward){
        if(radius<=0)return;
        int n=(int)Math.min(24,Math.max(12,radius*2));
        double angleOffset=a.elapsed*.15;
        for(int i=0;i<n;i++){
            double angle=i*Math.PI*2/n+angleOffset;
            Vec3 pos=a.at.add(Math.cos(angle)*radius,.25,Math.sin(angle)*radius);
            point(a,particle(a.page),pos,1,.03,inward?.025:.005);
        }
    }
    private static void beginWave(ServerPlayer p,Active a){
        a.begin(Stage.WAVE);
        CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,a.page==Page.CROSS_BLIZZARD?BLIZZARD_FIELD:a.page==Page.FLARE_BURST?FLARE_AFTERMATH:a.profile.cueImpactTicks(),(float)a.profile.radius());
        if(a.page==Page.CROSS_BLIZZARD)CrossReverieTerrain.frost(p,a.at,(int)a.profile.radius());
        point(a,particle(a.page),a.at.add(0,.25,0),14,.3,.07);
        if(a.page==Page.WHITE_NOVA)CrossReverieTerrain.start(p,a.at,(int)a.profile.radius());
    }
    private static void finish(ServerPlayer p,Active a){
        ACTIVE.remove(p,a);
    }
    private static void cancelActive(ServerPlayer p,Active a){
        land(a);
        if(ACTIVE.remove(p,a))
            CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.STOP,p.position(),0,0);
    }
    private static void projectileImpact(ServerPlayer p,Active a,Ray hit){
        a.at=hit.point();
        if(hit.wall())a.at=a.at.subtract(a.dir.scale(.15));
        point(a,particle(a.page),a.at,a.page==Page.DARK_BULLET?5:a.page==Page.HEAVENS_FALL?10:20,a.page==Page.DARK_BULLET?.12:.2,.07);
        if(a.page==Page.HEAVENS_FALL) a.level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),a.at.x,a.at.y,a.at.z,12,.45,.45,.45,.14);
        CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,a.page.rapid()?8:16,0);
        if(hit.victim()!=null)apply(p,a,hit.victim(),a.damage);
        finish(p,a);
    }
    private static void projectile(ServerPlayer p,Active a){
        if(a.profile.motion()==Motion.GUIDED){
            LivingEntity seek=locked(p,a);
            if(seek!=null&&loaded(a.level,middle(seek))){
                // Bounded turn: cannot instantly bend through a wall or snap/teleport a hit.
                Vec3 desired=middle(seek).subtract(a.pos).normalize();
                Vec3 direction=a.dir.scale(.74).add(desired.scale(.26));
                if(direction.lengthSqr()>1e-8)a.dir=direction.normalize();
            }
        }
        double step=Math.min(a.remaining,a.profile.speed());
        if(step<=0||a.elapsed>a.profile.flightTicks()){cancelActive(p,a);return;}
        Ray ray=trace(p,a.pos,a.pos.add(a.dir.scale(step)),a.page==Page.HEAVENS_FALL?.48:.25,a.page);
        trail(a,a.pos,ray.point());
        if(ray.unloaded()){cancelActive(p,a);return;}
        a.remaining-=a.pos.distanceTo(ray.point());a.pos=ray.point();
        if(ray.victim()!=null||ray.wall()){projectileImpact(p,a,ray);return;}
        if(a.remaining<.01){
            if(a.page==Page.BLACK_HOLE_ARROW)projectileImpact(p,a,ray);
            else {point(a,particle(a.page),a.pos,4,.1,.02);cancelActive(p,a);}
        }
    }
    private static List<LivingEntity> nearest(ServerPlayer p,Active a,double radius){
        List<LivingEntity> nearby=a.level.getEntitiesOfClass(LivingEntity.class,new AABB(a.at,a.at).inflate(radius),
            e->enemy(p,e,a.page)&&Math.min(middle(e).distanceToSqr(a.at),e.position().distanceToSqr(a.at))<=radius*radius);
        nearby.sort(Comparator.comparingDouble(e->Math.min(middle(e).distanceToSqr(a.at),e.position().distanceToSqr(a.at))));
        return nearby;
    }
    private static void pull(ServerPlayer p,Active a){
        int budget=16;
        for(LivingEntity e:nearest(p,a,a.profile.radius())){
            if(budget--<=0)break;
            if(!enemy(p,e)||!clearLine(p,a.at.add(0,.15,0),middle(e))||e instanceof ServerPlayer holder&&CrossReverieReflection.equipped(holder))continue;
            Vec3 diff=a.at.subtract(e.position()).multiply(1,0,1);double length=diff.length();
            if(a.page==Page.GRAVITY_ABYSS){
                // Visible weighted pressure during the actual cast, even at the center.
                Vec3 direction=length<.4?Vec3.ZERO:diff.normalize();
                double fall=Math.max(.25,1-length/a.profile.radius());
                e.push(direction.x*.12*fall,e.onGround()?-.12:-.42*fall,direction.z*.12*fall);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,10,2));
                e.hurtMarked=true;continue;
            }
            if(a.page==Page.NARAKU){
                // Increasing inward suction; damp lateral motion instead of teleporting the mob.
                if(!a.level.mayInteract(p,e.blockPosition()))continue;
                double strength=.40+.30*Math.max(0,1-length/a.profile.radius());
                Vec3 dir=length<.25?Vec3.ZERO:diff.normalize(),velocity=e.getDeltaMovement();
                e.setDeltaMovement(velocity.x*.42+dir.x*strength,e.onGround()?.025:Math.max(-.24,Math.min(.12,velocity.y*.65)),velocity.z*.42+dir.z*strength);
                e.hurtMarked=true;continue;
            }
            if(length<.4)continue;
            Vec3 dir=diff.normalize();
            double fall=Math.max(.25,1-length/a.profile.radius());
            e.push(dir.x*.18*fall,.025,dir.z*.18*fall); e.hurtMarked=true;
        }
    }
    private static void field(ServerPlayer p,Active a){
        if(a.page==Page.BLACK_WELL){
            if(a.elapsed%2==0){
                int cap=16;
                for(LivingEntity e:nearest(p,a,a.profile.radius())){
                    if(cap--<=0)break;
                    if(!clearLine(p,a.at.add(0,.15,0),middle(e))||!a.level.mayInteract(p,e.blockPosition())||e instanceof ServerPlayer holder&&CrossReverieReflection.equipped(holder))continue;
                    Vec3 direction=a.at.subtract(e.position()).multiply(1,0,1);if(direction.lengthSqr()<.25)continue;
                    direction=direction.normalize();Vec3 motion=e.getDeltaMovement();
                    e.setDeltaMovement(motion.x*.7+direction.x*.16,motion.y,motion.z*.7+direction.z*.16);e.hurtMarked=true;
                    if(e instanceof net.minecraft.world.entity.Mob mob&&mob.isNoAi())e.move(net.minecraft.world.entity.MoverType.SELF,direction.scale(.2));
                }
            }
            if(wellPulse(a.elapsed)){
                a.pulseAttempted.clear();
                for(LivingEntity e:nearest(p,a,a.profile.radius())){
                    if(!clearLine(p,a.at.add(0,.15,0),middle(e))||!a.level.mayInteract(p,e.blockPosition()))continue;
                    double distance=Math.min(middle(e).distanceTo(a.at),e.position().distanceToSqr(a.at)==0?0:e.position().distanceTo(a.at));
                    double factor=falloff(distance,a.profile.radius());if(factor>0)apply(p,a,e,a.damage*.25*factor);
                }
            }
            if(a.elapsed>=WELL_TICKS){CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,20,(float)a.profile.radius());finish(p,a);}
            return;
        }
        if(a.page==Page.AERO_SHREDDER){
            if(a.elapsed%4==0){
                int budget=16;
                for(LivingEntity e:nearest(p,a,a.profile.radius())){
                    if(budget--<=0)break;
                    if(!enemy(p,e,a.page)||!clearLine(p,a.at.add(0,.15,0),middle(e))||e instanceof ServerPlayer holder&&CrossReverieReflection.equipped(holder))continue;
                    Vec3 radial=e.position().subtract(a.at).multiply(1,0,1).normalize();
                    Vec3 gust=new Vec3(-radial.z,0,radial.x).subtract(radial.scale(.25));
                    if(gust.lengthSqr()>.001){e.knockback(.52,-gust.x,-gust.z);e.hurtMarked=true;}
                }
                if(a.elapsed%8==0)area(p,a,a.profile.radius(),true);
            }
            if(a.elapsed>=a.profile.delayTicks()){
                CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,24,(float)a.profile.radius());
                finish(p,a);
            }
            return;
        }
        if(a.page==Page.NARAKU){
            // Real inward pull, sustained native void erosion, and one final native execution
            // attempt only against eligible hostiles still caught in the fixed domain.
            if(a.elapsed%2==0)pull(p,a);
            if(a.elapsed%12==0&&a.elapsed<a.profile.delayTicks())area(p,a,a.profile.radius(),true);
            if(a.elapsed>=a.profile.delayTicks()){
                CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,28,(float)a.profile.radius());
                for(LivingEntity e:nearest(p,a,a.profile.radius())){
                    if(!enemy(p,e)||!a.level.mayInteract(p,e.blockPosition())||!clearLine(p,a.at.add(0,.15,0),middle(e)))continue;
                    boolean caught=a.attempted.contains(e.getUUID())||e.position().distanceToSqr(a.at)<=NARAKU_EXECUTION_CORE*NARAKU_EXECUTION_CORE;
                    if(!caught)continue;
                    // Previously attempted victims retain their place in the per-cast budget.
                    // Native damage resistance, invulnerability, reflection, claims and boss damage cap still apply.
                    apply(p,a,e,narakuFinalDamage(a.damage,e.getHealth(),e.getAbsorptionAmount()));
                }
                finish(p,a);
            }
            return;
        }
        if(a.elapsed%3==0){pull(p,a);ring(a,a.profile.radius()*Math.max(.18,1-a.elapsed/(double)a.profile.delayTicks()),true);}
        if(a.elapsed>=a.profile.delayTicks()){
            CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,24,(float)a.profile.radius());
            point(a,ParticleTypes.REVERSE_PORTAL,a.at.add(0,.3,0),24,.8,.08);
            area(p,a,a.profile.radius(),true);
            finish(p,a);
        }
    }
    /** Fixed-center native grand domain; four distinct elemental contacts then one final convergence.
     * The per-target sum never exceeds the former single-strike damage. No block changes, entity
     * removal, forced death, or bypass of the native reflection/health pathway. */
    private static void apocalypseDomain(ServerPlayer p,Active a){
        if(a.at.distanceToSqr(p.getEyePosition())>48*48){cancelActive(p,a);return;}
        int pulse=apocalypsePulse(a.elapsed);
        if(a.elapsed%8==0&&a.elapsed>=APOCALYPSE_PILLARS&&a.elapsed<=APOCALYPSE_DURATION){
            // Small, bounded particle hints; the thirteen pillars are procedural client art.
            for(int i=0;i<APOCALYPSE_ANCHORS;i+=2){double g=i*Math.PI*2/APOCALYPSE_ANCHORS;point(a,ParticleTypes.END_ROD,a.at.add(Math.cos(g)*a.profile.radius(),1+(a.elapsed%5)*2.4,Math.sin(g)*a.profile.radius()),1,.02,.01);}
        }
        if(pulse<0)return;
        if(pulse==4)CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,APOCALYPSE_IMPACT,(float)a.profile.radius());
        else{
            // Distinct native SFX synchronized to actual server contact; no sampled show music.
            float pitch=.85f+pulse*.09f;
            switch(pulse){
                case 0 -> a.level.playSound(null,a.at.x,a.at.y,a.at.z,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,1.05f,pitch);
                case 1 -> a.level.playSound(null,a.at.x,a.at.y,a.at.z,net.minecraft.sounds.SoundEvents.WIND_CHARGE_BURST,net.minecraft.sounds.SoundSource.PLAYERS,1.05f,pitch);
                case 2 -> a.level.playSound(null,a.at.x,a.at.y,a.at.z,net.minecraft.sounds.SoundEvents.GLASS_BREAK,net.minecraft.sounds.SoundSource.PLAYERS,1.05f,pitch);
                default -> a.level.playSound(null,a.at.x,a.at.y,a.at.z,net.minecraft.sounds.SoundEvents.FIRECHARGE_USE,net.minecraft.sounds.SoundSource.PLAYERS,1.05f,pitch);
            }
        }
        a.pulseAttempted.clear();
        for(LivingEntity e:nearest(p,a,a.profile.radius())){
            if(!enemy(p,e)||!clearLine(p,a.at.add(0,.35,0),middle(e)))continue;
            if(!a.attempted.contains(e.getUUID())&&a.attempted.size()>=a.profile.targetBudget())continue;
            double distance=Math.min(middle(e).distanceTo(a.at),e.position().distanceTo(a.at));
            double fraction=falloff(distance,a.profile.radius())*apocalypseFraction(pulse);
            if(fraction>0)apply(p,a,e,a.damage*fraction);
        }
        if(pulse==4){CrossReverieTerrain.rubble(p,a.at,7);finish(p,a);}
    }
    private static void focusedRitual(ServerPlayer p,Active a){
        LivingEntity target=locked(p,a);
        boolean reachable=target!=null&&middle(target).distanceToSqr(p.getEyePosition())<=a.profile.range()*a.profile.range()
            &&target.position().distanceToSqr(a.at)<=a.profile.radius()*a.profile.radius()
            &&clearLine(p,a.at.add(0,.7,0),middle(target))
            &&clearLine(p,p.getEyePosition(),middle(target));
        if(a.page==Page.DARK_PRESS){
            // The locked victim is physically pressed downward and the high slowness
            // prevents ordinary ground movement; no teleport or terrain mutation.
            if(reachable&&!(target instanceof ServerPlayer holder&&CrossReverieReflection.equipped(holder))){
                Vec3 motion=target.getDeltaMovement();
                target.setDeltaMovement(0,Math.min(motion.y,target.onGround()?-.08:-.36),0);
                target.hurtMarked=true;
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,8,6));
            }
            if(a.elapsed%4==0)point(a,ParticleTypes.REVERSE_PORTAL,a.at.add(0,Math.max(.1,4*(1-a.elapsed/(double)a.profile.delayTicks())),0),4,.18,.01);
        } else if(a.page==Page.NARAKU&&a.elapsed%4==0){
            ring(a,a.profile.radius(),true);
            point(a,ParticleTypes.SOUL_FIRE_FLAME,a.at.add(0,.8,0),10,.3,.025);
            // Brief native movement penalty only; no teleport, void kill or hard confinement.
            if(reachable&&!(target instanceof ServerPlayer holder&&CrossReverieReflection.equipped(holder)))target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,8,1));
        }
        if(a.elapsed<a.profile.delayTicks())return;
        CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,36,(float)a.profile.radius());
        point(a,particle(a.page),a.at.add(0,.8,0),24,.6,.05);
        if(reachable)apply(p,a,target,a.damage);
        finish(p,a);
    }
    private static void lightningRush(ServerPlayer p,Active a){
        LivingEntity target=locked(p,a);
        boolean reachable=target!=null&&target.position().distanceToSqr(a.at)<=a.profile.radius()*a.profile.radius()
            &&middle(target).distanceToSqr(p.getEyePosition())<=a.profile.range()*a.profile.range()
            &&clearLine(p,p.getEyePosition(),middle(target));
        double pulse=matoiPulseFraction(a.elapsed);
        if(a.elapsed<MATOI_WRAP_TICKS&&!reachable){cancelActive(p,a);return;}
        if(reachable&&a.elapsed%5==0)point(a,ParticleTypes.ELECTRIC_SPARK,middle(target),8,.72,.065);
        if(pulse<=0)return;
        a.pulseAttempted.clear();
        boolean finalPulse=a.elapsed==MATOI_FINAL_TICKS;
        if(!finalPulse&&!reachable){cancelActive(p,a);return;}
        if(finalPulse){
            Vec3 impact=reachable?target.position():a.at;
            CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,impact,46,(float)a.profile.radius());
            point(a,ParticleTypes.ELECTRIC_SPARK,impact.add(0,1.2,0),32,1.1,.16);
        }
        if(reachable&&(!finalPulse||a.attempted.contains(target.getUUID())))apply(p,a,target,a.damage*pulse);
        for(LivingEntity other:nearest(p,a,a.profile.radius())){
            if(!finalPulse&&a.attempted.size()>=a.profile.targetBudget())break;
            if(other.getUUID().equals(a.target)||!enemy(p,other)||finalPulse!=a.attempted.contains(other.getUUID()))continue;
            Vec3 anchor=reachable?middle(target):a.at.add(0,.7,0);
            if(!clearLine(p,anchor,middle(other))||!clearLine(p,p.getEyePosition(),middle(other))
                ||middle(other).distanceToSqr(p.getEyePosition())>a.profile.range()*a.profile.range())continue;
            apply(p,a,other,a.damage*.40*pulse);
        }
        if(finalPulse)finish(p,a);
    }
    private static void closeIceLock(ServerPlayer p,Active a){
        if(a.elapsed<a.profile.delayTicks())return;
        LivingEntity target=locked(p,a);
        if(target==null||target.getBoundingBox().distanceToSqr(p.getEyePosition())>CLOSE_FREEZE_RANGE*CLOSE_FREEZE_RANGE
            ||!clearLine(p,p.getEyePosition(),middle(target))){cancelActive(p,a);return;}
        a.at=target.position();
        CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,24,3);
        point(a,ParticleTypes.SNOWFLAKE,middle(target),20,.25,.08);
        apply(p,a,target,a.damage);
        finish(p,a);
    }
    /** One combined cast, fixed center, staged visual opening then four native erosion contacts.
     * The first three individual spells are NOT separately invoked/debited. */
    private record BeamContact(LivingEntity target,double distance){}
    /** Server-owned arrow corridor, then a finite forward beam from the planar well.
     * Native multipart hitboxes map to one parent, and protected/neutral entities never acquire wounds. */
    private static void multiplex(ServerPlayer p,Active a){
        if(a.pos.distanceToSqr(p.getEyePosition())>44*44){cancelActive(p,a);return;}
        double distance=a.at.distanceTo(a.pos);if(distance<.5){cancelActive(p,a);return;}
        Vec3 flat=a.at.subtract(a.pos).multiply(1,0,1);double across=flat.length();
        Vec3 direction=across<1e-3?horizontalForward(p):flat.normalize(),well=a.at.subtract(direction.scale(comboWellGap(across)));
        Vec3 arrow=new Vec3(a.pos.x,a.at.y,a.pos.z).add(direction.scale(comboArrowOffset(across)));
        if(a.elapsed>=COMBO_ARROW_START&&a.elapsed<=COMBO_ARROW_ARRIVE){
            double u=(a.elapsed-COMBO_ARROW_START)/(double)(COMBO_ARROW_ARRIVE-COMBO_ARROW_START);
            double prev=Math.max(0,u-1.0/(COMBO_ARROW_ARRIVE-COMBO_ARROW_START));
            Vec3 from=arrow.add(well.subtract(arrow).scale(prev)),to=arrow.add(well.subtract(arrow).scale(u));
            if(a.elapsed==COMBO_ARROW_START&&!clearLine(p,a.pos,arrow)||!loaded(a.level,from)||!loaded(a.level,to)
                ||from.distanceToSqr(to)>1e-6&&!clearLine(p,from,to)){cancelActive(p,a);return;}
        }
        if(a.elapsed==MULTIPLEX_BEAM){
            if(!loaded(a.level,well)||!a.level.mayInteract(p,BlockPos.containing(well))){cancelActive(p,a);return;}
            Vec3 far=loadedEnd(a.level,well,new Vec3(a.pos.x,a.at.y,a.pos.z).add(direction.scale(a.profile.range())));
            BlockHitResult obstacle=a.level.clip(new ClipContext(well,far,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(obstacle.getType()!=HitResult.Type.MISS)far=obstacle.getLocation();
            double length=well.distanceTo(far);if(length<.10){cancelActive(p,a);return;}
            Map<UUID,BeamContact> candidates=new HashMap<>();
            for(Entity part:a.level.getEntities(p,new AABB(well,far).inflate(COMBO_BEAM_RADIUS),candidate->victim(p,candidate,a.page)!=null)){
                LivingEntity target=victim(p,part,a.page);if(target==null||!enemy(p,target)||!a.level.mayInteract(p,target.blockPosition()))continue;
                Vec3 body=part.getBoundingBox().getCenter();
                double projection=body.subtract(well).dot(direction);
                if(projection<-.25||projection>length+.25||!clearLine(p,well,body))continue;
                Vec3 axis=well.add(direction.scale(Math.max(0,Math.min(length,projection))));
                double limit=COMBO_BEAM_RADIUS+Math.max(part.getBbWidth(),part.getBbHeight())*.5;
                if(body.distanceToSqr(axis)>limit*limit)continue;
                AABB contactBox=part.getBoundingBox().inflate(COMBO_BEAM_RADIUS);
                Vec3 contact=contactBox.contains(well)?well:contactBox.clip(well,far).orElse(null);
                if(contact==null)continue;
                double d=well.distanceToSqr(contact);
                candidates.merge(target.getUUID(),new BeamContact(target,d),(old,next)->old.distance()<=next.distance()?old:next);
            }
            List<BeamContact> contacts=new ArrayList<>(candidates.values());
            contacts.sort(Comparator.comparingDouble(BeamContact::distance).thenComparing(c->c.target().getUUID()));
            List<Wound> wounds=new ArrayList<>();
            a.pulseAttempted.clear();
            for(BeamContact contact:contacts){
                if(a.attempted.size()>=a.profile.targetBudget())break;
                LivingEntity target=contact.target();
                if(applyAccepted(p,a,target,a.damage*beamFraction(),true)&&target.isAlive())
                    wounds.add(new Wound(a,target.getUUID(),now(p)+MULTIPLEX_WOUND_DELAY));
            }
            if(!wounds.isEmpty())ABYSS_WOUNDS.put(p,wounds);
        }
        if(a.elapsed>=MULTIPLEX_END){
            CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,ABYSS_AFTERMATH,(float)a.profile.radius());finish(p,a);
        }
    }
    private record VoidMark(Active cast,UUID victim,long starts,double share){}
    private static final Map<ServerPlayer,List<VoidMark>> VOID_MARKS=new WeakHashMap<>();
    private static DamageSource voidSource(ServerPlayer p,ServerLevel level){
        var types=level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        for(String id:new String[]{"space_elemental","darkness_elemental","magic"}){
            var holder=types.getHolder(ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura",id)));
            if(holder.isPresent())return new DamageSource(holder.get(),p,p);
        }
        return new DamageSource(types.getHolderOrThrow(VOID_DAMAGE),p,p);
    }
    private static final String COPY_TAG="hearthwright_multiplex_copy";
    private static final class Portal {
        final Active cast; final Vec3 at,normal; final double cost; final long opened; final int wait;
        long fedAt=-1; List<UUID> targets=List.of(); Active arrow; 
        Portal(ServerPlayer p,Active cast,double cost,long now,int wait){
            this.cast=cast;this.cost=cost;opened=now;this.wait=wait;
            Vec3 feet=p.position();
            double[] c=multiplexPortal(feet.x,feet.y,feet.z,cast.at.x,cast.at.z);
            at=new Vec3(c[0],c[1],c[2]);
            Vec3 flat=cast.at.subtract(feet).multiply(1,0,1);
            normal=flat.lengthSqr()<1e-6?horizontalForward(p):flat.normalize();
        }
    }
    private static final Map<ServerPlayer,Portal> PORTALS=new WeakHashMap<>();
    private static final class PortalCopy {
        final ServerPlayer owner; final Active cast; final UUID target; final double share,speed; final long born; long hitAt; boolean hit; int index; void struck(){hit=true;hitAt=now(owner);CrossReverieCue.send(owner,Page.MULTIPLEX_MAGIC,cast.nonce,CrossReverieCue.DESCENT,owner.position(),0,30+index);}
        PortalCopy(ServerPlayer owner,Active cast,UUID target,double share,double speed,long born){this.owner=owner;this.cast=cast;this.target=target;this.share=share;this.speed=speed;this.born=born;}
    }
    private static final Map<Entity,PortalCopy> PORTAL_COPIES=new IdentityHashMap<>();
    static Vec3 portalCenter(ServerPlayer p){Portal portal=PORTALS.get(p);return portal==null?null:portal.at;}
    static int portalCopies(ServerPlayer p){Portal portal=PORTALS.get(p);return portal==null?0:portal.targets.size();}
    private static Portal portalFor(ServerPlayer p,Page page){
        Portal portal=PORTALS.get(p);
        return (page==Page.BLACK_HOLE_ARROW||page==Page.DARK_ARC_SEEK&&available(p,Page.BLACK_HOLE_ARROW))&&portal!=null&&portal.fedAt<0&&portal.cast.level==p.serverLevel()&&now(p)-portal.opened<portal.wait?portal:null;
    }
    private static void closePortal(ServerPlayer p,Portal portal,boolean stop){
        if(PORTALS.remove(p,portal)&&stop)CrossReverieCue.send(p,Page.MULTIPLEX_MAGIC,portal.cast.nonce,CrossReverieCue.STOP,p.position(),0,0);
    }
    private static List<UUID> portalTargets(ServerPlayer p,Portal portal){
        Active a=portal.cast;
        Ray ray=trace(p,p.getEyePosition(),p.getEyePosition().add(p.getLookAngle().scale(40)),.5,Page.MULTIPLEX_MAGIC);
        LivingEntity main=ray.victim()!=null&&enemy(p,ray.victim())&&middle(ray.victim()).subtract(portal.at).dot(portal.normal)>0?ray.victim()
            :a.target!=null&&a.level.getEntity(a.target) instanceof LivingEntity l&&enemy(p,l)&&middle(l).subtract(portal.at).dot(portal.normal)>0?l:null;
        Vec3 center=main!=null?middle(main):portal.at.add(portal.normal.scale(12));
        List<MultiplexCandidate<UUID>> near=new ArrayList<>();
        for(LivingEntity e:a.level.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(MULTIPLEX_SEEK),e->enemy(p,e))){
            Vec3 body=middle(e);
            if(body.subtract(portal.at).dot(portal.normal)<0||!a.level.mayInteract(p,e.blockPosition())||!clearLine(p,portal.at,body))continue;
            near.add(new MultiplexCandidate<>(e.getUUID(),body.distanceTo(center)));
        }
        near.sort(Comparator.comparingDouble(MultiplexCandidate::distance));
        UUID first=main!=null?main.getUUID():near.isEmpty()?null:near.get(0).id();
        return multiplexTargets(first,near,dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.multiplexCopies());
    }
    private static void markSplit(ServerPlayer p,Portal portal,boolean virtual){
        portal.fedAt=now(p);
        CrossReverieCue.send(p,Page.MULTIPLEX_MAGIC,portal.cast.nonce,CrossReverieCue.DESCENT,portal.at,0,virtual?11:10);
    }
    private static void sendCopies(ServerPlayer p,Portal portal){
        for(int i=0;i<portal.targets.size();i++)
            if(portal.cast.level.getEntity(portal.targets.get(i)) instanceof LivingEntity e&&e.isAlive())
                CrossReverieCue.send(p,Page.MULTIPLEX_MAGIC,portal.cast.nonce,CrossReverieCue.DESCENT,middle(e),0,i+1);
    }
    private static void markVoid(ServerPlayer p,Active cast,LivingEntity e,double share){
        if(!e.isAlive()||!enemy(p,e))return;
        List<VoidMark> marks=VOID_MARKS.computeIfAbsent(p,k->new ArrayList<>());
        if(marks.stream().anyMatch(m->m.victim().equals(e.getUUID())))return;
        marks.add(new VoidMark(cast,e.getUUID(),now(p),share));
        CrossReverieHitCue.send(p,Page.MULTIPLEX_MAGIC,cast.nonce,e,0);
    }
    /** Black Hole Arrow cast into an open portal: its copies are virtual homing shots. */
    private static boolean feedArrow(ServerPlayer p,Portal portal,CrossReverieProgress progress,int nonce,long time){
        Vec3 eye=p.getEyePosition(),look=p.getLookAngle(),far=eye.add(look.scale(16));
        if(!portalCross(eye.x,eye.y,eye.z,far.x,far.y,far.z,portal.at.x,portal.at.y,portal.at.z,portal.normal.x,portal.normal.z))return false;
        List<UUID> targets=portalTargets(p,portal);
        if(targets.isEmpty())return false;
        double cost=castCost(Page.BLACK_HOLE_ARROW,0,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
        double amount=damage(Page.BLACK_HOLE_ARROW,progress.route(),progress.tier(),TensuraBridge.getEp(p).orElse(Double.NaN));
        if(!Double.isFinite(cost)||cost<=0||!Double.isFinite(amount)||amount<=0||!TensuraBridge.spendMagicules(p,cost))return false;
        portal.targets=targets;
        portal.arrow=new Active(p,Page.BLACK_HOLE_ARROW,of(Page.MULTIPLEX_MAGIC),new Aim(portal.at,portal.at,null),amount,nonce);
        markSplit(p,portal,true);
        sendCopies(p,portal);
        return true;
    }
    private static Entity ownerOf(Entity e){
        if(e instanceof net.minecraft.world.entity.projectile.Projectile shot)return shot.getOwner();
        if(e instanceof net.minecraft.world.entity.TraceableEntity t)return t.getOwner();
        return null;
    }
    /** Any projectile, or any other owned moving spell entity. */
    private static boolean portalInput(Entity e){
        if(e instanceof net.minecraft.world.entity.projectile.FishingHook)return false;
        if(e instanceof net.minecraft.world.entity.projectile.Projectile)return true;
        return e instanceof net.minecraft.world.entity.TraceableEntity&&!(e instanceof LivingEntity)&&!(e instanceof net.minecraft.world.entity.item.ItemEntity)
            &&!(e instanceof net.minecraft.world.entity.AreaEffectCloud)&&!(e instanceof net.minecraft.world.entity.projectile.EvokerFangs)&&!(e instanceof PartEntity<?>);
    }
    private static void feedPortal(Entity shot){
        if(PORTALS.isEmpty()||shot.isRemoved()||!portalInput(shot)||!(ownerOf(shot) instanceof ServerPlayer p))return;
        Portal portal=PORTALS.get(p);
        if(portal==null||portal.fedAt>=0||portal.cast.level!=shot.level()||shot.getPersistentData().getBoolean(COPY_TAG))return;
        Vec3 s=shot.getPosition(0),e=shot.position();
        if(s.distanceToSqr(e)<1e-4||s.distanceToSqr(e)>16*16)return;
        if(!portalCross(s.x,s.y,s.z,e.x,e.y,e.z,portal.at.x,portal.at.y,portal.at.z,portal.normal.x,portal.normal.z))return;
        List<UUID> targets=portalTargets(p,portal);
        int room=portalRoom(targets.size(),PORTAL_COPIES.size());
        if(room==0)return;
        targets=targets.subList(0,room);
        double speed=Math.max(.6,Math.min(3,Math.max(shot.getDeltaMovement().length(),s.distanceTo(e))));
        shot.getPersistentData().putBoolean(COPY_TAG,true);
        List<UUID> made=new ArrayList<>();List<Entity> shots=new ArrayList<>();
        Vec3 side=new Vec3(-portal.normal.z,0,portal.normal.x);
        for(int i=0;i<targets.size();i++){
            if(!(portal.cast.level.getEntity(targets.get(i)) instanceof LivingEntity target))continue;
            Entity copy=cloneShot(shot,p);
            if(copy==null)break;
            double off=middle(target).subtract(portal.at).dot(side);
            double spread=targets.size()==1?0:Math.abs(off)>.5?Math.max(-1,Math.min(1,off/6)):(i%2==0?.5:-.5);
            Vec3 exit=portal.at.add(portal.normal.scale(.8)).add(side.scale(spread*1.4)).add(0,.4*Math.sin(i*2.4),0);
            copy.getPersistentData().putBoolean(COPY_TAG,true);
            copy.setPos(exit);copy.setOldPosAndRot();
            copy.setNoGravity(true);
            steer(copy,middle(target),speed);
            retarget(copy,target);
            PortalCopy pc=new PortalCopy(p,portal.cast,target.getUUID(),multiplexShare(i),speed,now(p));pc.index=made.size();
            PORTAL_COPIES.put(copy,pc);
            if(portal.cast.level.addFreshEntity(copy)){made.add(target.getUUID());shots.add(copy);}else PORTAL_COPIES.remove(copy);
        }
        if(made.isEmpty())return;
        portal.targets=made;
        markSplit(p,portal,false);
        sendCopies(p,portal);
        // Tell clients which entities are the copies so they can wear the comet trail.
        for(int i=0;i<shots.size();i++)CrossReverieCue.send(p,Page.MULTIPLEX_MAGIC,portal.cast.nonce,CrossReverieCue.DESCENT,new Vec3(shots.get(i).getId(),0,0),0,20+i);
    }
    /** Same entity type, same saved data, and the mod's own unsaved fields. */
    private static Entity cloneShot(Entity original,ServerPlayer p){
        try{
            Entity copy=original.getType().create(original.level());
            if(copy==null||copy.getClass()!=original.getClass())return null;
            var tag=original.saveWithoutId(new net.minecraft.nbt.CompoundTag());tag.remove("UUID");tag.remove("Passengers");
            copy.load(tag);
            for(Class<?> k=original.getClass();k!=null&&!k.getName().startsWith("net.minecraft.");k=k.getSuperclass()){
                for(var field:k.getDeclaredFields()){
                    int mod=field.getModifiers();
                    if(java.lang.reflect.Modifier.isStatic(mod)||java.lang.reflect.Modifier.isFinal(mod))continue;
                    Class<?> type=field.getType();
                    if(!(type.isPrimitive()||type.isEnum()||type==String.class||Number.class.isAssignableFrom(type)||type==Vec3.class||type==UUID.class
                        ||type.getName().startsWith("io.github.manasmods.manascore")||type.getName().startsWith("io.github.manasmods.tensura.ability")
                        ||type.getName().startsWith("io.redspace.ironsspellbooks.api")||type==net.minecraft.world.effect.MobEffectInstance.class||type==net.minecraft.nbt.CompoundTag.class||type==ResourceLocation.class))continue;
                    try{field.setAccessible(true);field.set(copy,field.get(original));}catch(Throwable ignored){}
                }
            }
            var synced=original.getEntityData().getNonDefaultValues();
            if(synced!=null)copy.getEntityData().assignValues(synced);
            copy.refreshDimensions();
            copy.tickCount=original.tickCount;
            if(copy instanceof net.minecraft.world.entity.projectile.Projectile shot)shot.setOwner(p);
            if(copy instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow)arrow.pickup=net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
            return copy.getUUID().equals(original.getUUID())?null:copy;
        }catch(Throwable ignored){return null;}
    }
    /** Points a projectile's own homing fields at the copy's target. */
    private static void retarget(Entity copy,LivingEntity target){
        for(Class<?> k=copy.getClass();k!=null&&!k.getName().startsWith("net.minecraft.");k=k.getSuperclass()){
            for(var field:k.getDeclaredFields()){
                int mod=field.getModifiers();
                if(java.lang.reflect.Modifier.isStatic(mod)||java.lang.reflect.Modifier.isFinal(mod)||!field.getName().toLowerCase(java.util.Locale.ROOT).contains("homingtarget"))continue;
                try{
                    field.setAccessible(true);
                    if(field.get(copy)==null)continue;
                    if(field.getType()==UUID.class)field.set(copy,target.getUUID());
                    else if(field.getType().isInstance(target))field.set(copy,target);
                }catch(Throwable ignored){}
            }
        }
    }
    private static void steer(Entity e,Vec3 to,double speed){
        Vec3 d=to.subtract(e.position());
        if(d.lengthSqr()<1e-6)return;
        Vec3 v=d.normalize().scale(speed);
        e.setDeltaMovement(v);
        float yaw=(float)(Math.toDegrees(Math.atan2(v.x,v.z))),pitch=(float)Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()));
        e.setYRot(yaw);e.setXRot(pitch);
        e.hurtMarked=true;
    }
    @SubscribeEvent public static void portalCopySteer(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event){
        Entity e=event.getEntity();
        if(PORTAL_COPIES.isEmpty()||e.level().isClientSide)return;
        PortalCopy c=PORTAL_COPIES.get(e);
        if(c==null)return;
        ServerPlayer p=c.owner;
        if(p.isRemoved()||!p.isAlive()||now(p)-c.born>PORTAL_COPY_LIFE||c.cast.level!=e.level()||!(c.cast.level.getEntity(c.target) instanceof LivingEntity t)||!enemy(p,t)){PORTAL_COPIES.remove(e);e.discard();return;}
        if(c.hit){if(now(p)-c.hitAt>20){PORTAL_COPIES.remove(e);e.discard();}return;}
        Vec3 body=middle(t);
        if(e.position().distanceTo(body)<=Math.max(c.speed,1)+t.getBbWidth()*.5&&t.getBoundingBox().inflate(c.speed+.5).contains(e.position())){
            // Area and aura projectiles may never report a direct hit.
            if(e.position().distanceTo(body)<1+t.getBbWidth()*.5){c.struck();markVoid(p,c.cast,t,c.share);}
        }
        steer(e,body,c.speed);
        if(now(p)%2==0)point(c.cast,ParticleTypes.REVERSE_PORTAL,e.position(),2,.15,.01);
    }
    @SubscribeEvent public static void portalCopyImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event){
        var shot=event.getProjectile();
        if(PORTAL_COPIES.isEmpty()||shot.level().isClientSide)return;
        PortalCopy c=PORTAL_COPIES.get(shot);
        if(c==null)return;
        if(event.getRayTraceResult() instanceof EntityHitResult hit){
            Entity other=hit.getEntity();
            if(other instanceof net.minecraft.world.entity.projectile.Projectile){event.setCanceled(true);return;}
            LivingEntity t=victim(c.owner,other,Page.MULTIPLEX_MAGIC);
            if(t==null||!enemy(c.owner,t)){event.setCanceled(true);return;}
            if(!c.hit){c.struck();markVoid(c.owner,c.cast,t,c.share);}
        }else{event.setCanceled(true);PORTAL_COPIES.remove(shot);shot.discard();}
    }
    @SubscribeEvent public static void portalCopyDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
        if(PORTAL_COPIES.isEmpty())return;
        Entity direct=event.getSource().getDirectEntity();
        PortalCopy c=direct==null?null:PORTAL_COPIES.get(direct);
        if(c==null)return;
        LivingEntity t=event.getEntity();
        if(!enemy(c.owner,t)){event.setCanceled(true);return;}
        t.invulnerableTime=0;
        if(!c.hit){c.struck();markVoid(c.owner,c.cast,t,c.share);}
    }
    private static void tickPortal(ServerPlayer p){
        if(!PORTAL_COPIES.isEmpty())PORTAL_COPIES.keySet().removeIf(Entity::isRemoved);
        Portal portal=PORTALS.get(p);if(portal==null)return;
        Active a=portal.cast;
        if(!available(p,Page.MULTIPLEX_MAGIC)||p.serverLevel()!=a.level||!loaded(a.level,portal.at)||p.position().distanceToSqr(portal.at)>48*48){closePortal(p,portal,true);return;}
        long time=now(p);
        if(portal.fedAt<0){
            if(time-portal.opened>=portal.wait){
                TensuraBridge.restoreMagicules(p,portal.cost*PORTAL_REFUND);
                CrossReverieCue.send(p,Page.MULTIPLEX_MAGIC,a.nonce,CrossReverieCue.IMPACT,a.at,PORTAL_CLOSE,1);
                closePortal(p,portal,false);
            }
            return;
        }
        long since=time-portal.fedAt;
        if(since<=PORTAL_FLIGHT&&since%2==0)sendCopies(p,portal);
        if(portal.arrow!=null&&since==PORTAL_FLIGHT){
            for(int i=0;i<portal.targets.size();i++){
                if(!(a.level.getEntity(portal.targets.get(i)) instanceof LivingEntity e)||!enemy(p,e))continue;
                portal.arrow.pulseAttempted.clear();
                e.invulnerableTime=0;
                if(applyAccepted(p,portal.arrow,e,portal.arrow.damage,false))markVoid(p,a,e,multiplexShare(i));
            }
        }
        if(since>=PORTAL_FLIGHT+PORTAL_CLOSE){
            CrossReverieCue.send(p,Page.MULTIPLEX_MAGIC,a.nonce,CrossReverieCue.IMPACT,a.at,VOID_DURATION,(float)a.profile.radius());
            closePortal(p,portal,false);
        }
    }
    private static void tickVoid(ServerPlayer p){
        List<VoidMark> marks=VOID_MARKS.get(p);if(marks==null)return;
        for(Iterator<VoidMark> it=marks.iterator();it.hasNext();){
            VoidMark mark=it.next();Active cast=mark.cast();long age=now(p)-mark.starts();
            if(age>VOID_DURATION||!available(p,cast.page)||p.serverLevel()!=cast.level){it.remove();continue;}
            if(!(cast.level.getEntity(mark.victim()) instanceof LivingEntity target)||!enemy(p,target)||!loaded(cast.level,middle(target))
                ||!cast.level.mayInteract(p,target.blockPosition())||target.distanceToSqr(p)>64*64){it.remove();continue;}
            if(age%5==0)point(cast,ParticleTypes.REVERSE_PORTAL,middle(target),6,.4,.02);
            if(!voidPulse(age))continue;
            DamageSource source=voidSource(p,cast.level);
            float amount=(float)Math.min(Float.MAX_VALUE,cast.damage*mark.share()*VOID_PULSE);
            if(!CrossReverieReflection.nativeSpell(p,target,source,amount,ignored->{})){Vec3 motion=target.getDeltaMovement();target.invulnerableTime=0;if(target.hurt(source,amount))target.setDeltaMovement(motion);}
            if(age>=VOID_DURATION||!target.isAlive())it.remove();
        }
        if(marks.isEmpty())VOID_MARKS.remove(p,marks);
    }
    private static void tickWound(ServerPlayer p){
        List<Wound> wounds=ABYSS_WOUNDS.get(p);if(wounds==null)return;
        for(Iterator<Wound> it=wounds.iterator();it.hasNext();){
            Wound wound=it.next();Active cast=wound.cast();long age=now(p)-wound.starts();
            if(age>MULTIPLEX_WOUND_DURATION||!available(p,cast.page)||p.serverLevel()!=cast.level){it.remove();continue;}
            if(age<0)continue;
            if(!(cast.level.getEntity(wound.victim()) instanceof LivingEntity target)||!enemy(p,target)||!loaded(cast.level,middle(target))
                ||!cast.level.mayInteract(p,target.blockPosition())||target.distanceToSqr(p)>64*64){it.remove();continue;}
            int stage=woundPulse((int)age);if(stage<0)continue;
            cast.pulseAttempted.clear();
            boolean accepted;
            if(stage%2==0)accepted=applyAccepted(p,cast,target,cast.damage*woundFraction(stage),false);
            else{
                var source=new DamageSource(cast.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BLEED_DAMAGE),p,p);
                float amount=(float)Math.min(Float.MAX_VALUE,cast.damage*woundFraction(stage));
                accepted=!CrossReverieReflection.nativeSpell(p,target,source,amount,ignored->{})&&target.hurt(source,amount);
            }
            if(accepted&&target.isAlive()){
                if(stage%2==0){
                    target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,50,0),p);
                    target.addEffect(new MobEffectInstance(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.PARALYSIS),50,4,false,false,false),p);
                }else point(cast,ParticleTypes.DAMAGE_INDICATOR,middle(target),8,.22,.04);
            }
            if(stage==5||!target.isAlive())it.remove();
        }
        if(wounds.isEmpty())ABYSS_WOUNDS.remove(p,wounds);
    }
    /** Returns every lifted survivor to where it stood. */
    private static void land(Active a){
        for(var en:a.lifted.entrySet()){
            if(a.level.getEntity(en.getKey()) instanceof LivingEntity e&&e.isAlive()){
                Vec3 h=en.getValue();e.teleportTo(h.x,h.y,h.z);e.setDeltaMovement(Vec3.ZERO);e.fallDistance=0;e.hurtMarked=true;
            }
        }
        a.lifted.clear();
    }
    /** Abyssal Throne: a purely visual domain. Never touches blocks. */
    private static void throne(ServerPlayer p,Active a){
        if(a.elapsed>=THRONE_LOCK&&a.elapsed<THRONE_VERDICT&&dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_BIND.get()){
            if(a.elapsed==THRONE_LOCK){
                for(LivingEntity e:nearest(p,a,a.profile.radius())){
                    if(a.lifted.size()>=a.profile.targetBudget())break;
                    if(a.level.mayInteract(p,e.blockPosition()))a.lifted.put(e.getUUID(),e.position());
                }
            }
            double up=Math.max(0,Math.min(1,(a.elapsed-THRONE_CHAINS)/(double)(THRONE_SPACE-THRONE_CHAINS)));
            for(var en:a.lifted.entrySet()){
                if(!(a.level.getEntity(en.getKey()) instanceof LivingEntity e)||!e.isAlive())continue;
                Vec3 home=en.getValue(),to=home.add(0,14*up*up*(3-2*up),0);
                Vec3 d=to.subtract(e.position());
                e.fallDistance=0;
                if(e instanceof ServerPlayer){e.setDeltaMovement(d.scale(.5));e.hurtMarked=true;}
                else{
                    // Direct, collision-checked drag: works whether or not the mob's own movement is running.
                    if(e instanceof net.minecraft.world.entity.Mob mob)mob.getNavigation().stop();
                    e.move(net.minecraft.world.entity.MoverType.SELF,d);
                    e.setDeltaMovement(Vec3.ZERO);e.hurtMarked=true;
                }
            }
        }
        if(a.elapsed==THRONE_VERDICT)land(a);
        if(a.elapsed==THRONE_VERDICT){
            for(LivingEntity e:nearest(p,a,a.profile.radius())){
                if(a.attempted.size()>=a.profile.targetBudget())break;
                if(!enemy(p,e,a.page)||!loaded(a.level,middle(e))||!a.level.mayInteract(p,e.blockPosition())||!a.attempted.add(e.getUUID()))continue;
                boolean player=e instanceof ServerPlayer,boss=!player&&CrossReverieEarned.boss(e);
                DamageSource source=new DamageSource(a.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(damageType(a.page)),p,p);
                double amount=a.damage;
                if(boss||player){
                    if(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_BOSS_TRUE.get()){amount=throneTrueDamage(a.damage,e.getMaxHealth(),player,dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_TRUE_CAP.get());source=LanceDamage.source(a.level,p,LanceDamage.TRUE);}
                    else if(player)amount=Math.min(amount,e.getMaxHealth()*.25);
                }else if(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_INSTANT_KILL.get()){
                    amount=Math.max(amount,(e.getMaxHealth()+e.getAbsorptionAmount())*4.0);
                    source=LanceDamage.source(a.level,p,LanceDamage.TRUE);
                }
                if(amount<=0)continue;
                float hit=(float)Math.min(Float.MAX_VALUE,amount);
                if(CrossReverieReflection.nativeSpell(p,e,source,hit,reflected->{}))continue;
                e.invulnerableTime=0;
                if(e.hurt(source,hit)&&a.hitVisuals<CrossReverieHitCue.MAX_PER_CAST){a.hitVisuals++;CrossReverieHitCue.send(p,a.page,a.nonce,e,0);}
            }
        }
        if(a.elapsed>=THRONE_DURATION){
            CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,THRONE_SHATTER,(float)a.profile.radius());
            finish(p,a);
        }
    }
    private static void descent(ServerPlayer p,Active a){
        if(a.page==Page.ABYSSAL_THRONE){throne(p,a);return;}
        if(abyssChain(a.page)){multiplex(p,a);return;}
        if(a.profile.motion()==Motion.ICE_LOCK){closeIceLock(p,a);return;}
        if(a.profile.motion()==Motion.LIGHTNING_RUSH){lightningRush(p,a);return;}
        if(a.page==Page.APOCALYPSE_ABYSS){apocalypseDomain(p,a);return;}
        if(a.profile.motion()==Motion.COMPRESSION||a.profile.motion()==Motion.DARK_PRISON||a.profile.motion()==Motion.RUNE_FIELD){
            focusedRitual(p,a);return;
        }
        double fraction=Math.max(0,1-a.elapsed/(double)a.profile.delayTicks());
        if(a.page==Page.WHITE_NOVA){
            // Cue-driven tiny star is drawn by clients. Do not spawn lingering END_ROD
            // particles behind its path: the requested descent has no trail.
        }else if(a.page==Page.ABSOLUTE_ZERO&&a.profile.radius()==FREEZIA_RADIUS){
            if(a.elapsed%3==0){
                for(int i=0;i<10;i++){double angle=a.elapsed*.2+i*2.399963,d=FREEZIA_RADIUS*Math.sqrt((i+.5)/10.0);point(a,ParticleTypes.SNOWFLAKE,a.at.add(Math.cos(angle)*d,7,Math.sin(angle)*d),2,.18,.02);}
            }
        }else if(a.page==Page.ANNIHILATION_SPHERE&&a.elapsed%3==0&&a.elapsed>=ANNIHILATION_SPHERE_AT){
            Vec3 orb=a.at.add(0,1.2,0);
            point(a,ParticleTypes.REVERSE_PORTAL,orb,8,1.2,.02);
        }else if(a.page==Page.INFINITY_DETONATION&&a.elapsed%4==0){
            ring(a,Math.max(1,a.profile.radius()*fraction),true);
        }
        if(a.elapsed<a.profile.delayTicks())return;
        if(a.page==Page.ANNIHILATION_SPHERE){
            // The telegraphed boss strike can be evaded or blocked. It remains a single
            // target hit, with no AoE fallback and no bypass of native health/DR rules.
            LivingEntity target=locked(p,a);
            CrossReverieCue.send(p,a.page,a.nonce,CrossReverieCue.IMPACT,a.at,36,0);
            point(a,ParticleTypes.FLAME,a.at.add(0,1.5,0),24,1.2,.12);
            if(target!=null&&target.position().distanceToSqr(a.at)<=25&&clearLine(p,a.at.add(0,.7,0),middle(target)))apply(p,a,target,a.damage);
            finish(p,a);
        }else beginWave(p,a);
    }
    private static boolean shielded(LivingEntity e){
        if(e==null)return false;
        if(e.isBlocking()||e.getAbsorptionAmount()>0||e.hasEffect(MobEffects.ABSORPTION))return true;
        for(var effect:e.getActiveEffects()){
            var key=effect.getEffect().unwrapKey();
            if(key.isPresent()){String id=key.get().location().getPath();if(id.contains("barrier")||id.contains("shield"))return true;}
        }
        return false;
    }
    /** Cross Blizzard lands on the ground of the enemy area the caster is aiming at. */
    private static Aim blizzardAim(ServerPlayer p,Profile profile){
        ServerLevel l=p.serverLevel();
        if(!loaded(l,p.position()))return null;
        Vec3 eye=p.getEyePosition(),fwd=horizontalForward(p);
        Ray ray=trace(p,eye,eye.add(p.getLookAngle().scale(profile.range())),.25,Page.CROSS_BLIZZARD);
        Vec3 at=ray.victim()!=null?ray.victim().position():ray.wall()?ray.point().subtract(p.getLookAngle().scale(.3)):ray.point();
        double reach=Math.hypot(at.x-p.getX(),at.z-p.getZ());
        if(ray.victim()==null&&reach<6)at=p.position().add(fwd.scale(10));
        if(!loaded(l,at))return null;
        Vec3 top=at.add(0,1.5,0),bottom=at.add(0,-8,0);
        BlockHitResult ground=l.clip(new ClipContext(top,bottom,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        Vec3 center=ground.getType()==HitResult.Type.MISS?new Vec3(at.x,p.getY(),at.z):ground.getLocation();
        if(!loaded(l,center))return null;
        return new Aim(center,center,null);
    }
    private static void wave(ServerPlayer p,Active a){
        if(a.page==Page.CROSS_BLIZZARD){
            // The dome expands from the ground point the beam struck.
            if(wavePulse(a.page,a.profile,a.elapsed)){
                double radius=waveRadius(a.page,a.profile,a.elapsed);
                for(LivingEntity target:nearest(p,a,radius)){
                    if(a.attempted.size()>=a.profile.targetBudget())break;
                    double dx=target.getX()-a.at.x,dz=target.getZ()-a.at.z;
                    if(!clearLine(p,a.at.add(0,1,0),middle(target)))continue;
                    double factor=falloff(Math.hypot(dx,dz),a.profile.radius());
                    if(factor>0)apply(p,a,target,a.damage*factor);
                }
            }
            if(a.elapsed>=a.profile.waveTicks())finish(p,a);
            return;
        }
        if(wavePulse(a.page,a.profile,a.elapsed)){
            double radius=waveRadius(a.page,a.profile,a.elapsed);
            ring(a,radius,false);
            // Ordinary shockwaves are obstructed by terrain. White Nova preserves its
            // original wide hostile-only biome-buster behavior and separate opt-in terrain guard.
            area(p,a,radius,a.page!=Page.WHITE_NOVA);
        }
        if(a.elapsed>=a.profile.waveTicks())finish(p,a);
    }
    private static void area(ServerPlayer p,Active a,double radius,boolean obstructed){
        int max=a.profile.targetBudget();
        for(LivingEntity e:nearest(p,a,radius)){
            boolean repeated=a.page==Page.NARAKU;
            if(a.attempted.size()>=max&&!repeated)break;
            if((!repeated&&a.attempted.contains(e.getUUID()))||!enemy(p,e,a.page))continue;
            if(obstructed&&!clearLine(p,a.at.add(0,.15,0),middle(e)))continue;
            double distance=Math.min(middle(e).distanceTo(a.at),e.position().distanceTo(a.at));
            double factor=falloff(distance,a.profile.radius());
            if(factor>0)apply(p,a,e,a.damage*factor*(repeated?.28:1));
        }
    }
    private static void apply(ServerPlayer p,Active a,LivingEntity e,double amount){applyAccepted(p,a,e,amount,true);}
    private static boolean applyAccepted(ServerPlayer p,Active a,LivingEntity e,double amount,boolean emit){
        boolean domain=a.page==Page.APOCALYPSE_ABYSS||a.page==Page.MATOI_IZUNA||a.page==Page.MULTIPLEX_MAGIC||a.page==Page.GRAVITY_ABYSS||a.page==Page.BLACK_WELL,repeated=a.page==Page.NARAKU||domain;
        if(!enemy(p,e,a.page)||!available(p,a.page)||!loaded(a.level,middle(e))||!Double.isFinite(amount)||amount<=0)return false;
        boolean seen=a.attempted.contains(e.getUUID());
        if(seen&&!repeated||!seen&&a.attempted.size()>=a.profile.targetBudget())return false;
        if(domain&&!a.pulseAttempted.add(e.getUUID()))return false;
        // For new ice and mine forms, fail closed at protected spawn/claim-aware interaction boundaries.
        boolean cold=iceFamily(a.page)||a.page==Page.CROSS_BLIZZARD;
        if((cold||a.page==Page.MAGIC_MINE||a.page==Page.NARAKU||darkFamily(a.page))&&!a.level.mayInteract(p,e.blockPosition()))return false;
        a.attempted.add(e.getUUID());
        // Exactly one 25% draw per eligible hard-freeze target; no roll for ordinary/held ice.
        // Existing attempted ledger is populated before any native hurt or reflection.
        if(hardFreeze(a.page,a.profile)&&e.canFreeze())
            amount=freezeDamage(amount,e.getHealth(),e.getAbsorptionAmount(),lethalFreeze(a.page,a.profile,p.getRandom().nextFloat()));
        // Mark the UUID before hurt even if native avoidance cancels it, so no pulse retries
        // or reentrant callbacks can artificially defeat a damage cap.
        DamageSource source=a.page==Page.SHINING_LANCE||a.page==Page.ANNIHILATION_SPHERE?LanceDamage.source(a.level,p,LanceDamage.HOLY)
            :a.page==Page.DARKNESS_LANCE?LanceDamage.source(a.level,p,LanceDamage.DARK)
            :new DamageSource(a.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(damageType(a.page)),p,p);
        double truePart=0,darkPart=0;
        if(a.page==Page.ANNIHILATION_SPHERE){
            var cfg=dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.CROSS_REVERIE_TRUE_DAMAGE;
            if(cfg.get())truePart=trueDamageShare(amount,e.getMaxHealth(),e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES),e instanceof ServerPlayer,dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.CROSS_REVERIE_TRUE_DAMAGE_CAP.get());
            darkPart=(amount-truePart)*.5;
            amount=amount-truePart-darkPart;
        }
        if((a.page==Page.NARAKU||darkFamily(a.page))&&source instanceof io.github.manasmods.tensura.damage.TensuraDamageSource spatial){
            spatial.tensura$setElement(io.github.manasmods.tensura.ability.magic.Element.SPACE);
        }
        float nativeAmount=(float)Math.min(Float.MAX_VALUE,amount);
        if(CrossReverieReflection.nativeSpell(p,e,source,(float)Math.min(Float.MAX_VALUE,amount+darkPart+truePart),reflected->{
            int coldTicks=cold?applyColdStatus(a,reflected,e):0;
            if(emit&&e instanceof ServerPlayer holder&&a.hitVisuals<CrossReverieHitCue.MAX_PER_CAST){a.hitVisuals++;CrossReverieHitCue.send(holder,a.page,a.nonce,reflected,coldTicks);}
            applyStatus(a,reflected,true,e);
        }))return false;
        boolean hurt=e.hurt(source,nativeAmount);
        if(darkPart>0||truePart>0){
            if(e.isAlive()&&darkPart>0){e.invulnerableTime=0;hurt|=e.hurt(LanceDamage.source(a.level,p,LanceDamage.DARK),(float)Math.min(Float.MAX_VALUE,darkPart));}
            if(e.isAlive()&&truePart>0){e.invulnerableTime=0;hurt|=e.hurt(LanceDamage.source(a.level,p,LanceDamage.TRUE),(float)truePart);}
        }
        if(!hurt)return false;
        // Visual only, after actual native hurt succeeds; target budgets/debits unchanged.
        int coldTicks=cold&&enemy(p,e,a.page)?applyColdStatus(a,e,p):cold?-1:0;
        // Preserve half of the bounded hit-cue budget for actual Naraku defeats, so a
        // native survivor never gets a fake death dissolve and accepted kills can be shown.
        boolean show=a.page!=Page.NARAKU||!e.isAlive()||!seen&&a.hitVisuals<CrossReverieHitCue.MAX_PER_CAST/2;
        if(emit&&show&&a.hitVisuals<CrossReverieHitCue.MAX_PER_CAST){a.hitVisuals++;CrossReverieHitCue.send(p,a.page,a.nonce,e,coldTicks);}
        if(enemy(p,e,a.page))applyStatus(a,e,false,p);
        return true;
    }
    /** Persistent terrain is never replaced. Freezia is broad slow; focused ice crystals
     * are native frozen ticks and duration-bounded movement effects, not entity locking. */
    private static int applyColdStatus(Active a,LivingEntity e,LivingEntity source){
        if(!e.isAlive()||!e.canFreeze())return -1;
        int ticks;int amplifier;
        if(hardFreeze(a.page,a.profile)){ticks=HARD_FREEZE_TICKS;amplifier=6;}
        else if(a.page==Page.FREEZE_ZONE){
            ticks=smallFreezeTicks(TensuraBridge.getEp(source).orElse(Double.NaN),TensuraBridge.getEp(e).orElse(Double.NaN));
            amplifier=3;
        }else{ticks=FREEZIA_SLOW_TICKS;amplifier=1;}
        boolean slowed=e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,ticks,amplifier),source);
        if(!slowed)return -1;
        MobEffectInstance actual=e.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if(actual==null||actual.getAmplifier()<amplifier)return -1;
        int duration=Math.min(ticks,actual.getDuration());
        if(duration<=0)return -1;
        if(amplifier!=1)e.setTicksFrozen(Math.max(e.getTicksFrozen(),e.getTicksRequiredToFreeze()+duration*2));
        recordCold(e,duration,amplifier);
        return amplifier==1?-duration:duration;
    }
    /** Sparse fallback frost from all accepted victims, including those beyond the richer hit-art
     * budget. Actual status/cure/death controls expiry; weak keys avoid retaining unloaded mobs. */
    private record ColdVisual(ServerLevel level,long expiry,int amplifier){}
    private static final Map<LivingEntity,ColdVisual> COLD_VISUALS=new WeakHashMap<>();
    private static void recordCold(LivingEntity victim,int duration,int amplifier){
        if(!(victim.level() instanceof ServerLevel level))return;
        if(COLD_VISUALS.size()>=512&&!COLD_VISUALS.containsKey(victim))return;
        long expiry=level.getGameTime()+duration;
        ColdVisual old=COLD_VISUALS.get(victim);
        if(old==null||amplifier>=old.amplifier()||expiry>old.expiry())
            COLD_VISUALS.put(victim,new ColdVisual(level,expiry,amplifier));
    }
    @SubscribeEvent public static void frostTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof LivingEntity victim)||!(victim.level() instanceof ServerLevel level))return;
        ColdVisual visual=COLD_VISUALS.get(victim);
        if(visual==null)return;
        MobEffectInstance effect=victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if(!victim.isAlive()||visual.level()!=level||level.getGameTime()>=visual.expiry()||effect==null||effect.getAmplifier()<visual.amplifier()){
            COLD_VISUALS.remove(victim);return;
        }
        if((level.getGameTime()+victim.getId())%5==0)
            level.sendParticles(ParticleTypes.SNOWFLAKE,victim.getX(),victim.getY()+victim.getBbHeight()*.55,victim.getZ(),3,
                Math.min(1.2,victim.getBbWidth()*.6),Math.min(2.2,victim.getBbHeight()*.4),Math.min(1.2,victim.getBbWidth()*.6),.015);
    }
    private static void applyStatus(Active a,LivingEntity e,boolean reflected,LivingEntity source){
        switch(a.page){
            case LIGHTNING_BULLET -> {double sign=reflected?1:-1;e.knockback(2.8,sign*a.dir.x,sign*a.dir.z);e.hurtMarked=true;}
            case MATOI_IZUNA -> {if(a.elapsed==MATOI_WRAP_TICKS)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,48,3),source);else if(a.elapsed==MATOI_FINAL_TICKS&&e.isAlive())e.addEffect(new MobEffectInstance(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS),120,4,false,false,true),source);}
            case FLARE_BURST,INFINITY_DETONATION -> e.igniteForSeconds(5);
            case BLACK_WELL -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,28,0));
            case BLACK_HOLE_ARROW -> {}
            case DARKNESS_LANCE -> {
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,80,1));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,0));
            }
            case DARK_PRESS -> {
                e.push(0,-.6,0);e.hurtMarked=true;
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,35,6));
            }
            case NARAKU -> {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,14,2));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,40,0));
            }
            case MULTIPLEX_MAGIC,GRAVITY_ABYSS -> {} // accepted surviving boss receives delayed wound separately
            case APOCALYPSE_ABYSS -> {
                int pulse=apocalypsePulse(a.elapsed);Vec3 away=e.position().subtract(a.at).multiply(1,0,1).normalize();
                switch(pulse){
                    case 0 -> e.push(0,.26,0);
                    case 1 -> e.push(-away.x*.26-away.z*.16,.07,-away.z*.26+away.x*.16);
                    case 2 -> {e.setTicksFrozen(Math.max(e.getTicksFrozen(),e.getTicksRequiredToFreeze()+20));e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,24,1));}
                    case 3 -> {e.push(0,-.35,0);e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,32,1));}
                    case 4 -> {e.push(away.x*.8,.33,away.z*.8);e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,60,1));}
                    default -> {}
                }
                e.hurtMarked=true;
            }
            case SHINING_LANCE -> e.addEffect(new MobEffectInstance(MobEffects.GLOWING,100,0));
            case WHITE_NOVA -> {
                Vec3 away=e.position().subtract(a.at).multiply(1,0,1).normalize();
                e.push(away.x*1.1,.4,away.z*1.1);e.hurtMarked=true;
            }
            default -> {}
        }
    }
    private static void cancelMines(ServerPlayer p){
        MineField field=MINES.remove(p);
        if(field!=null)for(Active ward:field.wards)CrossReverieCue.send(p,ward.page,ward.nonce,CrossReverieCue.STOP,ward.at,0,0);
    }
    private static void tickMines(ServerPlayer p){
        MineField field=MINES.get(p);if(field==null)return;
        for(Iterator<Active> it=field.wards.iterator();it.hasNext();){
            Active ward=it.next();
            if(p.serverLevel()!=ward.level||!available(p,ward.page)||!loaded(ward.level,ward.at)
                ||ward.at.distanceToSqr(p.position())>48*48||++ward.elapsed>=ward.profile.delayTicks()){
                it.remove();CrossReverieCue.send(p,ward.page,ward.nonce,CrossReverieCue.STOP,ward.at,0,0);continue;
            }
            BlockHitResult floor=ward.level.clip(new ClipContext(ward.at.add(0,.1,0),ward.at.add(0,-.2,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(floor.getType()==HitResult.Type.MISS||floor.getDirection()!=net.minecraft.core.Direction.UP||!ward.level.mayInteract(p,floor.getBlockPos())){
                it.remove();CrossReverieCue.send(p,ward.page,ward.nonce,CrossReverieCue.STOP,ward.at,0,0);continue;
            }
            if(!mineArmed(ward.elapsed)||ward.elapsed%2!=0)continue;
            boolean trigger=false;
            for(LivingEntity target:nearest(p,ward,MAGIC_MINE_TRIGGER)){
                if(Math.abs(target.getY()-ward.at.y)<1.5&&ward.level.mayInteract(p,target.blockPosition())&&clearLine(p,ward.at.add(0,.12,0),middle(target))){
                    trigger=true;break;
                }
            }
            if(!trigger)continue;
            it.remove();
            CrossReverieCue.send(p,ward.page,ward.nonce,CrossReverieCue.IMPACT,ward.at,20,(float)ward.profile.radius());
            point(ward,ParticleTypes.END_ROD,ward.at.add(0,.5,0),18,.55,.07);
            // Multiple distinct floor seals, one shared victim budget/debit for the entire cast.
            ward.attempted.addAll(field.attempted);
            area(p,ward,ward.profile.radius(),true);
            field.attempted.addAll(ward.attempted);
        }
        if(field.wards.isEmpty())MINES.remove(p,field);
    }
    // An overhead gate only reacts to actual native, already-paid magic or a plain arrow.
    // Exact proved classes only: subclasses may have unsaved state or special explosions.
    private static boolean supportedBowProjectile(net.minecraft.world.entity.projectile.Projectile shot){
        if(shot.getClass()==net.minecraft.world.entity.projectile.Arrow.class)return true;
        if(shot.getClass()==io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile.class){
            var instance=((io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile)shot).getSkill();
            return instance!=null&&instance.getSkill() instanceof io.github.manasmods.tensura.ability.magic.Magic;
        }
        return net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")&&IronBow.supported(shot);
    }
    private static class IronBow {
        static boolean supported(net.minecraft.world.entity.projectile.Projectile shot){return shot.getClass()==io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile.class;}
        static net.minecraft.world.entity.projectile.Projectile copy(ServerPlayer p){return new io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile(p.serverLevel(),p);}
        static void stopNativeHoming(net.minecraft.world.entity.projectile.Projectile shot){if(shot instanceof io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile magic){magic.setCursorHoming(false);magic.stopEntityHoming();}}
    }
    private record MirrorOutput(LivingEntity target,Vec3 origin){}
    private static boolean mirrorPath(ServerPlayer p,Vec3 origin,LivingEntity target){
        Vec3 destination=middle(target);
        if(!loaded(p.serverLevel(),origin)||!loaded(p.serverLevel(),destination)||!clearLine(p,origin,destination)
            ||!p.serverLevel().mayInteract(p,BlockPos.containing(origin))||!p.serverLevel().mayInteract(p,target.blockPosition()))return false;
        // Owner and non-hostile blockers are not valid output corridors.
        if(p.getBoundingBox().inflate(.32).clip(origin,destination).isPresent())return false;
        for(LivingEntity other:p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(origin,destination).inflate(.5),
                other->other!=p&&other!=target&&other.isAlive()))
            if(other.getBoundingBox().inflate(.32).clip(origin,destination).isPresent())return false;
        return true;
    }
    private static List<MirrorOutput> mirrorTargets(ServerPlayer p,BowGate gate,Vec3 end){
        Vec3 side=new Vec3(-gate.heading.z,0,gate.heading.x);
        var candidates=p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(gate.at,gate.at).inflate(28),
            target->enemy(p,target)&&middle(target).distanceToSqr(gate.at)<=28*28&&middle(target).subtract(gate.at).dot(gate.heading)>0);
        candidates.sort(Comparator.<LivingEntity>comparingDouble(target->middle(target).distanceToSqr(gate.at)).thenComparing(LivingEntity::getUUID));
        List<MirrorOutput> outputs=new ArrayList<>();
        for(LivingEntity target:candidates){
            for(double offset:new double[]{0,-1.4,1.4,-2.2,2.2}){
                Vec3 origin=gate.at.add(side.scale(offset)).add(gate.heading.scale(1.2)).add(0,.4,0);
                if(outputs.stream().noneMatch(other->other.origin().distanceToSqr(origin)<.75*.75)&&clearLine(p,end,origin)&&mirrorPath(p,origin,target)){outputs.add(new MirrorOutput(target,origin));break;}
            }
            if(outputs.size()==3)break;
        }
        return outputs;
    }
    private static net.minecraft.world.entity.projectile.Projectile mirrorCopy(ServerPlayer p,net.minecraft.world.entity.projectile.Projectile original){
        // Use original native serializer and fresh constructor; no spell recast or invented effect.
        // Only exact audited classes are accepted. Keep fresh UUID, reset positional state.
        net.minecraft.world.entity.projectile.Projectile copy;
        if(original.getClass()==io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile.class)
            copy=new io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile(p.serverLevel(),p);
        else if(net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks")&&IronBow.supported(original))copy=IronBow.copy(p);
        else return null;
        var tag=original.saveWithoutId(new net.minecraft.nbt.CompoundTag());tag.remove("UUID");
        copy.load(tag);copy.setOwner(p);
        return copy.getUUID().equals(original.getUUID())?null:copy;
    }
    private static void aimMirrorOutput(net.minecraft.world.entity.projectile.Projectile shot,MirrorOutput output,double speed){
        shot.getPersistentData().putUUID("hearthwright_mirror_target",output.target().getUUID());
        shot.getPersistentData().putDouble("hearthwright_mirror_speed",speed);
        Vec3 direction=middle(output.target()).subtract(output.origin()).normalize();
        shot.setPos(output.origin());shot.setDeltaMovement(direction.scale(speed));shot.hurtMarked=true;
        if(shot instanceof io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile flying)flying.setHomingTarget(null);
        else if(net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks"))IronBow.stopNativeHoming(shot);
    }
    private static void checkBowCross(net.minecraft.world.entity.projectile.Projectile shot,Vec3 end){
        if(!(shot.getOwner() instanceof ServerPlayer p)||shot.level()!=p.serverLevel()||!serverThread(p)||shot.isRemoved())return;
        BowGate gate=BOW_GATES.get(p);if(gate==null||gate.stopped||gate.level!=p.serverLevel()||now(p)-gate.opened>=BOW_GATE_TICKS
            ||!available(p,Page.DARK_ARC_SEEK)||gate.crossed.size()>=BOW_GATE_MAX||gate.crossed.contains(shot.getUUID())||gate.outputs.containsKey(shot.getUUID()))return;
        Vec3 start=shot.getPosition(0);
        if(start.distanceToSqr(end)>16*16||!supportedBowProjectile(shot))return;
        if(!overheadCross(start.x,start.y,start.z,end.x,end.y,end.z,gate.at.x,gate.at.y,gate.at.z)
            ||!loaded(gate.level,gate.at)||!loaded(gate.level,end)||!gate.level.mayInteract(p,BlockPos.containing(gate.at)))return;
        double speed=shot.getDeltaMovement().length();
        if(!Double.isFinite(speed)||speed<.05||speed>16)return;
        List<MirrorOutput> outputs=mirrorTargets(p,gate,end);if(outputs.isEmpty())return;
        if(shot instanceof net.minecraft.world.entity.projectile.Arrow){outputs=outputs.subList(0,1);shot.setNoGravity(true);}
        gate.crossed.add(shot.getUUID());
        List<net.minecraft.world.entity.projectile.Projectile> copies=new ArrayList<>();
        for(int i=1;i<outputs.size();i++){
            try{var copy=mirrorCopy(p,shot);if(copy!=null)copies.add(copy);}catch(RuntimeException ignored){break;}
        }
        aimMirrorOutput(shot,outputs.get(0),speed);gate.outputs.put(shot.getUUID(),outputs.get(0).target().getUUID());
        for(int i=0;i<copies.size();i++){
            var copy=copies.get(i);var output=outputs.get(i+1);aimMirrorOutput(copy,output,speed);
            gate.outputs.put(copy.getUUID(),output.target().getUUID());
            if(gate.level.addFreshEntity(copy))gate.copies++;else gate.outputs.remove(copy.getUUID());
        }
        CrossReverieCue.send(p,Page.DARK_ARC_SEEK,gate.nonce^shot.getUUID().hashCode(),CrossReverieCue.IMPACT,gate.at,14,(float)BOW_GATE_RADIUS);
        for(MirrorOutput o:outputs)CrossReverieCue.send(p,Page.DARK_ARC_SEEK,(gate.nonce^shot.getUUID().hashCode())+(o.target().getId()+1)*31,CrossReverieCue.IMPACT,middle(o.target()),ARC_CUE,ARC_MARK);
    }
    /** Native Iron slerp feeds an unclamped dot to acos; an exactly aligned output can
     * become NaN before its own raycast. Steer the existing projectile before its engine
     * tick instead. No damage or effect is simulated here. */
    @SubscribeEvent public static void gateProjectileSteer(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot)||shot.level().isClientSide
            ||!shot.getPersistentData().hasUUID("hearthwright_mirror_target")||shot.isRemoved())return;
        if(!(shot.getOwner() instanceof ServerPlayer p)||!serverThread(p)){shot.discard();return;}
        BowGate gate=BOW_GATES.get(p);
        UUID id=gate==null?null:gate.outputs.get(shot.getUUID());
        if(id==null||gate.level!=p.serverLevel()||!available(p,Page.DARK_ARC_SEEK)
            ||!id.equals(shot.getPersistentData().getUUID("hearthwright_mirror_target"))
            ||!(gate.level.getEntity(id) instanceof LivingEntity target)||!enemy(p,target)
            ||!gate.level.mayInteract(p,target.blockPosition())||!loaded(gate.level,shot.position())||!loaded(gate.level,middle(target))
            ||shot.distanceToSqr(p)>64*64){shot.discard();return;}
        Vec3 delta=middle(target).subtract(shot.position());
        double speed=shot.getPersistentData().getDouble("hearthwright_mirror_speed");
        if(!Double.isFinite(speed)||speed<.05||speed>16||!Double.isFinite(delta.lengthSqr())){shot.discard();return;}
        Vec3 direction=delta.lengthSqr()>1e-8?delta.normalize():shot.getDeltaMovement().normalize();
        if(direction.lengthSqr()<1e-8)direction=gate.heading;
        // Preserve actual native flight and wall collisions; do not jump through a block.
        // Recheck the nearby swept path, including targets that move after mirror emission.
        Vec3 to=shot.position().add(direction.scale(Math.min(speed,Math.max(.05,delta.length()))));
        if(!loaded(gate.level,to)||!gate.level.mayInteract(p,BlockPos.containing(to))){shot.discard();return;}
        if(shot instanceof io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile){
            for(LivingEntity other:gate.level.getEntitiesOfClass(LivingEntity.class,new AABB(shot.position(),to).inflate(.9),e->e!=target&&e!=p&&e.isAlive())){
                if(other.getBoundingBox().inflate(.6).clip(shot.position(),to).isPresent()){shot.discard();return;}
            }
        }
        shot.setDeltaMovement(direction.scale(speed));shot.hurtMarked=true;
    }
    @SubscribeEvent public static void gateProjectileTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event){
        if(!event.getEntity().level().isClientSide)feedPortal(event.getEntity());
        if(event.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot)checkBowCross(shot,shot.position());
    }
    // The target may move or a neutral may step into the emitted path. Never let a
    // mirror output deliver its copied magic to arbitrary/now-protected living entities.
    @SubscribeEvent public static void gateOutputImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event){
        var shot=event.getProjectile();
        if(shot.level().isClientSide||!shot.getPersistentData().hasUUID("hearthwright_mirror_target"))return;
        if(!(shot.getOwner() instanceof ServerPlayer p)||!serverThread(p)){event.setCanceled(true);shot.discard();return;}
        BowGate gate=BOW_GATES.get(p);
        UUID intended=gate==null?null:gate.outputs.get(shot.getUUID());
        if(intended==null){event.setCanceled(true);shot.discard();return;}
        if(event.getRayTraceResult() instanceof EntityHitResult hit){
            // Two native copies emitted together are not each other's hostile target.
            if(hit.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile sibling&&gate.outputs.containsKey(sibling.getUUID())){event.setCanceled(true);return;}
            LivingEntity target=victim(p,hit.getEntity(),Page.DARK_ARC_SEEK);
            if(target==null||!intended.equals(target.getUUID())||!gate.level.mayInteract(p,target.blockPosition())){
                event.setCanceled(true);shot.discard();
            }
        }
    }
    @SubscribeEvent public static void gateAcceptedHit(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        if(event.getNewDamage()<=0||!(event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot)
            ||!(shot.getOwner() instanceof ServerPlayer owner)||!serverThread(owner))return;
        BowGate gate=BOW_GATES.get(owner);LivingEntity victim=event.getEntity();
        if(gate==null||gate.level!=owner.serverLevel()||now(owner)-gate.opened>180||!available(owner,Page.DARK_ARC_SEEK)
            ||!enemy(owner,victim)||!gate.level.mayInteract(owner,victim.blockPosition())||!victim.getUUID().equals(gate.outputs.get(shot.getUUID()))
            ||!gate.consumed.add(shot.getUUID()))return;
        gate.accepted++;
        if(victim.isAlive())gate.bonuses.add(new BowBonus(victim.getUUID(),now(owner)+12,gate.nonce^shot.getUUID().hashCode(),3));
    }
    static Vec3 bowGateCenter(ServerPlayer p){BowGate gate=BOW_GATES.get(p);return gate==null?null:gate.at;}
    static int[] bowCounts(ServerPlayer p){BowGate gate=BOW_GATES.get(p);return gate==null?new int[]{0,0,0,0}:new int[]{gate.crossed.size(),gate.accepted,gate.applied,gate.copies};}
    private static void cancelBow(ServerPlayer p){
        BowGate gate=BOW_GATES.remove(p);if(gate!=null)settleGate(gate);if(gate!=null&&!gate.stopped)CrossReverieCue.send(p,Page.DARK_ARC_SEEK,gate.nonce,CrossReverieCue.STOP,gate.at,0,0);
    }
    private static void tickBow(ServerPlayer p){
        BowGate gate=BOW_GATES.get(p);if(gate==null)return;long age=now(p)-gate.opened;
        if(gate.level!=p.serverLevel()||!available(p,Page.DARK_ARC_SEEK)||!loaded(gate.level,gate.at)||gate.at.distanceToSqr(p.position())>48*48){cancelBow(p);return;}
        Charge feeding=CHARGES.get(p);
        if(age==gate.arcAt&&feeding!=null&&feedGate(p,feeding.page())==gate&&age<BOW_GATE_TICKS-ARC_FLIGHT-1)gate.arcAt++;
        if(age==gate.arcAt&&gate.crossed.isEmpty()){
            LivingEntity t=gate.target!=null&&gate.level.getEntity(gate.target) instanceof LivingEntity l&&enemy(p,l)?l:null;
            if(t==null){
                Vec3 eye=p.getEyePosition();double best=Double.MAX_VALUE;
                for(LivingEntity e:gate.level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(28),e->enemy(p,e))){
                    Vec3 d=middle(e).subtract(eye);double len=d.length();
                    if(len<.5||len>28||d.multiply(1,0,1).normalize().dot(gate.heading)<.6||len>=best||!clearLine(p,eye,middle(e)))continue;
                    best=len;t=e;
                }
            }
            if(t!=null&&gate.level.mayInteract(p,t.blockPosition())&&loaded(gate.level,middle(t))){
                gate.arc=t.getUUID();
                CrossReverieCue.send(p,Page.DARK_ARC_SEEK,gate.nonce^0x5A17,CrossReverieCue.IMPACT,middle(t),ARC_CUE,ARC_MARK);
            }
        }
        if(age==gate.arcAt+ARC_FLIGHT&&gate.arc!=null){
            if(gate.level.getEntity(gate.arc) instanceof LivingEntity victim&&enemy(p,victim)&&victim.distanceToSqr(p)<=40*40&&loaded(gate.level,middle(victim))&&gate.level.mayInteract(p,victim.blockPosition())){
                Active hit=new Active(p,Page.DARK_ARC_SEEK,of(Page.DARK_ARC_SEEK),new Aim(middle(victim),victim.position(),victim.getUUID()),gate.damage,gate.nonce^0x5A17);
                if(applyAccepted(p,hit,victim,gate.damage,true)&&victim.isAlive()){
                    Vec3 pull=p.position().subtract(victim.position()).multiply(1,0,1);
                    if(pull.lengthSqr()>4){pull=pull.normalize();victim.setDeltaMovement(pull.x*.9,.3,pull.z*.9);victim.hurtMarked=true;}
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,2));
                }
            }
            gate.arc=null;
        }
        if(age>=BOW_GATE_TICKS&&!gate.stopped){gate.stopped=true;settleGate(gate);CrossReverieCue.send(p,Page.DARK_ARC_SEEK,gate.nonce,CrossReverieCue.STOP,gate.at,0,0);}
        List<BowBonus> next=new ArrayList<>();
        for(Iterator<BowBonus> it=gate.bonuses.iterator();it.hasNext();){
            BowBonus bonus=it.next();if(now(p)<bonus.due())continue;it.remove();
            if(!(gate.level.getEntity(bonus.target()) instanceof LivingEntity victim)||!enemy(p,victim)||!gate.level.mayInteract(p,victim.blockPosition())
                ||!loaded(gate.level,middle(victim))||victim.distanceToSqr(p)>64*64)continue;
            Active hit=new Active(p,Page.DARK_ARC_SEEK,of(Page.DARK_ARC_SEEK),new Aim(middle(victim),victim.position(),victim.getUUID()),gate.damage,bonus.nonce());
            if(applyAccepted(p,hit,victim,gate.damage/3,true)){gate.applied++;CrossReverieCue.send(p,Page.DARK_ARC_SEEK,bonus.nonce(),CrossReverieCue.IMPACT,middle(victim),16,0);}
            if(bonus.remaining()>1&&victim.isAlive())next.add(new BowBonus(bonus.target(),now(p)+12,bonus.nonce()+1,bonus.remaining()-1));
        }
        gate.bonuses.addAll(next);
        if(age>180&&gate.bonuses.isEmpty())cancelBow(p);
    }
    private static void cancel(ServerPlayer p){
        BULLETS.remove(p);
        Charge c=CHARGES.remove(p);
        if(c!=null)CrossReverieCue.send(p,c.page(),c.nonce(),CrossReverieCue.STOP,p.position(),0,0);
        Active a=ACTIVE.get(p);if(a!=null)cancelActive(p,a);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        BulletBurst burst=BULLETS.get(p);if(burst!=null&&!validBurst(p,burst))BULLETS.remove(p);
        Charge c=CHARGES.get(p);if(c!=null&&!held(p,c.page()))cancel(p);
        Active a=ACTIVE.get(p);
        if(a!=null){
            if(!available(p,a.page)||p.serverLevel()!=a.level||!loaded(a.level,(a.stage==Stage.PROJECTILE||a.stage==Stage.RISE)?a.pos:a.at)
                ||++a.life>(abyssChain(a.page)?MULTIPLEX_END:a.page==Page.APOCALYPSE_ABYSS?APOCALYPSE_DURATION+10:a.page==Page.ABYSSAL_THRONE?THRONE_DURATION+10:100)){cancelActive(p,a);}
            else{
                a.elapsed++;
                switch(a.stage){
                    case RISE -> {
                        // Stone materializes from below eye height; no real blocks are spawned.
                        if(a.elapsed>=a.profile.delayTicks())a.begin(Stage.PROJECTILE);
                    }
                    case PROJECTILE -> projectile(p,a);
                    case FIELD -> field(p,a);
                    case DESCENT -> descent(p,a);
                    case WAVE -> wave(p,a);
                }
            }
        }
        tickMines(p);tickBow(p);tickWound(p);tickVoid(p);tickPortal(p);CrossReverieFlight.tick(p);
        CrossReverieTerrain.tick(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){cancel(p);cancelMines(p);cancelBow(p);ABYSS_WOUNDS.remove(p);VOID_MARKS.remove(p);PORTALS.remove(p);CrossReverieTerrain.clear(p);}
    }
    @SubscribeEvent public static void death(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer p){cancel(p);cancelMines(p);cancelBow(p);ABYSS_WOUNDS.remove(p);VOID_MARKS.remove(p);PORTALS.remove(p);CrossReverieTerrain.clear(p);}
    }
}
