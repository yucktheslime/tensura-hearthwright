package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** Verified native 2.0.6 API, no guessed classes and no separate payout authority. */
public final class WanderingTraderQuestBridge {
    public static final String MCA_QUESTS_MOD_ID="mcaquests";
    public static final String CATEGORY="economy";
    public static final ResourceLocation QUEST_LOC=ResourceLocation.parse(WanderingTraderPolicy.QUEST_ID);
    private WanderingTraderQuestBridge(){}
    public static boolean isReady(){
        try{return ModList.get().isLoaded(MCA_QUESTS_MOD_ID)&&QuestsLink.ready();}
        catch(RuntimeException|LinkageError ignored){return false;}
    }
    public static boolean isDefinitionResolved(ServerLevel level){
        if(level==null||!isReady())return false;
        try{
            var definitions=Class.forName("dev.otectus.mcaquests.quest.situation.QuestDefinitions",false,WanderingTraderQuestBridge.class.getClassLoader());
            Object result=definitions.getMethod("resolve",ResourceLocation.class).invoke(null,QUEST_LOC);
            return result instanceof Optional<?> found&&found.isPresent();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    /** Called only after persisted reservation, by the witnessed-settlement trigger. */
    static UUID open(ServerLevel level,int village,UUID giver,UUID merchant){
        return QuestsLink.open(level,WanderingTraderPolicy.CIRCUMSTANCE_ID,CATEGORY,village,giver,
            WanderingTraderPolicy.OFFER_DURATION_TICKS,"wandering_trader_supply/"+merchant);
    }
}
