import java.util.prefs.Preferences;

public class ScoreManager {

    private static final String PREF_KEY_SCORE = "echoLocationHighScore";
    private static final String PREF_KEY_LEVEL = "echoLocationHighestLevel";
    private static final String PREF_KEY_LEVEL_BEST_PREFIX = "echoLocationLvlBest_";

    private int score;
    private int levelStartScore; // snapshot at level entry, for display
    private int levelPings; // pings fired this level (first is free)
    private int levelTicks; // ticks elapsed this level

    // Constructor
    public ScoreManager() {
        reset();
    }

    // Run lifecycle
    /** Call when a brand-new game run starts. */
    public void reset() {
        score = 0;
        levelStartScore = 0;
        levelPings = 0;
        levelTicks = 0;
    }

    /** Call at the beginning of each level. */
    public void startLevel() {
        levelStartScore = score;
        levelPings = 0;
        levelTicks = 0;
    }

    /** Call once per game tick while PLAYING. */
    public void tick() {
        levelTicks++;
    }

    /** Call whenever the player fires a ping. */
    public void recordPing() {
        levelPings++;
    }

    /**
     * Immediately add bonus points (e.g. from a star pickup). Rounded to nearest
     * 10.
     */
    public void addBonus(int pts) {
        int rounded = roundTo10(pts);
        score += rounded;
        if (score > getHighScore()) {
            Preferences.userRoot().node("echoLocation").putInt(PREF_KEY_SCORE, score);
        }
    }

    /**
     * Call when the player completes a level.
     * Unlocks the next level, stores per-level best, and returns points earned.
     * All returned values are multiples of 10.
     */
    public int levelComplete(int completedLevelIndex) {
        int earned = 500;
        int timeBonus = Math.max(0, 10_000 - levelTicks);
        earned += timeBonus;
        int pingPenalty = Math.max(0, levelPings - 1) * 20;
        earned = Math.max(0, earned - pingPenalty);
        earned = roundTo10(earned); // round to multiple of 10
        score += earned;

        // Unlock next level (capped at last level index)
        int nextUnlocked = Math.min(completedLevelIndex + 1, DungeonLevel.LEVEL_COUNT - 1);
        if (nextUnlocked > getHighestUnlockedLevel()) {
            Preferences.userRoot().node("echoLocation").putInt(PREF_KEY_LEVEL, nextUnlocked);
        }

        // Persist per-level best score
        int levelEarned = score - levelStartScore;
        if (levelEarned > getLevelBestScore(completedLevelIndex)) {
            Preferences.userRoot().node("echoLocation")
                    .putInt(PREF_KEY_LEVEL_BEST_PREFIX + completedLevelIndex, levelEarned);
        }

        // Persist overall high score
        if (score > getHighScore()) {
            Preferences.userRoot().node("echoLocation").putInt(PREF_KEY_SCORE, score);
        }
        return earned;
    }

    // Accessors
    public int getScore() {
        return score;
    }

    public int getLevelPings() {
        return levelPings;
    }

    public int getLevelTicks() {
        return levelTicks;
    }

    public int getHighScore() {
        return Preferences.userRoot().node("echoLocation").getInt(PREF_KEY_SCORE, 0);
    }

    /**
     * Index of the highest level that is now unlocked (0 = Level 1 always
     * unlocked).
     */
    public int getHighestUnlockedLevel() {
        return Preferences.userRoot().node("echoLocation").getInt(PREF_KEY_LEVEL, 0);
    }

    /** Get the best score achieved on a specific level (0 if never completed). */
    public int getLevelBestScore(int levelIndex) {
        return Preferences.userRoot().node("echoLocation")
                .getInt(PREF_KEY_LEVEL_BEST_PREFIX + levelIndex, 0);
    }

    /** Wipe saved progress (call on a full restart if desired). */
    public void resetProgress() {
        Preferences.userRoot().node("echoLocation").putInt(PREF_KEY_LEVEL, 0);
    }

    /** Set the highest unlocked level (used when loading a player profile). */
    public void setHighestUnlockedLevel(int level) {
        Preferences.userRoot().node("echoLocation").putInt(PREF_KEY_LEVEL, level);
    }

    /** Wipe ALL saved data: high score + level progress + per-level bests. */
    public void resetAll() {
        Preferences prefs = Preferences.userRoot().node("echoLocation");
        prefs.putInt(PREF_KEY_SCORE, 0);
        prefs.putInt(PREF_KEY_LEVEL, 0);
        for (int i = 0; i < DungeonLevel.LEVEL_COUNT; i++) {
            prefs.remove(PREF_KEY_LEVEL_BEST_PREFIX + i);
        }
        score = 0;
        levelStartScore = 0;
        levelPings = 0;
        levelTicks = 0;
    }

    // Utility
    /** Round a value to the nearest multiple of 10. */
    private static int roundTo10(int value) {
        return ((value + 5) / 10) * 10;
    }
}
