package model;

import java.util.Properties;

import engine.Balance;

/**
 * Small data holders about one run: how it ended (GameResult), a line of the high-score table
 * (LeaderboardEntry) and a saved game (SaveSlot). No real behavior, so they share one file.
 */
public final class GameRecords {

    /** Holder class, no instances. */
    private GameRecords() {
    }

    /** Final numbers of a run, for the result screen and the leaderboard. partnerShip = P2's ship in co-op, else null. */
    public record GameResult(ShipType shipType, ShipType partnerShip, int score, int level, int kills, double playSeconds, boolean coop) {
    }

    /** One line of the high-score table. */
    public record LeaderboardEntry(String name, int score, int level, String shipName, String date) {

        /** One-line text form for the data file (fields split by '|'). */
        public String toLine() {
            return name.replace("|", "/") + "|" + score + "|" + level + "|" + shipName + "|" + date;
        }

        /** Parses one line back into an entry (null if broken). */
        public static LeaderboardEntry fromLine(String line) {
            String[] parts = line.split("\\|");
            if (parts.length < 5) {
                return null;
            }
            try {
                return new LeaderboardEntry(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), parts[3], parts[4]);
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    /**
     * Snapshot of a single-player run, taken from the pause menu.
     * Converts itself to/from Properties so it's easy to write to disk.
     */
    public static class SaveSlot {

        public ShipType shipType = ShipType.STANDARD;
        public int score;
        public int level = 1;
        public int nextBossScore = Balance.BOSS_BASE_STEP;
        public double maxHp;
        public double hp;
        public double atk;
        public double moveSpeed;
        public double fireInterval;
        public int defense;
        public int mana;
        public String[] skillNames = new String[3];
        public int[] skillLevels = new int[3];
        public String savedAt = "";

        /** Packs the save into Properties. */
        public Properties toProperties() {
            Properties p = new Properties();
            p.setProperty("ship", shipType.name());
            p.setProperty("score", String.valueOf(score));
            p.setProperty("level", String.valueOf(level));
            p.setProperty("nextBossScore", String.valueOf(nextBossScore));
            p.setProperty("maxHp", String.valueOf(maxHp));
            p.setProperty("hp", String.valueOf(hp));
            p.setProperty("atk", String.valueOf(atk));
            p.setProperty("moveSpeed", String.valueOf(moveSpeed));
            p.setProperty("fireInterval", String.valueOf(fireInterval));
            p.setProperty("defense", String.valueOf(defense));
            p.setProperty("mana", String.valueOf(mana));
            p.setProperty("savedAt", savedAt);
            for (int i = 0; i < skillNames.length; i++) {
                if (skillNames[i] != null) {
                    p.setProperty("skill" + i, skillNames[i]);
                    p.setProperty("skillLevel" + i, String.valueOf(skillLevels[i]));
                }
            }
            return p;
        }

        /** null if the properties are empty or broken. */
        public static SaveSlot fromProperties(Properties p) {
            if (p.isEmpty()) {
                return null;
            }
            try {
                SaveSlot s = new SaveSlot();
                s.shipType = ShipType.valueOf(p.getProperty("ship"));
                s.score = Integer.parseInt(p.getProperty("score"));
                s.level = Integer.parseInt(p.getProperty("level"));
                s.nextBossScore = Integer.parseInt(p.getProperty("nextBossScore"));
                s.maxHp = Double.parseDouble(p.getProperty("maxHp"));
                s.hp = Double.parseDouble(p.getProperty("hp"));
                s.atk = Double.parseDouble(p.getProperty("atk"));
                s.moveSpeed = Double.parseDouble(p.getProperty("moveSpeed"));
                s.fireInterval = Double.parseDouble(p.getProperty("fireInterval"));
                s.defense = Integer.parseInt(p.getProperty("defense"));
                s.mana = Integer.parseInt(p.getProperty("mana"));
                s.savedAt = p.getProperty("savedAt", "");
                for (int i = 0; i < s.skillNames.length; i++) {
                    s.skillNames[i] = p.getProperty("skill" + i);
                    s.skillLevels[i] = Integer.parseInt(p.getProperty("skillLevel" + i, "1"));
                }
                return s;
            } catch (RuntimeException e) {
                return null;
            }
        }

        /** One-line text for the slot buttons. */
        public String summary() {
            return shipType.displayName + " | Lv " + level + " | " + score + " pts | " + savedAt;
        }
    }
}
