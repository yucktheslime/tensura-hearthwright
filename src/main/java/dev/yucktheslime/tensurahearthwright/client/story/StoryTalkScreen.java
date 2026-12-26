package dev.yucktheslime.tensurahearthwright.client.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.StoryAnswerPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Talking with the leader of a camp or a dragon in human form, laid out like the talking screen of MCA Conversations: the words on parchment at the
 * upper right with a portrait and the name on its edge, the answers in the dark panel below, and the camera close to the face (TalkCamera).
 * The pictures are read from that mod when it is installed and never copied; without it plain panels take their place.
 * It shows only what the server sent, and an answer is only a wish until the server sends the next words.
 */
public final class StoryTalkScreen extends Screen {
    private static final int INK = 0xFF302D29, LIGHT = 0xFFE3DFD4, BRIGHT = 0xFFF7F4E9, GOLD = 0xFFD0BFA0, QUIET = 0xFFBDBAB1, FACE = 34;
    private StoryTalkPayload talk;
    private List<FormattedCharSequence> words = List.of();
    private final List<Button> buttons = new ArrayList<>();
    private int paperX, paperY, paperW, paperH, panelX, panelY, panelW, panelH, side, shown = 1, first;
    private static final int STEP = 21;
    private boolean told;
    private Component hint = Component.empty();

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
            open.first = 0;
            open.rebuildWidgets();
        } else if (mc.player != null) {
            mc.setScreen(new StoryTalkScreen(talk));
        }
    }

    /** Whoever is talking, for the camera. */
    LivingEntity speaker() {
        return minecraft != null && minecraft.level != null && minecraft.level.getEntity(talk.speaker()) instanceof LivingEntity e ? e : null;
    }

    @Override
    protected void init() {
        int edge = width < 360 || height < 240 ? 6 : 12, rows = Math.max(1, rows().size());
        // never so high that it covers the face; more answers than fit are reached with the wheel or the arrow keys
        shown = Math.max(2, Math.min(rows, (Math.min(150, height * 36 / 100) - 18) / STEP));
        first = Math.max(0, Math.min(first, rows - shown));
        panelW = Math.min(width - edge * 2, Math.max(220, Math.min(680, width * 88 / 100)));
        List<Answer> tabs = tabs();
        shown = Math.max(shown, tabs.size());
        panelH = shown * STEP + 18;
        panelX = (width - panelW) / 2;
        panelY = height - edge - 16 - panelH;
        side = panelW < 310 ? 32 : Math.max(96, Math.min(156, panelW / 4));
        paperW = Math.min(width - edge * 2, Math.max(200, Math.min(390, width * 54 / 100)));
        paperY = edge + 14;
        words = font.split(talk.line(), paperW - 26);
        if (paperY + 40 + words.size() * 11 > panelY) { // much to say on a small screen
            paperW = Math.min(width - edge * 2, 390);
            words = font.split(talk.line(), paperW - 26);
        }
        paperX = width - edge - paperW;
        paperH = 36 + words.size() * 11;
        buttons.clear();
        int x = panelX + 10 + side + 13, y = panelY + 10, room = panelX + panelW - 10 - x - (rows > shown ? 10 : 0);
        int n = 1;
        for (int i = 0; i < tabs.size(); i++) {
            Answer a = tabs.get(i);
            addRenderableWidget(new Tab(panelX + 10, panelY + 10 + i * STEP, side, 20, a.label(), a.hint(), talk.step().startsWith(a.id().substring(TAB.length()) + "/"), i, b -> answer(a)));
        }
        for (Answer a : rows()) {
            buttons.add(addRenderableWidget(new Row(x, y, room, STEP - 2, n++, coloured(a.label()), a.hint(), b -> answer(a))));
        }
        place();
        if (talk.answers().isEmpty()) addRenderableWidget(new Row(x, y, room, STEP - 2, 1, Component.translatable("message." + TensuraHearthwrightMod.MOD_ID + ".story.farewell"),
            Component.empty(), b -> onClose()));
    }

    private static final String TAB = "tab:";

    /** Answers called tab:something stand at the left like the tabs of MCA Conversations; the step begins with the open one: something/... */
    private List<Answer> tabs() { return talk.answers().stream().filter(a -> a.id().startsWith(TAB)).toList(); }
    private List<Answer> rows() { return talk.answers().stream().filter(a -> !a.id().startsWith(TAB)).toList(); }

    /** Puts the answers in sight where they belong and hides the others. */
    private void place() {
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).setY(panelY + 10 + (i - first) * STEP);
            buttons.get(i).visible = i >= first && i < first + shown;
        }
    }

    private void scroll(int by) {
        first = Math.max(0, Math.min(first + by, Math.max(0, buttons.size() - shown)));
        place();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double up) {
        scroll(up > 0 ? -1 : 1);
        return true;
    }

    /** The arrow keys walk through the answers. */
    private void walk(int by) {
        int now = -1;
        for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).isFocused()) now = i;
        int to = now < 0 ? (by > 0 ? first : first + shown - 1) : Math.max(0, Math.min(buttons.size() - 1, now + by));
        if (to < first) scroll(to - first);
        if (to >= first + shown) scroll(to - first - shown + 1);
        if (to >= 0 && to < buttons.size()) setFocused(buttons.get(to));
    }

    /** The kind of answer by color, for those that say it: [Heroic], [Political], [Pragmatic], [Villainous]. */
    private static Component coloured(Component label) {
        String s = label.getString();
        ChatFormatting color = s.startsWith("[Heroic]") ? ChatFormatting.GOLD : s.startsWith("[Political]") ? ChatFormatting.AQUA : s.startsWith("[Pragmatic]") ? ChatFormatting.GREEN
            : s.startsWith("[Villainous]") ? ChatFormatting.RED : null;
        return color == null ? label : label.copy().withStyle(color);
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
            answer(rows().get(n));
            return true;
        }
        if (key == 264 || key == 265) { // down, up
            walk(key == 264 ? 1 : -1);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** Vanilla would blur the world and dim it; here whoever speaks should stay in sight. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        frame(g, "panel_parchment", paperX, paperY, paperW, paperH, 48, 48, 12, 0xF0E4D6B4, 0xFF8A7350);
        if (has("parchment_tail")) g.blit(art("parchment_tail"), paperX + 8, paperY + paperH - 6, 0, 0, 24, 18, 24, 18);
        frame(g, "panel_charcoal", panelX, panelY, panelW, panelH, 48, 48, 12, 0xF0181A1C, 0xFF9A896B);
        if (tabs().isEmpty()) frame(g, "selection_cyan", panelX + 10, panelY + 10, side, 20, 36, 24, 8, 0xFF34373B, GOLD);
        if (tabs().isEmpty() && has("icons")) g.blit(art("icons"), panelX + 15, panelY + 12, 16, 16, 0, 0, 32, 32, 512, 512);
        if (tabs().isEmpty() && side > 40) g.drawString(font, Component.translatable("talk." + TensuraHearthwrightMod.MOD_ID + ".tab"), panelX + 35, panelY + 16, BRIGHT);
        g.fill(panelX + 16 + side, panelY + 12, panelX + 17 + side, panelY + panelH - 12, 0xAA55595C);
        if (buttons.size() > shown) {
            int bar = panelX + panelW - 14, high = panelH - 22, part = high * shown / buttons.size();
            g.fill(bar, panelY + 11, bar + 5, panelY + 11 + high, 0xCC181A1C);
            g.fill(bar, panelY + 11 + (high - part) * first / (buttons.size() - shown), bar + 5, panelY + 11 + (high - part) * first / (buttons.size() - shown) + part, 0xFF8A8D91);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        hint = Component.empty();
        super.render(g, mouseX, mouseY, partial);
        int y = paperY + 27;
        for (FormattedCharSequence line : words) {
            g.drawString(font, line, paperX + 13, y, INK, false);
            y += 11;
        }
        int faceX = paperX + 8, faceY = Math.max(2, paperY - FACE / 2 - 2), nameX = faceX + FACE - 2, nameW = Math.min(paperW - FACE - 16, Math.max(54, font.width(talk.name()) + 18));
        frame(g, "nameplate_frame", nameX, paperY - 9, nameW, 17, 36, 24, 8, 0xFF242629, GOLD);
        g.drawString(font, talk.name(), nameX + 9, paperY - 4, LIGHT);
        frame(g, "portrait_frame", faceX, faceY, FACE, FACE, 32, 32, 8, 0xFF242629, GOLD);
        LivingEntity who = speaker();
        if (who != null) {
            float high = who.getBbHeight();
            int size = (int) (FACE * 0.62f / Math.max(0.5f, high * 0.3f));
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, faceX + 4, faceY + 4, faceX + FACE - 4, faceY + FACE - 4, size, who.getEyeHeight() - high / 2f, faceX + FACE / 2f, faceY + FACE / 2f, who);
        }
        Component below = hint.getString().isEmpty() ? Component.translatable("talk." + TensuraHearthwrightMod.MOD_ID + ".keys", Math.max(1, rows().size())) : hint;
        int w = Math.min(panelW, Math.max(font.width(below) + 24, Math.min(panelW, 560))), x = (width - w) / 2, top = panelY + panelH + 3;
        frame(g, "panel_charcoal", x, top, w, 18, 48, 48, 12, 0xE0181A1C, 0xFF55595C);
        g.drawCenteredString(font, below, width / 2, top + 5, QUIET);
    }

    private static ResourceLocation art(String name) { return ResourceLocation.fromNamespaceAndPath("mcaconversations", "textures/gui/cinematic/" + name + ".png"); }

    private static final Map<String, Boolean> FOUND = new HashMap<>();

    private static boolean has(String name) { return FOUND.computeIfAbsent(name, n -> Minecraft.getInstance().getResourceManager().getResource(art(n)).isPresent()); }

    /** A frame from a small picture: corners as they are, edges and middle stretched. Plain colors when the picture is not there. */
    private static void frame(GuiGraphics g, String name, int x, int y, int w, int h, int tw, int th, int corner, int fill, int border) {
        if (!has(name)) {
            g.fill(x, y, x + w, y + h, border);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
            return;
        }
        int c = Math.min(corner, Math.min(w, h) / 2);
        int[] dx = {x, x + c, x + w - c}, dw = {c, w - 2 * c, c}, u = {0, corner, tw - corner}, uw = {corner, tw - 2 * corner, corner};
        int[] dy = {y, y + c, y + h - c}, dh = {c, h - 2 * c, c}, v = {0, corner, th - corner}, vh = {corner, th - 2 * corner, corner};
        RenderSystem.enableBlend();
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) if (dw[i] > 0 && dh[j] > 0) g.blit(art(name), dx[i], dy[j], dw[i], dh[j], u[i], v[j], uw[i], vh[j], tw, th);
        RenderSystem.disableBlend();
    }

    /** One of the tabs at the left. */
    private final class Tab extends Button {
        private final Component about;
        private final boolean open;
        private final int icon;

        Tab(int x, int y, int w, int h, Component label, Component about, boolean open, int icon, OnPress press) {
            super(x, y, w, h, label, press, DEFAULT_NARRATION);
            this.about = about;
            this.open = open;
            this.icon = icon;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean on = active && isHoveredOrFocused();
            if (on) hint = about;
            if (open) frame(g, "selection_cyan", getX(), getY(), getWidth(), getHeight(), 36, 24, 8, 0xFF34373B, GOLD);
            else frame(g, on ? "row_hover" : "row_idle", getX(), getY(), getWidth(), getHeight(), 32, 20, 6, on ? 0xFF3A3E43 : 0xFF242629, on ? GOLD : 0xFF55595C);
            if (has("icons")) g.blit(art("icons"), getX() + 5, getY() + 2, 16, 16, icon == 0 ? 0 : 32, icon == 0 ? 0 : 96, 32, 32, 512, 512); // speech, people
            if (getWidth() > 40) g.drawString(font, getMessage(), getX() + 25, getY() + 6, open || on ? BRIGHT : LIGHT);
        }
    }

    /** One answer. */
    private final class Row extends Button {
        private final int number;
        private final Component about;

        Row(int x, int y, int w, int h, int number, Component label, Component about, OnPress press) {
            super(x, y, w, h, label, press, DEFAULT_NARRATION);
            this.number = number;
            this.about = about;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean on = active && isHoveredOrFocused();
            if (on) hint = about;
            frame(g, !active ? "row_disabled" : on ? "row_hover" : "row_idle", getX(), getY(), getWidth(), getHeight(), 32, 20, 6, on ? 0xFF3A3E43 : 0xFF242629, on ? GOLD : 0xFF55595C);
            int y = getY() + (getHeight() - 8) / 2;
            if (has("icons")) g.blit(art("icons"), getX() + 5, getY() + (getHeight() - 14) / 2, 14, 14, 8 * 32, 0, 32, 32, 512, 512);
            int right = getX() + getWidth() - 20;
            Component text = getMessage();
            if (font.width(text) <= right - getX() - 28) g.drawString(font, text, getX() + 24, y, !active ? 0xFF929497 : on ? BRIGHT : LIGHT);
            else renderScrollingString(g, font, text, getX() + 24, getY(), right - 4, getY() + getHeight(), !active ? 0xFF929497 : on ? BRIGHT : LIGHT);
            g.fill(right, y - 3, right + 14, y + 10, 0xFF55595C);
            g.fill(right + 1, y - 2, right + 13, y + 9, 0xFF1C1E21);
            g.drawCenteredString(font, String.valueOf(number), right + 7, y, QUIET);
        }
    }

    @Override
    public void removed() {
        if (!told && !talk.answers().isEmpty()) PacketDistributor.sendToServer(new StoryAnswerPayload(talk.story(), talk.step(), ""));
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
