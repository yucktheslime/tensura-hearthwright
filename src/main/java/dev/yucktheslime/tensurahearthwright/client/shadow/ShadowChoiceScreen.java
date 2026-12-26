package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.network.ShadowActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Inside the cocoon: the one choice that can't be taken back. Closing it changes nothing, it comes back as long as the choice is open. */
public final class ShadowChoiceScreen extends Screen {
    private static final int VIOLET = 0xFF8B3DF0, DIM = 0xFF3B2459;
    private int cardWidth, cardHigh, top, sure = -1;
    private Button yes, no;

    public ShadowChoiceScreen() { super(ShadowSlime.text("choice.title")); }

    private int cardX(int card) { return card == 0 ? width / 2 - cardWidth - 6 : width / 2 + 6; }

    @Override
    protected void init() {
        cardWidth = Math.min(168, width / 2 - 14);
        int lines = 0;
        for (String card : List.of("full", "quiet")) lines = Math.max(lines, words(card).size());
        cardHigh = 30 + lines * 10;
        top = Math.max(40, (height - cardHigh - 34) / 2 + 12);
        yes = addRenderableWidget(Button.builder(ShadowSlime.text("choice.yes"), b -> {
            ShadowClient.send(ShadowActionPayload.CHOICE, sure == 0 ? 1 : 0);
            onClose();
        }).bounds(width / 2 - 104, top + cardHigh + 10, 100, 20).build());
        no = addRenderableWidget(Button.builder(ShadowSlime.text("choice.no"), b -> pick(-1)).bounds(width / 2 + 4, top + cardHigh + 10, 100, 20).build());
        pick(sure);
    }

    private void pick(int card) {
        sure = card;
        yes.visible = no.visible = card >= 0;
    }

    private List<FormattedCharSequence> words(String card) {
        List<FormattedCharSequence> out = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            if (i > 1) out.add(FormattedCharSequence.EMPTY);
            out.addAll(font.split(ShadowSlime.text("choice." + card + "." + i), cardWidth - 16));
        }
        return out;
    }

    private int over(double mx, double my) {
        if (my < top || my >= top + cardHigh) return -1;
        for (int c = 0; c < 2; c++) if (mx >= cardX(c) && mx < cardX(c) + cardWidth) return c;
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int c = over(mx, my);
        if (button != 0 || c < 0) return super.mouseClicked(mx, my, button);
        pick(c);
        if (minecraft != null) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, c == 0 ? 0.6f : 1.2f));
        return true;
    }

    /** The inside of the cocoon: dark, with two slow rings of violet sparks. */
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        g.fillGradient(0, 0, width, height, 0xE0120A1C, 0xF0050208);
        double turn = (System.currentTimeMillis() % 3600000L) / 60.0;
        for (int ring = 0; ring < 2; ring++) {
            double r = Math.min(width, height) * (ring == 0 ? .58 : .47);
            for (int i = 0; i < 44; i++) {
                double a = Math.toRadians(i * 360.0 / 44 + (ring == 0 ? turn : -turn * 1.4));
                int x = (int) (width / 2.0 + Math.cos(a) * r * 1.35), y = (int) (height / 2.0 + Math.sin(a) * r), s = i % 4 == 0 ? 2 : 1;
                g.fill(x - s, y - s, x + s, y + s, i % 4 == 0 ? 0xA08B3DF0 : 0x605A2A9A);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawCenteredString(font, title, width / 2, top - 32, 0xE2C8FF);
        g.drawCenteredString(font, sure >= 0 ? ShadowSlime.text("choice.sure") : ShadowSlime.text("choice.under"), width / 2, top - 18, sure >= 0 ? 0xFFB0B0 : 0xA898C0);
        card(g, 0, "full", over(mx, my) == 0);
        card(g, 1, "quiet", over(mx, my) == 1);
    }

    private void card(GuiGraphics g, int card, String key, boolean hover) {
        int x = cardX(card), edge = sure == card || hover ? VIOLET : DIM;
        g.fill(x, top, x + cardWidth, top + cardHigh, edge);
        g.fill(x + 1, top + 1, x + cardWidth - 1, top + cardHigh - 1, sure == card ? 0xFF24123A : 0xFF140C20);
        g.fill(x + 8, top + 19, x + cardWidth - 8, top + 20, edge);
        g.drawCenteredString(font, ShadowSlime.text("choice." + key), x + cardWidth / 2, top + 7, card == 0 ? 0xD9A6FF : 0xC9CCD8);
        int y = top + 25;
        for (FormattedCharSequence line : words(key)) {
            g.drawString(font, line, x + 8, y, 0xCFC6DC, false);
            y += 10;
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void tick() { if (minecraft != null && minecraft.player != null && !ShadowSlime.of(minecraft.player).choosing()) onClose(); }
}
