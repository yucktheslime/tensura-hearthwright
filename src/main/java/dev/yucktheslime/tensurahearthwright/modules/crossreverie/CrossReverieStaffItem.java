package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Vector3f;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.List;

/** Return Magic utility of the existing staff: identity-preserving, server-only, no forced chunk loads. */
@EventBusSubscriber(modid="tensura_hearthwright")
public final class CrossReverieStaffItem extends Item {
    private static final String ANCHOR="hearthwright_return_anchor";
    private static final double COST_FRACTION=.04;
    private static final int REST_TICKS=100;
    private static final String PULSE_READY="hearthwright_staff_pulse_ready";
    private static final double PULSE_COST=.01,PULSE_RANGE=3.5,PULSE_STRENGTH=2.8;
    private static final int PULSE_REST=20;
    public CrossReverieStaffItem(){super(new Item.Properties().stacksTo(1));}
    private static boolean entitled(ServerPlayer p){
        return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!CrossReverieChoice.protectedNow(p)
            &&p.serverLevel().getServer().isSameThread()
            &&CrossReverieAuthority.current(p).filter(s->s.hasRelic(CrossReverieRules.Relic.STAFF_OF_CROSS_REVERIE)).isPresent();
    }
    private static boolean fail(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);return false;}
    private static CompoundTag saved(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(ANCHOR);}
    private static CompoundTag identity(ServerPlayer p){
        CompoundTag t=new CompoundTag();t.putUUID("owner",p.getUUID());t.putString("dim",p.serverLevel().dimension().location().toString());return t;
    }
    private static void store(ItemStack stack,CompoundTag value){CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.put(ANCHOR,value));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(level.isClientSide)return InteractionResultHolder.success(stack);
        if(!(player instanceof ServerPlayer p))return InteractionResultHolder.fail(stack);
        boolean ok=p.isShiftKeyDown()?bindLocation(p,stack,p.position()):recall(p,stack);
        return ok?InteractionResultHolder.success(stack):InteractionResultHolder.fail(stack);
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        if(ctx.getLevel().isClientSide)return InteractionResult.SUCCESS;
        if(!(ctx.getPlayer() instanceof ServerPlayer p))return InteractionResult.FAIL;
        BlockPos block=ctx.getClickedPos().relative(ctx.getClickedFace());
        Vec3 to=new Vec3(block.getX()+.5,block.getY(),block.getZ()+.5);
        boolean ok=p.isShiftKeyDown()?bindLocation(p,ctx.getItemInHand(),to):recall(p,ctx.getItemInHand());
        return ok?InteractionResult.SUCCESS:InteractionResult.FAIL;
    }
    @Override public InteractionResult interactLivingEntity(ItemStack stack,Player player,LivingEntity target,InteractionHand hand){
        if(player.level().isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p))return InteractionResult.FAIL;
        if(p.isShiftKeyDown())return bindEntity(p,stack,target)?InteractionResult.SUCCESS:InteractionResult.FAIL;
        pulse(p,target,hand);
        return InteractionResult.SUCCESS;
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void onEntityAt(PlayerInteractEvent.EntityInteractSpecific e){
        if(e.getItemStack().getItem() instanceof CrossReverieStaffItem item&&e.getTarget() instanceof LivingEntity living){
            e.setCancellationResult(item.interactLivingEntity(e.getItemStack(),e.getEntity(),living,e.getHand()));e.setCanceled(true);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void onEntity(PlayerInteractEvent.EntityInteract e){
        if(e.getItemStack().getItem() instanceof CrossReverieStaffItem item&&e.getTarget() instanceof LivingEntity living){
            e.setCancellationResult(item.interactLivingEntity(e.getItemStack(),e.getEntity(),living,e.getHand()));e.setCanceled(true);
        }
    }
    /** Point-blank staff release: a single deliberate hostile contact, not a spell page. */
    private static boolean opponent(ServerPlayer p,LivingEntity t){
        if(t==p||t.level()!=p.level()||!t.isAlive()||t.isRemoved()||t.isInvulnerable()
            ||p.isAlliedTo(t)||t.isAlliedTo(p))return false;
        if(t instanceof ServerPlayer other){
            int elapsed=p.tickCount-p.getLastHurtByMobTimestamp();
            return !other.isCreative()&&!other.isSpectator()&&!CrossReverieChoice.protectedNow(other)
                &&p.serverLevel().getServer().isPvpAllowed()&&p.canHarmPlayer(other)&&other.canHarmPlayer(p)
                &&p.getLastHurtByMob()==other&&elapsed>=0&&elapsed<=100;
        }
        return WeaponTraitHandler.eligibleEnemy(p,t);
    }
    private boolean pulse(ServerPlayer p,LivingEntity target,InteractionHand hand){
        if(!entitled(p))return fail(p,"Staff release: unlock the Cross Reverie staff first.");
        if(!p.getItemInHand(hand).is(this)||!opponent(p,target))return false;
        var level=p.serverLevel();
        if(target.getBoundingBox().distanceToSqr(p.getEyePosition())>PULSE_RANGE*PULSE_RANGE||!p.hasLineOfSight(target)
            ||level.getChunkSource().getChunkNow(target.getBlockX()>>4,target.getBlockZ()>>4)==null
            ||!level.getWorldBorder().isWithinBounds(target.blockPosition())||!level.mayInteract(p,target.blockPosition()))return false;
        long now=level.getServer().overworld().getGameTime();
        if(p.getPersistentData().getLong(PULSE_READY)>now)return false;
        double pay=TensuraBridge.getMaxMagicules(p).orElse(Double.NaN)*PULSE_COST;
        if(!Double.isFinite(pay)||pay<=0||!TensuraBridge.spendMagicules(p,pay))return fail(p,"Staff release: not enough magicules.");
        p.getPersistentData().putLong(PULSE_READY,now+PULSE_REST);
        Vec3 look=p.getLookAngle();Vec3 side=look.cross(new Vec3(0,1,0));
        if(side.lengthSqr()<1e-6)side=new Vec3(1,0,0);else side=side.normalize();
        boolean right=(p.getMainArm()==HumanoidArm.RIGHT)==(hand==InteractionHand.MAIN_HAND);
        Vec3 crystal=p.getEyePosition().add(look.scale(.65)).add(side.scale(right?.42:-.42)).add(0,-.20,0);
        var red=new DustParticleOptions(new Vector3f(1f,.025f,.025f),1.6f);
        level.sendParticles(red,crystal.x,crystal.y,crystal.z,12,.095,.095,.095,.015);
        level.sendParticles(ParticleTypes.FLASH,crystal.x,crystal.y,crystal.z,1,0,0,0,0);
        level.playSound(null,crystal.x,crystal.y,crystal.z,SoundEvents.EVOKER_CAST_SPELL,SoundSource.PLAYERS,.7f,1.35f);
        if(!CrossReverieReflection.reflectStaffPulse(p,target,PULSE_STRENGTH))knockAway(p,target,PULSE_STRENGTH);
        return true;
    }
    static void knockAway(LivingEntity source,LivingEntity target,double strength){
        double dx=source.getX()-target.getX(),dz=source.getZ()-target.getZ();
        if(dx*dx+dz*dz<1e-6){var look=source.getLookAngle();dx=-look.x;dz=-look.z;if(dx*dx+dz*dz<1e-6)dx=1;}
        target.knockback(strength,dx,dz);target.hurtMarked=true;
    }
    private static boolean bindLocation(ServerPlayer p,ItemStack stack,Vec3 at){
        if(!entitled(p))return fail(p,"Return Magic: unlock the Cross Reverie staff first.");
        if(!safe(p,at))return fail(p,"Return Magic: mark an open, solid, safe place.");
        CompoundTag t=identity(p);t.putString("kind","position");t.putDouble("x",at.x);t.putDouble("y",at.y);t.putDouble("z",at.z);
        store(stack,t);p.displayClientMessage(Component.literal("Return point marked."),true);return true;
    }
    private static boolean bindEntity(ServerPlayer p,ItemStack stack,LivingEntity target){
        if(!entitled(p))return fail(p,"Return Magic: unlock the Cross Reverie staff first.");
        if(target==p||target.level()!=p.level()||!target.isAlive()||target.isRemoved())return fail(p,"Return Magic: invalid entity anchor.");
        if(target instanceof Player other&&(!other.isShiftKeyDown()||other.isSpectator()))return fail(p,"Ask that player to crouch with you to mark them.");
        CompoundTag t=identity(p);t.putString("kind","entity");t.putUUID("entity",target.getUUID());
        store(stack,t);p.displayClientMessage(Component.literal("Return entity marked: ").append(target.getDisplayName()),true);
        if(target instanceof ServerPlayer other)other.displayClientMessage(Component.literal("You agreed to be a Return Magic anchor for ").append(p.getDisplayName()),false);
        return true;
    }
    private boolean recall(ServerPlayer p,ItemStack stack){
        if(!entitled(p))return fail(p,"Return Magic: unlock the Cross Reverie staff first.");
        if(p.isPassenger()||p.isVehicle()||p.isSleeping())return fail(p,"Return Magic: stand freely before returning.");
        if(p.getCooldowns().isOnCooldown(this))return fail(p,"Return Magic is recovering.");
        CompoundTag t=saved(stack);
        if(!t.hasUUID("owner")||!p.getUUID().equals(t.getUUID("owner")))return fail(p,"Return Magic: mark your own anchor with sneak-right-click.");
        ServerLevel level=p.serverLevel();
        if(!level.dimension().location().toString().equals(t.getString("dim")))return fail(p,"Return Magic: anchor is in another dimension.");
        Vec3 to=null;
        if(t.getString("kind").equals("position")){
            Vec3 marked=new Vec3(t.getDouble("x"),t.getDouble("y"),t.getDouble("z"));
            if(safe(p,marked))to=marked;
        }else if(t.getString("kind").equals("entity")&&t.hasUUID("entity")){
            Entity e=level.getEntity(t.getUUID("entity"));
            if(!(e instanceof LivingEntity target)||!target.isAlive()||target.isRemoved()||target instanceof Player pl&&pl.isSpectator())
                return fail(p,"Return Magic: marked entity is absent, dead or unloaded.");
            to=nearEntity(p,target);
        }
        if(to==null)return fail(p,"Return Magic: marked arrival is unsafe or unloaded.");
        EntityTeleportEvent event=new EntityTeleportEvent(p,to.x,to.y,to.z);
        if(NeoForge.EVENT_BUS.post(event).isCanceled())return fail(p,"Return Magic was prevented.");
        to=event.getTarget();if(!safe(p,to))return fail(p,"Return Magic: arrival is no longer safe.");
        double pay=TensuraBridge.getMaxMagicules(p).orElse(Double.NaN)*COST_FRACTION;
        if(!Double.isFinite(pay)||pay<=0||!TensuraBridge.spendMagicules(p,pay))return fail(p,"Return Magic: not enough magicules.");
        Vec3 old=p.position();level.sendParticles(ParticleTypes.PORTAL,old.x,old.y+1,old.z,24,.25,.45,.25,.12);
        p.connection.teleport(to.x,to.y,to.z,p.getYRot(),p.getXRot());p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
        level.sendParticles(ParticleTypes.PORTAL,to.x,to.y+1,to.z,24,.25,.45,.25,.12);
        p.getCooldowns().addCooldown(this,REST_TICKS);p.displayClientMessage(Component.literal("Return Magic!"),true);return true;
    }
    private static Vec3 nearEntity(ServerPlayer p,LivingEntity target){
        double first=Math.max(1.5,(p.getBbWidth()+target.getBbWidth())*.5+.6);
        if(first>12)return null;
        int[] dy={0,1,-1,2,-2};
        for(int ring=0;ring<3;ring++)for(int i=0;i<8;i++)for(int y:dy){
            double a=i*Math.PI/4,rad=first+ring;
            Vec3 at=target.position().add(Math.cos(a)*rad,y,Math.sin(a)*rad);
            if(safe(p,at))return at;
            Vec3 floor=new Vec3(at.x,Math.floor(at.y),at.z);if(safe(p,floor))return floor;
        }
        return null;
    }
    private static boolean hazard(BlockState s){
        return !s.getFluidState().isEmpty()||s.is(Blocks.FIRE)||s.is(Blocks.SOUL_FIRE)||s.is(Blocks.MAGMA_BLOCK)
            ||s.is(Blocks.CAMPFIRE)||s.is(Blocks.SOUL_CAMPFIRE)||s.is(Blocks.CACTUS)||s.is(Blocks.POWDER_SNOW)
            ||s.is(Blocks.SWEET_BERRY_BUSH)||s.is(Blocks.WITHER_ROSE)||s.is(Blocks.POINTED_DRIPSTONE)||s.is(Blocks.COBWEB);
    }
    static boolean safe(ServerPlayer p,Vec3 at){
        if(at==null||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z)||Math.abs(at.x)>30_000_000||Math.abs(at.z)>30_000_000)return false;
        ServerLevel level=p.serverLevel();AABB old=p.getBoundingBox().move(at.subtract(p.position()));
        AABB box=new AABB(old.minX,old.minY,old.minZ,old.maxX,old.minY+Math.max(2,old.getYsize()),old.maxZ).deflate(1e-5);
        BlockPos min=BlockPos.containing(box.minX,box.minY-.08,box.minZ),max=BlockPos.containing(box.maxX,box.maxY,box.maxZ);
        if(max.getX()-min.getX()>8||max.getY()-min.getY()>12||max.getZ()-min.getZ()>8)return false;
        for(int x=min.getX();x<=max.getX();x++)for(int z=min.getZ();z<=max.getZ();z++){
            if(level.getChunkSource().getChunkNow(x>>4,z>>4)==null)return false;
            for(int y=min.getY();y<=max.getY();y++){
                BlockPos pos=new BlockPos(x,y,z);
                if(!level.isInWorldBounds(pos)||!level.getWorldBorder().isWithinBounds(pos)||!level.mayInteract(p,pos)||hazard(level.getBlockState(pos)))return false;
            }
        }
        BlockPos floor=BlockPos.containing(at.x,at.y-.08,at.z);
        if(!level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP))return false;
        return level.noCollision(p,box)&&level.getEntities(p,box,Entity::isAlive).isEmpty();
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("Return Magic: sneak-use to mark a safe place or living entity."));
        lines.add(Component.literal("Right-click air to return (same loaded dimension; 4% magicules)."));
        lines.add(Component.literal("Right-click opponent: point-blank magic knockback (1% magicules; 1s recovery)."));
        lines.add(Component.literal("Player anchors must crouch with you when marked."));
        CompoundTag t=saved(stack);if(t.hasUUID("owner"))lines.add(Component.literal("Anchor marked: "+t.getString("kind")+" / "+t.getString("dim")));
    }
}
