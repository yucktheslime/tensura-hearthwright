package dev.yucktheslime.tensurahearthwright.compat.learned;

import java.util.UUID;
public final class SpellLessonPolicyTest {
  private static int checks;
  private static void check(boolean result){checks++; if(!result)throw new AssertionError("check "+checks);}
  public static void main(String[] args) {
    UUID master=UUID.randomUUID(),other=UUID.randomUUID();
    check(SpellLessonPolicy.matchesCommittedName("Gobta",master,"Gobta",master));
    check(!SpellLessonPolicy.matchesCommittedName("Gobta",master,"Gobta",other));
    check(!SpellLessonPolicy.matchesCommittedName("Gobta",master,"Wrong",master));
    check(!SpellLessonPolicy.matchesCommittedName("Gobta",master,"Gobta",null));
    check(!SpellLessonPolicy.matchesCommittedName("Gobta",master,null,master));
    check(!SpellLessonPolicy.matchesCommittedName(" ",master," ",master));
    check(!SpellLessonPolicy.matchesCommittedName("Gobta",null,"Gobta",null));
    check(!SpellLessonPolicy.matchesCommittedName("Gobta",new UUID(0,0),"Gobta",new UUID(0,0)));
    check(!SpellLessonPolicy.matchesCommittedName("x".repeat(257),master,"x".repeat(257),master));
    Object world=new Object();
    for(String allowed:new String[]{"SPELLBOOK","SCROLL","SWORD"}){
      var attempt=new SpellLessonPolicy.CastAttempt("irons_spellbooks:firebolt",allowed,world,100);
      check(attempt.matches("irons_spellbooks:firebolt",allowed,world,100));
      check(attempt.matches("irons_spellbooks:firebolt",allowed,world,2500));
      check(!attempt.matches("irons_spellbooks:firebolt",allowed,world,2501));
      check(!attempt.matches("irons_spellbooks:firebolt",allowed,world,99));
      check(!attempt.matches("irons_spellbooks:firebolt",allowed,new Object(),100));
      check(!attempt.matches("irons_spellbooks:wrong",allowed,world,100));
      check(!attempt.matches("irons_spellbooks:firebolt","COMMAND",world,100));
    }
    for(String bad:new String[]{"NONE","MOB","COMMAND","unknown",""}) {
      check(!SpellLessonPolicy.acceptedPlayerSource(bad));
      check(!new SpellLessonPolicy.CastAttempt("spell",bad,world,100).matches("spell",bad,world,100));
    }
    check(!SpellLessonPolicy.acceptedPlayerSource(null));
    System.out.println("Pure authority/cast-token checks passed: "+checks);
  }
}
