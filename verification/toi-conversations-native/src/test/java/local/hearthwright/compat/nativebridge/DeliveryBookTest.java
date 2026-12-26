package local.hearthwright.compat.nativebridge;
import java.util.UUID;
final class DeliveryBookTest {
    static UUID id(){return UUID.randomUUID();}
    static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args){
        var b=new DeliveryBook(2); UUID p=id(),s=id(),npc=id();
        var key=new DeliveryBook.Key(p,id(),7,npc);
        var line=new DeliveryBook.Line(key,id(),s,"gift","approved exact line",100);
        check(b.stage(line,10));check(!b.stage(line,11));
        check(b.consume(new DeliveryBook.Key(id(),key.identity(),7,npc),s,11)==null);
        check(b.consume(key,id(),11)==null);check(b.consume(key,s,11).equals(line));
        check(b.consume(key,s,12)==null);check(!b.stage(line,12));
        var later=new DeliveryBook.Key(p,id(),8,npc);
        check(b.stage(new DeliveryBook.Line(later,id(),s,"quest","exact text",25),20));
        check(b.consume(later,s,26)==null);
        b.clear();check(b.stage(line,30));b.clearPlayer(p);check(b.consume(key,s,31)==null);
        System.out.println("DELIVERY_BOOK_NATIVE_PASS");
    }
}
