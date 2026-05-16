import java.awt.*;
import java.awt.geom.*;

public class LightPulse {

    // Encapsulated state
    private final float originX;
    private final float originY;
    private float radius; // current wave radius in pixels
    private final float maxRadius; // wave dies when it reaches this
    private final float growSpeed; // pixels of expansion per tick
    private float intensity; // 1.0 → 0.0; drives alpha of the gradient
    private final float decayRate; // subtracted from intensity each tick
    private boolean alive;
    private final boolean isDeathPulse; // wider, instant-reveal flash on player death

    // Constructor
    /**
     * @param x            origin pixel X (player centre)
     * @param y            origin pixel Y
     * @param maxRadius    maximum expansion before the pulse dies
     * @param growSpeed    pixels per game tick the wave front advances
     * @param decayRate    intensity lost per tick (e.g. 0.008 = ~2 s lifetime)
     * @param isDeathPulse true → renders as a solid disk instead of a ring
     */
    public LightPulse(float x, float y, float maxRadius,
            float growSpeed, float decayRate, boolean isDeathPulse) {
        this.originX = x;
        this.originY = y;
        this.maxRadius = maxRadius;
        this.growSpeed = growSpeed;
        this.decayRate = decayRate;
        this.isDeathPulse = isDeathPulse;
        this.radius = 2f;
        this.intensity = 1.0f;
        this.alive = true;
    }

    // Lifecycle
    /** Advance the pulse by one game tick. */
    public void update() {
        radius += growSpeed;
        intensity -= decayRate;
        if (intensity <= 0f || radius >= maxRadius) {
            intensity = Math.max(0f, intensity);
            alive = false;
        }
    }

    public boolean isAlive() {
        return alive;
    }

    // Rendering
    /*
     * Draw this pulse onto the darkness-mask Graphics2D (which already has
     * AlphaComposite.DstOut set). High alpha → larger hole → more visible.
     * Normal sonar pulse: a bright ring (wave-front) with a dimmer trailing glow.
     * Death pulse: a solid expanding disk (dramatic flash).
     */
    public void renderToMask(Graphics2D dg) {
        if (!alive || radius < 1f)
            return;

        float[] fractions;
        Color[] colors;

        if (isDeathPulse) {
            // Solid disk that fades from centre to edge
            int a0 = (int) (200 * intensity);
            int a1 = (int) (80 * intensity);
            fractions = new float[] { 0f, 0.7f, 1f };
            colors = new Color[] {
                    new Color(255, 255, 255, a0),
                    new Color(255, 255, 255, a1),
                    new Color(255, 255, 255, 0)
            };
        } else {
            // Ring: dimmer inner glow + bright wave-front ring
            float normR = Math.min(radius / maxRadius, 0.99f);
            float ringLeadIn = Math.max(0f, normR - 0.18f);

            int dimAlpha = (int) (55 * intensity);
            int brightAlpha = (int) (235 * intensity);

            if (ringLeadIn > 0.02f) {
                fractions = new float[] {
                        0f,
                        ringLeadIn * 0.9f,
                        ringLeadIn,
                        normR,
                        Math.min(normR + 0.05f, 1f)
                };
                colors = new Color[] {
                        new Color(255, 255, 255, dimAlpha),
                        new Color(255, 255, 255, dimAlpha),
                        new Color(255, 255, 255, brightAlpha),
                        new Color(255, 255, 255, brightAlpha),
                        new Color(255, 255, 255, 0)
                };
            } else {
                // Pulse just started – full bright disk
                fractions = new float[] { 0f, normR, Math.min(normR + 0.05f, 1f) };
                colors = new Color[] {
                        new Color(255, 255, 255, brightAlpha),
                        new Color(255, 255, 255, brightAlpha),
                        new Color(255, 255, 255, 0)
                };
            }
        }

        try {
            RadialGradientPaint rgp = new RadialGradientPaint(
                    new Point2D.Float(originX, originY),
                    radius,
                    fractions,
                    colors);
            dg.setPaint(rgp);
            dg.fillOval(
                    (int) (originX - radius),
                    (int) (originY - radius),
                    (int) (radius * 2),
                    (int) (radius * 2));
        } catch (Exception ignored) {
            // Degenerate gradient (radius too small) – skip gracefully
        }
    }
}
