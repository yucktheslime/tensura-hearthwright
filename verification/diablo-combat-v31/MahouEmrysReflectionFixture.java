package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.Holder;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Native Mahou Tsukai 1.36.32 spell proof; disposable server only.
 * No production hook is called directly by this fixture and no payer is fabricated in a source map. */
final class MahouEmrysReflectionFixture {
    private static final String MAHOU="stepsword.mahoutsukai.";
    private MahouEmrysReflectionFixture(){}

    @SuppressWarnings("unchecked")
    static String verify(ServerPlayer p){
        if(!net.neoforged.fml.ModList.get().isLoaded("mahoutsukai"))return "FAIL Mahou fixture requires installed Mahou";
        var oldMain=p.getMainHandItem().copy();var oldOff=p.getOffhandItem().copy();
        float original=p.getHealth();Mob intermediary=null;
        Holder<MobEffect> cooldown=null;MobEffectInstance prior=null;
        try{
            cooldown=(Holder<MobEffect>)Class.forName(MAHOU+"potion.ModEffects").getField("ZAP_COOLDOWN").get(null);
            var existing=p.getEffect(cooldown);prior=existing==null?null:new MobEffectInstance(existing);
            if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.getAbilities().invulnerable||!CrossReverieReflection.equipped(p))
                return "FAIL Mahou authorized susceptible ring holder";
            intermediary=EntityType.ZOMBIE.create(p.serverLevel());
            if(intermediary==null)return "FAIL Mahou intermediary spawn";
            intermediary.moveTo(p.getX()+2,p.getY(),p.getZ(),0,0);
            intermediary.setNoAi(true);intermediary.setNoGravity(true);intermediary.setSilent(true);
            if(!p.serverLevel().addFreshEntity(intermediary))return "FAIL Mahou intermediary not added";
            var data=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(p);
            int dodge=data==null?-1:data.getDodgeInvulnerability();
            if(data!=null){data.setDodgeInvulnerability(0);data.markDirty();}
            try{
                String focus=focusedControl(p,intermediary,original);
                if(!focus.startsWith("PASS "))return focus;
                System.out.println("DIABLO_REFLECTION "+focus);
                String unknown=unknownZapControl(p,intermediary,cooldown,original);
                if(!unknown.startsWith("PASS "))return unknown;
                System.out.println("DIABLO_REFLECTION "+unknown);
                // Official NeoForge test framework's mock connection pattern. Actual ServerPlayer,
                // normal native player login/mana data and native StaffEmrys.zap payer argument.
                try(MockPayer mock=MockPayer.create(p)){
                    String chain=chainControl(p,mock.player,intermediary,cooldown,original);
                    if(!chain.startsWith("PASS "))return chain;
                    System.out.println("DIABLO_REFLECTION "+chain);
                    String drain=drainLifeControl(p,mock.player,intermediary,original);
                    if(!drain.startsWith("PASS "))return drain;
                    System.out.println("DIABLO_REFLECTION "+drain);
                    String tensura=verifyTensuraPureStatuses(p,mock.player,intermediary);
                    if(!tensura.startsWith("PASS "))return tensura;
                    System.out.println("DIABLO_REFLECTION "+tensura);
                }
                return "PASS Mahou native Emrys focus returned native source/defense, unknown Zap absorbed, paid chain damage+cooldown returned; Drain Life boundary reflection; Tensura pure status reflection";
            }finally{
                if(data!=null&&dodge>0){data.setDodgeInvulnerability(dodge);data.markDirty();}
            }
        }catch(ReflectiveOperationException|RuntimeException ex){
            return "FAIL native Mahou Emrys fixture "+ex+" cause="+ex.getCause();
        }finally{
            if(intermediary!=null)intermediary.discard();
            if(p.isAlive())p.setHealth(original);
            if(cooldown!=null){p.removeEffect(cooldown);if(prior!=null)p.addEffect(prior);}
            p.setItemSlot(EquipmentSlot.MAINHAND,oldMain);p.setItemSlot(EquipmentSlot.OFFHAND,oldOff);
        }
    }

    private static void ring(ServerPlayer p,boolean equipped){
        p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        p.setItemSlot(EquipmentSlot.OFFHAND,equipped?new ItemStack(ModItems.DEMON_LORDS_RING.get()):ItemStack.EMPTY);
        if(CrossReverieReflection.equipped(p)!=equipped)throw new IllegalStateException("actual Mahou test ring state "+equipped);
    }
    private static void clean(ServerPlayer p,LivingEntity other,float hp){
        p.setHealth(hp);other.setHealth(other.getMaxHealth());p.invulnerableTime=0;other.invulnerableTime=0;
    }

    private static String focusedControl(ServerPlayer p,Mob caster,float hp)throws ReflectiveOperationException{
        Object deferred=Class.forName(MAHOU+"item.ModItems").getField("emrysStaff").get(null);
        Item staff=(Item)deferred.getClass().getMethod("get").invoke(deferred);
        caster.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(staff));caster.startUsingItem(InteractionHand.MAIN_HAND);
        if(!caster.getUseItem().is(staff))return "FAIL native Mahou focus caster is not channeling Emrys";
        Class<?> handler=Class.forName(MAHOU+"handlers.ServerHandler");
        Field clock=handler.getField("tickCounter");long beforeTick=clock.getLong(null);
        int[] returned={0};
        Consumer<LivingIncomingDamageEvent> observer=e->{
            if(e.getEntity()==caster&&e.getSource().getEntity()==p&&e.getSource().is(DamageTypes.LIGHTNING_BOLT)
                &&e.getAmount()>0)returned[0]++;
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,LivingIncomingDamageEvent.class,observer);
        try{
            clock.setLong(null,beforeTick-beforeTick%20);
            ring(p,false);clean(p,caster,hp);float enemy=caster.getHealth();
            impactNew(p,caster,false);
            if(p.getHealth()>=hp||caster.getHealth()!=enemy||returned[0]!=0)
                return "FAIL native Mahou ringless focus susceptible holder";
            ring(p,true);clean(p,caster,hp);enemy=caster.getHealth();
            impactNew(p,caster,false);
            // Emrys itself grants native lightning immunity to its holder. The return must
            // reach the actual native caster's hurt event and respect that native defense.
            if(p.getHealth()!=hp||returned[0]!=1||caster.getHealth()!=enemy)
                return "FAIL native Mahou focus actual returned lightning/source or caster native immunity";
            return "PASS Mahou focus real native direct caster hurt event; staff lightning immunity preserved";
        }finally{
            NeoForge.EVENT_BUS.unregister(observer);clock.setLong(null,beforeTick);
            caster.stopUsingItem();caster.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
    }

    private static String unknownZapControl(ServerPlayer p,Mob intermediary,Holder<MobEffect> cooldown,float hp)throws ReflectiveOperationException{
        // Deliberately construct a native true-Zap WITHOUT its real StaffEmrys paying-caster spawn.
        // Native ringless behavior still hits, but a ring must absorb it rather than blame intermediary.
        for(boolean enabled:new boolean[]{false,true}){
            ring(p,enabled);clean(p,intermediary,hp);
            p.removeEffect(cooldown);intermediary.removeEffect(cooldown);float enemy=intermediary.getHealth();
            impactNew(p,intermediary,true);
            if(!enabled&&(p.getHealth()>=hp||!p.hasEffect(cooldown)||intermediary.getHealth()!=enemy))
                return "FAIL Mahou unknown Zap ringless native damage/cooldown";
            if(enabled&&(p.getHealth()!=hp||p.hasEffect(cooldown)||intermediary.getHealth()!=enemy||intermediary.hasEffect(cooldown)))
                return "FAIL Mahou unknown source leaked wearer effect or harmed intermediary";
        }
        return "PASS Mahou untracked true native Zap absorbed without phantom return or cooldown";
    }

    private static String chainControl(ServerPlayer p,ServerPlayer payer,Mob intermediary,Holder<MobEffect> cooldown,float hp)throws ReflectiveOperationException{
        if(payer==p||payer.level()!=p.level()||payer.isCreative()||payer.isSpectator()||payer.getAbilities().invulnerable)
            return "FAIL Mahou real susceptible paying-caster fixture";
        Class<?> utils=Class.forName(MAHOU+"util.Utils");
        Class<?> mahouType=Class.forName(MAHOU+"dataattachments.mahou.IMahou");
        Object data=utils.getMethod("getPlayerMahou",Player.class).invoke(null,payer);
        if(data==null)return "FAIL payer Mahou native attachment";
        Class<?> staff=Class.forName(MAHOU+"item.emrys.StaffEmrys");
        Class<?> lightning=Class.forName(MAHOU+"entity.LightningEntity");
        var zap=staff.getMethod("zap",LivingEntity.class,boolean.class,Player.class);
        var targetId=lightning.getMethod("getTargetId");
        var casterId=lightning.getField("caster");
        var isZap=lightning.getMethod("getZap");
        // New login can have native Tensura dodge initialization; remove it on this
        // disposable mock only, exactly as for the existing primary fixture player.
        var payerData=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(payer);
        int priorDodge=payerData==null?-1:payerData.getDodgeInvulnerability();
        if(payerData!=null){payerData.setDodgeInvulnerability(0);payerData.markDirty();}
        float nativeAmount=((Number)Class.forName("stepsword.mahoutsukai.config.MTConfig").getField("EMRYS_DAMAGE_ZAP").get(null)).floatValue();
        int[] returnedHigh={0},returnedLow={0};
        Consumer<LivingIncomingDamageEvent> incomingHigh=e->{
            if(e.getEntity()==payer&&e.getSource().getEntity()==p&&e.getSource().is(DamageTypes.MAGIC)){
                returnedHigh[0]++;
                System.out.println("DIABLO_REFLECTION Mahou payer HIGHEST amount="+e.getAmount()+" canceled="+e.isCanceled());
            }
        };
        Consumer<LivingIncomingDamageEvent> incomingLow=e->{
            if(e.getEntity()==payer&&e.getSource().getEntity()==p&&e.getSource().is(DamageTypes.MAGIC)){
                returnedLow[0]++;
                System.out.println("DIABLO_REFLECTION Mahou payer LOWEST amount="+e.getAmount()+" canceled="+e.isCanceled());
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,LivingIncomingDamageEvent.class,incomingHigh);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,incomingLow);
        try{
        // Same native damage holder, exact native configured amount and exact attribution
        // as explicitMagicDamage, with NO ring. Prove payer really can receive that hit.
        ring(p,false);clean(p,intermediary,hp);
        payer.setHealth(payer.getMaxHealth());payer.invulnerableTime=0;
        float baseline=payer.getHealth();
        var source=payer.damageSources().magic();
        boolean accepted=payer.hurt(new DamageSource(source.typeHolder(),p,p),nativeAmount);
        float baselineAfter=payer.getHealth();
        System.out.println("DIABLO_REFLECTION Mahou payer baseline accepted="+accepted+" amount="+nativeAmount
            +" hp="+baseline+"->"+baselineAfter+" high="+returnedHigh[0]+" low="+returnedLow[0]
            +" priorDodge="+priorDodge+" invul="+payer.isInvulnerable()+" abilityInvul="+payer.getAbilities().invulnerable
            +" absorption="+payer.getAbsorptionAmount()+" magicResist="+payer.getAttributeValue(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAGIC_RESISTANCE));
        boolean susceptible=baselineAfter<baseline&&returnedHigh[0]==1;
        if(!susceptible){
            payer.setHealth(payer.getMaxHealth());payer.invulnerableTime=0;
            if(payerData!=null){payerData.setDodgeInvulnerability(0);payerData.markDirty();}
            boolean nativeAccepted=payer.hurt(source,nativeAmount);
            System.out.println("DIABLO_REFLECTION Mahou payer native sourceless baseline accepted="+nativeAccepted+" hp="+payer.getHealth()+" / "+payer.getMaxHealth());
            return "FAIL Mahou paid payer is not susceptible to same attributed native magic: inspect baseline or native PvP/defense";
        }
        for(boolean enabled:new boolean[]{false,true}){
            returnedHigh[0]=0;returnedLow[0]=0;
            ring(p,enabled);clean(p,intermediary,hp);
            payer.setHealth(payer.getMaxHealth());payer.invulnerableTime=0;
            if(payerData!=null){payerData.setDodgeInvulnerability(0);payerData.markDirty();}
            p.removeEffect(cooldown);payer.removeEffect(cooldown);intermediary.removeEffect(cooldown);
            mahouType.getMethod("setMaxMana",int.class).invoke(data,10000);
            mahouType.getMethod("setStoredMana",int.class).invoke(data,10000);
            int manaBefore=((Number)mahouType.getMethod("getStoredMana").invoke(data)).intValue();
            var bounds=new AABB(intermediary.blockPosition()).inflate(8);
            List<Entity> before=p.serverLevel().getEntities((Entity)null,bounds,lightning::isInstance);
            List<Entity> generated=new ArrayList<>();
            try{
                // Actual native chain call chooses nearby targets, drains actual Mahou mana
                // from payer and constructs true LightningEntity with intermediary as visual caster.
                zap.invoke(null,intermediary,false,payer);
                int manaAfter=((Number)mahouType.getMethod("getStoredMana").invoke(data)).intValue();
                if(manaAfter>=manaBefore)return "FAIL Mahou chain did not debit actual payer mana";
                for(Entity e:p.serverLevel().getEntities((Entity)null,bounds,lightning::isInstance))if(!before.contains(e))generated.add(e);
                List<Entity> toHolder=new ArrayList<>();
                for(Entity e:generated)if(((Number)targetId.invoke(e)).intValue()==p.getId())toHolder.add(e);
                if(toHolder.size()!=1)return "FAIL Mahou native paid chain wearer target count "+toHolder.size();
                Entity actual=toHolder.get(0);
                if(!Boolean.TRUE.equals(isZap.invoke(actual))||casterId.get(actual)!=intermediary)
                    return "FAIL Mahou true Zap native intermediary provenance";
                float enemy=payer.getHealth(),middle=intermediary.getHealth();
                payer.invulnerableTime=0;p.invulnerableTime=0;
                actual.tickCount=9;actual.tick();
                int manaEnd=((Number)mahouType.getMethod("getStoredMana").invoke(data)).intValue();
                var reflectedCooldown=payer.getEffect(cooldown);
                System.out.println("DIABLO_REFLECTION Mahou paid trueZap ring="+enabled+" wearer="+hp+"->"+p.getHealth()
                    +" payer="+enemy+"->"+payer.getHealth()+" middle="+middle+"->"+intermediary.getHealth()
                    +" mana="+manaBefore+"->"+manaAfter+"->"+manaEnd
                    +" wearerCooldown="+p.hasEffect(cooldown)+" payerCooldown="+(reflectedCooldown==null?0:reflectedCooldown.getDuration())
                    +" returnedHigh="+returnedHigh[0]+" returnedLow="+returnedLow[0]);
                if(manaEnd!=manaAfter||intermediary.getHealth()!=middle||intermediary.hasEffect(cooldown))
                    return "FAIL Mahou paid chain double debit or intermediary affected";
                if(!enabled&&(p.getHealth()>=hp||!p.hasEffect(cooldown)||payer.getHealth()!=enemy||reflectedCooldown!=null||returnedHigh[0]!=0))
                    return "FAIL Mahou paid native chain ringless susceptibility";
                if(enabled&&(p.getHealth()!=hp||p.hasEffect(cooldown)||payer.getHealth()>=enemy||returnedHigh[0]!=1
                    ||reflectedCooldown==null||reflectedCooldown.getDuration()!=60))
                    return "FAIL Mahou paid chain missing actual caster damage/exact cooldown return";
            }finally{
                for(Entity e:p.serverLevel().getEntities((Entity)null,bounds,lightning::isInstance))
                    if(!before.contains(e))e.discard();
            }
        }
        return "PASS Mahou actual paid native chain returns damage+60t cooldown to original payer, not intermediary, no second mana debit";
        }finally{
            NeoForge.EVENT_BUS.unregister(incomingHigh);NeoForge.EVENT_BUS.unregister(incomingLow);
            if(payerData!=null){payerData.setDodgeInvulnerability(Math.max(0,priorDodge));payerData.markDirty();}
        }
    }

    @SuppressWarnings("unchecked")
    private static String drainLifeControl(ServerPlayer p,ServerPlayer payer,Mob intermediary,float hp)throws ReflectiveOperationException{
        Class<?> type=Class.forName(MAHOU+"tile.boundary.DrainLifeBoundaryMahoujinTileEntity");
        var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mahoutsukai","mahoujin_drain_life_barrier"));
        if(block==net.minecraft.world.level.block.Blocks.AIR)return "FAIL native Drain Life block registry";
        var pos=p.blockPosition().above(8);
        if(!p.serverLevel().isEmptyBlock(pos))return "FAIL native Drain Life fixture air position";
        p.serverLevel().setBlockAndUpdate(pos,block.defaultBlockState());
        var tile=p.serverLevel().getBlockEntity(pos);
        if(!type.isInstance(tile)){p.serverLevel().removeBlock(pos,false);return "FAIL native Drain Life tile";}
        var casterSet=type.getMethod("setCasterUUID",UUID.class);
        var casterGet=type.getMethod("getCaster");
        var barrier=type.getMethod("doBarrier",List.class);
        var data=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(payer);
        int priorDodge=data==null?-1:data.getDodgeInvulnerability();
        // Native Utils.schedule enqueues TickTask; run only this spell's new callback.
        Field pending=net.minecraft.util.thread.BlockableEventLoop.class.getDeclaredField("pendingRunnables");
        pending.setAccessible(true);
        var queue=(java.util.Queue<Runnable>)pending.get(p.serverLevel().getServer());
        boolean oldInvul=payer.isInvulnerable();
        int[] returned={0};
        Consumer<LivingIncomingDamageEvent> observer=e->{
            if(e.getEntity()==payer&&e.getSource().getEntity()==p&&e.getSource().is(DamageTypes.MAGIC)&&e.getAmount()>0)returned[0]++;
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,LivingIncomingDamageEvent.class,observer);
        try{
            casterSet.invoke(tile,payer.getUUID());
            if(casterGet.invoke(tile)!=payer)return "FAIL native Drain Life actual tile payer";
            for(int mode=0;mode<4;mode++){
                boolean ward=mode!=0,protectedCaster=mode==2,unknown=mode==3;
                ring(p,ward);clean(p,intermediary,hp);payer.setHealth(payer.getMaxHealth()-4);payer.invulnerableTime=0;
                payer.setInvulnerable(protectedCaster);
                if(data!=null){data.setDodgeInvulnerability(0);data.markDirty();}
                if(unknown){casterSet.invoke(tile,UUID.randomUUID());if(casterGet.invoke(tile)!=null)return "FAIL Drain Life absent caster control";}
                returned[0]=0;float payerHp=payer.getHealth(),other=intermediary.getHealth();
                var before=new ArrayList<Runnable>(queue);
                barrier.invoke(tile,List.of(p));
                var tasks=new ArrayList<Runnable>(queue);tasks.removeAll(before);
                float wearerDirect=p.getHealth();
                for(Runnable task:tasks){if(!queue.remove(task))return "FAIL Drain Life callback not in native queue";task.run();}
                System.out.println("DIABLO_REFLECTION Mahou Drain Life mode="+mode+" wearer="+hp+"->"+wearerDirect+"->"+p.getHealth()
                    +" payer="+payerHp+"->"+payer.getHealth()+" queued="+tasks.size()+" returned="+returned[0]);
                if(intermediary.getHealth()!=other)return "FAIL Drain Life harmed innocent intermediary";
                if(!ward&&(wearerDirect>=hp||tasks.size()!=1||payer.getHealth()<=payerHp||returned[0]!=0))return "FAIL native Drain Life ringless damage/reward queued control";
                if(ward&&(p.getHealth()!=hp||!tasks.isEmpty()))return "FAIL Drain Life ward allowed damage or generic reward/punishment callback";
                if(mode==1&&(payer.getHealth()>=payerHp||returned[0]!=1))return "FAIL Drain Life not actually returned to payer";
                if(mode>=2&&payer.getHealth()!=payerHp)return "FAIL Drain Life ignored native caster protection or invented source";
                if(unknown&&returned[0]!=0)return "FAIL Drain Life returned to absent caster";
            }
            ring(p,true);clean(p,intermediary,hp);
            if(!p.hurt(p.damageSources().mobAttack(intermediary),4)||p.getHealth()>=hp)return "FAIL Drain Life altered physical vulnerability";
            return "PASS Mahou actual Drain Life boundary returns native magic to payer, blocks delayed generic punishment/reward, preserves protected/unknown caster and physical controls";
        }finally{
            NeoForge.EVENT_BUS.unregister(observer);payer.setInvulnerable(oldInvul);
            if(data!=null){data.setDodgeInvulnerability(Math.max(0,priorDodge));data.markDirty();}
            p.serverLevel().removeBlock(pos,false);
        }
    }

    private static String verifyTensuraPureStatuses(ServerPlayer p,ServerPlayer payer,Mob bystander){
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(payer);
        var existence=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(payer);
        var capacity=payer.getAttribute(io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_MAGICULE);
        if(storage==null||existence==null||capacity==null)return "FAIL Tensura native pure status caster resources";
        double oldBase=capacity.getBaseValue(),oldPool=existence.getMagicule();
        var darkness=net.minecraft.world.effect.MobEffects.DARKNESS;
        var sleep=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.SLEEP);
        var confusion=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.CONFUSION);
        var spells=List.of(io.github.manasmods.tensura.registry.magic.SpiritualMagics.DARKNESS.get(),
            io.github.manasmods.tensura.registry.magic.AspectualMagics.HYPNOS.get(),
            io.github.manasmods.tensura.registry.magic.AspectualMagics.CONFUSION.get());
        var effects=List.of(darkness,sleep,confusion);
        var current=p.position();var bpos=bystander.position();
        // Native Hypnos costs at least 50k; only the disposable caster gets a native attribute
        // capacity and real magicule pool sufficient for the two actual releases.
        double needed=Math.max(1_000_000,io.github.manasmods.tensura.util.EnergyHelper.getMaxEP(p)*.80+100_000);
        capacity.setBaseValue(Math.max(oldBase,needed));
        double pool=io.github.manasmods.tensura.util.EnergyHelper.getMaxMagicule(payer);
        if(pool<needed*.5)return "FAIL Tensura native pure status capacity not available";
        try{
            payer.connection.teleport(p.getX()+4,p.getY(),p.getZ(),90,0);
            payer.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition());
            bystander.moveTo(p.getX(),p.getY(),p.getZ()+2,0,0);
            for(int i=0;i<spells.size();i++){
                var spell=spells.get(i);var effect=effects.get(i);
                var instance=spell.createDefaultInstance();
                if(!storage.learnSkill(instance,null))return "FAIL Tensura native skill learn "+instance.getSkillId();
                int[] nativeToWearer={0},nativeReturned={0};
                Consumer<net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable> observer=e->{
                    if(e.getEffectInstance()==null||!e.getEffectInstance().getEffect().equals(effect))return;
                    if(e.getEntity()==p&&e.getEffectSource()==payer)nativeToWearer[0]++;
                    if(e.getEntity()==payer&&e.getEffectSource()==p)nativeReturned[0]++;
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.class,observer);
                int duration=-1,amplifier=-1;
                double charged=-1;
                try{
                    for(int mode=0;mode<3;mode++){
                        boolean ward=mode!=0,protectedCaster=mode==2;
                        ring(p,ward);p.removeEffect(effect);payer.removeEffect(effect);bystander.removeEffect(effect);
                        payer.gameMode.changeGameModeForPlayer(protectedCaster?GameType.CREATIVE:GameType.SURVIVAL);
                        payer.setInvulnerable(false);instance.setMastery(0);instance.setCoolDown(0,0);
                        existence.setMagicule(pool);existence.markDirty();
                        nativeToWearer[0]=0;nativeReturned[0]=0;
                        double before=existence.getMagicule();
                        spell.onRelease(instance,payer,20000,0,0);
                        double debit=before-existence.getMagicule();
                        var wearerEffect=p.getEffect(effect);var returned=payer.getEffect(effect);
                        System.out.println("DIABLO_REFLECTION Tensura pure spell="+instance.getSkillId()+" mode="+mode+" wearer="+wearerEffect+" caster="+returned+" directEvents="+nativeToWearer[0]+" returnedEvents="+nativeReturned[0]+" debit="+debit);
                        if(!ward){
                            if(wearerEffect==null||returned!=null||nativeToWearer[0]!=1||nativeReturned[0]!=0||debit<=0)return "FAIL Tensura pure native ringless susceptible control "+instance.getSkillId();
                            duration=wearerEffect.getDuration();amplifier=wearerEffect.getAmplifier();charged=debit;
                        }else if(mode==1){
                            if(wearerEffect!=null||returned==null||returned.getDuration()!=duration||returned.getAmplifier()!=amplifier||nativeToWearer[0]!=0||nativeReturned[0]!=1||Math.abs(charged-debit)>.001)return "FAIL Tensura pure actual return/duration/amplifier/single cost "+instance.getSkillId();
                        }else if(wearerEffect!=null||returned!=null||nativeReturned[0]!=0)return "FAIL Tensura pure protected native caster or wearer leak "+instance.getSkillId();
                        if((i==0||i==2)&&!bystander.hasEffect(effect))return "FAIL Tensura native area spell lost bystander effect";
                    }
                }finally{NeoForge.EVENT_BUS.unregister(observer);p.removeEffect(effect);payer.removeEffect(effect);bystander.removeEffect(effect);storage.forgetSkill(instance.getSkillId(),null);}
            }
            String mud=verifyNativeMudHands(p,payer,bystander,pool);
            if(!mud.startsWith("PASS "))return mud;
            System.out.println("DIABLO_REFLECTION "+mud);
            String elemental=verifyNativeElementalStatuses(p,payer,bystander,pool);
            if(!elemental.startsWith("PASS "))return elemental;
            System.out.println("DIABLO_REFLECTION "+elemental);
            String mental=verifyNativeMentalCrush(p,payer,bystander,pool);
            if(!mental.startsWith("PASS "))return mental;
            System.out.println("DIABLO_REFLECTION "+mental);
            payer.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            // The earlier Mahou focused caster is already in RECENT for this same synchronous tick.
            // Use a genuinely new native source that has never cast, hit or reflected anything.
            Mob nonMagic=EntityType.ZOMBIE.create(p.serverLevel());
            if(nonMagic==null)return "FAIL unrelated vanilla status source creation";
            nonMagic.moveTo(p.getX()+3,p.getY(),p.getZ()+3,0,0);
            nonMagic.setNoAi(true);nonMagic.setNoGravity(true);nonMagic.setSilent(true);
            if(!p.serverLevel().addFreshEntity(nonMagic))return "FAIL unrelated vanilla status source not added";
            try{
                for(boolean ward:new boolean[]{false,true}){
                    ring(p,ward);p.removeEffect(darkness);nonMagic.removeEffect(darkness);
                    boolean accepted=p.addEffect(new MobEffectInstance(darkness,30,0),nonMagic);
                    var actual=p.getEffect(darkness);
                    System.out.println("DIABLO_REFLECTION Tensura unrelated direct vanilla status ring="+ward+" accepted="+accepted+" wearer="+actual+" source="+nonMagic.getEffect(darkness));
                    if(!accepted||actual==null||actual.getDuration()!=30||actual.getAmplifier()!=0||nonMagic.hasEffect(darkness))
                        return "FAIL Tensura unrelated direct vanilla status changed ring="+ward;
                }
            }finally{p.removeEffect(darkness);nonMagic.discard();}
            return "PASS Tensura exact Darkness/Hypnos/Confusion and Mud Hand native pure-status casts return source/amplifier/duration, native immunity and single debit preserved";
        }finally{
            payer.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);capacity.setBaseValue(oldBase);existence.setMagicule(oldPool);existence.markDirty();
            p.removeEffect(darkness);p.removeEffect(sleep);payer.removeEffect(darkness);payer.removeEffect(sleep);
            bystander.removeEffect(darkness);bystander.removeEffect(sleep);bystander.moveTo(bpos.x,bpos.y,bpos.z,0,0);
        }
    }

    private static String verifyNativeMudHands(ServerPlayer p,ServerPlayer payer,Mob bystander,double pool){
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(payer);
        var existence=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(payer);
        var spell=io.github.manasmods.tensura.registry.magic.AspectualMagics.MUD_HAND.get();
        var instance=spell.createDefaultInstance();
        if(!storage.learnSkill(instance,null))return "FAIL native Mud Hand skill learn";
        var binding=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.MOVEMENT_INTERFERENCE);
        var slow=net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
        var effects=List.of(binding,slow);
        int[] toWearer={0,0},toCaster={0,0};
        Consumer<net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable> observer=e->{
            if(e.getEffectInstance()==null)return;
            int index=effects.indexOf(e.getEffectInstance().getEffect());if(index<0)return;
            if(e.getEntity()==p&&e.getEffectSource()==payer)toWearer[index]++;
            if(e.getEntity()==payer&&e.getEffectSource()==p)toCaster[index]++;
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.class,observer);
        int[] duration={-1,-1},amplifier={-1,-1};double charged=-1;
        try{
            for(int mode=0;mode<3;mode++){
                boolean ward=mode!=0,protectedCaster=mode==2;
                ring(p,ward);for(var effect:effects){p.removeEffect(effect);payer.removeEffect(effect);bystander.removeEffect(effect);}
                java.util.Arrays.fill(toWearer,0);java.util.Arrays.fill(toCaster,0);
                payer.gameMode.changeGameModeForPlayer(protectedCaster?GameType.CREATIVE:GameType.SURVIVAL);
                payer.setInvulnerable(false);instance.setMastery(0);instance.setCoolDown(0,0);
                payer.connection.teleport(p.getX()+4,p.getY(),p.getZ(),90,0);
                payer.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition());
                existence.setMagicule(pool);existence.markDirty();double before=existence.getMagicule();
                spell.onPressed(instance,payer,0,0);
                int castTime=spell.getCastingTime(instance,payer);
                spell.onHeld(instance,payer,castTime,0);
                var nativeField=p.serverLevel().getEntity(instance.getOrCreateTag().getInt("FieldID"));
                if(!(nativeField instanceof io.github.manasmods.tensura.entity.magic.field.MudHands field))return "FAIL Mud Hand actual onHeld field spawn";
                try{
                    if(field.getOwner()!=payer||field.getTarget()!=p||field.getSkill()==null||field.getSkill().getSkill()!=spell)
                        return "FAIL Mud Hand native field/caster/target/skill provenance";
                    // Native zero-damage field's exact applyEffect path, followed by native release.
                    field.applyEffect(p,false);
                    spell.onRelease(instance,payer,castTime+1,0,0);
                    double debit=before-existence.getMagicule();
                    if(!ward){if(debit<=0)return "FAIL Mud Hand native cast did not debit";charged=debit;}
                    if(mode==1&&Math.abs(charged-debit)>.001)return "FAIL Mud Hand double debit";
                    for(int i=0;i<effects.size();i++){
                        var effect=effects.get(i);var wearing=p.getEffect(effect);var returned=payer.getEffect(effect);
                        System.out.println("DIABLO_REFLECTION Tensura Mud Hand mode="+mode+" phase="+i+" wearer="+wearing+" caster="+returned+" directEvents="+toWearer[i]+" returnedEvents="+toCaster[i]+" debit="+debit);
                        if(!ward){
                            if(wearing==null||returned!=null||toWearer[i]!=1||toCaster[i]!=0)return "FAIL Mud Hand native ringless binding/release phase "+i;
                            duration[i]=wearing.getDuration();amplifier[i]=wearing.getAmplifier();
                        }else if(mode==1){
                            if(wearing!=null||returned==null||returned.getDuration()!=duration[i]||returned.getAmplifier()!=amplifier[i]||toWearer[i]!=0||toCaster[i]!=1)
                                return "FAIL Mud Hand native reflected binding/release phase "+i;
                        }else if(wearing!=null||returned!=null||toCaster[i]!=0)return "FAIL Mud Hand protected native caster phase "+i;
                        if(i==0&&mode<2){
                            var applied=ward?returned:wearing;
                            if(!(applied instanceof io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance nativeEffect)
                                ||!java.util.Objects.equals(nativeEffect.tensura$getSource(),(ward?p:payer).getUUID())
                                ||nativeEffect.tensura$getSourceAbility()==null||nativeEffect.tensura$getSourceAbility().getSkill()!=spell)
                                return "FAIL Mud Hand native binding source/ability metadata";
                        }
                        if(bystander.hasEffect(effect))return "FAIL Mud Hand altered untargeted bystander";
                    }
                }finally{field.discard();instance.getOrCreateTag().putInt("FieldID",0);}
            }
            return "PASS Tensura native Mud Hand initial field and release return exact source, ability/duration/amplifier, protected caster and single debit";
        }finally{
            NeoForge.EVENT_BUS.unregister(observer);payer.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            for(var effect:effects){p.removeEffect(effect);payer.removeEffect(effect);bystander.removeEffect(effect);}
            storage.forgetSkill(instance.getSkillId(),null);
        }
    }

    private record ElementalStatusSample(int duration,int amplifier){}

    private static String verifyNativeElementalStatuses(ServerPlayer p,ServerPlayer payer,Mob bystander,double pool){
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(payer);
        var existence=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(payer);
        var spells=List.of(io.github.manasmods.tensura.registry.magic.SpiritualMagics.SOLAR_FLARE.get(),
                           io.github.manasmods.tensura.registry.magic.SpiritualMagics.EARTH_JAIL.get());
        var solarEffects=List.of(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.FLASHED_BLINDNESS),net.minecraft.world.effect.MobEffects.CONFUSION,net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        var movement=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.MOVEMENT_INTERFERENCE);
        var earthEffects=List.of(movement,net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN,
            io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.BURDEN),
            io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.FRAGILITY));
        var allEffects=new java.util.HashSet<Holder<MobEffect>>();allEffects.addAll(solarEffects);allEffects.addAll(earthEffects);
        var resistanceSkill=io.github.manasmods.tensura.registry.skill.ResistanceSkills.EARTH_ATTACK_RESISTANCE.get();
        var nullifySkill=io.github.manasmods.tensura.registry.skill.ResistanceSkills.EARTH_ATTACK_NULLIFICATION.get();
        var resistance=resistanceSkill.createDefaultInstance();var nullify=nullifySkill.createDefaultInstance();
        var resistanceConfig=(io.github.manasmods.tensura.config.ability.skill.ResistanceConfig)io.github.manasmods.manascore.config.ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.ResistanceConfig.class);
        var cfg=((io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig)io.github.manasmods.manascore.config.ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig.class)).EarthJail;
        var pData=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(p);
        var payerData=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(payer);
        int pDodge=pData==null?-1:pData.getDodgeInvulnerability(),payerDodge=payerData==null?-1:payerData.getDodgeInvulnerability();
        var participants=List.<LivingEntity>of(p,payer,bystander);
        double[] bases=new double[3];float[] oldHealth=new float[3];
        // Solar Flare is native 200 damage; only disposable participants receive temporary
        // actual health capacity so the native damage and all aftermath can be observed.
        for(int j=0;j<participants.size();j++){
            LivingEntity e=participants.get(j);var a=e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if(a==null)return "FAIL elemental fixture health capacity";
            bases[j]=a.getBaseValue();oldHealth[j]=e.getHealth();a.setBaseValue(Math.max(bases[j],4096));e.setHealth(e.getMaxHealth());
        }
        boolean learnedResistance=false,learnedNullify=false;
        try{
            for(int i=0;i<spells.size();i++){
                boolean solar=i==0;var spell=spells.get(i);var effects=solar?solarEffects:earthEffects;
                var damageType=solar?io.github.manasmods.tensura.damage.TensuraDamageTypes.LIGHT_ELEMENTAL:io.github.manasmods.tensura.damage.TensuraDamageTypes.EARTH_ELEMENTAL;
                var instance=spell.createDefaultInstance();if(!storage.learnSkill(instance,null))return "FAIL native elemental skill learn "+instance.getSkillId();
                var wearerStatuses=new java.util.HashMap<Holder<MobEffect>,ElementalStatusSample>();
                var casterStatuses=new java.util.HashMap<Holder<MobEffect>,ElementalStatusSample>();
                int[] returnedHits={0},wrongSource={0},duplicateStatuses={0};
                Consumer<LivingIncomingDamageEvent> damageObserver=e->{
                    if(e.getEntity()==payer&&e.getSource().is(damageType)&&e.getSource().getEntity()==p&&e.getAmount()>0)returnedHits[0]++;
                };
                Consumer<net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable> statusObserver=e->{
                    var status=e.getEffectInstance();if(status==null||!effects.contains(status.getEffect()))return;
                    if(e.getEntity()==p){if(e.getEffectSource()!=null)wrongSource[0]++;if(wearerStatuses.put(status.getEffect(),new ElementalStatusSample(status.getDuration(),status.getAmplifier()))!=null)duplicateStatuses[0]++;}
                    if(e.getEntity()==payer){if(e.getEffectSource()!=p)wrongSource[0]++;if(casterStatuses.put(status.getEffect(),new ElementalStatusSample(status.getDuration(),status.getAmplifier()))!=null)duplicateStatuses[0]++;}
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,LivingIncomingDamageEvent.class,damageObserver);
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.class,statusObserver);
                java.util.Map<Holder<MobEffect>,ElementalStatusSample> baseline=null;double debitBaseline=-1;
                try{
                    for(int mode=0;mode<(solar?3:6);mode++){
                        boolean ward=mode!=0,protectedCaster=mode==2;
                        ring(p,ward);payer.gameMode.changeGameModeForPlayer(protectedCaster?GameType.CREATIVE:GameType.SURVIVAL);payer.setInvulnerable(false);
                        if(mode==3){
                            // Native combat may already have created an incompletely learned resistance.
                            // Complete/toggle the ACTUAL stored native instance on the disposable payer.
                            var existing=storage.getSkill(resistance.getSkillId()).orElse(null);
                            if(existing==null){learnedResistance=storage.learnSkill(resistance,null);existing=storage.getSkill(resistance.getSkillId()).orElse(null);}
                            if(existing==null)return "FAIL Earth Jail native resistance stored instance missing";
                            System.out.println("DIABLO_REFLECTION Earth Jail native resistance setup newlyLearned="+learnedResistance+" priorMastery="+existing.getMastery()+" priorToggle="+existing.isToggled());
                            existing.setMastery(Math.max(0,existing.getMastery()));existing.setToggled(true);storage.updateSkill(existing,true);
                            if(!io.github.manasmods.tensura.ability.SkillUtils.isSkillToggled(payer,resistanceSkill))return "FAIL Earth Jail native resistance active stored instance";
                        }
                        if(mode==5){
                            var existing=storage.getSkill(nullify.getSkillId()).orElse(null);
                            if(existing==null){learnedNullify=storage.learnSkill(nullify,null);existing=storage.getSkill(nullify.getSkillId()).orElse(null);}
                            if(existing==null)return "FAIL Earth Jail native nullification stored instance missing";
                            System.out.println("DIABLO_REFLECTION Earth Jail native nullification setup newlyLearned="+learnedNullify+" priorMastery="+existing.getMastery()+" priorToggle="+existing.isToggled());
                            existing.setMastery(Math.max(0,existing.getMastery()));existing.setToggled(true);storage.updateSkill(existing,true);
                            if(!io.github.manasmods.tensura.ability.SkillUtils.isSkillToggled(payer,nullifySkill))return "FAIL Earth Jail native nullification active stored instance";
                        }
                        for(LivingEntity e:participants){for(var effect:allEffects)e.removeEffect(effect);e.setHealth(e.getMaxHealth());e.invulnerableTime=0;}
                        if(!solar&&mode==4){
                            // Native resistance rejects small hits relative to CURRENT HP. The high-HP
                            // mode 3 must reject; mode 4 uses a real vulnerable current HP that naturally
                            // admits the configured native reduced hit. Neither changes resistance/config.
                            double threshold=resistanceConfig.hpDamageBypassResistance,multiplier=resistanceConfig.resistanceDamageMultiplier;
                            double min=cfg.jailDamage*multiplier+2,max=cfg.jailDamage/threshold-1;
                            if(threshold<=0||multiplier<=0||max<=min)return "FAIL native resistance config has no surviving accepted-hit window";
                            float current=(float)Math.min(payer.getMaxHealth(),(min+max)/2);
                            if(current<=min||cfg.jailDamage<=current*threshold)return "FAIL native accepted resistance HP fixture range";
                            payer.setHealth(current);
                            System.out.println("DIABLO_REFLECTION Earth Jail native resistance accepted HP="+current+" threshold="+threshold+" multiplier="+multiplier);
                        }
                        if(pData!=null){pData.setDodgeInvulnerability(0);pData.markDirty();}
                        if(payerData!=null){payerData.setDodgeInvulnerability(0);payerData.markDirty();}
                        payer.connection.teleport(p.getX()+4,p.getY(),p.getZ(),90,0);payer.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition());
                        instance.setMastery(0);instance.setCoolDown(0,0);existence.setMagicule(pool);existence.markDirty();double before=existence.getMagicule();
                        float wearerHp=p.getHealth(),casterHp=payer.getHealth(),otherHp=bystander.getHealth();
                        wearerStatuses.clear();casterStatuses.clear();returnedHits[0]=0;wrongSource[0]=0;duplicateStatuses[0]=0;
                        spell.onRelease(instance,payer,20000,0,0);
                        double debit=before-existence.getMagicule();
                        System.out.println("DIABLO_REFLECTION Tensura elemental spell="+instance.getSkillId()+" mode="+mode+" wearerHP="+wearerHp+"->"+p.getHealth()+" casterHP="+casterHp+"->"+payer.getHealth()+" otherHP="+otherHp+"->"+bystander.getHealth()+" wearerStatuses="+wearerStatuses+" casterStatuses="+casterStatuses+" returnedHits="+returnedHits[0]+" debit="+debit);
                        if(wrongSource[0]!=0||duplicateStatuses[0]!=0)return "FAIL native elemental source attribution or duplicate status "+instance.getSkillId();
                        if(solar&&bystander.getHealth()>=otherHp)return "FAIL Solar Flare altered ordinary native bystander damage";
                        if(!solar&&bystander.getHealth()!=otherHp)return "FAIL Earth Jail altered untargeted bystander";
                        if(!ward){
                            if(p.getHealth()>=wearerHp||payer.getHealth()!=casterHp||wearerStatuses.size()!=3||!casterStatuses.isEmpty()||returnedHits[0]!=0||debit<=0)
                                return "FAIL native elemental ringless damage/aftermath "+instance.getSkillId();
                            baseline=new java.util.HashMap<>(wearerStatuses);debitBaseline=debit;
                        }else{
                            if(p.getHealth()!=wearerHp||!wearerStatuses.isEmpty())return "FAIL native elemental ward wearer leak "+instance.getSkillId();
                            if(mode==1&&(payer.getHealth()>=casterHp||returnedHits[0]!=1||!casterStatuses.equals(baseline)||Math.abs(debitBaseline-debit)>.001))
                                return "FAIL native elemental return accepted/status values/single debit "+instance.getSkillId();
                            if(protectedCaster&&(payer.getHealth()!=casterHp||!casterStatuses.isEmpty()))return "FAIL native elemental caster protection "+instance.getSkillId();
                            if(mode==3&&(payer.getHealth()!=casterHp||!casterStatuses.isEmpty()||Math.abs(debitBaseline-debit)>.001))
                                return "FAIL Earth Jail native resistance rejected-hit gate at high HP";
                            if(mode==4){
                                var expected=new java.util.HashMap<>(baseline);var orig=expected.get(movement);
                                if(orig==null)return "FAIL Earth Jail baseline movement interference missing";
                                expected.put(movement,new ElementalStatusSample(orig.duration(),orig.amplifier()-cfg.jailSpeedResisted));
                                if(payer.getHealth()>=casterHp||returnedHits[0]!=1||!casterStatuses.equals(expected)||Math.abs(debitBaseline-debit)>.001)
                                    return "FAIL Earth Jail did not evaluate actual reflected caster resistance";
                            }
                            if(mode==5&&(payer.getHealth()!=casterHp||!casterStatuses.isEmpty()||Math.abs(debitBaseline-debit)>.001))return "FAIL Earth Jail native caster nullification/accepted gate";
                        }
                    }
                }finally{NeoForge.EVENT_BUS.unregister(damageObserver);NeoForge.EVENT_BUS.unregister(statusObserver);storage.forgetSkill(instance.getSkillId(),null);}
            }
            return "PASS Tensura native Solar Flare source-less aftermath and Earth Jail accepted-hit/reflected native resistance/nullification, source/status/debit preserved";
        }finally{
            if(learnedNullify)storage.forgetSkill(nullify.getSkillId(),null);if(learnedResistance)storage.forgetSkill(resistance.getSkillId(),null);
            payer.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            for(int j=0;j<participants.size();j++){LivingEntity e=participants.get(j);for(var effect:allEffects)e.removeEffect(effect);
                e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(bases[j]);if(e.isAlive())e.setHealth(oldHealth[j]);e.invulnerableTime=0;}
            if(pData!=null){pData.setDodgeInvulnerability(Math.max(0,pDodge));pData.markDirty();}
            if(payerData!=null){payerData.setDodgeInvulnerability(Math.max(0,payerDodge));payerData.markDirty();}
        }
    }

    private static String verifyNativeMentalCrush(ServerPlayer p,ServerPlayer payer,Mob bystander,double pool){
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(payer);
        var casterExist=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(payer);
        var wearerExist=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(p);
        var bystanderExist=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(bystander);
        var spell=io.github.manasmods.tensura.registry.magic.AspectualMagics.MENTAL_CRUSH.get();
        var cfg=io.github.manasmods.tensura.ability.magic.aspectual.mental.MentalCrushMagic.CONFIG;
        var instance=spell.createDefaultInstance();if(!storage.learnSkill(instance,null))return "FAIL native Mental Crush skill learn";
        var fragility=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.FRAGILITY);
        var blindness=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.FLASHED_BLINDNESS);
        var insanity=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.INSANITY);
        var effects=List.of(fragility,blindness,insanity);
        var spiritual=io.github.manasmods.tensura.registry.attribute.TensuraAttributes.MAX_SPIRITUAL_HEALTH;
        var pMax=p.getAttribute(spiritual);var cMax=payer.getAttribute(spiritual);
        if(casterExist==null||wearerExist==null||bystanderExist==null||pMax==null||cMax==null)return "FAIL native Mental Crush spiritual storage";
        double oldPBase=pMax.getBaseValue(),oldCBase=cMax.getBaseValue(),oldP=wearerExist.getSpiritualHealth(),oldC=casterExist.getSpiritualHealth();
        pMax.setBaseValue(Math.max(oldPBase,10000));cMax.setBaseValue(Math.max(oldCBase,20000));
        // Distinct real native maximum SHP values distinguish recipient-native calculations.
        double pSpirit=p.getAttributeValue(spiritual),cSpirit=payer.getAttributeValue(spiritual);
        var resist=io.github.manasmods.tensura.registry.skill.ResistanceSkills.SPIRITUAL_ATTACK_RESISTANCE.get();
        var nullify=io.github.manasmods.tensura.registry.skill.ResistanceSkills.SPIRITUAL_ATTACK_NULLIFICATION.get();
        var resistInstance=resist.createDefaultInstance();var nullInstance=nullify.createDefaultInstance();
        boolean learnedResist=false,learnedNull=false;
        boolean[] observe={true},veto={false};int[] directSpiritual={0},returnedSpiritual={0},wrongSpiritual={0};
        float[] directRaw={0},returnedRaw={0},directNative={0},returnedNative={0};
        // Native Architectury spiritual event; this listener is inert after fixture and only
        // ever vetoes the exact disposable caster return in the dedicated mode.
        io.github.manasmods.tensura.event.TensuraEntityEvents.SPIRITUAL_HURT_EVENT.register((target,attacker,amount,resistance,damage,source)->{
            if(!observe[0]||source.get()==null||!source.get().is(io.github.manasmods.tensura.damage.TensuraDamageTypes.MIND_CRUSH))return dev.architectury.event.EventResult.pass();
            if(target==p){directSpiritual[0]++;directRaw[0]=amount;directNative[0]=damage.get();if(attacker!=payer||source.get().getEntity()!=payer)wrongSpiritual[0]++;}
            if(target==payer){returnedSpiritual[0]++;returnedRaw[0]=amount;returnedNative[0]=damage.get();if(attacker!=p||source.get().getEntity()!=p)wrongSpiritual[0]++;if(veto[0])return dev.architectury.event.EventResult.interruptFalse();}
            return dev.architectury.event.EventResult.pass();
        });
        var wearerStatuses=new java.util.HashMap<Holder<MobEffect>,ElementalStatusSample>();
        var casterStatuses=new java.util.HashMap<Holder<MobEffect>,ElementalStatusSample>();int[] wrongStatus={0};
        Consumer<net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable> statusObserver=e->{
            var status=e.getEffectInstance();if(status==null||!effects.contains(status.getEffect()))return;
            if(e.getEntity()==p){if(e.getEffectSource()!=payer)wrongStatus[0]++;wearerStatuses.put(status.getEffect(),new ElementalStatusSample(status.getDuration(),status.getAmplifier()));}
            if(e.getEntity()==payer){if(e.getEffectSource()!=p)wrongStatus[0]++;casterStatuses.put(status.getEffect(),new ElementalStatusSample(status.getDuration(),status.getAmplifier()));}
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.class,statusObserver);
        try{
            if(pSpirit<=cfg.minSHP||cSpirit<=cfg.minSHP||pSpirit==cSpirit)return "FAIL Mental Crush distinct susceptible native spiritual capacity";
            for(int mode=0;mode<6;mode++){
                boolean ward=mode!=0,creative=mode==2;veto[0]=mode==3;
                ring(p,ward);payer.gameMode.changeGameModeForPlayer(creative?GameType.CREATIVE:GameType.SURVIVAL);payer.setInvulnerable(false);
                if(mode==4){var nativeResist=storage.getSkill(resistInstance.getSkillId()).orElse(null);if(nativeResist==null){learnedResist=storage.learnSkill(resistInstance,null);nativeResist=storage.getSkill(resistInstance.getSkillId()).orElse(null);}
                    if(nativeResist==null)return "FAIL Mental Crush stored resistance";nativeResist.setMastery(Math.max(0,nativeResist.getMastery()));nativeResist.setToggled(true);storage.updateSkill(nativeResist,true);
                    if(!io.github.manasmods.tensura.ability.SkillUtils.isSkillToggled(payer,resist))return "FAIL Mental Crush native resistance active";}
                if(mode==5){var nativeNull=storage.getSkill(nullInstance.getSkillId()).orElse(null);if(nativeNull==null){learnedNull=storage.learnSkill(nullInstance,null);nativeNull=storage.getSkill(nullInstance.getSkillId()).orElse(null);}
                    if(nativeNull==null)return "FAIL Mental Crush stored nullification";nativeNull.setMastery(Math.max(0,nativeNull.getMastery()));nativeNull.setToggled(true);storage.updateSkill(nativeNull,true);
                    if(!io.github.manasmods.tensura.ability.SkillUtils.isSkillToggled(payer,nullify))return "FAIL Mental Crush native nullification active";}
                boolean insanitySeen=false;
                // Use real native optional RNG rolls until the metadata-carrying insanity
                // occurs in both normal/warded paths; no native config or chance changes.
                int attempts=mode<=1?32:1;
                for(int attempt=0;attempt<attempts;attempt++){
                    for(var effect:effects){p.removeEffect(effect);payer.removeEffect(effect);bystander.removeEffect(effect);}
                    wearerExist.setSpiritualHealth(pSpirit);wearerExist.markDirty();casterExist.setSpiritualHealth(cSpirit);casterExist.markDirty();
                    double other=bystanderExist.getSpiritualHealth();float playerHp=p.getHealth(),casterHp=payer.getHealth();
                    payer.connection.teleport(p.getX()+4,p.getY(),p.getZ(),90,0);payer.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition());
                    instance.setMastery(0);instance.setCoolDown(0,0);existenceSeed(casterExist,pool);double before=casterExist.getMagicule();
                    directSpiritual[0]=0;returnedSpiritual[0]=0;wrongSpiritual[0]=0;directRaw[0]=0;returnedRaw[0]=0;directNative[0]=0;returnedNative[0]=0;wrongStatus[0]=0;wearerStatuses.clear();casterStatuses.clear();
                    spell.onRelease(instance,payer,20000,0,0);
                    double debit=before-casterExist.getMagicule(),pLoss=pSpirit-wearerExist.getSpiritualHealth(),cLoss=cSpirit-casterExist.getSpiritualHealth();
                    System.out.println("DIABLO_REFLECTION Tensura Mental Crush mode="+mode+" attempt="+attempt+" wearerSHP="+pSpirit+"->"+wearerExist.getSpiritualHealth()+" casterSHP="+cSpirit+"->"+casterExist.getSpiritualHealth()+" directEvents="+directSpiritual[0]+" returnEvents="+returnedSpiritual[0]+" nativeRaw="+directRaw[0]+"/"+returnedRaw[0]+" nativeAfterEvent="+directNative[0]+"/"+returnedNative[0]+" debit="+debit+" wearerStatus="+wearerStatuses+" casterStatus="+casterStatuses);
                    if(wrongSpiritual[0]!=0||wrongStatus[0]!=0||p.getHealth()!=playerHp||payer.getHealth()!=casterHp||bystanderExist.getSpiritualHealth()!=other)return "FAIL Mental Crush physical health, bystander, or true source changed";
                    if(!creative&&Math.abs(cfg.magiculeCost-debit)>.001)return "FAIL Mental Crush native single debit";
                    if(mode==0){double expected=(float)Math.max(pSpirit*cfg.shpMultiplier,cfg.minSHP);if(Math.abs(directRaw[0]-expected)>.01||pLoss<=0||Math.abs(pLoss-directNative[0])>.01||cLoss!=0||directSpiritual[0]!=1||returnedSpiritual[0]!=0||!casterStatuses.isEmpty())return "FAIL Mental Crush native ringless spiritual damage";}
                    else if(pLoss!=0||directSpiritual[0]!=0||!wearerStatuses.isEmpty())return "FAIL Mental Crush ring wearer spiritual/status leak";
                    if(mode==1||mode==4){double expected=(float)(mode==4?Math.max(cSpirit*cfg.shpMultiplierResist,cfg.minSHPResisted):Math.max(cSpirit*cfg.shpMultiplier,cfg.minSHP));
                        if(Math.abs(returnedRaw[0]-expected)>.01||cLoss<=0||Math.abs(cLoss-returnedNative[0])>.01||returnedSpiritual[0]!=1)return "FAIL Mental Crush reflected native recipient SHP/resistance";}
                    if((mode==2||mode==5)&&(cLoss!=0||returnedSpiritual[0]!=0||!casterStatuses.isEmpty()))return "FAIL Mental Crush native protected/nullified caster";
                    if(mode==3&&(cLoss!=0||returnedSpiritual[0]!=1))return "FAIL Mental Crush native spiritual event veto ignored";
                    if(mode==0||mode==1||mode==3||mode==4){var actual=ward?casterStatuses:wearerStatuses;
                        if(!new ElementalStatusSample(cfg.fragilityDuration,cfg.fragilityLevel-1).equals(actual.get(fragility))||!new ElementalStatusSample(2,1).equals(actual.get(blindness)))return "FAIL Mental Crush native aftereffect values";
                        if(actual.containsKey(insanity)){var applied=(ward?payer:p).getEffect(insanity);
                            if(!(applied instanceof io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance nativeEffect)||!java.util.Objects.equals(nativeEffect.tensura$getSource(),(ward?p:payer).getUUID())||nativeEffect.tensura$getSourceAbility()==null||nativeEffect.tensura$getSourceAbility().getSkill()!=spell||applied.getDuration()!=cfg.insanityDuration||applied.getAmplifier()<0||applied.getAmplifier()>=cfg.insanityLevel)return "FAIL Mental Crush native insanity source/ability metadata";
                            insanitySeen=true;break;}
                    }
                    if(mode>1)break;
                }
                if(mode<=1&&!insanitySeen)return "FAIL Mental Crush native optional insanity roll not observed";
            }
            return "PASS Tensura native Mental Crush actual spiritual pool/source/veto, status metadata, native resistance/nullification and single debit";
        }finally{
            observe[0]=false;veto[0]=false;NeoForge.EVENT_BUS.unregister(statusObserver);
            if(learnedNull)storage.forgetSkill(nullInstance.getSkillId(),null);if(learnedResist)storage.forgetSkill(resistInstance.getSkillId(),null);
            storage.forgetSkill(instance.getSkillId(),null);payer.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            for(var effect:effects){p.removeEffect(effect);payer.removeEffect(effect);bystander.removeEffect(effect);}
            pMax.setBaseValue(oldPBase);cMax.setBaseValue(oldCBase);wearerExist.setSpiritualHealth(oldP);wearerExist.markDirty();casterExist.setSpiritualHealth(oldC);casterExist.markDirty();
        }
    }
    private static void existenceSeed(io.github.manasmods.tensura.storage.ep.IExistence existence,double pool){existence.setMagicule(pool);existence.markDirty();}

    private static void impactNew(ServerPlayer p,LivingEntity caster,boolean zap)throws ReflectiveOperationException{
        Class<?> c=Class.forName(MAHOU+"entity.LightningEntity");
        Entity spell=(Entity)c.getConstructor(Level.class,LivingEntity.class,LivingEntity.class,
            float.class,float.class,float.class,float.class,float.class,boolean.class)
            .newInstance(p.serverLevel(),caster,p,1f,1f,1f,1f,.01f,zap);
        if(!p.serverLevel().addFreshEntity(spell))throw new IllegalStateException("native Mahou lightning not added");
        try{spell.tickCount=9;spell.tick();}finally{spell.discard();}
    }

    /** Derived from official NeoForge 1.21.1 ExtendedGameTestHelper mock-connection pattern.
     * Uses actual ServerPlayer and native login, not FakePlayer, not a fabricated source map entry. */
    private static final class MockPayer implements AutoCloseable{
        final ServerPlayer player;final Connection connection;final EmbeddedChannel channel;
        private MockPayer(ServerPlayer p,Connection c,EmbeddedChannel ch){player=p;connection=c;channel=ch;}
        static MockPayer create(ServerPlayer holder)throws ReflectiveOperationException{
            var server=holder.serverLevel().getServer();
            CommonListenerCookie cookie=CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(),"MahouFixture"),false);
            ServerPlayer player=new ServerPlayer(server,holder.serverLevel(),cookie.gameProfile(),cookie.clientInformation());
            Connection connection=new Connection(PacketFlow.SERVERBOUND){
                @Override public boolean isMemoryConnection(){return true;}
            };
            EmbeddedChannel channel=new EmbeddedChannel(connection);
            boolean success=false;
            try{
                NetworkRegistry.configureMockConnection(connection);
                server.getPlayerList().placeNewPlayer(connection,player,cookie);
                server.getConnection().getConnections().add(connection);
                player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                player.connection.teleport(holder.getX()+8,holder.getY(),holder.getZ(),0,0);
                // Fixture-only newly joined player cooldown, not a production protection change.
                Field spawn=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                spawn.setAccessible(true);spawn.setInt(player,0);
                player.invulnerableTime=0;
                // Native login can initialize Entity.invulnerable independently of
                // spawnInvulnerableTime and survival abilities (observed true in CI).
                player.setInvulnerable(false);
                if(player.isInvulnerable()||player.getAbilities().invulnerable)
                    throw new IllegalStateException("mock payer still invulnerable after disposable login initialization");
                player.connection.chunkSender.sendNextChunks(player);
                player.connection.chunkSender.onChunkBatchReceivedByClient(64f);
                success=true;
                return new MockPayer(player,connection,channel);
            }finally{
                if(!success){
                    if(server.getPlayerList().getPlayer(player.getUUID())==player)server.getPlayerList().remove(player);
                    server.getConnection().getConnections().remove(connection);channel.finishAndReleaseAll();
                }
            }
        }
        @Override public void close(){
            var server=player.serverLevel().getServer();
            try{server.getPlayerList().remove(player);}
            finally{server.getConnection().getConnections().remove(connection);channel.finishAndReleaseAll();}
        }
    }
}

