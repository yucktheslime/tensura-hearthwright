package dev.yucktheslime.tensurahearthwright.compat.ftb;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Properties;

/**
 * Puts our two chapters, world quests and side quests, into the quest book of FTB Quests: config/ftbquests/quests, where that mod keeps its own.
 * Chapters of others are never touched, and ours are left alone as soon as somebody has edited them. Nothing happens without FTB Quests.
 */
public final class QuestBook {
    private static final String[] CHAPTERS = {"chapters/hearthwright_world_quests.snbt", "chapters/hearthwright_side_quests.snbt"};
    private static final String LANG = "lang/en_us.snbt", MARK = "4857";

    private QuestBook() {}

    /** Before any world is opened. */
    public static void install() {
        if (!ModList.get().isLoaded("ftbquests")) return;
        try {
            install(FMLPaths.CONFIGDIR.get().resolve("ftbquests/quests"), FMLPaths.CONFIGDIR.get().resolve("tensura_hearthwright_quest_book.properties"));
        } catch (IOException | RuntimeException ex) {
            TensuraHearthwrightMod.LOGGER.warn("[Quest book] our chapters could not be written", ex);
        }
    }

    static void install(Path book, Path memory) throws IOException {
        Properties before = new Properties();
        if (Files.exists(memory)) try (var in = Files.newBufferedReader(memory)) { before.load(in); }
        Files.createDirectories(book.resolve("chapters"));
        Files.createDirectories(book.resolve("lang"));
        if (!Files.exists(book.resolve("data.snbt"))) Files.writeString(book.resolve("data.snbt"), "{\n\tversion: 13\n}\n"); // an empty book so far
        for (String name : CHAPTERS) {
            Path file = book.resolve(name);
            String text = ours(name);
            if (Files.exists(file) && !hash(Files.readString(file)).equals(before.getProperty(name))) continue; // edited, or already there from elsewhere
            Files.writeString(file, text);
            before.setProperty(name, hash(text));
        }
        words(book.resolve(LANG), before);
        try (var out = Files.newBufferedWriter(memory)) { before.store(out, "What Hearthwright wrote into the FTB quest book. A chapter that differs has been edited and stays as it is."); }
        TensuraHearthwrightMod.LOGGER.info("[Quest book] world quests and side quests are in {}", book);
    }

    /** The texts share one file with every other chapter. Ours all have ids that begin with 4857. */
    private static void words(Path file, Properties before) throws IOException {
        String mine = ours(LANG), lines = mine.substring(mine.indexOf('\n') + 1, mine.lastIndexOf('}'));
        String now = Files.exists(file) ? Files.readString(file) : "{\n}\n";
        if (hash(lines).equals(before.getProperty(LANG)) && now.contains("chapter." + MARK)) return;
        if (now.contains("." + MARK)) { // an older version of ours, one line for each text, unless the book was saved in the game
            StringBuilder rest = new StringBuilder();
            for (String line : now.split("\n", -1)) {
                String l = line.strip();
                boolean our = l.startsWith("quest." + MARK) || l.startsWith("task." + MARK) || l.startsWith("chapter." + MARK);
                if (our && l.endsWith("[")) return;
                if (!our) rest.append(line).append('\n');
            }
            now = rest.toString();
        }
        int end = now.lastIndexOf('}');
        if (end < 0) return;
        String head = now.substring(0, end).stripTrailing();
        Files.writeString(file, head + "\n" + lines + "}\n");
        before.setProperty(LANG, hash(lines));
    }

    private static String ours(String name) throws IOException {
        try (InputStream in = QuestBook.class.getResourceAsStream("/quest_book/" + name)) {
            if (in == null) throw new IOException("missing in the jar: " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String hash(String text) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
