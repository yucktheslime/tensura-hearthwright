package dev.yucktheslime.tensurahearthwright.modules.roleplay.routing;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import java.io.IOException;
import java.util.Set;
import java.util.Optional;

/** Native entry points. No periodic scanning, no forced chunks, no NPC replacement. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class NativeEncounterRouting {
    private static final WorldEventRouting CATALOG=load();
    private static WorldEventRouting load(){
        try{return WorldEventRouting.bundled();}
        catch(IOException|RuntimeException e){
            TensuraHearthwrightMod.LOGGER.error("[Roleplay] encounter routing disabled: {}",e.toString());return null;
        }
    }
    public static boolean registered(String id){
        return BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(id));
    }
    // Deliberately explicit, not all title candidates and not ordinary mobs.
    // An actual death can be aftermath evidence, not by itself quest completion.
    private static final Set<String> BOSS_DEATHS=Set.of(
        "tensura:charybdis","tensura:elemental_colossus","tensura:orc_lord","tensura:orc_disaster",
        "mowziesmobs:umvuthi","mowziesmobs:frostmaw","mowziesmobs:sculptor","mowziesmobs:ferrous_wroughtnaut",
        "cataclysm:netherite_monstrosity","cataclysm:ender_guardian","cataclysm:ignis","cataclysm:the_harbinger",
        "cataclysm:the_leviathan","cataclysm:ancient_remnant","cataclysm:maledictus","cataclysm:scylla",
        "bosses_of_mass_destruction:lich","bosses_of_mass_destruction:obsidilith","bosses_of_mass_destruction:gauntlet","bosses_of_mass_destruction:void_blossom",
        "twilightforest:naga","twilightforest:lich","twilightforest:minoshroom","twilightforest:hydra",
        "twilightforest:knight_phantom","twilightforest:ur_ghast","twilightforest:alpha_yeti","twilightforest:snow_queen",
        "born_in_chaos_v1:lord_pumpkinhead","born_in_chaos_v1:krampus","born_in_chaos_v1:supreme_bonescaller","born_in_chaos_v1:fallen_chaos_knight",
        "tensura_neb:carrion","tensura_neb:luminous_valentine","tensura_neb:rimuru_ogre_fight","tensura_neb:veldora"
    );
    public static boolean isBossEvidenceType(String id){
        return id!=null&&CATALOG!=null&&BOSS_DEATHS.contains(id)&&ModList.get().isLoaded(id.substring(0,id.indexOf(':')))&&CATALOG.lookup(id,NativeEncounterRouting::registered).status()==WorldEventRouting.Status.CANDIDATE;
    }
    /** A matching loaded boss registry and explicit semantic death-family binding must both exist. */
    public static Optional<NativeStoryRoutes.Match> storyCandidate(String id,WorldEventRouting.Evidence facts){
        return !isBossEvidenceType(id)?Optional.empty():NativeStoryRoutes.select(CATALOG,id,NativeEncounterRouting::registered,ModList.get()::isLoaded,facts);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent event){
        if(CATALOG==null||!(event.getEntity().level() instanceof ServerLevel level)
            || !(event.getSource().getEntity() instanceof ServerPlayer player))return;
        var dead=event.getEntity();
        String id=BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
        if(!isBossEvidenceType(id))return;
        EncounterEvidenceData.get(level).record(new EncounterEvidenceData.ObservedDeath(dead.getUUID(),player.getUUID(),
            id,level.dimension().location().toString(),level.getServer().overworld().getGameTime(),dead.blockPosition().asLong()));
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hearthwright_event_routes").requires(s->s.hasPermission(2))
            .then(Commands.literal("inspect").then(Commands.argument("entity",EntityArgument.entity()).executes(ctx->{
                if(CATALOG==null){ctx.getSource().sendFailure(Component.literal("Routing catalog is disabled."));return 0;}
                var entity=EntityArgument.getEntity(ctx,"entity");
                String id=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
                var result=CATALOG.lookup(id,NativeEncounterRouting::registered);
                ctx.getSource().sendSuccess(()->Component.literal(id+" : "+result.status()+result.route()
                    .map(r->" | candidate families "+r.families()+" | tier "+r.tier()+" | "+r.role()).orElse("")
                    +" (not an active quest)"),false);return 1;
            })))
            .then(Commands.literal("recent").executes(ctx->{
                var evidence=EncounterEvidenceData.get(ctx.getSource().getLevel()).recent();
                ctx.getSource().sendSuccess(()->Component.literal("Recorded boss defeats: "+evidence.size()+" (actual evidence, not quest completion)"),false);
                int printed=0;
                for(var death:evidence.reversed()){
                    if(printed++>=8)break;
                    ctx.getSource().sendSuccess(()->Component.literal(death.entityType()+" @ "+death.dimension()+" tick "+death.tick()),false);
                }
                return 1;
            })));
    }
    private NativeEncounterRouting(){}
}
