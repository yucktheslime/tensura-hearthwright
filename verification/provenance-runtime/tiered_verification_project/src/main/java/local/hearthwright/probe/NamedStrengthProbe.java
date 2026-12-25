package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
import java.lang.reflect.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class NamedStrengthProbe {
 static void log(String s){System.out.println("[NAMING_STRENGTH_PROBE] "+s);}
 static final String NS="dev.yucktheslime.tensurahearthwright.modules.social.";
 static final String TEN="io.github.manasmods.tensura.";
 static final String RACIAL="tensura:goblin";
 static final class NamingPlayer extends net.neoforged.neoforge.common.util.FakePlayer {
    final List<net.minecraft.network.chat.Component> messages=new ArrayList<>();
    NamingPlayer(ServerLevel level){super(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"NameStrengthProbe"));}
    @Override public void sendSystemMessage(net.minecraft.network.chat.Component c){messages.add(c);log("actual player message: "+c.getString());}
    @Override public void displayClientMessage(net.minecraft.network.chat.Component c,boolean actionBar){messages.add(c);log("actual player display: "+c.getString());}
    static boolean hasKey(net.minecraft.network.chat.Component c,String key){
      if(c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t&&t.getKey().equals(key))return true;
      return c.getSiblings().stream().anyMatch(x->hasKey(x,key));
    }
    long count(String key){return messages.stream().filter(x->hasKey(x,key)).count();}
 }
 static NamingPlayer player(GameTestHelper h){var p=new NamingPlayer(h.getLevel());LegendaryExpansionProbe.position(h,p,6,1,6);p.setGameMode(GameType.SURVIVAL);return p;}
 static Mob target(GameTestHelper h,int i){var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager"));var m=(Mob)type.create(h.getLevel());LegendaryExpansionProbe.position(h,m,3+i,1,3);m.finalizeSpawn(h.getLevel(),h.getLevel().getCurrentDifficultyAt(m.blockPosition()),MobSpawnType.COMMAND,null);m.setNoAi(true);h.assertTrue(h.getLevel().addFreshEntity(m),"Actual MCA entity join failed");h.assertTrue(McaBridge.isMcaVillager(m),"MCA villager unavailable");VillagerRaceChange.apply(m,RACIAL);h.assertTrue(VillagerRaceChange.current(m).equals(RACIAL),"Original racial MCA assignment failed");m.setHealth(Math.max(.5f,m.getMaxHealth()*.15f));return m;}
 static Object state(LivingEntity e)throws ReflectiveOperationException{return Class.forName(TEN+"storage.TensuraStorages").getMethod("getExistenceFrom",LivingEntity.class).invoke(null,e);}
 static Object read(LivingEntity e,String method)throws ReflectiveOperationException{return Class.forName(TEN+"storage.ep.IExistence").getMethod(method).invoke(state(e));}
 @SuppressWarnings("unchecked") static void max(LivingEntity e,double n)throws ReflectiveOperationException{var classAttr=Class.forName(TEN+"registry.attribute.TensuraAttributes");var a=(Holder<Attribute>)classAttr.getField("MAX_MAGICULE").get(null);e.getAttribute(a).setBaseValue(n);var regen=(Holder<Attribute>)classAttr.getField("MAGICULE_REGENERATION_MULTIPLIER").get(null);e.getAttribute(regen).setBaseValue(0);}
 static void fund(LivingEntity e,double n)throws ReflectiveOperationException{var api=Class.forName(TEN+"storage.ep.IExistence");Object s=state(e);for(String k:new String[]{"setEP","setMagicule","setAura"})api.getMethod(k,double.class).invoke(s,n);api.getMethod("markDirty").invoke(s);}
 static double cap(LivingEntity e){return TensuraBridge.getMaxMagicules(e).orElse(Double.NaN);}
 @SuppressWarnings("unchecked") static Map<UUID,ServerPlayer> lookup(GameTestHelper h)throws ReflectiveOperationException{Field f=PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);return (Map<UUID,ServerPlayer>)f.get(h.getLevel().getServer().getPlayerList());}
 static void clean(Entity...es){for(Entity e:es)if(e!=null)e.discard();}
 @GameTest(template="floor",timeoutTicks=100,batch="naming_strength_native_gate")
 public static void actualMcaNativeNameEligible(GameTestHelper h){var p=player(h);var m=target(h,0);try{max(p,100000);fund(p,100000);max(m,1000);fund(m,1000);var can=Class.forName(TEN+"network.c2s.RequestNamingKeyPacket").getMethod("canName",net.minecraft.world.entity.player.Player.class,LivingEntity.class);boolean eligible=(Boolean)can.invoke(null,p,m);log("native MCA naming eligibility="+eligible+" actual MCA type="+BuiltInRegistries.ENTITY_TYPE.getKey(m.getType())+" max="+cap(m));h.assertTrue(eligible,"Real MCA goblin rejected native naming before callback; verify can_be_named tag and submission");h.succeed();}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}finally{clean(m,p);}}
 @GameTest(template="floor",timeoutTicks=100,batch="naming_strength_real_ratio")
 @SuppressWarnings({"rawtypes","unchecked"})
 public static void realNativeNamingRatioAndDuplicate(GameTestHelper h){var p=player(h);var weak=target(h,0);var equal=target(h,3);try{
    // Test-only native FakePlayer lookup, without a real connection, login protocol or player admission.
    var map=lookup(h);h.assertTrue(map.putIfAbsent(p.getUUID(),p)==null,"Test player UUID already in server list");
    int weakHearts=McaBridge.getHearts(weak,p),equalHearts=McaBridge.getHearts(equal,p);
    var before=weak.getUUID();var other=equal.getUUID();float weakHp=weak.getMaxHealth();
    var nativeClass=Class.forName(TEN+"network.c2s.RequestNamingMenuPacket");var flavor=Class.forName(nativeClass.getName()+"$NamingType");
    var name=nativeClass.getMethod("name",LivingEntity.class,ServerPlayer.class,flavor,String.class);var can=Class.forName(TEN+"network.c2s.RequestNamingKeyPacket").getMethod("canName",net.minecraft.world.entity.player.Player.class,LivingEntity.class);
    Object low=Enum.valueOf((Class)flavor,"LOW");
    // Real callback duplicates are injected ONLY as an extra delivery to the subscribed bridge, in the actual native event.
    // Native naming still performs its own accepted resource debit and writes its own existence bond.
    var events=Class.forName(TEN+"event.TensuraEntityEvents");var event=events.getField("NAMING_EVENT").get(null);var shape=Class.forName(events.getName()+"$NamingEvent");
    var duplicate=Class.forName(NS+"TensuraSocialCallbackBridge").getDeclaredMethod("onNaming",Object[].class);duplicate.setAccessible(true);
    Object pass=Class.forName("dev.architectury.event.EventResult").getMethod("pass").invoke(null);boolean[] ran={false};Object observer=Proxy.newProxyInstance(shape.getClassLoader(),new Class<?>[]{shape},(proxy,method,args)->{if(method.getDeclaringClass()==Object.class)return switch(method.getName()){case "equals"->proxy==args[0];case "hashCode"->System.identityHashCode(proxy);default->"Duplicate naming test observer";};if(args!=null&&args[0]==equal){ran[0]=true;duplicate.invoke(null,(Object)args);}return pass;});
    Class.forName("dev.architectury.event.Event").getMethod("register",Object.class).invoke(event,observer);
    max(weak,100000);fund(weak,100000);max(equal,100000);fund(equal,100000);max(p,199900);fund(p,199900);
    h.assertTrue(cap(p)<cap(weak)*2&&cap(p)>cap(weak),"Native weak fixture ratio mismatch "+cap(p)+"/"+cap(weak));
    weak.setHealth(.5f);log("actual weak submission HP="+weak.getHealth()+"/"+weak.getMaxHealth()+" cap="+cap(p)+"/"+cap(weak));h.assertTrue((Boolean)can.invoke(null,p,weak),"Native weak naming not eligible");name.invoke(null,weak,p,low,"UnderDouble");
    h.assertTrue("UnderDouble".equals(read(weak,"getName"))&&p.getUUID().equals(read(weak,"getPermanentOwner")),"Native weak naming didn't commit");
    max(p,200000);fund(p,200000);h.assertTrue(cap(p)>=cap(equal)*2,"Native equal fixture ratio mismatch "+cap(p)+"/"+cap(equal));
    equal.setHealth(.5f);log("actual strong submission HP="+equal.getHealth()+"/"+equal.getMaxHealth()+" cap="+cap(p)+"/"+cap(equal));h.assertTrue((Boolean)can.invoke(null,p,equal),"Native strong naming not eligible");name.invoke(null,equal,p,low,"AtLeastDouble");
    h.assertTrue(ran[0]&&"AtLeastDouble".equals(read(equal,"getName"))&&p.getUUID().equals(read(equal,"getPermanentOwner")),"Native strong naming didn't commit or duplicate event didn't fire");
    h.runAfterDelay(4,()->{try{h.assertTrue(weak.getUUID().equals(before)&&equal.getUUID().equals(other),"Naming replaced MCA entity");h.assertTrue(VillagerRaceChange.current(weak).equals(RACIAL),"Under 2x native naming falsely evolved");h.assertTrue(VillagerRaceChange.current(equal).equals("tensura:hobgoblin"),"At least 2x native naming didn't evolve");h.assertTrue(McaBridge.getHearts(weak,p)==weakHearts+30&&McaBridge.getHearts(equal,p)==equalHearts+30,"Native bond hearts not exactly once (+30 even duplicate)");h.assertTrue(p.count("naming.tensura_hearthwright.evolved")==1&&p.count("naming.tensura_hearthwright.too_weak")==1,"Native duplicate callback repeated or lost outcome announcement");log("native accepted naming: weak stays "+VillagerRaceChange.current(weak)+"; strong becomes "+VillagerRaceChange.current(equal)+"; exact one-time heart delta 30/30, one evolved and one too-weak announcement");h.succeed();}finally{map.remove(p.getUUID(),p);clean(weak,equal,p);}});
 }catch(Exception ex){try{lookup(h).remove(p.getUUID(),p);}catch(Exception ignored){}clean(weak,equal,p);throw new IllegalStateException(ex);}}
 @GameTest(template="floor",timeoutTicks=100,batch="naming_strength_nan")
 public static void actualMcaNanNoEvolution(GameTestHelper h){var p=player(h);var m=target(h,0);try{max(m,100000);max(p,200000);var named=Class.forName(NS+"NamedEvolution").getDeclaredMethod("named",ServerLevel.class,LivingEntity.class,ServerPlayer.class,double.class,double.class);named.setAccessible(true);var strength=Class.forName(NS+"NamedEvolution").getDeclaredMethod("strongEnough",double.class,double.class,double.class);strength.setAccessible(true);h.assertTrue(!(Boolean)strength.invoke(null,Double.NaN,cap(m),2d)&&!(Boolean)strength.invoke(null,cap(p),Double.NaN,2d),"Missing native power not rejected");var before=m.getMaxHealth();int hearts=McaBridge.getHearts(m,p);named.invoke(null,h.getLevel(),m,p,Double.NaN,cap(m));h.assertTrue(VillagerRaceChange.current(m).equals(RACIAL)&&m.getMaxHealth()==before,"Unknown strength evolved/boosted actual MCA mob");h.assertTrue(McaBridge.getHearts(m,p)==hearts+30,"Unknown capacity shouldn't erase confirmed bond");log("NaN explicitly injected at post-commit boundary; real MCA entity remains goblin, no boost, one bond gain; does not simulate native naming success");h.succeed();}catch(Exception ex){throw new IllegalStateException(ex);}finally{clean(m,p);}}
}
