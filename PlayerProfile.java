import java.util.prefs.Preferences;
import java.util.ArrayList;
import java.util.List;

public class PlayerProfile {

    private static final String NODE = "echoLocationPlayers";
    private static final int MAX_PROFILES = 20;

    // Preference key prefixes
    private static final String KEY_COUNT = "profileCount";
    private static final String KEY_NAME = "p_name_";
    private static final String KEY_LEVEL = "p_level_";
    private static final String KEY_COMPLETED = "p_completed_";
    private static final String KEY_SCORE = "p_score_";
    private static final String KEY_HIGHSCORE = "p_highscore_";
    private static final String KEY_TIMESTAMP = "p_time_";
    private static final String KEY_LEVEL_BEST = "p_lvlbest_";
    private static final String KEY_ACTIVE = "activeProfile";

    // Data class
    public static class Profile {
        public final int id; // internal slot index (0-based)
        public final String name;
        public int highestLevel; // highest unlocked level index
        public int levelsCompleted; // total levels completed
        public int totalScore; // cumulative score
        public int highScore; // best single-run score
        public long lastPlayed; // System.currentTimeMillis()

        public Profile(int id, String name, int highestLevel, int levelsCompleted,
                int totalScore, int highScore, long lastPlayed) {
            this.id = id;
            this.name = name;
            this.highestLevel = highestLevel;
            this.levelsCompleted = levelsCompleted;
            this.totalScore = totalScore;
            this.highScore = highScore;
            this.lastPlayed = lastPlayed;
        }
    }

