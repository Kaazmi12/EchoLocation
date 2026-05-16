import java.util.*;

public class DungeonLevel {

    public static final int LEVEL_COUNT = 6;

    // Private data
    private final int[][] grid;
    private final List<Obstacle> allObstacles; // Wall + Spike + MovingGhost
    private int playerStartX, playerStartY;
    private int exitX, exitY;

    // Constructor (private – use factory)
    private DungeonLevel(int[][] grid, List<MovingGhost> ghosts) {
        this.grid = grid;
        this.allObstacles = new ArrayList<>();

        // Parse grid to build Obstacle list and record special tile coords
        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                switch (grid[row][col]) {
                    case 1 -> allObstacles.add(new Wall(col, row));
                    case 2 -> allObstacles.add(new Spike(col, row));
                    case 4 -> {
                        playerStartX = col;
                        playerStartY = row;
                    }
                    case 5 -> {
                        exitX = col;
                        exitY = row;
                    }
                }
            }
        }
        allObstacles.addAll(ghosts);
    }

    // Factory
    public static DungeonLevel createLevel(int levelIndex) {
        return switch (levelIndex) {
            case 0 -> buildLevel1();
            case 1 -> buildLevel2();
            case 2 -> buildLevel3();
            case 3 -> buildLevel4();
            case 4 -> buildLevel5();
            case 5 -> buildLevel6();
            default -> buildLevel1();
        };
    }

    // Level 1: Open dungeon with rooms and corridors
    // Player (P) at col 1, row 1. Exit (E) at col 18, row 11.
    // Two ghosts patrol open corridors.
    // Central walled room with inner spike.
    private static DungeonLevel buildLevel1() {
        int[][] g = {
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
                { 1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 1, 0, 2, 0, 0, 0, 0, 0, 1, 0, 2, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 1, 0, 0, 1, 0, 2, 0, 0, 1, 0, 0, 0, 1, 1, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
        };

        List<MovingGhost> ghosts = new ArrayList<>();
        // Ghost 1: patrols top corridor (row 1) east-west
        ghosts.add(new MovingGhost(9, 1, 1.2f, 0f, g));
        // Ghost 2: patrols mid corridor (row 5) west-east
        ghosts.add(new MovingGhost(10, 5, -1.0f, 0f, g));

        return new DungeonLevel(g, ghosts);
    }

    // Level 2: Snake-corridor maze — 2-tile-wide corridors, slower ghosts
    // Each "snake" section is 2 rows tall so the player can step up/down to dodge
    // ghosts. Transition gaps are 2 tiles wide.
    // Spikes sit off-centre — always a clear lane beside them.
    private static DungeonLevel buildLevel2() {
        int[][] g = {
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
                { 1, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 5, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
        };

        List<MovingGhost> ghosts = new ArrayList<>();
        // Ghost 1: slow patrol on top corridor (rows 1-2)
        ghosts.add(new MovingGhost(10, 1, 1.0f, 0f, g));
        // Ghost 2: counter-patrol on mid corridor (rows 4-5)
        ghosts.add(new MovingGhost(9, 5, -1.1f, 0f, g));
        // Ghost 3: patrol on lower corridor (rows 7-8)
        ghosts.add(new MovingGhost(10, 8, 1.2f, 0f, g));

        return new DungeonLevel(g, ghosts);
    }

    // Level 3: Chamber maze — 4 rooms, 4 ghosts
    private static DungeonLevel buildLevel3() {
        int[][] g = {
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
                { 1, 4, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 1, 0, 2, 0, 2, 0, 2, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 0, 1, 1, 1, 1, 1, 0, 1, 1, 0, 1, 1, 1, 1, 1, 0, 1, 1, 1, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 2, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 2, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 1, 0, 2, 0, 0, 2, 0, 0, 2, 0, 1, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
        };
        List<MovingGhost> ghosts = new ArrayList<>();
        ghosts.add(new MovingGhost(2, 1, 1.4f, 0f, g));
        ghosts.add(new MovingGhost(16, 1, -1.4f, 0f, g));
        ghosts.add(new MovingGhost(2, 6, 1.6f, 0f, g));
        ghosts.add(new MovingGhost(16, 6, -1.6f, 0f, g));
        return new DungeonLevel(g, ghosts);
    }

    // Level 4: Crossroads — narrow paths, 5 ghosts
    private static DungeonLevel buildLevel4() {
        int[][] g = {
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
                { 1, 4, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 1, 0, 1, 0, 1, 2, 1, 0, 1, 2, 1, 0, 1, 1, 0, 1, 0, 0, 0, 1 },
                { 1, 0, 1, 0, 0, 0, 1, 0, 1, 0, 1, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 0, 1, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1, 1, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 0, 1, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1, 1, 0, 1 },
                { 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 1, 0, 0, 0, 1, 0, 1, 0, 1, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 1 },
                { 1, 0, 1, 0, 1, 0, 1, 2, 1, 0, 1, 2, 1, 0, 1, 1, 0, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 5, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
        };
        List<MovingGhost> ghosts = new ArrayList<>();
        ghosts.add(new MovingGhost(9, 1, 2.0f, 0f, g));
        ghosts.add(new MovingGhost(9, 11, -2.0f, 0f, g));
        ghosts.add(new MovingGhost(9, 6, 2.2f, 0f, g));
        ghosts.add(new MovingGhost(3, 6, -1.5f, 0f, g));
        ghosts.add(new MovingGhost(15, 6, 1.5f, 0f, g));
        return new DungeonLevel(g, ghosts);
    }

    // Level 5: Abyss — very dark, spike field, 5 fast ghosts
    private static DungeonLevel buildLevel5() {
        int[][] g = {
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
                { 1, 4, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 1 },
                { 1, 2, 1, 1, 0, 1, 0, 2, 0, 1, 0, 2, 0, 1, 0, 1, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 2, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 2, 1, 1, 0, 1, 0, 2, 0, 1, 0, 2, 0, 1, 0, 1, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 1 },
                { 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1, 0, 1, 1, 1, 0, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 5, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
        };
        List<MovingGhost> ghosts = new ArrayList<>();
        ghosts.add(new MovingGhost(9, 1, 2.5f, 0f, g));
        ghosts.add(new MovingGhost(9, 11, -2.5f, 0f, g));
        ghosts.add(new MovingGhost(1, 6, 0f, 2.0f, g));
        ghosts.add(new MovingGhost(18, 6, 0f, -2.0f, g));
        ghosts.add(new MovingGhost(9, 6, 2.0f, 0f, g));
        return new DungeonLevel(g, ghosts);
    }

    // Level 6: The Final Abyss — tightest layout, 6 rapid ghosts
    private static DungeonLevel buildLevel6() {
        int[][] g = {
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
                { 1, 4, 0, 0, 2, 0, 0, 0, 2, 0, 2, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 1 },
                { 1, 0, 1, 1, 1, 0, 1, 2, 1, 0, 1, 2, 1, 0, 1, 1, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 2, 1, 0, 1, 0, 0, 0, 2, 0, 2, 0, 0, 0, 1, 0, 1, 2, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 0, 1, 1, 1, 0, 1, 2, 1, 0, 1, 2, 1, 0, 1, 1, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 1 },
                { 1, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 0, 1, 1, 0, 0, 0, 1 },
                { 1, 0, 0, 0, 2, 0, 0, 0, 2, 0, 2, 0, 0, 0, 2, 0, 0, 0, 0, 0, 5, 1 },
                { 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 },
                { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 },
        };
        List<MovingGhost> ghosts = new ArrayList<>();
        ghosts.add(new MovingGhost(9, 1, 3.0f, 0f, g));
        ghosts.add(new MovingGhost(9, 11, -3.0f, 0f, g));
        ghosts.add(new MovingGhost(1, 3, 0f, 2.5f, g));
        ghosts.add(new MovingGhost(18, 3, 0f, -2.5f, g));
        ghosts.add(new MovingGhost(9, 6, 2.8f, 0f, g));
        ghosts.add(new MovingGhost(5, 9, -2.5f, 0f, g));
        return new DungeonLevel(g, ghosts);
    }

    // Queries
    /**
     * Returns true when a game entity may occupy tile (col, row).
     * Walls (1) block movement; everything else is passable.
     * (Spikes kill but don't block movement.)
     */
    public boolean isTileWalkable(int col, int row) {
        if (col < 0 || row < 0 || col >= GamePanel.COLS || row >= GamePanel.ROWS)
            return false;
        return grid[row][col] != 1;
    }

    public int getTile(int col, int row) {
        if (col < 0 || row < 0 || col >= GamePanel.COLS || row >= GamePanel.ROWS)
            return 1;
        return grid[row][col];
    }

    public int getPlayerStartX() {
        return playerStartX;
    }

    public int getPlayerStartY() {
        return playerStartY;
    }

    public int getExitX() {
        return exitX;
    }

    public int getExitY() {
        return exitY;
    }

    public List<Obstacle> getAllObstacles() {
        return allObstacles;
    }

    public int[][] getGrid() {
        return grid;
    }
}
