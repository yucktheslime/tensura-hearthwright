package dev.yucktheslime.tensurahearthwright.client.shadow;

import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import dev.yucktheslime.tensurahearthwright.network.ShadowActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;

/** A new slime picks its color, once. Black is one of them and looks like all the others. */
public final class SlimeColorScreen extends Screen {
    private static final int COLS = 6, CELL_W = 36, CELL_H = 32, WIDE = COLS * CELL_W + 20, HIGH = 176;
    private int left, top, picked = -1;
    private Button yes;

    public SlimeColorScreen() { super(ShadowSlime.text("color.title")); }

    @Override
    protected void init() {
        left = (width - WIDE) / 2;
        top = Math.max(4, (height - HIGH) / 2);
        yes = addRenderableWidget(Button.builder(ShadowSlime.text("color.yes"), b -> {
            ShadowClient.send(ShadowActionPayload.COLOR, picked);
            onClose();
        }).bounds(width / 2 - 60, top + HIGH - 28, 120, 20).build());
        yes.active = picked >= 0;
    }

    private int over(double mx, double my) {
        int x = (int) Math.floor((mx - left - 10) / CELL_W), y = (int) Math.floor((my - top - 40) / CELL_H), i = y * COLS + x;
        return x >= 0 && x < COLS && y >= 0 && i < RaceColorLock.tensuraSlimes() ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = over(mx, my);
        if (button != 0 || i < 0) return super.mouseClicked(mx, my, button);
        picked = i;
        yes.active = true;
        if (minecraft != null) minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.SLIME_SQUISH_SMALL, 1f));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        g.fill(left - 1, top - 1, left + WIDE + 1, top + HIGH + 1, 0xFF0B0E14);
        g.fill(left, top, left + WIDE, top + HIGH, 0xFF232A36);
        g.fill(left + 2, top + 2, left + WIDE - 2, top + HIGH - 2, 0xFF1A202A);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawCenteredString(font, title, width / 2, top + 9, 0xFFFFFF);
        int shown = over(mx, my) >= 0 ? over(mx, my) : picked;
        g.drawCenteredString(font, shown >= 0 ? ShadowSlime.text("color." + shown) : ShadowSlime.text("color.under"), width / 2, top + 23, shown >= 0 ? 0xFFE9B0 : 0x9AA6B8);
        for (int i = 0; i < RaceColorLock.tensuraSlimes(); i++) {
            int x = left + 10 + i % COLS * CELL_W, y = top + 40 + i / COLS * CELL_H;
            if (i == picked) g.fill(x + 1, y + 1, x + CELL_W - 1, y + CELL_H - 1, 0xFFE9B0 | 0xFF000000);
            if (i == picked || i == over(mx, my)) g.fill(x + 2, y + 2, x + CELL_W - 2, y + CELL_H - 2, 0xFF313B4B);
            float breath = i == picked ? (float) Math.sin((System.currentTimeMillis() % 100000) / 180.0) : 0;
            slime(g, x + CELL_W / 2, y + CELL_H - 6, RaceColorLock.tensuraSlime(i), breath);
        }
    }

    /** A little slime in hard pixels: body, light, and two eyes. */
    private static void slime(GuiGraphics g, int x, int floor, int rgb, float breath) {
        int w = 10 + Math.round(breath), h = 15 - Math.round(breath), dark = mix(rgb, 0, .35f), light = mix(rgb, 0xFFFFFF, .4f);
        g.fill(x - w, floor - h + 3, x + w, floor, 0xFF000000 | dark);
        g.fill(x - w + 3, floor - h, x + w - 3, floor, 0xFF000000 | dark);
        g.fill(x - w + 1, floor - h + 4, x + w - 1, floor - 1, 0xFF000000 | rgb);
        g.fill(x - w + 4, floor - h + 1, x + w - 4, floor - 1, 0xFF000000 | rgb);
        g.fill(x - w + 5, floor - h + 3, x - w + 9, floor - h + 5, 0xFF000000 | light);
        g.fill(x - 5, floor - 8, x - 3, floor - 5, 0xFF10131A);
        g.fill(x + 3, floor - 8, x + 5, floor - 5, 0xFF10131A);
    }

    static int mix(int a, int b, float k) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) out |= Math.round((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s;
        return out;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