    // Public API
    /** Load all saved profiles, sorted by last-played (most recent first). */
    public static List<Profile> loadAll() {
        Preferences prefs = Preferences.userRoot().node(NODE);
        int count = prefs.getInt(KEY_COUNT, 0);
        List<Profile> profiles = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String name = prefs.get(KEY_NAME + i, "");
            if (!name.isEmpty()) {
                profiles.add(new Profile(
                        i,
                        name,
                        prefs.getInt(KEY_LEVEL + i, 0),
                        prefs.getInt(KEY_COMPLETED + i, 0),
                        prefs.getInt(KEY_SCORE + i, 0),
                        prefs.getInt(KEY_HIGHSCORE + i, 0),
                        prefs.getLong(KEY_TIMESTAMP + i, 0)));
            }
        }
        // Sort by last played (most recent first)
        profiles.sort((a, b) -> Long.compare(b.lastPlayed, a.lastPlayed));
        return profiles;
    }

    /**
     * Create a new profile with the given name. Returns the profile, or null if max
     * reached.
     */
    public static Profile createProfile(String name) {
        if (name == null || name.isBlank())
            return null;
        String trimmed = name.trim();
        if (trimmed.length() > 12)
            trimmed = trimmed.substring(0, 12);

        Preferences prefs = Preferences.userRoot().node(NODE);
        int count = prefs.getInt(KEY_COUNT, 0);

        // Check for duplicate name (case-insensitive)
        for (int i = 0; i < count; i++) {
            String existing = prefs.get(KEY_NAME + i, "");
            if (existing.equalsIgnoreCase(trimmed)) {
                // Return existing profile instead
                return new Profile(
                        i, existing,
                        prefs.getInt(KEY_LEVEL + i, 0),
                        prefs.getInt(KEY_COMPLETED + i, 0),
                        prefs.getInt(KEY_SCORE + i, 0),
                        prefs.getInt(KEY_HIGHSCORE + i, 0),
                        prefs.getLong(KEY_TIMESTAMP + i, 0));
            }
        }

        if (count >= MAX_PROFILES)
            return null;

        int slot = count;
        prefs.put(KEY_NAME + slot, trimmed);
        prefs.putInt(KEY_LEVEL + slot, 0);
        prefs.putInt(KEY_COMPLETED + slot, 0);
        prefs.putInt(KEY_SCORE + slot, 0);
        prefs.putInt(KEY_HIGHSCORE + slot, 0);
        prefs.putLong(KEY_TIMESTAMP + slot, System.currentTimeMillis());
        prefs.putInt(KEY_COUNT, count + 1);

        return new Profile(slot, trimmed, 0, 0, 0, 0, System.currentTimeMillis());
    }

    /** Update a profile's progress after completing a level. */
    public static void updateProgress(int profileId, int highestLevel, int levelsCompleted,
            int currentRunScore) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        String name = prefs.get(KEY_NAME + profileId, "");
        if (name.isEmpty())
            return;

        int storedLevel = prefs.getInt(KEY_LEVEL + profileId, 0);
        if (highestLevel > storedLevel) {
            prefs.putInt(KEY_LEVEL + profileId, highestLevel);
        }

        int storedCompleted = prefs.getInt(KEY_COMPLETED + profileId, 0);
        if (levelsCompleted > storedCompleted) {
            prefs.putInt(KEY_COMPLETED + profileId, levelsCompleted);
        }

        // Update total score (add the current run score)
        int total = prefs.getInt(KEY_SCORE + profileId, 0);
        prefs.putInt(KEY_SCORE + profileId, total + currentRunScore);

        // Update high score if current run is better
        int high = prefs.getInt(KEY_HIGHSCORE + profileId, 0);
        if (currentRunScore > high) {
            prefs.putInt(KEY_HIGHSCORE + profileId, currentRunScore);
        }

        prefs.putLong(KEY_TIMESTAMP + profileId, System.currentTimeMillis());
    }

    /** Get a profile's highest unlocked level. */
    public static int getHighestLevel(int profileId) {
        return Preferences.userRoot().node(NODE).getInt(KEY_LEVEL + profileId, 0);
    }

    /** Update only the highest unlocked level for a profile. */
    public static void setHighestLevel(int profileId, int level) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        int current = prefs.getInt(KEY_LEVEL + profileId, 0);
        if (level > current) {
            prefs.putInt(KEY_LEVEL + profileId, level);
        }
        prefs.putLong(KEY_TIMESTAMP + profileId, System.currentTimeMillis());
    }

    /** Update the per-level best score for a profile. */
    public static void setLevelBest(int profileId, int levelIndex, int score) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        int current = prefs.getInt(KEY_LEVEL_BEST + profileId + "_" + levelIndex, 0);
        if (score > current) {
            prefs.putInt(KEY_LEVEL_BEST + profileId + "_" + levelIndex, score);
        }
    }

    /** Get the per-level best score for a profile. */
    public static int getLevelBest(int profileId, int levelIndex) {
        return Preferences.userRoot().node(NODE)
                .getInt(KEY_LEVEL_BEST + profileId + "_" + levelIndex, 0);
    }

    /** Increment levels completed count. */
    public static void incrementCompleted(int profileId) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        int current = prefs.getInt(KEY_COMPLETED + profileId, 0);
        prefs.putInt(KEY_COMPLETED + profileId, current + 1);
        prefs.putLong(KEY_TIMESTAMP + profileId, System.currentTimeMillis());
    }

    /** Update high score if better than stored. */
    public static void updateHighScore(int profileId, int score) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        int current = prefs.getInt(KEY_HIGHSCORE + profileId, 0);
        if (score > current) {
            prefs.putInt(KEY_HIGHSCORE + profileId, score);
        }
    }

    /** Touch last-played timestamp. */
    public static void touch(int profileId) {
        Preferences.userRoot().node(NODE)
                .putLong(KEY_TIMESTAMP + profileId, System.currentTimeMillis());
    }

    /** Load a single profile by ID. Returns null if not found. */
    public static Profile load(int profileId) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        String name = prefs.get(KEY_NAME + profileId, "");
        if (name.isEmpty())
            return null;
        return new Profile(
                profileId, name,
                prefs.getInt(KEY_LEVEL + profileId, 0),
                prefs.getInt(KEY_COMPLETED + profileId, 0),
                prefs.getInt(KEY_SCORE + profileId, 0),
                prefs.getInt(KEY_HIGHSCORE + profileId, 0),
                prefs.getLong(KEY_TIMESTAMP + profileId, 0));
    }

    /** Delete a profile by id, compacting remaining slots. */
    public static void deleteProfile(int profileId) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        int count = prefs.getInt(KEY_COUNT, 0);

        // Remove all keys for this profile
        prefs.remove(KEY_NAME + profileId);
        prefs.remove(KEY_LEVEL + profileId);
        prefs.remove(KEY_COMPLETED + profileId);
        prefs.remove(KEY_SCORE + profileId);
        prefs.remove(KEY_HIGHSCORE + profileId);
        prefs.remove(KEY_TIMESTAMP + profileId);
        for (int lv = 0; lv < DungeonLevel.LEVEL_COUNT; lv++) {
            prefs.remove(KEY_LEVEL_BEST + profileId + "_" + lv);
        }

        // Compact: shift all profiles above this slot down by 1
        for (int i = profileId; i < count - 1; i++) {
            prefs.put(KEY_NAME + i, prefs.get(KEY_NAME + (i + 1), ""));
            prefs.putInt(KEY_LEVEL + i, prefs.getInt(KEY_LEVEL + (i + 1), 0));
            prefs.putInt(KEY_COMPLETED + i, prefs.getInt(KEY_COMPLETED + (i + 1), 0));
            prefs.putInt(KEY_SCORE + i, prefs.getInt(KEY_SCORE + (i + 1), 0));
            prefs.putInt(KEY_HIGHSCORE + i, prefs.getInt(KEY_HIGHSCORE + (i + 1), 0));
            prefs.putLong(KEY_TIMESTAMP + i, prefs.getLong(KEY_TIMESTAMP + (i + 1), 0));
            for (int lv = 0; lv < DungeonLevel.LEVEL_COUNT; lv++) {
                int best = prefs.getInt(KEY_LEVEL_BEST + (i + 1) + "_" + lv, 0);
                if (best > 0)
                    prefs.putInt(KEY_LEVEL_BEST + i + "_" + lv, best);
                else
                    prefs.remove(KEY_LEVEL_BEST + i + "_" + lv);
            }
        }

        // Clean up the last slot (now a duplicate)
        int last = count - 1;
        if (last >= 0) {
            prefs.remove(KEY_NAME + last);
            prefs.remove(KEY_LEVEL + last);
            prefs.remove(KEY_COMPLETED + last);
            prefs.remove(KEY_SCORE + last);
            prefs.remove(KEY_HIGHSCORE + last);
            prefs.remove(KEY_TIMESTAMP + last);
            for (int lv = 0; lv < DungeonLevel.LEVEL_COUNT; lv++) {
                prefs.remove(KEY_LEVEL_BEST + last + "_" + lv);
            }
        }

        prefs.putInt(KEY_COUNT, Math.max(0, count - 1));
    }

    /** Save / set the active profile index. */
    public static void setActiveProfile(int profileId) {
        Preferences.userRoot().node(NODE).putInt(KEY_ACTIVE, profileId);
    }

    /** Get the active profile index (-1 if none). */
    public static int getActiveProfileId() {
        return Preferences.userRoot().node(NODE).getInt(KEY_ACTIVE, -1);
    }

    /** Get total number of profiles. */
    public static int getProfileCount() {
        return Preferences.userRoot().node(NODE).getInt(KEY_COUNT, 0);
    }

    /** Check if any profile has made any progress. */
    public static boolean hasAnyProgress() {
        List<Profile> profiles = loadAll();
        for (Profile p : profiles) {
            if (p.highestLevel > 0 || p.levelsCompleted > 0 || p.highScore > 0 || p.totalScore > 0) {
                return true;
            }
        }
        return false;
    }

    /** Reset a specific profile's progress (levels and scores) to 0. */
    public static void resetProgress(int profileId) {
        Preferences prefs = Preferences.userRoot().node(NODE);
        prefs.putInt(KEY_LEVEL + profileId, 0);
        prefs.putInt(KEY_COMPLETED + profileId, 0);
        prefs.putInt(KEY_SCORE + profileId, 0);
        prefs.putInt(KEY_HIGHSCORE + profileId, 0);
        for (int lv = 0; lv < DungeonLevel.LEVEL_COUNT; lv++) {
            prefs.remove(KEY_LEVEL_BEST + profileId + "_" + lv);
        }
        prefs.putLong(KEY_TIMESTAMP + profileId, System.currentTimeMillis());
    }

    /** Clear all profile data. */
    public static void clearAll() {
        Preferences prefs = Preferences.userRoot().node(NODE);
        try {
            // Clear all possible slots up to MAX_PROFILES to ensure no lingering data
            for (int i = 0; i < MAX_PROFILES; i++) {
                prefs.remove(KEY_NAME + i);
                prefs.remove(KEY_LEVEL + i);
                prefs.remove(KEY_COMPLETED + i);
                prefs.remove(KEY_SCORE + i);
                prefs.remove(KEY_HIGHSCORE + i);
                prefs.remove(KEY_TIMESTAMP + i);
                for (int lv = 0; lv < 10; lv++) {
                    prefs.remove(KEY_LEVEL_BEST + i + "_" + lv);
                }
            }
            prefs.clear(); // Wipe everything else in this node
            prefs.putInt(KEY_COUNT, 0);
            prefs.remove(KEY_ACTIVE);
            prefs.flush();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
