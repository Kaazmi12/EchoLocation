import java.awt.*;

public class BonusItem {

    public enum Type {
        EXTRA_LIFE, SCORE_BOOST
    }

    private final int tileX, tileY;
    private final Type type;
    private boolean collected = false;
    private int animTimer = 0;

    // Constructor
    public BonusItem(int tileX, int tileY, Type type) {
        this.tileX = tileX;
        this.tileY = tileY;
        this.type = type;
    }

    // Per-tick logic
    public void update() {
        if (!collected)
            animTimer++;
    }

    // Rendering
    public void render(Graphics2D g) {
        if (collected)
            return;

        int cx = tileX * GamePanel.TILE + GamePanel.TILE / 2;
        int cy = tileY * GamePanel.TILE + GamePanel.TILE / 2;

        float pulse = (float) (0.5 + 0.5 * Math.sin(animTimer * 0.12));
        float bob = (float) (Math.sin(animTimer * 0.08) * 3); // gentle float

        cy += (int) bob;

        if (type == Type.EXTRA_LIFE) {
            drawHeart(g, cx, cy, pulse);
        } else {
            drawStar(g, cx, cy, pulse);
        }
    }

    private void drawHeart(Graphics2D g, int cx, int cy, float pulse) {
        // Outer glow
        int ga = (int) (60 + 70 * pulse);
        g.setColor(new Color(255, 80, 180, ga));
        g.fillOval(cx - 18, cy - 18, 36, 36);

        // Heart body (two circles + triangle)
        g.setColor(new Color(255, 60, 140));
        g.fillOval(cx - 10, cy - 8, 12, 12);
        g.fillOval(cx - 2, cy - 8, 12, 12);
        int[] hx = { cx - 12, cx + 12, cx };
        int[] hy = { cy - 2, cy - 2, cy + 12 };
        g.fillPolygon(hx, hy, 3);

        // Highlight
        g.setColor(new Color(255, 180, 220, 160));
        g.fillOval(cx - 8, cy - 7, 5, 4);

        // "+1" label
        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        g.setColor(Color.WHITE);
        g.drawString("+LIFE", cx - 12, cy + 22);
    }

    private void drawStar(Graphics2D g, int cx, int cy, float pulse) {
        // Outer glow
        int ga = (int) (60 + 70 * pulse);
        g.setColor(new Color(255, 210, 0, ga));
        g.fillOval(cx - 16, cy - 16, 32, 32);

        // 4-point star
        g.setColor(new Color(255, 195, 0));
        int[] sx = { cx, cx + 10, cx, cx - 10 };
        int[] sy = { cy - 14, cy, cy + 14, cy };
        g.fillPolygon(sx, sy, 4);
        int[] sx2 = { cx + 8, cx, cx - 8, cx };
        int[] sy2 = { cy - 8, cy + 2, cy - 8, cy - 18 };
        g.fillPolygon(sx2, sy2, 4);

        // Shine
        g.setColor(new Color(255, 240, 150, 180));
        g.fillOval(cx - 5, cy - 12, 4, 4);

        // "+1000" label
        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        g.setColor(new Color(255, 220, 50));
        g.drawString("+1000", cx - 16, cy + 22);
    }

    // Accessors
    public Type getType() {
        return type;
    }

    public int getTileX() {
        return tileX;
    }

    public int getTileY() {
        return tileY;
    }

    public boolean isCollected() {
        return collected;
    }

    public void collect() {
        collected = true;
    }

    /**
     * Returns true if the player is on this tile and the item is still available.
     */
    public boolean isCollectedBy(int playerTileX, int playerTileY) {
        return !collected && playerTileX == tileX && playerTileY == tileY;
    }
}
