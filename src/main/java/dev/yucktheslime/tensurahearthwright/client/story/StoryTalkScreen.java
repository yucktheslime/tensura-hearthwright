package dev.yucktheslime.tensurahearthwright.client.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.StoryAnswerPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Talking with the leader of a camp: who speaks on the left, the words, and the answers below. At the bottom of the screen, with the world still
 * in sight. It shows only what the server sent, and an answer is only a wish until the server sends the next words.
 */
public final class StoryTalkScreen extends Screen {
    private static final int FACE = 64, PAD = 8, ROW = 20, GOLD = 0xFFE8B64C;
    private StoryTalkPayload talk;
    private List<FormattedCharSequence> words = List.of();
    private final List<Button> buttons = new ArrayList<>();
    private int left, top, wide, high;
    private boolean told;

    private StoryTalkScreen(StoryTalkPayload talk) {
        super(talk.name());
        this.talk = talk;
    }

    public static void receive(StoryTalkPayload talk) {
        Minecraft mc = Minecraft.getInstance();
        if (talk.story().isEmpty()) {
            if (mc.screen instanceof StoryTalkScreen open) {
                open.told = true; // the server knows
                open.onClose();
            }
        } else if (mc.screen instanceof StoryTalkScreen open) {
            open.talk = talk;
            open.rebuildWidgets();
        } else if (mc.player != null) {
            mc.setScreen(new StoryTalkScreen(talk));
        }
    }

    @Override
    protected void init() {
        wide = Math.min(360, width - 16);
        left = (width - wide) / 2;
        int text = left + FACE + PAD * 2, room = wide - FACE - PAD * 3;
        words = font.split(talk.line(), room);
        int rows = Math.max(1, talk.answers().size());
        high = Math.max(FACE + 24 + PAD * 2, PAD * 2 + 14 + words.size() * 10 + 6 + rows * ROW);
        top = Math.max(4, height - high - 28);
        buttons.clear();
        int y = top + high - PAD - rows * ROW + 2;
        for (Answer a : talk.answers()) {
            buttons.add(addRenderableWidget(Button.builder(coloured(a.label()), b -> answer(a)).bounds(text, y, room, ROW - 2).tooltip(Tooltip.create(a.hint())).build()));
            y += ROW;
        }
        if (talk.answers().isEmpty()) addRenderableWidget(Button.builder(Component.translatable("message." + TensuraHearthwrightMod.MOD_ID + ".story.farewell"), b -> onClose())
            .bounds(text, y, room, ROW - 2).build());
    }

    /** The kind of answer by color, for those that say it: [Heroic], [Political], [Pragmatic], [Villainous]. */
    private static Component coloured(Component label) {
        String s = label.getString();
        ChatFormatting color = s.startsWith("[Heroic]") ? ChatFormatting.GOLD : s.startsWith("[Political]") ? ChatFormatting.AQUA : s.startsWith("[Pragmatic]") ? ChatFormatting.GREEN
            : s.startsWith("[Villainous]") ? ChatFormatting.RED : ChatFormatting.WHITE;
        return label.copy().withStyle(color);
    }

    private void answer(Answer a) {
        for (Button b : buttons) b.active = false; // until the server answers
        PacketDistributor.sendToServer(new StoryAnswerPayload(talk.story(), talk.step(), a.id()));
    }

    /** 1 to 6 pick an answer. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        int n = key - '1';
        if (n >= 0 && n < buttons.size() && buttons.get(n).active) {
            answer(talk.answers().get(n));
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** Vanilla would blur the world and dim it; here the camp should stay visible. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(left - 1, top - 1, left + wide + 1, top + high + 1, GOLD);
        g.fill(left, top, left + wide, top + high, 0xF0141018);
        g.fill(left + PAD, top + PAD, left + PAD + FACE, top + high - PAD, 0xFF241C2A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        if (minecraft != null && minecraft.level != null && minecraft.level.getEntity(talk.speaker()) instanceof LivingEntity speaker) {
            int size = (int) (Math.min(high - PAD * 2, 110) / (speaker.getBbHeight() + 0.4f));
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + PAD, top + PAD, left + PAD + FACE, top + high - PAD, size, 0.0625f, mouseX, mouseY, speaker);
        }
        int x = left + FACE + PAD * 2, y = top + PAD;
        g.drawString(font, talk.name(), x, y, GOLD);
        y += 14;
        for (FormattedCharSequence line : words) {
            g.drawString(font, line, x, y, 0xFFF0EAD8);
            y += 10;
        }
    }

    @Override
    public void removed() {
        if (!told && !talk.answers().isEmpty()) PacketDistributor.sendToServer(new StoryAnswerPayload(talk.story(), talk.step(), ""));
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
