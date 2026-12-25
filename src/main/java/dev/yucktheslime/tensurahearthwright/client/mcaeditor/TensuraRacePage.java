package dev.yucktheslime.tensurahearthwright.client.mcaeditor;

import dev.yucktheslime.tensurahearthwright.mcaeditor.EditorText;
import dev.yucktheslime.tensurahearthwright.mcaeditor.RaceCatalog;
import dev.yucktheslime.tensurahearthwright.mcaeditor.RaceSelection;
import dev.yucktheslime.tensurahearthwright.mcaeditor.RaceSelectionRules;
import dev.yucktheslime.tensurahearthwright.mcaeditor.RowWindow;
import dev.yucktheslime.tensurahearthwright.mcaeditor.SlotSpec;
import dev.yucktheslime.tensurahearthwright.mcaeditor.TensuraEditorBackend;
import dev.yucktheslime.tensurahearthwright.mcaeditor.TensuraEditorBackends;
import dev.yucktheslime.tensurahearthwright.network.SetVillagerRacePayload;
import net.conczin.mca.client.gui.VillagerEditorScreen;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The "Tensura" tab of one open MCA villager editor: the unsaved choice and its widgets.
 * Like MCA's own pages, nothing is saved until MCA saves (Done); leaving with Escape drops the choice.
 */
public final class TensuraRacePage {
    /** Not used by MCA ("general", "body", ...) or A Trade of Immersion ("shape"). */
    public static final String PAGE_ID = "tensura_race";

    private static final int ROW = 22;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ARROW = 20;
    /** MCA's column width; its preview fills the same width to the left of the screen centre. */
    private static final int MAX_WIDTH = 175;
    private static final int NOTE_HEIGHT = 30;

    private final TensuraEditorBackend backend = TensuraEditorBackends.get();
    private final VillagerEditorScreen screen;
    private final UUID villagerId;
    private final boolean editingSelf;
    private final VillagerEntityMCA preview;
    private final VillagerEntityMCA visualization;

    /** What the villager has, or null while that is unknown. */
    private RaceSelection saved;
    /** Set together with {@link #saved}. */
    private RaceCatalog catalog;
    private RaceSelection draft = RaceSelection.NONE;
    private boolean touched;
    private boolean sent;
    private boolean previewWritten;
    private int scroll;
    private RowWindow window = RowWindow.of(0, 1, 0);

    public TensuraRacePage(VillagerEditorScreen screen, UUID villagerId, UUID playerId,
                           VillagerEntityMCA preview, VillagerEntityMCA visualization) {
        this.screen = screen;
        this.villagerId = villagerId;
        this.editingSelf = villagerId.equals(playerId);
        this.preview = preview;
        this.visualization = visualization;
    }

    /** MCA's destiny, comb, needle and limited screens extend the editor; they must stay as they are. */
    public static boolean supports(Object screen) {
        return screen.getClass() == VillagerEditorScreen.class;
    }

    public String[] withTab(String[] pages) {
        if ((!editingSelf && findVillager() == null) || Arrays.asList(pages).contains(PAGE_ID)) {
            return pages;
        }
        String[] more = Arrays.copyOf(pages, pages.length + 1);
        more[pages.length] = PAGE_ID;
        return more;
    }

    /** After MCA has rebuilt any page. MCA may have reloaded its preview villagers, so the parts are put back on them. */
    public void afterPageBuilt(String page, Consumer<AbstractWidget> add, Runnable rebuild) {
        if (!editingSelf) {
            loadSaved();
            refreshPreview();
        }
        if (PAGE_ID.equals(page)) {
            build(add, rebuild);
        }
    }

    /** After MCA has sent its own save, so the server already has the new age and gender when it checks ours. */
    public void afterMcaSave() {
        if (editingSelf || !touched) {
            return;
        }
        RaceSelection result = current();
        touched = false;
        draft = result;
        if (!result.equals(saved)) {
            saved = result;
            sent = true;
            PacketDistributor.sendToServer(new SetVillagerRacePayload(villagerId, result.race(), result.parts()));
        }
    }

    /** Mouse wheel over the part list. Returns true if it moved the list. */
    public boolean wheel(double mouseX, double mouseY, double amount, Runnable rebuild) {
        int step = amount > 0 ? -1 : 1;
        if (amount == 0 || mouseX < left() || mouseX > left() + width() || mouseY < top() || mouseY > bottom()
                || !window.canScroll(step)) {
            return false;
        }
        scroll = window.first() + step;
        rebuild.run();
        return true;
    }

    private void loadSaved() {
        VillagerEntityMCA villager = findVillager();
        if (villager == null) {
            return;
        }
        catalog = backend.catalog(villager);
        if (!touched && !sent) { // otherwise keep the player's choice; after sending, the synced copy may still be the old one
            saved = backend.read(villager);
            draft = saved;
        }
    }

    /** The choice as it would be saved: beards vanish for anyone but an adult man, and come back if switched back. */
    private RaceSelection current() {
        return touched ? RaceSelectionRules.normalize(draft, catalog, allowsBeard()) : draft;
    }

    private boolean allowsBeard() {
        return backend.allowsBeard(preview);
    }

    private void refreshPreview() {
        RaceSelection now = current();
        if (now.isNone() && !previewWritten) {
            return; // a plain MCA villager stays completely untouched
        }
        VillagerEntityMCA source = findVillager();
        if (source == null) {
            return;
        }
        previewWritten = true;
        backend.preview(preview, source, now);
        backend.preview(visualization, source, now);
    }

