package local.hearthwright.compat.nativebridge;
import net.minecraft.server.level.ServerPlayer;
import net.conczin.mca.entity.VillagerEntityMCA;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
final class Toi {
    private static final String BASE="dev.yucktheslime.tradeofimmersion.compat.";
    static boolean active() {
        try { return Boolean.TRUE.equals(Class.forName(BASE+"NativeMcaCompatibility").getMethod("active").invoke(null))
            && Class.forName(BASE+"NativeLineRewriter").getMethod("recordDelivered",ServerPlayer.class,VillagerEntityMCA.class,UUID.class,String.class,String.class)!=null; }
        catch (ReflectiveOperationException|LinkageError|RuntimeException e) { return false; }
    }
    @SuppressWarnings("unchecked")
    static CompletableFuture<String> rewrite(ServerPlayer p,VillagerEntityMCA v,String action,String line) {
        if (!active()) return CompletableFuture.completedFuture(line);
        try {
            Object r=Class.forName(BASE+"NativeLineRewriter").getMethod("rewriteResolvedLine",ServerPlayer.class,VillagerEntityMCA.class,String.class,String.class).invoke(null,p,v,action,line);
            if(r instanceof CompletableFuture<?> f) return ((CompletableFuture<String>)f).exceptionally(e->line);
        } catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
        return CompletableFuture.completedFuture(line);
    }
    static boolean record(ServerPlayer p,VillagerEntityMCA v,UUID nonce,String action,String line) {
        if (!active()) return false;
        try {return Boolean.TRUE.equals(Class.forName(BASE+"NativeLineRewriter").getMethod("recordDelivered",ServerPlayer.class,VillagerEntityMCA.class,UUID.class,String.class,String.class).invoke(null,p,v,nonce,action,line));}
        catch(ReflectiveOperationException|LinkageError|RuntimeException e){return false;}
    }
}
