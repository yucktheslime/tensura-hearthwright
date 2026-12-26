package dev.yucktheslime.tensurahearthwright.client.text;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.text.TextThreads;
import dev.yucktheslime.tensurahearthwright.network.TextThreadPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Messages with one person, for the phone, letter, crystal, mirror and book of MCA Social Expansion: what was written so far, and buttons for what to
 * say. The buttons send that mod's own message, so its rules, waiting times and answers stay as they are. A line to type in appears only when an
 * add-on can answer it. Everything is drawn here; no picture of that mod is used.
 */
public final class TextScreen extends Screen {
    private static final String KEY = "text." + TensuraHearthwrightMod.MOD_ID + ".", THEIRS = "com.joelj.mcasocial.";
    /** What can be said at once; everything else is in that mod's own menu. */
    private static final List<String> SAY = List.of("amistad_saludar", "preguntar_dia", "chismear", "contar_anecdota", "dar_apoyo", "elogiar", "humor_contar_chiste");
    private static final int ROW = 18, GAP = 3, PAD = 8, HEAD = 26, WAIT = 2400;

    /** Colors: frame, back, head, my words, their words, ink, ink on mine, quiet. */
    private enum Look {
        PHONE(0xFF0E1116, 0xFF1B2028, 0xFF262D38, 0xFF2F7DE1, 0xFF38414F, 0xFFF1F4F8, 0xFFFFFFFF, 0xFF93A0B2),
        LETTER(0xFF5B4128, 0xFFEADFC4, 0xFFD6C59F, 0xFFCDB98C, 0xFFF7F0DD, 0xFF3A2A1A, 0xFF33241A, 0xFF86704E),
        CRYSTAL(0xFF3B1D63, 0xFF1E1233, 0xFF33205A, 0xFF7A48D6, 0xFF3D2A66, 0xFFF0E6FF, 0xFFFFFFFF, 0xFFB69BE6),
        MIRROR(0xFF9A8248, 0xFF13262B, 0xFF1E3B43, 0xFF2C8A8F, 0xFF25464F, 0xFFE4F6F6, 0xFFFFFFFF, 0xFF8FC0C4),
        BOOK(0xFF3C2417, 0xFFE4D3AE, 0xFFC9AF7C, 0xFFB98F4E, 0xFFF3E8CC, 0xFF35200F, 0xFF2B190B, 0xFF7C6137);

        final int frame, back, head, mine, theirs, ink, inkMine, quiet;

        Look(int frame, int back, int head, int mine, int theirs, int ink, int inkMine, int quiet) {
            this.frame = frame; this.back = back; this.head = head; this.mine = mine; this.theirs = theirs; this.ink = ink; this.inkMine = inkMine; this.quiet = quiet;
        }
    }

    private record Bubble(boolean mine, List<FormattedCharSequence> words, int width, long day) {
        int height() { return words.size() * 10 + 6; }
    }

    private static boolean pass;
    private final Screen before;
    private final UUID contact;
    /** That mod's own message that opened this, to open its menu with; null when an answer opened this. */
    private final Object packet;
    private final int entity;
    private int device;
    private String name;
    private boolean typing;
    private List<TextThreads.Line> lines = List.of();
    private final List<Bubble> bubbles = new ArrayList<>();
    private int left, top, wide, high, listTop, listBottom, full, scroll, waiting;
    private EditBox box;
    private String draft = "";

    private TextScreen(Screen before, UUID contact, String name, int device, Object packet, int entity) {
        super(Component.literal(name));
        this.before = before;
        this.contact = contact;
        this.name = name;
        this.device = device;
        this.packet = packet;
        this.entity = entity;
    }

    // ---- opened by the other mod or by an answer ----

    /** True when the messages are shown instead of that mod's menu. */
    public static boolean instead(Object packet) {
        if (pass) return false;
        try {
            Class<?> c = packet.getClass();
            UUID contact = (UUID) c.getField("contactUuid").get(packet);
            if (contact == null || !c.getField("remoteContact").getBoolean(packet) || c.getField("isBaby").getBoolean(packet)) return false;
            Minecraft mc = Minecraft.getInstance();
            Screen before = mc.screen instanceof TextScreen open ? open.before : mc.screen;
            mc.setScreen(new TextScreen(before, contact, (String) c.getField("nombre").get(packet), c.getField("interfaceType").getInt(packet), packet, c.getField("entityId").getInt(packet)));
            PacketDistributor.sendToServer(new TextThreadPayload.Ask(contact, ""));
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            TensuraHearthwrightMod.LOGGER.warn("[Texts] the messages could not be opened, the other mod's menu is used", e);
            return false;
        }
    }

