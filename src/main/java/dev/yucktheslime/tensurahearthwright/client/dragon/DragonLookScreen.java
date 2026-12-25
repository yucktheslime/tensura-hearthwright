package dev.yucktheslime.tensurahearthwright.client.dragon;

import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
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
    private static final int ROW = 24;
    private final LivingEntity dragon;
    private final DragonLookChoice before;
    private DragonLookChoice now;
    private boolean saved;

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
    private DragonLookChoice shown() { return now != null ? now : (dragon instanceof TrueDragonEntity ours ? DragonHumanLook.of(ours.getSpecies()) : IafPersonRenderer.look(dragon)).asChoice(); }

    private void set(DragonLookChoice c) {
        now = c;
        DragonLookChoice.write(dragon, c);
        rebuildWidgets();
    }

    static <T> T step(List<T> all, T current, int by) { return all.get(Math.floorMod(Math.max(0, all.indexOf(current)) + by, all.size())); }

    static DragonLookChoice withBody(DragonLookChoice c, boolean woman) {
        return new DragonLookChoice(woman, DragonLookChoice.hair(woman).get(woman ? 15 : 1), DragonLookChoice.clothes(woman).get(0), c.skin());
    }

    static DragonLookChoice withSkin(DragonLookChoice c, int by) {
        int n = DragonLookChoice.SKINS.length + 1;
        return new DragonLookChoice(c.woman(), c.hair(), c.clothes(), Math.floorMod(c.skin() + 1 + by, n) - 1);
    }

    @Override
    protected void init() {
        int x = width / 2 + 10, y = Math.max(30, height / 2 - 70);
        DragonLookChoice c = shown();
        addRenderableWidget(Button.builder(Component.literal(c.woman() ? "Woman" : "Man"), b -> set(withBody(c, !c.woman()))).bounds(x, y, 150, 20).build());
        List<String> hair = DragonLookChoice.hair(c.woman()), clothes = DragonLookChoice.clothes(c.woman());
        row(x, y + ROW, "Hairstyle " + (hair.indexOf(c.hair()) + 1) + "/" + hair.size(),
                by -> set(new DragonLookChoice(c.woman(), step(hair, c.hair(), by), c.clothes(), c.skin())));
        row(x, y + ROW * 2, "Clothes " + (clothes.indexOf(c.clothes()) + 1) + "/" + clothes.size(),
                by -> set(new DragonLookChoice(c.woman(), c.hair(), step(clothes, c.clothes(), by), c.skin())));
        row(x, y + ROW * 3, c.skin() == DragonLookChoice.OWN_SKIN ? "Skin: its own" : "Skin " + (c.skin() + 1) + "/" + DragonLookChoice.SKINS.length, by -> set(withSkin(c, by)));
        addRenderableWidget(Button.builder(Component.literal("Original look"), b -> set(null)).bounds(x, y + ROW * 4 + 6, 73, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> {
            saved = true;
            PacketDistributor.sendToServer(new DragonLookPayload(dragon.getId(), now, false));
            onClose();
        }).bounds(x + 77, y + ROW * 4 + 6, 73, 20).build());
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
        int x = width / 2 - 130, y = Math.max(30, height / 2 - 70);
        g.fill(x - 2, y - 2, x + 122, y + 152, 0xFF8FA0B2);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x = width / 2 - 130, y = Math.max(30, height / 2 - 70);
        g.drawCenteredString(font, title, width / 2, y - 18, 0xFFFFFF);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x, y, x + 120, y + 150, 55, 0.0625f, mouseX, mouseY, dragon);
        g.drawCenteredString(font, Component.literal("Hair and horn colors come from the dragon"), width / 2, y + ROW * 6 + 14, 0xA0A0A0);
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
