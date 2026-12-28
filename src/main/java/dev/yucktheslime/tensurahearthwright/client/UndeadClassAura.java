package dev.yucktheslime.tensurahearthwright.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import java.util.Map;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** Readable, class-shaped native particles. Client-only, no network traffic, spawned entities,
 * equipment or anatomy changes. Base Skeleton and ordinary Zombie remain unadorned. */
public final class UndeadClassAura {
    private UndeadClassAura(){}
    private enum Shape { ASH, MARTIAL, SPIRIT, DIVINE, MAGE, SHADOW, WARD, DARK_WARD, LICH, SIGIL, CROWN, ROYAL }
    private record Palette(DustParticleOptions primary,DustParticleOptions accent,int period,int count,Shape shape){}
    private static Palette palette(int primary,int accent,int period,int count,Shape shape) {
        return new Palette(dust(primary,1.28f),dust(accent,1.50f),period,count,shape);
    }
    private static DustParticleOptions dust(int rgb,float scale){
        return new DustParticleOptions(new Vector3f((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f),scale);
    }
    private static final Map<String,Palette> PALETTES=Map.ofEntries(
        Map.entry("tensura:wight",palette(0xb4c8ad,0xe7f2d2,13,5,Shape.ASH)),
        Map.entry("tensura:wight_king",palette(0xae62e2,0xe2bdff,10,8,Shape.CROWN)),
        Map.entry("tensura:spirit_skeleton",palette(0x37d6ed,0xc2faff,9,8,Shape.SPIRIT)),
        Map.entry("tensura:divine_skeleton",palette(0xffc43e,0xfff0a0,10,8,Shape.DIVINE)),
        Map.entry("ascension:skeleton_warrior",palette(0xe47533,0xffbf6e,11,6,Shape.MARTIAL)),
        Map.entry("ascension:mage_skeleton",palette(0x6b6bff,0x4ce8ff,9,8,Shape.MAGE)),
        Map.entry("ascension:death_knight",palette(0x28364f,0x5eb4f5,9,8,Shape.SHADOW)),
        Map.entry("ascension:dullahan",palette(0x9fb5cc,0xd7eff9,11,6,Shape.WARD)),
        Map.entry("ascension:dark_lord_dullahan",palette(0x56318d,0xc084fc,10,8,Shape.DARK_WARD)),
        Map.entry("ascension:lich",palette(0x18191d,0x38383d,12,5,Shape.LICH)),
        Map.entry("ascension:elder_lich",palette(0x32aaff,0x9ae9ff,11,7,Shape.SIGIL)),
        Map.entry("ascension:lich_king",palette(0x08ce38,0x66ff7c,10,7,Shape.ROYAL)));
    private static final Map<LivingEntity,Integer> LAST=new WeakHashMap<>();
    private static long window=Long.MIN_VALUE,tickTime=Long.MIN_VALUE;
    private static int windowUsed,tickUsed;
    private static WeakReference<Object> activeLevel=new WeakReference<>(null);
    // Cap at most 16 once per tick and 40 over every 10 game ticks (<=80/s total).
    private static final int TICK_BUDGET=16, WINDOW_BUDGET=40;
    public static boolean classed(String id){return id!=null&&PALETTES.containsKey(id);}
    public static void render(LivingEntity entity,String id){
        if(id==null)return;
        Palette p=PALETTES.get(id);
        var camera=Minecraft.getInstance().getCameraEntity();
        if(p==null||camera==null||camera.distanceToSqr(entity)>24*24||entity.isInvisible())return;
        int tick=entity.tickCount;
        if(Math.floorMod(tick+entity.getId(),p.period)!=0||LAST.getOrDefault(entity,Integer.MIN_VALUE)==tick)return;
        long now=entity.level().getGameTime(),epoch=Math.floorDiv(now,10);
        if(activeLevel.get()!=entity.level()){activeLevel=new WeakReference<>(entity.level());LAST.clear();window=Long.MIN_VALUE;tickTime=Long.MIN_VALUE;}
        if(epoch!=window){window=epoch;windowUsed=0;}
        if(now!=tickTime){tickTime=now;tickUsed=0;}
        if(tickUsed+p.count>TICK_BUDGET||windowUsed+p.count>WINDOW_BUDGET)return;
        LAST.put(entity,tick);tickUsed+=p.count;windowUsed+=p.count;
        double t=tick*.09+entity.getId()*.27;
        double r=Math.max(.76,entity.getBbWidth()*.93+.18);
        double h=entity.getBbHeight();
        for(int i=0;i<p.count;i++){
            double a=i*Math.PI*2/p.count,angle=a+t,radius=r,height=.45,drift=.012;
            boolean accent=(i%3==0);
            ParticleOptions special=null;
            boolean greenSoul=false;
            switch(p.shape){
                // Sparse ash field across legs; no crown or mesh added.
                case ASH -> {height=.10+(i%3)*.14;radius*=.94;angle=a+t*.45;drift=.025;}
                // Opposing shoulder-level blade-like slashes; six points in two short lines.
                case MARTIAL -> {angle=(i<3?0:Math.PI)+t*.42+(i%3-1)*.28;height=.48+(i%3)*.13;radius*=1.08;accent=i%3==2;}
                // Two rising luminous wisps, in opposed corkscrews.
                case SPIRIT -> {height=.15+(i%4)*.24;angle=(i<4?0:Math.PI)+height*2.5+t*1.2;radius*=1.02;drift=.027;accent=i%4==3;}
                // Gold double-height ring, resembles divine halo energy, not a baked crown.
                case DIVINE -> {height=i%2==0?.83:.94;angle=a+t*.8;radius*=1.03;accent=i%2==0;}
                // Six arcane points at waist level, with two orbiting raised sigil points.
                case MAGE -> {if(i<6){angle=i*Math.PI/3+t*.9;height=.44;radius*=1.15;}else{angle=t*1.4+(i-6)*Math.PI;height=.82;radius*=1.12;}accent=i>=6||i%2==0;}
                // Low dark shadow coils, punctuated by cold electric blue.
                case SHADOW -> {height=.06+(i%4)*.11;angle=(i<4?0:Math.PI)+height*4-t;radius*=1.21;accent=i%4==3||i%4==0;drift=.019;}
                // Locked cardinal defense points around headless warrior.
                case WARD -> {angle=i*Math.PI/3;height=.5;radius*=1.10;accent=i%2==0;}
                // Two-tier rotating barrier for the superior lord.
                case DARK_WARD -> {angle=(i%4)*Math.PI/2+(i<4?0:Math.PI/4)+t*.45;height=i<4?.26:.76;radius*=1.19;accent=i>=4;}
                // Human lich line: puffy black native smoke; no opaque model shell.
                case LICH -> {
                    angle=a+t*.32;height=.12+(i%3)*.22;radius*=1.22;drift=.022;
                    special=i%2==0?ParticleTypes.LARGE_SMOKE:ParticleTypes.SMOKE;
                }
                // Elder has sparse actual soul-fire embers interspersed with dark puffs.
                case SIGIL -> {
                    angle=a-t*.48;height=.16+(i%3)*.23;radius*=1.23;drift=.024;
                    special=i<4?(i%2==0?ParticleTypes.LARGE_SMOKE:ParticleTypes.SMOKE):ParticleTypes.SOUL_FIRE_FLAME;
                }
                // Lich King has black smoke plus distinctly green-tinted actual soul-fire ember sprite, no ordinary fire.
                case ROYAL -> {
                    angle=a+t*.66;height=.12+(i%4)*.21;radius*=1.28;drift=.024;
                    special=i<4?(i%2==0?ParticleTypes.LARGE_SMOKE:ParticleTypes.SMOKE):ParticleTypes.SOUL_FIRE_FLAME;
                    greenSoul=i>=4;
                }
            }
            double px=entity.getX()+Math.cos(angle)*radius,py=entity.getY()+h*height,pz=entity.getZ()+Math.sin(angle)*radius;
            if(greenSoul){
                var mc=Minecraft.getInstance();
                var setting=mc.options.particles().get();
                if(setting==ParticleStatus.MINIMAL||setting==ParticleStatus.DECREASED&&i%2!=0)continue;
                var particle=mc.particleEngine.createParticle(ParticleTypes.SOUL_FIRE_FLAME,px,py,pz,0,drift,0);
                if(particle!=null)particle.setColor(.32f,1f,.12f);
            }else entity.level().addParticle(special!=null?special:(accent?p.accent:p.primary),px,py,pz,0,drift,0);
        }
    }
}
