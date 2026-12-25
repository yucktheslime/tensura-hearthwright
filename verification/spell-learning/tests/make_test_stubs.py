"""Minimal test doubles. NOT a Minecraft game runtime; compile actual learning classes against controlled doubles."""
from pathlib import Path
import sys
root=Path(sys.argv[1]);root.mkdir(parents=True,exist_ok=True)
def cls(name,body):
    path=root/Path(*name.split('.')).with_suffix('.java')
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text('package '+name.rsplit('.',1)[0]+';\n'+body)
cls("net.minecraft.nbt.CompoundTag",'''
import java.util.*;
public class CompoundTag{
 private final Map<String,Object> m=new HashMap<>();
 public CompoundTag getCompound(String k){return m.get(k) instanceof CompoundTag c?c:new CompoundTag();}
 public void put(String k,CompoundTag v){m.put(k,v);}
 public int getInt(String k){return m.get(k) instanceof Number n?n.intValue():0;}
 public long getLong(String k){return m.get(k) instanceof Number n?n.longValue():0;}
 public boolean getBoolean(String k){return Boolean.TRUE.equals(m.get(k));}
 public String getString(String k){return m.get(k) instanceof String s?s:"";}
 public void putInt(String k,int v){m.put(k,v);} public void putLong(String k,long v){m.put(k,v);}
 public void putBoolean(String k,boolean v){m.put(k,v);}
 public void putString(String k,String v){m.put(k,v);}
 public boolean hasUUID(String k){return m.get(k) instanceof UUID;}
 public UUID getUUID(String k){return (UUID)m.get(k);}
 public void putUUID(String k,UUID v){m.put(k,v);}
 public Set<String> getAllKeys(){return m.keySet();}
 public boolean contains(String k){return m.containsKey(k);}
 public void remove(String k){m.remove(k);}
}
''')
cls("net.minecraft.world.InteractionHand",'''public enum InteractionHand {MAIN_HAND,OFF_HAND}''')
cls("net.minecraft.world.phys.AABB","public class AABB{public AABB inflate(double r){return this;}}")
cls("net.minecraft.world.level.Level",'''
import java.util.*;import java.util.function.Predicate;import net.minecraft.world.entity.*;import net.minecraft.world.phys.AABB;
public class Level{
 public boolean isClientSide=false; public long time; public List<Entity> entities=new ArrayList<>();
 public boolean isClientSide(){return isClientSide;} public long getGameTime(){return time;}
 public <T extends Entity> List<T> getEntitiesOfClass(Class<T> cls,AABB b,Predicate<T> p){
 return entities.stream().filter(cls::isInstance).map(cls::cast).filter(p).toList();}
}
''')
cls("net.minecraft.server.level.ServerLevel",'''
import java.util.UUID;import net.minecraft.world.entity.Entity;import net.minecraft.world.level.Level;
public class ServerLevel extends Level{public Entity getEntity(UUID u){return entities.stream().filter(e->e.getUUID().equals(u)).findFirst().orElse(null);}}
''')
cls("net.minecraft.world.entity.Entity",'''
import java.util.UUID;import net.minecraft.world.level.Level;import net.minecraft.world.phys.AABB;
public class Entity{
 protected final Level level; public final UUID uuid=UUID.randomUUID(); public boolean alive=true;
 public double x; public int tickCount,id;
 public Entity(Level l){level=l;l.entities.add(this);}
 public Level level(){return level;}public UUID getUUID(){return uuid;}
 public boolean isAlive(){return alive;} public int getId(){return id;}
 public AABB getBoundingBox(){return new AABB();}public double distanceToSqr(Entity e){return Math.pow(x-e.x,2);}
}
''')
cls("net.minecraft.world.entity.LivingEntity",'''
import net.minecraft.nbt.CompoundTag;import net.minecraft.world.level.Level;
import io.github.manasmods.tensura.storage.ep.IExistence;
public class LivingEntity extends Entity{
 public final CompoundTag tags=new CompoundTag();
 public boolean baby,mca,gate=true,los=true,dragon,allied;
 public final IExistence nativeState=new IExistence();
 public LivingEntity(Level l){super(l);}
 public CompoundTag getPersistentData(){return tags;}
 public boolean isBaby(){return baby;} public boolean hasLineOfSight(LivingEntity o){return los;}
 public boolean isAlliedTo(LivingEntity o){return allied&&o.allied;}
}
''')
cls("net.minecraft.world.entity.ai.goal.Goal",'''public class Goal{public boolean canUse(){return false;}public boolean canContinueToUse(){return false;}public void start(){}}''')
cls("net.minecraft.world.entity.ai.goal.GoalSelector",'''
import java.util.*;public class GoalSelector{
 public record Wrapped(Goal getGoal){}private final Set<Wrapped> g=new HashSet<>();
 public Set<Wrapped> getAvailableGoals(){return g;}public void addGoal(int p,Goal goal){g.add(new Wrapped(goal));}
}
''')
cls("net.minecraft.world.entity.Mob",'''
import java.util.Random;import net.minecraft.world.level.Level;import net.minecraft.world.entity.ai.goal.GoalSelector;
public class Mob extends LivingEntity{
 public final GoalSelector goalSelector=new GoalSelector();public LivingEntity target;
 public Mob(Level l){super(l);}public LivingEntity getTarget(){return target;}
 public Random getRandom(){return new Random(0);}
 public Look getLookControl(){return new Look();}
 public Sense getSensing(){return new Sense();}
 public class Look{public void setLookAt(LivingEntity e,float a,float b){}}
 public class Sense{public boolean hasLineOfSight(LivingEntity e){return los;}}
}
''')
cls("net.minecraft.world.entity.player.Player",'''
import net.minecraft.world.entity.LivingEntity;import net.minecraft.world.level.Level;import net.minecraft.world.item.ItemStack;import net.minecraft.world.InteractionHand;
public class Player extends LivingEntity{
 public boolean creative,spectator,sneaking;public ItemStack main=new ItemStack(new Object(),0),off=new ItemStack(new Object(),0);
 public Player(Level l){super(l);}public boolean isCreative(){return creative;}
 public boolean isSpectator(){return spectator;}public boolean isShiftKeyDown(){return sneaking;}
 public boolean hasInfiniteMaterials(){return creative;}public ItemStack getItemInHand(InteractionHand h){return h==InteractionHand.MAIN_HAND?main:off;}
}
''')
cls("net.minecraft.server.level.ServerPlayer","import net.minecraft.world.entity.player.Player;public class ServerPlayer extends Player{public ServerPlayer(ServerLevel l){super(l);}}")
cls("net.minecraft.world.item.ItemStack",'''
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
public class ItemStack{
 public final Object item;public int count;public ISpellContainer container;
 public ItemStack(Object i,int n){item=i;count=n;}public Object getItem(){return item;}
 public boolean isEmpty(){return count<=0;}public void shrink(int n){count=Math.max(0,count-n);}
}
''')
cls("net.minecraft.world.entity.item.ItemEntity",'''
import net.minecraft.world.entity.*;import net.minecraft.world.item.ItemStack;import net.minecraft.world.level.Level;
public class ItemEntity extends Entity{
 public Entity owner;public boolean delay;public ItemStack stack;
 public ItemEntity(Level l,ItemStack s){super(l);stack=s;}
 public boolean hasPickUpDelay(){return delay;}public Entity getOwner(){return owner;}
 public ItemStack getItem(){return stack;}public void setItem(ItemStack s){stack=s;}public void discard(){alive=false;}
}
''')
cls("net.minecraft.world.damagesource.DamageSource",'''import net.minecraft.world.entity.Entity;public class DamageSource{private final Entity e;public DamageSource(Entity e){this.e=e;}public Entity getEntity(){return e;}}''')
cls("net.neoforged.bus.api.Event","public class Event{}")
cls("net.neoforged.bus.api.EventPriority","public enum EventPriority{HIGHEST,LOWEST}")
cls("net.neoforged.bus.api.ICancellableEvent","public interface ICancellableEvent{void setCanceled(boolean v);boolean isCanceled();}")
cls("net.neoforged.bus.api.SubscribeEvent","public @interface SubscribeEvent{}")
cls("net.neoforged.neoforge.common.NeoForge",'''
import java.util.*;import java.util.function.Consumer;import net.neoforged.bus.api.*;
public class NeoForge{
 public static final Bus EVENT_BUS=new Bus();
 public static class Bus{
  private final Map<Class<?>,Consumer<Event>> listeners=new HashMap<>();
  public void register(Class<?> c){}
  public void addListener(EventPriority priority,boolean canceled,Class<Event> c,Consumer<Event> l){listeners.put(c,l);}
  public void post(Event e){if(e instanceof ICancellableEvent x&&x.isCanceled())return;var l=listeners.get(e.getClass());if(l!=null)l.accept(e);}
 }
}
''')
cls("net.neoforged.neoforge.common.ModConfigSpec",'''
public class ModConfigSpec{
 public static class BooleanValue{public boolean value; public BooleanValue(boolean v){value=v;}public Boolean get(){return value;}}
 public static class Builder{public Builder comment(String s){return this;}public BooleanValue define(String n,boolean v){return new BooleanValue(v);}public ModConfigSpec build(){return new ModConfigSpec();}}
}
''')
cls("net.neoforged.neoforge.event.entity.EntityJoinLevelEvent",'''
import net.minecraft.world.entity.Entity;import net.minecraft.world.level.Level;
public class EntityJoinLevelEvent{private final Entity e;public EntityJoinLevelEvent(Entity e){this.e=e;}public Level getLevel(){return e.level();}public Entity getEntity(){return e;}}
''')
cls("net.neoforged.neoforge.event.tick.EntityTickEvent",'''import net.minecraft.world.entity.Entity;public class EntityTickEvent{public record Post(Entity getEntity){}}''')
cls("net.neoforged.neoforge.event.entity.living.LivingEvent",'''import net.neoforged.bus.api.Event;import net.minecraft.world.entity.LivingEntity;public class LivingEvent extends Event{private final LivingEntity e;public LivingEvent(LivingEntity e){this.e=e;}public LivingEntity getEntity(){return e;}}''')
cls("io.github.manasmods.tensura.storage.ep.IExistence",'''
import java.util.UUID;
public class IExistence{public String name="";public UUID owner;public String getName(){return name;}public UUID getPermanentOwner(){return owner;}}
''')
cls("io.github.manasmods.tensura.storage.TensuraStorages","import net.minecraft.world.entity.LivingEntity;import io.github.manasmods.tensura.storage.ep.IExistence;public class TensuraStorages{public static IExistence getExistenceFrom(LivingEntity e){return e.nativeState;}}")
cls("io.redspace.ironsspellbooks.api.item.IScroll","public interface IScroll{}")
cls("io.redspace.ironsspellbooks.api.spells.AbstractSpell","public class AbstractSpell{private final String id;public AbstractSpell(String id){this.id=id;}public String getSpellResource(){return id;}}")
cls("io.redspace.ironsspellbooks.api.spells.SpellSlot","public record SpellSlot(AbstractSpell getSpell,int getLevel){}")
cls("io.redspace.ironsspellbooks.api.spells.ISpellContainer",'''
import java.util.List;import net.minecraft.world.item.ItemStack;
public interface ISpellContainer{List<SpellSlot> getActiveSpells();static ISpellContainer get(ItemStack s){return s.container;}}
''')
for name in ("SpellPreCastEvent","SpellOnCastEvent"):
    extra = "implements ICancellableEvent" if name=="SpellPreCastEvent" else ""
    cancel = "private boolean canceled;public void setCanceled(boolean v){canceled=v;}public boolean isCanceled(){return canceled;}" if extra else ""
    cls("io.redspace.ironsspellbooks.api.events."+name, """
import net.neoforged.bus.api.*;import net.minecraft.world.entity.player.Player;
public class %s extends Event %s {
 private final Player p;private final String id,source;private final int level;
 public %s(Player p,String id,int level,String source){this.p=p;this.id=id;this.level=level;this.source=source;}
 public Player getEntity(){return p;}public String getSpellId(){return id;}public String getCastSource(){return source;}public int getSpellLevel(){return level;}
 %s
}
""" %(name,extra,name,cancel))
cls("io.redspace.ironsspellbooks.api.events.SpellDamageEvent",'''
import net.neoforged.neoforge.event.entity.living.LivingEvent;import net.neoforged.bus.api.ICancellableEvent;import net.minecraft.world.entity.LivingEntity;import net.minecraft.world.damagesource.DamageSource;
public class SpellDamageEvent extends LivingEvent implements ICancellableEvent {
 private final DamageSource source;private boolean cancel;
 public SpellDamageEvent(LivingEntity e,DamageSource s){super(e);source=s;}
 public DamageSource getSpellDamageSource(){return source;}
 public void setCanceled(boolean v){cancel=v;}public boolean isCanceled(){return cancel;}
}
''')
p="dev.yucktheslime.tensurahearthwright."
cls(p+"TensuraHearthwrightMod","public class TensuraHearthwrightMod{public static final L LOGGER=new L();public static class L{public void warn(String m,Object... o){}public void debug(String m,Object... o){}}}")
cls(p+"compat.ModCompat","public class ModCompat{public static boolean irons=true,tensura=true;public static boolean isIronsSpellbooksLoaded(){return irons;}public static boolean isTensuraLoaded(){return tensura;}}")
cls(p+"compat.IronsSpellsBridge",'''
import net.minecraft.world.entity.LivingEntity;public class IronsSpellsBridge{
 public static int casts;public static boolean isExactEnabled(String id){return id.startsWith("irons_spellbooks:")&&!id.endsWith(":none")&&!id.contains("*")&&!id.contains("disabled");}
 public static boolean isVillagerSpellAllowed(String id){return isExactEnabled(id)&&!id.contains("forbidden");}
 public static boolean isAvailable(){return true;}
 public static boolean tryCastExactSpell(LivingEntity a,LivingEntity b,String id,int level){casts++;return true;}
}
''')
cls(p+"compat.McaBridge",'''
import net.minecraft.world.entity.*;import java.util.UUID;
public class McaBridge{
 public static LivingEntity mcaTarget;public static boolean isMcaVillager(Entity e){return e instanceof LivingEntity l&&l.mca;}
 public static boolean isMcaVillagerAdult(Entity e){return isMcaVillager(e)&&!((LivingEntity)e).isBaby();}
 public static LivingEntity getCurrentAttackTarget(Entity e){if(!isMcaVillager(e))throw new AssertionError("fake MCA target access");return mcaTarget;}
 public static boolean isRelativeOf(Entity e,UUID u){return false;}
}
''')
cls(p+"compat.KingdomCompatBridge","import net.minecraft.world.entity.LivingEntity;public class KingdomCompatBridge{public static boolean areAllied(LivingEntity a,LivingEntity b){return false;}}")
cls(p+"compat.MineColoniesBridge","import net.minecraft.world.entity.LivingEntity;public class MineColoniesBridge{public static boolean isColonyCitizen(LivingEntity a){return false;}}")
cls(p+"modules.pvp.PvpGuardDefenseHandler","import net.minecraft.world.entity.Mob;import net.minecraft.world.entity.player.Player;public class PvpGuardDefenseHandler{public static boolean isActivePvpAggressorForAnyRelativeOrOwner(Mob m,Player p,long t){return false;}}")
cls(p+"modules.social.HumanoidSocialGate","import net.minecraft.world.entity.LivingEntity;public class HumanoidSocialGate{public static boolean canUseHumanoidSocial(LivingEntity e){return e.gate;}}")
cls(p+"modules.dragon.DragonHumanizationService","import java.util.UUID;import net.minecraft.world.entity.LivingEntity;public class DragonHumanizationService{public static boolean supported(LivingEntity e){return e.dragon;}public static UUID owner(LivingEntity e){return e.nativeState.owner;}}")
cls(p+"config.SuperPatchConfig",'''
public class SuperPatchConfig{
 public static final Value<Boolean> IRONS_SPELLS_MCA_BRIDGE_ENABLED=new Value<>(true);
 public static final Value<Integer> IRONS_SPELLS_COOLDOWN_TICKS=new Value<>(60);
 public static final Value<Double> IRONS_SPELLS_CAST_RANGE=new Value<>(12d);
 public static class Value<T>{public T value;public Value(T v){value=v;}public T get(){return value;}}
}
''')
cls(p+"compat.learned.SpellTeachingTalk",'''
import java.util.UUID;import net.minecraft.world.entity.LivingEntity;import net.minecraft.server.level.ServerPlayer;
public class SpellTeachingTalk{static void afterLesson(LivingEntity e,ServerPlayer p,String id,int before,boolean learned){}
 static void refusals(ServerPlayer p,String id){}static void foundScroll(LivingEntity e,UUID u,String id){}}
''')
