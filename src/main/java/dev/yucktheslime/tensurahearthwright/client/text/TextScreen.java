package dev.yucktheslime.tensurahearthwright.client.text;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.text.TextThreads;
import dev.yucktheslime.tensurahearthwright.modules.text.TextMode;
import dev.yucktheslime.tensurahearthwright.network.TextThreadPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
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
 * say. The buttons send that mod's own message, so its rules, waiting times and answers stay as they are. Free composition works without an add-on; failed delivery stays on the outgoing message, never as a made-up answer. Generic mode uses the native ready-made sentences. It is shown in the same phone, letter, crystal, mirror or book
 * as that mod's own pages: their pictures are read from that mod while it is installed and never copied.
 */
public final class TextScreen extends Screen {
    private static final String KEY = "text." + TensuraHearthwrightMod.MOD_ID + ".", THEIRS = "com.joelj.mcasocial.";
    /** What can be said at once; everything else is in that mod's own menu. */
    private static final List<String> SAY = List.of("amistad_saludar", "preguntar_dia", "chismear", "contar_anecdota", "dar_apoyo", "elogiar", "humor_contar_chiste");
    private static final int ROW = 15, GAP = 2, PAD = 2, HEAD = 25, WAIT = 2400;

    /** A picture of that mod with its size, how much of it is shown, where the messages and where the buttons go on it, and colors that fit. */
    private enum Look {
        PHONE("smartphone_ui", 256, 256, 156, 251, 11, 22, 134, 207, 0, 0xFF262D38, 0xFF2F7DE1, 0xFF323C4B, 0xFFF1F4F8, 0xFFFFFFFF, 0xFFB4C0CF),
        LETTER("carta_fondo", 512, 512, 166, 279, 14, 18, 132, 222, 0, 0xFFB08C5A, 0xFF8A5F36, 0xFFEBDCB8, 0xFF3A2A1A, 0xFFFFF6E0, 0xFF5E4426),
        CRYSTAL("crystal_ui", 512, 512, 161, 278, 12, 14, 134, 226, 0, 0xFF241A45, 0xFF6B3FC9, 0xFF2C2358, 0xFFF0E6FF, 0xFFFFFFFF, 0xFFB69BE6),
        MIRROR("magic_mirror_ui", 512, 512, 168, 290, 16, 20, 134, 224, 0, 0xFF3A3A34, 0xFF8C6A22, 0xFF3B444C, 0xFFF4EFE0, 0xFFFFFFFF, 0xFFD8C690),
        BOOK("grimoire", 384, 304, 384, 304, 208, 30, 142, 212, 36, 0xFFD9BE8C, 0xFF8E2F36, 0xFFFBF1D8, 0xFF35200F, 0xFFFFF3DC, 0xFF7C5A33);

        final ResourceLocation picture;
        final int tw, th, w, h, x, y, iw, ih, side, head, mine, theirs, ink, inkMine, quiet;

        /** side: where the left page begins, for the book; 0 when all is on one page. */
        Look(String picture, int tw, int th, int w, int h, int x, int y, int iw, int ih, int side, int head, int mine, int theirs, int ink, int inkMine, int quiet) {
            this.picture = ResourceLocation.fromNamespaceAndPath("mcasocial", "textures/gui/" + picture + ".png");
            this.tw = tw; this.th = th; this.w = w; this.h = h; this.x = x; this.y = y; this.iw = iw; this.ih = ih; this.side = side;
            this.head = head; this.mine = mine; this.theirs = theirs; this.ink = ink; this.inkMine = inkMine; this.quiet = quiet;
        }
    }

    private record Bubble(boolean mine, List<FormattedCharSequence> words, List<FormattedCharSequence> notice,
                          int width, long day, TextThreads.Delivery delivery) {
        int height() { return (words.size() + notice.size()) * 10 + 6 + (notice.isEmpty() ? 0 : 3); }
    }

