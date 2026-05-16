import java.awt.*;

public class Spike extends Obstacle {

    public Spike(int tileX, int tileY) {
        super(tileX, tileY);
    }

    @Override
    public void update() {
        // Spikes are static – nothing to update
    }

    @Override
    public void render(Graphics2D g) {
        int x = tileX * GamePanel.TILE;
        int y = tileY * GamePanel.TILE;
        int t = GamePanel.TILE;

        // Dark stone floor
        g.setColor(new Color(35, 15, 45));
        g.fillRect(x, y, t, t);

        // Subtle blood-red glow on the floor
        g.setColor(new Color(160, 20, 20, 60));
        g.fillRect(x, y + t / 2, t, t / 2);

        // Three spike triangles
        int spikeCount = 3;
        int sw = (t - 8) / spikeCount; // width of each spike slot

        for (int i = 0; i < spikeCount; i++) {
            int baseX = x + 4 + i * sw;
            int baseY = y + t - 5;
            int tipX = baseX + sw / 2;
            int tipY = y + 6;

            // Spike body
            int[] xPts = { baseX, tipX, baseX + sw - 2 };
            int[] yPts = { baseY, tipY, baseY };
            g.setColor(new Color(210, 40, 40));
            g.fillPolygon(xPts, yPts, 3);

            // Highlight edge
            g.setColor(new Color(255, 120, 120));
            g.drawLine(baseX, baseY, tipX, tipY);
        }

        // Outer danger border
        g.setColor(new Color(180, 30, 30, 160));
        g.drawRect(x, y, t - 1, t - 1);
    }

    @Override
    public String getType() {
        return "SPIKE";
    }
}
