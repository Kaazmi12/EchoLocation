import java.awt.*;

public class Player {

    // Encapsulated state
    private float x; // pixel centre X
    private float y; // pixel centre Y
    private int lives;
    private int sonarCooldown; // ticks remaining; 0 = ready
    private int animTimer;
    private boolean invincible; // brief i-frames after respawn
    private int invincibleTimer;

    // Constants
    public static final int MAX_LIVES = 3;
    public static final int PING_COOLDOWN_MAX = 90; // ticks (≈ 1.5 s at 60 fps)
    private static final int INVINCIBLE_TICKS = 90;

    // Constructor
    public Player(float startX, float startY) {
        this.x = startX;
        this.y = startY;
        this.lives = MAX_LIVES;
        this.sonarCooldown = 0;
        this.animTimer = 0;
        this.invincible = false;
        this.invincibleTimer = 0;
    }

    // Per-tick logic
    public void update() {
        if (sonarCooldown > 0)
            sonarCooldown--;
        animTimer++;
        if (invincible) {
            invincibleTimer--;
            if (invincibleTimer <= 0)
                invincible = false;
        }
    }

    // Movement
    //  Teleport player's pixel centre to the centre of the given tile.
    public void moveTo(int tileX, int tileY) {
        x = tileX * GamePanel.TILE + GamePanel.TILE / 2f;
        y = tileY * GamePanel.TILE + GamePanel.TILE / 2f;
    }

    // Sonar
    public boolean canPing() {
        return sonarCooldown == 0;
    }

    public void usePing() {
        sonarCooldown = PING_COOLDOWN_MAX;
    }

    /** Returns 0.0 (just fired) → 1.0 (fully charged/ready). */
    public float getSonarCooldownFraction() {
        return 1f - (float) sonarCooldown / PING_COOLDOWN_MAX;
    }

    // Life management
    public void loseLife() {
        if (invincible)
            return;
        lives--;
    }

    /** Grants an extra life. Capped at 5 to prevent unlimited stacking. */
    public void addLife() {
        if (lives < 5)
            lives++;
    }

    public void respawn(float startX, float startY) {
        x = startX;
        y = startY;
        sonarCooldown = 0;
        invincible = true;
        invincibleTimer = INVINCIBLE_TICKS;
    }

    // Accessors
    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public int getLives() {
        return lives;
    }

    public int getTileX() {
        return (int) (x / GamePanel.TILE);
    }

    public int getTileY() {
        return (int) (y / GamePanel.TILE);
    }

    public boolean isInvincible() {
        return invincible;
    }

    // Rendering
    public void render(Graphics2D g) {
        int cx = (int) x;
        int cy = (int) y;

        // Blink when invincible
        if (invincible && (invincibleTimer / 6) % 2 == 0)
            return;

        // Wing animation
        int wingUp = (animTimer / 8) % 2 == 0 ? -6 : 2;
        int wingDown = (animTimer / 8) % 2 == 0 ? 4 : -2;

        // Left wing
        g.setColor(new Color(160, 100, 240));
        int[] lx = { cx - 7, cx - 24, cx - 20, cx - 5 };
        int[] ly = { cy - 2, cy + wingUp, cy + wingDown, cy + 4 };
        g.fillPolygon(lx, ly, 4);

        // Right wing (mirror)
        int[] rx = { cx + 7, cx + 24, cx + 20, cx + 5 };
        int[] ry = { cy - 2, cy + wingUp, cy + wingDown, cy + 4 };
        g.fillPolygon(rx, ry, 4);

        // Body
        g.setColor(new Color(210, 170, 255));
        g.fillOval(cx - 9, cy - 7, 18, 14);

        // Ears
        g.setColor(new Color(195, 140, 255));
        int[] ex1 = { cx - 8, cx - 5, cx - 2 };
        int[] ey1 = { cy - 7, cy - 16, cy - 7 };
        g.fillPolygon(ex1, ey1, 3);
        int[] ex2 = { cx + 2, cx + 5, cx + 8 };
        int[] ey2 = { cy - 7, cy - 16, cy - 7 };
        g.fillPolygon(ex2, ey2, 3);

        // Eyes (glowing red)
        g.setColor(new Color(255, 80, 80));
        g.fillOval(cx - 6, cy - 4, 4, 4);
        g.fillOval(cx + 2, cy - 4, 4, 4);

        // Pupil highlight
        g.setColor(new Color(255, 200, 200));
        g.fillOval(cx - 5, cy - 4, 2, 2);
        g.fillOval(cx + 3, cy - 4, 2, 2);

        // Sonar-ready indicator: tiny green dot above head
        if (sonarCooldown == 0) {
            g.setColor(new Color(80, 255, 130));
            g.fillOval(cx - 3, cy - 22, 6, 6);
        }
    }
}