    private static boolean pass;
    private final Screen before;
    private final UUID contact;
    /** That mod's own message that opened this, to open its menu with; null when an answer opened this. */
    private final Object packet;
    private final int entity;
    private int device;
    private String name;
    private boolean typing = true, typedWaiting;
    private int pollTicks;
    private TextMode.Status status = TextMode.Status.UNAVAILABLE;
    private List<TextThreads.Line> lines = List.of();
    private final List<Bubble> bubbles = new ArrayList<>();
    private int panelX, panelY, headX, left, top, wide, high, listTop, listBottom, full, scroll, waiting;
    private EditBox box;
    private String draft = "";
    private Look drawn;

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
        if (!got.asked() || typedWaiting) waiting = 0;
        typedWaiting = false;
        pollTicks = 0;
        if (!got.name().isBlank()) name = got.name();
        if (got.device() >= 0) device = got.device();
        lines = got.lines();
        boolean other = typing != got.typing() || got.device() >= 0 && look() != drawn;
        typing = got.typing();
        status = got.status();
        if (minecraft != null) { if (other) rebuildWidgets(); else wrap(); }
    }

    // ---- laying it out ----

    private Look look() { return Look.values()[Mth.clamp(device, 0, Look.values().length - 1)]; }

    @Override
    protected void init() {
        Look c = drawn = look();
        panelX = (width - c.w) / 2;
        panelY = Math.max(0, (height - c.h) / 2);
        left = panelX + c.x;
        top = panelY + c.y;
        wide = c.iw;
        high = Math.min(c.ih, height - top - 2);
        headX = c.side > 0 ? panelX + c.side : left;
        // Free text is always available unless the player deliberately chooses native Generic mode.
        List<String> say = typing ? List.of() : SAY;
        int count = say.size() + 1, across = typing ? 1 : 2, rows = (count + across - 1) / across;
        int each = (wide - 2 * PAD - (across - 1) * GAP) / across, bottom = top + high - 2, y = bottom - (rows + 1) * (ROW + GAP) + GAP;
        for (int i = 0; i < count; i++) {
            boolean more = i == say.size();
            String action = more ? "" : say.get(i);
            Row row = new Row(headX + PAD + i % across * (each + GAP), y + i / across * (ROW + GAP), each, Component.translatable(KEY + (more ? "more" : "button." + action)), b -> { if (more) menu(); else say(action); });
            addRenderableWidget(row);
        }
        addRenderableWidget(new Row(headX + PAD, y + rows * (ROW + GAP), wide - 2 * PAD,
            Component.translatable(KEY + (typing ? "switch.generic" : "switch.text")), b -> switchMode()));
        listBottom = c.side > 0 ? bottom : y - GAP - 1;
        box = null;
        if (typing) {
            listBottom -= ROW + GAP;
            box = new EditBox(font, left + PAD + 3, listBottom + 5, wide - 2 * PAD - 38, ROW - 5, Component.translatable(KEY + "type"));
            box.setBordered(false);
            box.setTextColor(c.ink & 0xFFFFFF);
            box.setMaxLength(TextThreadPayload.Ask.LONGEST);
            box.setHint(Component.translatable(KEY + "type").withStyle(s -> s.withColor(c.quiet & 0xFFFFFF)));
            box.setValue(draft);
            box.setResponder(s -> draft = s);
            addRenderableWidget(box);
            setInitialFocus(box);
            addRenderableWidget(new Row(left + wide - PAD - 32, listBottom + 1, 32, Component.translatable(KEY + "send"), b -> typed()));
        }
        listTop = c.side > 0 ? top : top + HEAD + 2;
        wrap();
    }

    private void wrap() {
        bubbles.clear();
        int most = Math.max(60, (wide - 2 * PAD) * 5 / 6);
        full = 4;
        for (TextThreads.Line line : lines) {
            List<FormattedCharSequence> words = font.split(line.text(), most - 10);
            List<FormattedCharSequence> notice = line.delivery().failed()
                ? font.split(Component.translatable(KEY + "delivery.failed"), most - 10)
                : line.delivery() == TextThreads.Delivery.SENDING
                    ? font.split(Component.translatable(KEY + "delivery.sending"), most - 10)
                    : List.of();
            int w = 0;
            for (FormattedCharSequence s : words) w = Math.max(w, font.width(s));
            for (FormattedCharSequence s : notice) w = Math.max(w, font.width(s));
            Bubble bubble = new Bubble(line.mine(), words, notice, w + 10, line.day(), line.delivery());
            bubbles.add(bubble);
            full += bubble.height() + 4;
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
        if (box == null || box.getValue().isBlank() || typedWaiting || status == TextMode.Status.PENDING) return;
        try {
            PacketDistributor.sendToServer(new TextThreadPayload.Ask(contact, box.getValue().strip(), TextMode.Request.TYPED));
            box.setValue("");
            typedWaiting = true;
            waiting = WAIT;
            wrap();
        } catch (RuntimeException e) {
            TensuraHearthwrightMod.LOGGER.warn("[Texts] message could not be submitted; draft retained", e);
        }
    }

    private void switchMode() {
        if (typedWaiting || status == TextMode.Status.PENDING) return;
        PacketDistributor.sendToServer(new TextThreadPayload.Ask(contact, "", typing ? TextMode.Request.GENERIC : TextMode.Request.TOI));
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
    public void tick() {
        if (waiting > 0 && --waiting == 0) { typedWaiting = false; wrap(); }
        if (status == TextMode.Status.PENDING && ++pollTicks >= 20) {
            pollTicks = 0;
            PacketDistributor.sendToServer(new TextThreadPayload.Ask(contact, "", TextMode.Request.POLL));
        }
    }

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
        RenderSystem.enableBlend();
        g.blit(c.picture, panelX, panelY, 0, 0, c.w, c.h, c.tw, c.th);
        RenderSystem.disableBlend();
        g.fill(headX, top, headX + wide, top + HEAD - 2, c.head);
        int text = headX + 5;
        if (minecraft.level != null && find() instanceof LivingEntity who) {
            float tall = who.getBbHeight();
            g.fill(headX + 2, top + 1, headX + 22, top + 21, c.quiet);
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, headX + 3, top + 2, headX + 21, top + 20, (int) (12 / Math.max(0.5f, tall * 0.3f)), who.getEyeHeight() - tall / 2f, headX + 12, top + 11, who);
            text = headX + 27;
        }
        g.drawString(font, font.plainSubstrByWidth(name, headX + wide - text - 2), text, top + 7, c.ink, false);
        if (box != null) g.fill(left + PAD, listBottom + 1, left + wide - PAD - 34, listBottom + 1 + ROW, c.theirs);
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
            int x = b.mine ? left + wide - PAD - b.width : left + PAD, h = b.height();
            int color = b.delivery.failed() ? 0xFF872D39 : b.mine ? c.mine : c.theirs;
            g.fill(x + 1, y, x + b.width - 1, y + h, color);
            g.fill(x, y + 1, x + b.width, y + h - 1, color);
            g.fill(b.mine ? x + b.width : x - 2, y + h - 4, b.mine ? x + b.width + 2 : x, y + h - 1, color);
            int ink = b.delivery.failed() ? 0xFFFFFFFF : b.mine ? c.inkMine : c.ink;
            for (int i = 0; i < b.words.size(); i++) g.drawString(font, b.words.get(i), x + 5, y + 4 + i * 10, ink, false);
            for (int i = 0; i < b.notice.size(); i++) g.drawString(font, b.notice.get(i), x + 5,
                y + 7 + (b.words.size() + i) * 10, b.delivery.failed() ? 0xFFFFBDC5 : ink, false);
            y += h + 4;
        }
        if (waiting > 0) g.drawString(font, Component.translatable(KEY + "waiting"), left + PAD, y + 1, c.quiet, false);
        else if (bubbles.isEmpty()) {
            g.drawWordWrap(font, Component.translatable(KEY + "none", name), left + 8, (listTop + listBottom) / 2 - 10, wide - 16, c.quiet);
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
            g.drawString(font, text, getX() + (getWidth() - font.width(text)) / 2, getY() + 4, on ? c.inkMine : c.ink, false);
        }
    }
}