    public static void receive(TextThreadPayload got) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.screen instanceof TextScreen open && open.contact.equals(got.contact())) open.show(got);
        else if (got.asked()) return; // closed again meanwhile
        else if (mc.screen != null && mc.screen.getClass().getName().startsWith(THEIRS)) {
            TextScreen open = new TextScreen(mc.screen, got.contact(), got.name(), Math.max(0, got.device()), null, -1);
            open.show(got);
            mc.setScreen(open);
        } else if (!got.lines().isEmpty()) {
            SystemToast.add(mc.getToasts(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.translatable(KEY + "new", got.name()), got.lines().getLast().text());
        }
    }

    private void show(TextThreadPayload got) {
        if (!got.asked()) waiting = 0;
        if (!got.name().isBlank()) name = got.name();
        if (got.device() >= 0) device = got.device();
        lines = got.lines();
        boolean other = typing != got.typing();
        typing = got.typing();
        if (minecraft != null) { if (other) rebuildWidgets(); else wrap(); }
    }

    // ---- laying it out ----

    private Look look() { return Look.values()[Mth.clamp(device, 0, Look.values().length - 1)]; }

    @Override
    protected void init() {
        wide = Math.min(300, width - 12);
        high = Math.min(262, height - 12);
        left = (width - wide) / 2;
        top = (height - high) / 2;
        int count = SAY.size() + 1, across = wide >= 240 ? 2 : 1, rows = (count + across - 1) / across;
        if (rows * (ROW + GAP) > high / 2) { across = 2; rows = (count + 1) / 2; }
        int each = (wide - 2 * PAD - (across - 1) * GAP) / across, y = top + high - PAD - rows * (ROW + GAP) + GAP;
        for (int i = 0; i < count; i++) {
            boolean more = i == SAY.size();
            String action = more ? "" : SAY.get(i);
            Row row = new Row(left + PAD + i % across * (each + GAP), y + i / across * (ROW + GAP), each, Component.translatable(KEY + (more ? "more" : "button." + action)), b -> { if (more) menu(); else say(action); });
            addRenderableWidget(row);
        }
        listBottom = y - GAP - 2;
        box = null;
        if (typing) {
            listBottom -= ROW + GAP;
            box = new EditBox(font, left + PAD, listBottom + 4, wide - 2 * PAD - 44, ROW - 2, Component.translatable(KEY + "type"));
            box.setMaxLength(TextThreadPayload.Ask.LONGEST);
            box.setHint(Component.translatable(KEY + "type"));
            box.setValue(draft);
            box.setResponder(s -> draft = s);
            addRenderableWidget(box);
            addRenderableWidget(new Row(left + wide - PAD - 40, listBottom + 3, 40, Component.translatable(KEY + "send"), b -> typed()));
        }
        listTop = top + HEAD + 3;
        wrap();
    }

    private void wrap() {
        bubbles.clear();
        int most = Math.max(60, (wide - 2 * PAD) * 3 / 4);
        full = 4;
        for (TextThreads.Line line : lines) {
            List<FormattedCharSequence> words = font.split(line.text(), most - 10);
            int w = 0;
            for (FormattedCharSequence s : words) w = Math.max(w, font.width(s));
            bubbles.add(new Bubble(line.mine(), words, w + 10, line.day()));
            full += words.size() * 10 + 6 + 4;
        }
        long day = -1;
        for (Bubble b : bubbles) { if (b.day != day) full += 12; day = b.day; }
        if (waiting > 0) full += 14;
        scroll = Math.max(0, full - (listBottom - listTop)); // the newest words are at the bottom
    }

    // ---- saying something ----

    private void say(String action) {
        try {
            Object message = Class.forName(THEIRS + "network.ContactInteractPacket").getConstructor(UUID.class, String.class, int.class).newInstance(contact, action, device);
            PacketDistributor.sendToServer((CustomPacketPayload) message);
            waiting = WAIT;
            wrap();
        } catch (ReflectiveOperationException e) { TensuraHearthwrightMod.LOGGER.warn("[Texts] {} could not be sent", action, e); }
    }

    private void typed() {
        if (box == null || box.getValue().isBlank()) return;
        PacketDistributor.sendToServer(new TextThreadPayload.Ask(contact, box.getValue().strip()));
        box.setValue("");
        waiting = WAIT;
        wrap();
    }

    /** That mod's own menu, with everything else that can be said. */
    private void menu() {
        if (packet == null) { onClose(); return; }
        pass = true;
        try { Class.forName(THEIRS + "client.ClientScreenOpener").getMethod("open", packet.getClass()).invoke(null, packet); }
        catch (ReflectiveOperationException e) { TensuraHearthwrightMod.LOGGER.warn("[Texts] the other mod's menu could not be opened", e); }
        finally { pass = false; }
    }

    // ---- the usual ----

    @Override
    public void tick() { if (waiting > 0 && --waiting == 0) wrap(); }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (box != null && box.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) { typed(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double by) {
        scroll = Mth.clamp(scroll - (int) (by * 14), 0, Math.max(0, full - (listBottom - listTop)));
        return true;
    }

    @Override
    public void onClose() { minecraft.setScreen(before != null && before.getClass().getName().startsWith(THEIRS) ? before : null); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        Look c = look();
        g.fill(0, 0, width, height, 0x70000000);
        g.fill(left - 2, top - 2, left + wide + 2, top + high + 2, c.frame);
        g.fill(left, top, left + wide, top + high, c.back);
        g.fill(left, top, left + wide, top + HEAD, c.head);
        int text = left + PAD;
        if (minecraft.level != null && find() instanceof LivingEntity who) {
            g.fill(left + 5, top + 3, left + 25, top + 23, c.frame);
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + 6, top + 4, left + 24, top + 22, 22, who.getEyeHeight() - who.getBbHeight() / 2f, mouseX, mouseY, who);
            text = left + 31;
        }
        g.drawString(font, font.plainSubstrByWidth(name, wide / 2), text, top + 9, c.ink, false);
        Component what = Component.translatable(KEY + "device." + look().name().toLowerCase(java.util.Locale.ROOT));
        g.drawString(font, what, left + wide - PAD - font.width(what), top + 9, c.quiet, false);
        g.enableScissor(left, listTop, left + wide, listBottom);
        int y = listTop + 2 - scroll + Math.max(0, listBottom - listTop - full);
        long day = -1;
        for (Bubble b : bubbles) {
            if (b.day != day) {
                Component when = Component.translatable(KEY + "day", b.day);
                g.drawString(font, when, left + (wide - font.width(when)) / 2, y + 1, c.quiet, false);
                y += 12;
                day = b.day;
            }
            int x = b.mine ? left + wide - PAD - b.width : left + PAD, h = b.height(), color = b.mine ? c.mine : c.theirs;
            g.fill(x + 1, y, x + b.width - 1, y + h, color);
            g.fill(x, y + 1, x + b.width, y + h - 1, color);
            g.fill(b.mine ? x + b.width : x - 2, y + h - 4, b.mine ? x + b.width + 2 : x, y + h - 1, color);
            for (int i = 0; i < b.words.size(); i++) g.drawString(font, b.words.get(i), x + 5, y + 4 + i * 10, b.mine ? c.inkMine : c.ink, false);
            y += h + 4;
        }
        if (waiting > 0) g.drawString(font, Component.translatable(KEY + "waiting", name), left + PAD, y + 1, c.quiet, false);
        else if (bubbles.isEmpty()) {
            Component none = Component.translatable(KEY + "none", name);
            g.drawString(font, none, left + (wide - font.width(none)) / 2, (listTop + listBottom) / 2 - 4, c.quiet, false);
        }
        g.disableScissor();
    }

    private Entity find() {
        Entity e = entity >= 0 ? minecraft.level.getEntity(entity) : null;
        if (e != null && e.getUUID().equals(contact)) return e;
        for (Entity other : minecraft.level.entitiesForRendering()) if (other.getUUID().equals(contact)) return other;
        return null;
    }

    private final class Row extends Button {
        Row(int x, int y, int w, Component label, OnPress press) { super(x, y, w, ROW, label, press, DEFAULT_NARRATION); }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            Look c = look();
            boolean on = isHoveredOrFocused();
            g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), on ? c.mine : c.quiet);
            g.fill(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1, on ? c.mine : c.theirs);
            String text = font.plainSubstrByWidth(getMessage().getString(), getWidth() - 6);
            g.drawString(font, text, getX() + (getWidth() - font.width(text)) / 2, getY() + 5, on ? c.inkMine : c.ink, false);
        }
    }
}
