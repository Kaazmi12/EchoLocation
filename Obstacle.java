import java.awt.*;

public abstract class Obstacle {

    // Encapsulated position – subclasses access via getters or protected fields
    protected int tileX;
    protected int tileY;

    public Obstacle(int tileX, int tileY) {
        this.tileX = tileX;
        this.tileY = tileY;
    }

    /** Called every game tick. Static obstacles do nothing; dynamic ones move. */
    public abstract void update();

    /** Draw this obstacle into the provided world-buffer Graphics2D. */
    public abstract void render(Graphics2D g);

    /** Human-readable type tag for collision logic. */
    public abstract String getType();

    // Accessors
    public int getTileX() {
        return tileX;
    }

    public int getTileY() {
        return tileY;
    }

    /** Axis-aligned bounding box in pixel space (top-left corner, full tile). */
    public Rectangle getBounds() {
        return new Rectangle(
                tileX * GamePanel.TILE,
                tileY * GamePanel.TILE,
                GamePanel.TILE,
                GamePanel.TILE);
    }
}
