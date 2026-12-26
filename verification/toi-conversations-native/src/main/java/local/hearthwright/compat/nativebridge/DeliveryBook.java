package local.hearthwright.compat.nativebridge;
import java.util.*;
/** Single-threaded server-owned, bounded record. No client text/action accepted. */
final class DeliveryBook {
    record Key(UUID player, UUID identity, long seq, UUID speaker) {}
    record Line(Key key,UUID receipt,UUID session,String action,String text,long expires) {}
    private final LinkedHashMap<Key,Line> lines=new LinkedHashMap<>();
    private final LinkedHashMap<Key,Long> completed=new LinkedHashMap<>();
    private final int limit;
    DeliveryBook(int limit){this.limit=limit;}
    boolean stage(Line line,long now){
        prune(now);
        if(lines.containsKey(line.key())||completed.containsKey(line.key())) return false;
        while(lines.size()>=limit) lines.remove(lines.keySet().iterator().next());
        lines.put(line.key(),line);return true;
    }
    Line consume(Key key,UUID session,long now){
        prune(now);
        Line line=lines.get(key);
        if(line==null || !line.session().equals(session))return null;
        lines.remove(key);completed.put(key,line.expires());while(completed.size()>limit)completed.remove(completed.keySet().iterator().next());return line;
    }
    void clearPlayer(UUID p){lines.keySet().removeIf(k->k.player().equals(p));completed.keySet().removeIf(k->k.player().equals(p));}
    void clear(){lines.clear();completed.clear();}
    void prune(long now){lines.values().removeIf(v->v.expires()<now);completed.values().removeIf(v->v<now);}
}