    private void change(RaceSelection next) {
        draft = next;
        touched = true;
        refreshPreview();
    }

    private void build(Consumer<AbstractWidget> add, Runnable rebuild) {
        window = RowWindow.of(0, 1, 0);
        if (editingSelf) {
            addNote(add, top(), EditorText.text("self"));
            return;
        }
        if (saved == null) {
            addNote(add, top(), EditorText.text("not_loaded"));
            return;
        }

        int y = top();
        addSelector(add, y, EditorText.text("race"), EditorText.text("row", EditorText.text("race"), EditorText.race(draft.race())), true,
                step -> {
                    RaceSelection next = new RaceSelection(RaceSelectionRules.cycleRace(catalog, draft.race(), step), draft.parts());
                    // Pass allowsBeard=true so a beard is only hidden, not forgotten, while the villager is not an adult man.
                    change(RaceSelectionRules.normalize(next, catalog, true));
                    scroll = 0;
                    rebuild.run();
                });
        y += ROW;

        int noteY = bottom() - ROW - NOTE_HEIGHT;
        List<SlotSpec> slots = catalog.slots(draft);
        window = RowWindow.of(slots.size(), (noteY - y) / ROW, scroll);
        scroll = window.first();
        for (SlotSpec slot : slots.subList(window.first(), window.first() + window.count())) {
            addSlotRow(add, y, slot, rebuild);
            y += ROW;
        }
        if (window.scrolls()) {
            addScrollRow(add, y, rebuild);
        }

        addNote(add, noteY, EditorText.text(draft.isNone() ? "note_none" : "note_race"));
        Button undo = Button.builder(EditorText.text("undo"), b -> {
            draft = saved;
            touched = false;
            refreshPreview();
            rebuild.run();
        }).bounds(left(), bottom() - BUTTON_HEIGHT, width(), BUTTON_HEIGHT).build();
        add.accept(undo);
    }

    private void addSlotRow(Consumer<AbstractWidget> add, int y, SlotSpec slot, Runnable rebuild) {
        boolean blocked = slot.adultMaleOnly() && !allowsBeard();
        Button[] value = new Button[1];
        value[0] = addSelector(add, y, EditorText.slot(slot.id()), slotLabel(slot, blocked), !blocked, step -> {
            RaceSelection next = draft.withPart(slot.id(), RaceSelectionRules.cyclePart(slot, draft, step));
            if (slot.id().equals(SlotSpec.SUBTYPE)) { // another animal has other ears and tails
                change(RaceSelectionRules.normalize(next, catalog, true));
                rebuild.run();
                return;
            }
            change(next);
            value[0].setMessage(slotLabel(slot, false)); // in place, so keyboard focus is kept
        });
    }

    private Component slotLabel(SlotSpec slot, boolean blocked) {
        Component value = blocked ? EditorText.text("adult_male_only") : EditorText.part(slot.id(), RaceSelectionRules.shownPart(slot, draft));
        return EditorText.text("row", EditorText.slot(slot.id()), value);
    }

    /** One row: previous, current value (click for next), next. Returns the value button. */
    private Button addSelector(Consumer<AbstractWidget> add, int y, Component name, Component label, boolean enabled, IntConsumer onStep) {
        int x = left();
        Button previous = Button.builder(Component.literal("<"), b -> onStep.accept(-1))
                .bounds(x, y, ARROW, BUTTON_HEIGHT).tooltip(Tooltip.create(EditorText.text("previous", name))).build();
        Button value = Button.builder(label, b -> onStep.accept(1))
                .bounds(x + ARROW, y, width() - 2 * ARROW, BUTTON_HEIGHT).build();
        Button next = Button.builder(Component.literal(">"), b -> onStep.accept(1))
                .bounds(x + width() - ARROW, y, ARROW, BUTTON_HEIGHT).tooltip(Tooltip.create(EditorText.text("next", name))).build();
        for (Button button : List.of(previous, value, next)) {
            button.active = enabled;
            add.accept(button);
        }
        return value;
    }

    private void addScrollRow(Consumer<AbstractWidget> add, int y, Runnable rebuild) {
        int half = width() / 2;
        for (int step : new int[]{-1, 1}) {
            Component label = step < 0
                    ? EditorText.text("scroll_up", window.first() + 1, window.first() + window.count(), window.total())
                    : EditorText.text("scroll_down");
            Button button = Button.builder(label, b -> {
                scroll = window.first() + step;
                rebuild.run();
            }).bounds(step < 0 ? left() : left() + half, y, step < 0 ? half : width() - half, BUTTON_HEIGHT).build();
            button.active = window.canScroll(step);
            add.accept(button);
        }
    }

    private void addNote(Consumer<AbstractWidget> add, int y, Component text) {
        add.accept(new MultiLineTextWidget(left(), y, text, Minecraft.getInstance().font).setMaxWidth(width()));
    }

    private int left() {
        return screen.width / 2;
    }

    /** MCA's fixed 175 runs off a 320 wide screen (the smallest GUI); this does not. */
    private int width() {
        return Math.min(MAX_WIDTH, screen.width / 2 - 4);
    }

    private int top() {
        return screen.height / 2 - 80;
    }

    private int bottom() {
        return Math.min(screen.height / 2 + 118, screen.height - 2);
    }

    private VillagerEntityMCA findVillager() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (villagerId.equals(entity.getUUID())) {
                return entity instanceof VillagerEntityMCA villager && backend.manages(villager) ? villager : null;
            }
        }
        return null;
    }
}

