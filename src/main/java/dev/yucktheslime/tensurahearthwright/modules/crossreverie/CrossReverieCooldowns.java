package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Actual per-page and shared grand-mode cooldowns, persisted world tick deadlines, no fake mana. */
public final class CrossReverieCooldowns {
    public record Snapshot(Map<Page,Long> pages,long grandUntil){
        public Snapshot { pages=Map.copyOf(pages);if(grandUntil<0||pages.values().stream().anyMatch(v->v<0))throw new IllegalArgumentException("negative deadline"); }
    }
    private final EnumMap<Page,Long> pages=new EnumMap<>(Page.class);
    private long grandUntil;
    /** Set by the server from config; plain default for tests. */
    public static volatile long throneCooldown=Page.ABYSSAL_THRONE.cooldownTicks();
    public CrossReverieCooldowns(){}
    public CrossReverieCooldowns(Snapshot state){pages.putAll(state.pages());grandUntil=state.grandUntil();}
    public synchronized Snapshot snapshot(){return new Snapshot(pages,grandUntil);}
    public synchronized long remaining(Page page,long now){
        if(page==null||now<0)return Long.MAX_VALUE;
        long expiry=Math.max(pages.getOrDefault(page,0L),page.grand?grandUntil:0L);
        if(CrossReverieAttackProfiles.iceFamily(page))expiry=Math.max(expiry,pages.getOrDefault(page==Page.ABSOLUTE_ZERO?Page.FREEZE_ZONE:Page.ABSOLUTE_ZERO,0L));
        if(page==Page.MATOI_IZUNA||page==Page.LIGHTNING_BULLET)expiry=Math.max(expiry,pages.getOrDefault(page==Page.MATOI_IZUNA?Page.LIGHTNING_BULLET:Page.MATOI_IZUNA,0L));
        if(CrossReverieAttackProfiles.darkFamily(page)){
            for(Page sibling:new Page[]{Page.DARK_ARC_SEEK,Page.BLACK_HOLE_ARROW,Page.BLACK_WELL,Page.GRAVITY_ABYSS,Page.MULTIPLEX_MAGIC})
                expiry=Math.max(expiry,pages.getOrDefault(sibling,0L));
        }
        return Math.max(0,expiry-now);
    }
    public synchronized boolean ready(Page page,long now){return remaining(page,now)==0;}
    /** Extends an open gate's cooldown to the full chain once a Black Hole Arrow feeds it. */
    public synchronized void chain(long now){
        long until=now+Page.GRAVITY_ABYSS.cooldownTicks();
        pages.put(Page.GRAVITY_ABYSS,Math.max(until,pages.getOrDefault(Page.GRAVITY_ABYSS,0L)));
        if(Page.GRAVITY_ABYSS.grand)grandUntil=Math.max(grandUntil,until);
    }
    /** Commit exactly once after the caller's actual native resource debit; old active grant blocks repeats. */
    public synchronized boolean commit(Page page,long now){
        if(!ready(page,now))return false;
        long delta=page==Page.ABYSSAL_THRONE?throneCooldown:page.cooldownTicks(),until=now>Long.MAX_VALUE-delta?Long.MAX_VALUE:now+delta;
        pages.put(page,until);
        // The throne's own long cooldown stays on its page; other grand pages wait at most 180 s.
        long shared=page==Page.ABYSSAL_THRONE&&delta>3600?now+3600:until;
        if(page.grand)grandUntil=Math.max(grandUntil,shared);
        return true;
    }
}
