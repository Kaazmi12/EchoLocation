import java.awt.*;

public class MovingGhost extends Obstacle {

    // Encapsulated state
    private float pixelX; // centre x in pixel space
    private float pixelY; // centre y in pixel space
    private float vx; // pixels per tick, horizontal
    private float vy; // pixels per tick, vertical
    private final int[][] grid; // reference to dungeon grid for wall checks

    private int animTimer = 0;
    private int animFrame = 0; // 0 or 1 – drives wavy-body animation

    // Constants
    private static final Color GHOST_BODY = new Color(210, 165, 255, 210);
    private static final Color GHOST_GLOW = new Color(170, 100, 255, 35);
    private static final Color GHOST_EYE = new Color(20, 0, 50);

    // Constructor
    /**
     * @param startTileX starting grid column
     * @param startTileY starting grid row
     * @param vx         horizontal speed (pixels/tick); 0 for vertical patrol
     * @param vy         vertical speed (pixels/tick); 0 for horizontal patrol
     * @param grid       dungeon grid for collision
     */
    public MovingGhost(int startTileX, int startTileY,
            float vx, float vy, int[][] grid) {
        super(startTileX, startTileY);
        this.pixelX = startTileX * GamePanel.TILE + GamePanel.TILE / 2f;
        this.pixelY = startTileY * GamePanel.TILE + GamePanel.TILE / 2f;
        this.vx = vx;
        this.vy = vy;
        this.grid = grid;
    }

    // Obstacle contract
    @Override
    public void update() {
        // Animation tick
        animTimer++;
        if (animTimer >= 18) {
            animTimer = 0;
            animFrame = 1 - animFrame;
        }

        int T = GamePanel.TILE;

        // Horizontal movement & bounce
        if (vx != 0) {
            float nextX = pixelX + vx;
            // Leading edge column when moving in the +/- x direction
            float edge = nextX + (vx > 0 ? T / 2f - 2 : -T / 2f + 2);
            int leadCol = clampCol((int) (edge / T));
            int myRow = clampRow((int) (pixelY / T));

            if (isWall(leadCol, myRow)) {
                vx = -vx; // bounce
            } else {
                pixelX = nextX;
            }
        }

        // Vertical movement & bounce
        if (vy != 0) {
            float nextY = pixelY + vy;
            float edge = nextY + (vy > 0 ? T / 2f - 2 : -T / 2f + 2);
            int myCol = clampCol((int) (pixelX / T));
            int leadRow = clampRow((int) (edge / T));

            if (isWall(myCol, leadRow)) {
                vy = -vy;
            } else {
                pixelY = nextY;
            }
        }

        // Sync inherited tile fields
        tileX = clampCol((int) (pixelX / T));
        tileY = clampRow((int) (pixelY / T));
    }

    @Override
    public void render(Graphics2D g) {
        int cx = (int) pixelX;
        int cy = (int) pixelY;
        int T = GamePanel.TILE;
        int r = (T - 12) / 2; // body radius

        // Outer glow
        g.setColor(GHOST_GLOW);
        g.fillOval(cx - r - 5, cy - r - 5, (r + 5) * 2, (r + 5) * 2);

        // Head circle
        g.setColor(GHOST_BODY);
        g.fillOval(cx - r, cy - r, r * 2, r * 2);

        // Wavy bottom body Polygon: left edge → wavy bottom → right edge
        int waveAmp = animFrame == 0 ? 5 : 2;
        int[] xp = {
                cx - r,
                cx - r,
                cx - r / 2,
                cx,
                cx + r / 2,
                cx + r,
                cx + r
        };
        int[] yp = {
                cy,
                cy + r + waveAmp,
                cy + r + (6 - waveAmp),
                cy + r + waveAmp,
                cy + r + (6 - waveAmp),
                cy + r + waveAmp,
                cy
        };
        g.fillPolygon(xp, yp, xp.length);

        // Eyes
        g.setColor(GHOST_EYE);
        int ey = cy - r / 4;
        g.fillOval(cx - r / 2 - 1, ey, r / 2, r / 2);
        g.fillOval(cx + 2, ey, r / 2, r / 2);

        // Pupil gleam
        g.setColor(new Color(255, 80, 80));
        g.fillOval(cx - r / 2, ey + 1, 3, 3);
        g.fillOval(cx + 4, ey + 1, 3, 3);
    }

    @Override
    public String getType() {
        return "GHOST";
    }

    // Public helpers
    /** Pixel-space centre X (for distance checks). */
    public float getCenterX() {
        return pixelX;
    }

    /** Pixel-space centre Y. */
    public float getCenterY() {
        return pixelY;
    }

    // Private helpers
    private boolean isWall(int col, int row) {
        if (col < 0 || row < 0 || col >= GamePanel.COLS || row >= GamePanel.ROWS)
            return true;
        return grid[row][col] == 1;
    }

    private int clampCol(int c) {
        return Math.max(0, Math.min(GamePanel.COLS - 1, c));
    }

    private int clampRow(int r) {
        return Math.max(0, Math.min(GamePanel.ROWS - 1, r));
    }
}
