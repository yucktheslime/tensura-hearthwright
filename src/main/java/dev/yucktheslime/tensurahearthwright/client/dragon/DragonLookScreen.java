package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookChoice;
import dev.yucktheslime.tensurahearthwright.modules.dragon.look.DragonLookHandler;
import dev.yucktheslime.tensurahearthwright.network.DragonLookPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** The menu for a True Dragon's human form. Changes show on the dragon right away and are only saved with Done. */
public final class DragonLookScreen extends Screen {
    private static final int ROW = 22;
    private final LivingEntity dragon;
    private final DragonLookChoice before;
    private DragonLookChoice now;
    private boolean saved, style;

    private DragonLookScreen(LivingEntity dragon, DragonLookChoice current) {
        super(Component.literal("Human form"));
        this.dragon = dragon;
        this.before = current;
        this.now = current;
    }

    public static void receive(DragonLookPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(p.dragon()) instanceof LivingEntity dragon)) return;
        DragonLookChoice.write(dragon, p.choice());
        if (p.open()) mc.setScreen(new DragonLookScreen(dragon, p.choice()));
    }

    /** What the arrows start from: the player's choice so far, or the dragon's own look. */
    private DragonLookChoice shown() { return now != null ? now : DragonHumanForm.born(dragon); }

    private void set(DragonLookChoice c) {
        now = c;
        DragonLookChoice.write(dragon, c);
        rebuildWidgets();
    }

    static <T> T step(List<T> all, T current, int by) { return all.get(Math.floorMod(Math.max(0, all.indexOf(current)) + by, all.size())); }

    static DragonLookChoice withBody(DragonLookChoice c, boolean woman) {
        return new DragonLookChoice(woman, DragonLookChoice.hair(woman).get(woman ? 15 : 1), DragonLookChoice.clothes(woman).get(0), c.skin(), c.eyes(), c.horns(), c.hornColor(), c.height(),
            c.width(), c.chest());
    }

    /** Goes round through its own color (-1) and all the others. */
    static int round(int now, int by, int many) { return Math.floorMod(now + 1 + by, many + 1) - 1; }

    private static String of(String what, int now, int many) { return now < 0 ? what + ": its own" : what + " " + (now + 1) + "/" + many; }

    private int top() { return Math.max(16, height / 2 - ROW * 4 - 8); }

    private static int within(int v, int low, int high) { return Math.max(low, Math.min(high, v)); }

    @Override
    protected void init() {
        int x = width / 2 + 10, y = top();
        DragonLookChoice c = shown();
        Button body = addRenderableWidget(Button.builder(Component.literal("Body"), b -> { style = false; rebuildWidgets(); }).bounds(x, y, 73, 20).build());
        Button other = addRenderableWidget(Button.builder(Component.literal("Style"), b -> { style = true; rebuildWidgets(); }).bounds(x + 77, y, 73, 20).build());
        body.active = style;
        other.active = !style;
        y += ROW + 4;
        if (style) {
            List<String> hair = DragonLookChoice.hair(c.woman()), clothes = DragonLookChoice.clothes(c.woman());
            row(x, y, "Hairstyle " + (hair.indexOf(c.hair()) + 1) + "/" + hair.size(), by -> set(c.hair(step(hair, c.hair(), by))));
            row(x, y + ROW, "Clothes " + (clothes.indexOf(c.clothes()) + 1) + "/" + clothes.size(), by -> set(c.clothes(step(clothes, c.clothes(), by))));
            row(x, y + ROW * 2, of("Eyes", c.eyes(), DragonLookChoice.EYES), by -> set(c.eyes(round(c.eyes(), by, DragonLookChoice.EYES))));
            int horns = DragonLookChoice.HORNS.size();
            row(x, y + ROW * 3, c.horns() == horns - 1 ? "No horns" : "Horns " + (c.horns() + 1) + "/" + (horns - 1), by -> set(c.horns(Math.floorMod(c.horns() + by, horns))));
            row(x, y + ROW * 4, of("Horn color", c.hornColor(), DragonLookChoice.HORN_COLORS.length), by -> set(c.hornColor(round(c.hornColor(), by, DragonLookChoice.HORN_COLORS.length))));
        } else {
            addRenderableWidget(Button.builder(Component.literal(c.woman() ? "Woman" : "Man"), b -> set(withBody(c, !c.woman()))).bounds(x, y, 150, 20).build());
            int build = c.build();
            row(x, y + ROW, "Body: " + (build < 0 ? "my own" : DragonLookChoice.BUILDS.get(build)), by -> set(c.build(Math.floorMod(build < 0 ? (by > 0 ? 0 : -1) : build + by, c.builds()))));
            row(x, y + ROW * 2, "Height " + c.height() + "%", by -> set(c.height(within(c.height() + by, DragonLookChoice.SHORT, DragonLookChoice.TALL))));
            row(x, y + ROW * 3, "Width " + c.width() + "%", by -> set(c.width(within(c.width() + by * 2, DragonLookChoice.THIN, DragonLookChoice.WIDE))));
            if (c.woman()) row(x, y + ROW * 4, "Chest " + c.chest() + "%", by -> set(c.chest(within(c.chest() + by * 5, 0, 100))));
            row(x, y + ROW * (c.woman() ? 5 : 4), of("Skin", c.skin(), DragonLookChoice.SKINS.length), by -> set(c.skin(round(c.skin(), by, DragonLookChoice.SKINS.length))));
        }
        y += ROW * 6 + 4;
        addRenderableWidget(Button.builder(Component.literal("Surprise me"), b -> set(DragonLookChoice.born(java.util.UUID.randomUUID(), c.woman()))).bounds(x, y, 73, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Original look"), b -> set(null)).bounds(x + 77, y, 73, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> {
            saved = true;
            PacketDistributor.sendToServer(new DragonLookPayload(dragon.getId(), now, false));
            onClose();
        }).bounds(x, y + ROW, 150, 20).build());
    }

    private void row(int x, int y, String label, java.util.function.IntConsumer change) {
        addRenderableWidget(Button.builder(Component.literal("<"), b -> change.accept(-1)).bounds(x, y, 20, 20).build());
        Button middle = Button.builder(Component.literal(label), b -> change.accept(1)).bounds(x + 22, y, 106, 20).build();
        addRenderableWidget(middle);
        addRenderableWidget(Button.builder(Component.literal(">"), b -> change.accept(1)).bounds(x + 130, y, 20, 20).build());
    }

    /** Vanilla blurs and dims everything behind a menu, which also dulled the preview. A plain see-through panel keeps it clear. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0x66101418);
        int x = width / 2 - 130, y = top();
        g.fill(x - 2, y - 2, x + 122, y + 152, 0xFF8FA0B2);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x = width / 2 - 130, y = top();
        g.drawCenteredString(font, title, width / 2, y - 14, 0xFFFFFF);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, y, x + 120, y + 150, 55, 0.0625f, mouseX, mouseY, dragon);
        int line = y + 157;
        for (var part : font.split(Component.literal("Hair and tail keep the dragon's own color"), 124)) {
            g.drawCenteredString(font, part, x + 60, line, 0xD0D0D0);
            line += 10;
        }
    }

    @Override
    public void tick() {
        if (dragon.isRemoved() || DragonLookHandler.person(dragon) == null) onClose();
    }

    @Override
    public void removed() {
        if (!saved) DragonLookChoice.write(dragon, before); // closed without Done
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
