package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** CI fixture only. Copied into source by the isolated graphical workflow, never shipped. */
@EventBusSubscriber(modid="tensura_hearthwright")
public final class DiabloGraphicsFixture {
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("diablofx").requires(s -> s.hasPermission(2))
            .then(Commands.argument("page", StringArgumentType.word())
                .then(Commands.argument("phase", StringArgumentType.word()).executes(ctx -> {
                    var p=ctx.getSource().getPlayerOrException();
                    var page=CrossReverieRules.Page.valueOf(StringArgumentType.getString(ctx,"page"));
                    String phaseWord=StringArgumentType.getString(ctx,"phase");
                    boolean second=phaseWord.endsWith("2");
                    if(second)phaseWord=phaseWord.substring(0,phaseWord.length()-1);
                    int phase=switch(phaseWord){
                        case "charge" -> CrossReverieCue.CHARGE;
                        case "stop" -> CrossReverieCue.STOP;
                        case "descent" -> CrossReverieCue.DESCENT;
                        case "impact" -> CrossReverieCue.IMPACT;
                        default -> throw new IllegalArgumentException("phase");
                    };
                    int nonce=(second?820000:810000)+page.ordinal();
                    int duration=phase==CrossReverieCue.STOP?0:phase==CrossReverieCue.CHARGE?Math.min(200,page.chargeTicks+100):phase==CrossReverieCue.DESCENT?(page==CrossReverieRules.Page.APOCALYPSE_ABYSS?44:page==CrossReverieRules.Page.ANNIHILATION_SPHERE?24:36):70;
                    float radius=phase==CrossReverieCue.IMPACT?(page==CrossReverieRules.Page.WHITE_NOVA?64:page==CrossReverieRules.Page.APOCALYPSE_ABYSS?10:page==CrossReverieRules.Page.ANNIHILATION_SPHERE?0:4):0;
                    var cue=new CrossReverieCue(p.getId(),nonce,page,phase,.5,100.3,8,duration,radius);
                    PacketDistributor.sendToPlayer(p,cue);
                    ctx.getSource().sendSuccess(()->Component.literal("GRAPHICS_CUE "+page+" "+phase),false);
                    return 1;
                }))));
    }
}
