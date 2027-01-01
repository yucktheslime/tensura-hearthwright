package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Fact;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.Optional;

/**
 * Four words MCA: Quests learns from us, so that its own quest files can follow what happens in the camp:
 * the goal {@code story_goal} (something has happened), the condition {@code story_is} (the same as a condition), and the condition
 * {@code story_talk} (this answer can be given right now, face to face), and
 * {@code story_open} (the web lets this player have the story). Built as stand-ins for the add-on's interfaces, without linking them.
 */
public final class StoryQuestTypes {
    private record Goal(String story, String goal, String text) {
        static final MapCodec<Goal> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("story").forGetter(Goal::story),
            Codec.STRING.fieldOf("goal").forGetter(Goal::goal), Codec.STRING.fieldOf("text").forGetter(Goal::text)).apply(i, Goal::new));
    }
    private record Is(String story, String is) {
        static final MapCodec<Is> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("story").forGetter(Is::story),
            Codec.STRING.fieldOf("is").forGetter(Is::is)).apply(i, Is::new));
    }
    private record Opens(String story) {
        static final MapCodec<Opens> CODEC = Codec.STRING.fieldOf("story").xmap(Opens::new, Opens::story);
    }
    private record Talk(String story, String choice) {
        static final MapCodec<Talk> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Codec.STRING.fieldOf("story").forGetter(Talk::story),
            Codec.STRING.fieldOf("choice").forGetter(Talk::choice)).apply(i, Talk::new));
    }

    /** Leaves the question to the add-on's own default. */
    private static final Object DEFAULT = new Object();
    private interface Answers<D> { Object to(D data, String question, Object[] args) throws ReflectiveOperationException; }

    private record StandIn<D>(D data, Answers<D> answers) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.getDeclaringClass() == Object.class) return switch (method.getName()) {
                case "equals" -> args[0] != null && Proxy.isProxyClass(args[0].getClass()) && Proxy.getInvocationHandler(args[0]) instanceof StandIn<?> other && data.equals(other.data);
                case "hashCode" -> data.hashCode();
                default -> data.toString();
            };
            Object answer = answers.to(data, method.getName(), args);
            return answer == DEFAULT ? InvocationHandler.invokeDefault(proxy, method, args) : answer;
        }
    }

    private static Object goalType, isType, talkType, opensType;
    private static Method count, setCount, asked, askedVillager;

    private StoryQuestTypes() {}

    static boolean registered() { return goalType != null && isType != null && talkType != null && opensType != null; }

    /** Once in common setup, on the server and on every client, before any quest file is read. */
    public static void register() {
        if (!QuestsLink.installed() || registered()) return;
        try {
            Class<?> objective = QuestsLink.type("api.PollingObjective"), condition = QuestsLink.type("quest.condition.QuestCondition");
            count = QuestsLink.call("quest.objective.ObjectiveProgress", "count");
            setCount = QuestsLink.call("quest.objective.ObjectiveProgress", "setCount", int.class);
            asked = QuestsLink.call("quest.condition.QuestContext", "player");
            askedVillager = QuestsLink.call("quest.condition.QuestContext", "villager");
            goalType = QuestsLink.registerGoal(id("story_goal"), codec(objective, Goal.CODEC, StoryQuestTypes::goal));
            isType = QuestsLink.registerCondition(id("story_is"), codec(condition, Is.CODEC, StoryQuestTypes::is));
            talkType = QuestsLink.registerCondition(id("story_talk"), codec(condition, Talk.CODEC, StoryQuestTypes::talk));
            opensType = QuestsLink.registerCondition(id("story_open"), codec(condition, Opens.CODEC, StoryQuestTypes::opens));
            StoryVoice.register();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            goalType = null;
            TensuraHearthwrightMod.LOGGER.warn("[Stories] off: MCA: Quests did not take our quest words ({})", ex.toString());
        }
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, path); }

    @SuppressWarnings("unchecked")
    private static <D> MapCodec<Object> codec(Class<?> face, MapCodec<D> data, Answers<D> answers) {
        return data.xmap(d -> Proxy.newProxyInstance(face.getClassLoader(), new Class<?>[] {face}, new StandIn<>(d, answers)),
            made -> ((StandIn<D>) Proxy.getInvocationHandler(made)).data);
    }

    private static Fact fact(String word) { return Fact.valueOf(word.toUpperCase(Locale.ROOT)); }

    // PollingObjective: describe has three longer forms, they all say the same here.
    private static Object goal(Goal g, String question, Object[] args) throws ReflectiveOperationException {
        return switch (question) {
            case "type" -> goalType;
            case "describe" -> Component.translatable(g.text);
            case "required" -> 1;
            case "current" -> done(g, (ServerPlayer) args[0], args[1]) ? 1 : 0;
            case "isSatisfied" -> done(g, (ServerPlayer) args[0], args[1]);
            case "poll" -> {
                boolean news = (int) count.invoke(args[2]) == 0 && done(g, (ServerPlayer) args[0], args[2]);
                if (news) setCount.invoke(args[2], 1);
                yield news;
            }
            case "guidance" -> done(g, (ServerPlayer) args[0], args[2]) ? Optional.empty() : StoryStage.whereTo((ServerPlayer) args[0], g.story, (ServerLevel) args[3]);
            default -> DEFAULT;
        };
    }

    private static boolean done(Goal g, ServerPlayer player, Object progress) throws ReflectiveOperationException {
        return (int) count.invoke(progress) > 0 || StoryDirector.is(player, g.story, fact(g.goal));
    }

    private static Object is(Is c, String question, Object[] args) throws ReflectiveOperationException {
        return switch (question) {
            case "type" -> isType;
            case "test" -> StoryDirector.is((ServerPlayer) asked.invoke(args[0]), c.story, fact(c.is));
            default -> DEFAULT;
        };
    }

    private static Object opens(Opens c, String question, Object[] args) throws ReflectiveOperationException {
        return switch (question) {
            case "type" -> opensType;
            case "test" -> StoryWeb.offers((ServerPlayer) asked.invoke(args[0]), (net.minecraft.world.entity.Entity) askedVillager.invoke(args[0]), c.story);
            default -> DEFAULT;
        };
    }

    private static Object talk(Talk c, String question, Object[] args) throws ReflectiveOperationException {
        return switch (question) {
            case "type" -> talkType;
            case "test" -> StoryTalk.mayAnswer((ServerPlayer) asked.invoke(args[0]), c.story, c.choice);
            case "describe" -> StoryText.ours("face_to_face");
            default -> DEFAULT;
        };
    }
}
