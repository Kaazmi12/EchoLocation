import java.awt.*;

public class Wall extends Obstacle {

    public Wall(int tileX, int tileY) {
        super(tileX, tileY);
    }

    @Override
    public void update() {
        // Walls are static – nothing to update
    }

    @Override
    public void render(Graphics2D g) {
        int x = tileX * GamePanel.TILE;
        int y = tileY * GamePanel.TILE;
        int t = GamePanel.TILE;

        // Stone gradient fill
        GradientPaint stone = new GradientPaint(
                x, y, new Color(55, 42, 72),
                x + t, y + t, new Color(28, 18, 42));
        g.setPaint(stone);
        g.fillRect(x, y, t, t);

        // Highlight edges (top / left)
        g.setColor(new Color(85, 65, 110));
        g.drawLine(x, y, x + t - 1, y); // top
        g.drawLine(x, y, x, y + t - 1); // left

        // Shadow edges (bottom / right)
        g.setColor(new Color(18, 10, 28));
        g.drawLine(x, y + t - 1, x + t - 1, y + t - 1); // bottom
        g.drawLine(x + t - 1, y, x + t - 1, y + t - 1); // right

        // Inner bevel detail
        g.setColor(new Color(42, 30, 58));
        g.drawRect(x + 4, y + 4, t - 8, t - 8);

        // Subtle crack texture (diagonal line)
        g.setColor(new Color(22, 14, 34, 120));
        g.drawLine(x + 8, y + 6, x + t - 10, y + t - 8);
    }

    @Override
    public String getType() {
        return "WALL";
    }
}
