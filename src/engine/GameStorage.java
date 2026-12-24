package engine;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

import model.GameRecords.LeaderboardEntry;
import model.GameRecords.SaveSlot;

/**
 * Everything that touches the disk: 3 save slots, top-10 leaderboard, and the small helpers that
 * read/write .properties in ~/.spacefx/ (settings and profile use those too).
 */
public class GameStorage {

    public static final int SLOT_COUNT = 3;
    private static final int MAX_LEADERBOARD_ENTRIES = 10;
    private static final String LEADERBOARD_FILE = "leaderboard.properties";
    private static final Path BASE_DIR = Path.of(System.getProperty("user.home"), ".spacefx");

    // ------------------------------------------------------- low-level files

    /** Reads a properties file (empty if it doesn't exist yet). */
    public static Properties loadFile(String fileName) {
        Properties props = new Properties();
        Path file = BASE_DIR.resolve(fileName);
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("[GameStorage] Could not read " + file + ": " + e.getMessage());
            }
        }
        return props;
    }

    /** Writes a properties file, creating the folder if needed. */
    public static void saveFile(String fileName, Properties props) {
        try {
            Files.createDirectories(BASE_DIR);
            try (OutputStream out = Files.newOutputStream(BASE_DIR.resolve(fileName))) {
                props.store(out, "SpaceFX data");
            }
        } catch (IOException e) {
            System.err.println("[GameStorage] Could not write " + fileName + ": " + e.getMessage());
        }
    }

    /** Does this file exist yet? */
    private static boolean fileExists(String fileName) {
        return Files.exists(BASE_DIR.resolve(fileName));
    }

    // ------------------------------------------------------------ save slots

    /** File name of a slot. */
    private static String slotFile(int slot) {
        return "save_" + (slot + 1) + ".properties";
    }

    /** Reads a slot (0-based). null if it's empty or damaged. */
    public SaveSlot readSave(int slot) {
        if (!fileExists(slotFile(slot))) {
            return null;
        }
        return SaveSlot.fromProperties(loadFile(slotFile(slot)));
    }

    /** Stamps the save with the time and writes it. */
    public void writeSave(int slot, SaveSlot data) {
        data.savedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm"));
        saveFile(slotFile(slot), data.toProperties());
    }

    /** Any slot filled? (enables the Continue button) */
    public boolean hasAnySave() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (readSave(i) != null) {
                return true;
            }
        }
        return false;
    }

    /** Newest save by timestamp text, for the Continue button. */
    public SaveSlot readLatestSave() {
        SaveSlot latest = null;
        for (int i = 0; i < SLOT_COUNT; i++) {
            SaveSlot candidate = readSave(i);
            if (candidate != null && (latest == null || candidate.savedAt.compareTo(latest.savedAt) > 0)) {
                latest = candidate;
            }
        }
        return latest;
    }

    // ----------------------------------------------------------- leaderboard

    /** Top scores, best first. */
    public List<LeaderboardEntry> loadLeaderboard() {
        Properties p = loadFile(LEADERBOARD_FILE);
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (int i = 0; i < MAX_LEADERBOARD_ENTRIES; i++) {
            String line = p.getProperty("entry" + i);
            if (line != null) {
                LeaderboardEntry entry = LeaderboardEntry.fromLine(line);
                if (entry != null) {
                    entries.add(entry);
                }
            }
        }
        entries.sort(Comparator.comparingInt(LeaderboardEntry::score).reversed());
        return entries;
    }

    /** Inserts a score, keeps only the top 10. */
    public void addLeaderboardEntry(LeaderboardEntry newEntry) {
        List<LeaderboardEntry> entries = loadLeaderboard();
        entries.add(newEntry);
        entries.sort(Comparator.comparingInt(LeaderboardEntry::score).reversed());

        Properties p = new Properties();
        for (int i = 0; i < Math.min(MAX_LEADERBOARD_ENTRIES, entries.size()); i++) {
            p.setProperty("entry" + i, entries.get(i).toLine());
        }
        saveFile(LEADERBOARD_FILE, p);
    }
}
