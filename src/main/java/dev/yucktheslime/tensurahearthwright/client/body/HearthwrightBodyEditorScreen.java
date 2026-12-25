package dev.yucktheslime.tensurahearthwright.client.body;

import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightDirectSliders;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightEditorCategories;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightMorphState;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.network.SyncHearthwrightBodyPayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * In-game 6-category Hearthwright Body Editor Screen:
 * - 3 independent model choices: OG MCA, TOI (when installed), Hearthwright
 * - 6 ordered categories: Bust, Chest, Body, Hips, Thighs, Legs
 * - All 12 shape controls direct integers 1..500 (no named presets)
 * - Thighs <-> Legs link (default 100%) and Overall proportion link (default 0%)
 */
public final class HearthwrightBodyEditorScreen extends Screen {
    private final LivingEntity target;
    private HearthwrightBodyData working;
    private int selectedCategory = 0;

    public HearthwrightBodyEditorScreen(LivingEntity target) {
        super(Component.literal("Hearthwright Body Editor"));
        this.target = target;
        this.working = target.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())
                ? target.getData(ModAttachments.HEARTHWRIGHT_BODY.get())
                : HearthwrightBodyData.DEFAULT;
    }

    @Override
    protected void init() {
        clearWidgets();
        int panelW = Math.min(380, this.width - 24);
        int left = (this.width - panelW) / 2;
        int top = 28;

        // Top controls: 3-mode selector + OutfitFit + Save
        int btnW = (panelW - 12) / 3;
        addRenderableWidget(Button.builder(Component.literal("Mode: " + modeLabel(working.mode())), b -> {
            working = working.withMode(nextMode(working.mode()));
            applyLive();
            rebuildWidgets();
        }).bounds(left, top, btnW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Fit: " + working.outfitFit().name()), b -> {
            HearthwrightMorphState.OutfitFit[] fits = HearthwrightMorphState.OutfitFit.values();
            HearthwrightMorphState.OutfitFit next = fits[(working.outfitFit().ordinal() + 1) % fits.length];
            working = working.withOutfitFit(next);
            applyLive();
            rebuildWidgets();
        }).bounds(left + btnW + 6, top, btnW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Save & Close"), b -> {
            saveAndClose();
        }).bounds(left + (btnW + 6) * 2, top, btnW, 20).build());

        // 6 Category Tabs
        List<HearthwrightEditorCategories.Category> cats = HearthwrightEditorCategories.CATEGORIES;
        int tabY = top + 26;
        int tabW = (panelW - (cats.size() - 1) * 4) / cats.size();
        for (int i = 0; i < cats.size(); i++) {
            final int idx = i;
            String title = (i == selectedCategory ? "> " : "") + cats.get(i).title();
            addRenderableWidget(Button.builder(Component.literal(title), b -> {
                selectedCategory = idx;
                rebuildWidgets();
            }).bounds(left + i * (tabW + 4), tabY, tabW, 18).build());
        }

        // Category Sliders (1..500 direct integers)
        HearthwrightEditorCategories.Category activeCat = cats.get(selectedCategory);
        int sliderY = tabY + 28;
        for (var entry : activeCat.controls()) {
            int val = working.sliders().get(entry.axis());
            addRenderableWidget(new IntRangeSlider(
                    left, sliderY, panelW, 20,
                    entry.label(), HearthwrightDirectSliders.MIN, HearthwrightDirectSliders.MAX, val,
                    newVal -> {
                        working = working.withSliders(working.sliders().set(entry.axis(), newVal));
                        applyLive();
                    }
            ));
            sliderY += 28;
        }

        // Bottom Linking Controls (Thighs <-> Legs 100% default, Overall link 0% default)
        int linkY = Math.max(sliderY + 10, this.height - 64);
        int halfW = (panelW - 8) / 2;
        addRenderableWidget(new IntRangeSlider(
                left, linkY, halfW, 20,
                "Thighs <-> Legs %", 0, 100, working.sliders().legLinkPercent(),
                newVal -> {
                    working = working.withSliders(working.sliders().withLegLink(newVal));
                    applyLive();
                }
        ));
        addRenderableWidget(new IntRangeSlider(
                left + halfW + 8, linkY, halfW, 20,
                "Overall Link %", 0, 100, working.sliders().linkPercent(),
                newVal -> {
                    working = working.withSliders(working.sliders().withLink(newVal));
                    applyLive();
                }
        ));
    }

    private void applyLive() {
        target.setData(ModAttachments.HEARTHWRIGHT_BODY.get(), working);
    }

    private void saveAndClose() {
        applyLive();
        PacketDistributor.sendToServer(new SyncHearthwrightBodyPayload(target.getId(), working));
        onClose();
    }

    private static HearthwrightBodyProfile.Mode nextMode(HearthwrightBodyProfile.Mode current) {
        boolean toi = ModCompat.isToiLoaded();
        return switch (current) {
            case OG_MCA -> toi ? HearthwrightBodyProfile.Mode.TRADE_OF_IMMERSION : HearthwrightBodyProfile.Mode.HEARTHWRIGHT;
            case TRADE_OF_IMMERSION -> HearthwrightBodyProfile.Mode.HEARTHWRIGHT;
            case HEARTHWRIGHT -> HearthwrightBodyProfile.Mode.OG_MCA;
        };
    }

    private static String modeLabel(HearthwrightBodyProfile.Mode mode) {
        return switch (mode) {
            case OG_MCA -> "OG MCA";
            case TRADE_OF_IMMERSION -> "TOI";
            case HEARTHWRIGHT -> "Hearthwright";
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xE6F2F2);
        graphics.drawCenteredString(this.font,
                Component.literal("1-500 (100 = 1x, 200 = 2x, 250 = 2.5x, 500 = 5x)"),
                this.width / 2, this.height - 18, 0x9BB0B5);
    }

    private static final class IntRangeSlider extends AbstractSliderButton {
        private final String label;
        private final int min;
        private final int max;
        private final java.util.function.IntConsumer onChange;

        IntRangeSlider(int x, int y, int w, int h, String label, int min, int max, int initial,
                       java.util.function.IntConsumer onChange) {
            super(x, y, w, h, Component.empty(), (initial - min) / (double) Math.max(1, max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.onChange = onChange;
            updateMessage();
        }

        private int currentInt() {
            return min + (int) Math.round(this.value * (max - min));
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(label + ": " + currentInt()));
        }

        @Override
        protected void applyValue() {
            onChange.accept(currentInt());
        }
    }
}
