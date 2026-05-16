import javax.sound.sampled.*;
public class GhostProximityAudio {

    private static final int SR = 44100;
    private static final int BUFFER_FRAMES = 1024;

    private volatile float proximity = 0f;   // 0 = far, 1 = touching
    private volatile boolean running = false;
    private volatile boolean enabled = true;
    private Thread audioThread;

    // Public API
    /**
     * Set the current proximity to the nearest ghost.
     * @param p  0.0 (no ghost nearby) to 1.0 (ghost touching)
     */
    public void setProximity(float p) {
        this.proximity = Math.max(0f, Math.min(1f, p));
    }

    public void setEnabled(boolean on) {
        this.enabled = on;
    }

    public void start() {
        if (running) return;
        running = true;
        audioThread = new Thread(this::audioLoop, "EchoLocation-GhostProximity");
        audioThread.setDaemon(true);
        audioThread.start();
    }

    public void stop() {
        running = false;
        if (audioThread != null) audioThread.interrupt();
    }

    // Audio generation loop
    private void audioLoop() {
        AudioFormat fmt = new AudioFormat(SR, 16, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
            line.open(fmt, BUFFER_FRAMES * 4);
            line.start();

            byte[] buf = new byte[BUFFER_FRAMES * 2];
            long sampleIndex = 0;

            while (running && !Thread.interrupted()) {
                float vol = enabled ? proximity : 0f;

                for (int i = 0; i < BUFFER_FRAMES; i++) {
                    double t = (double) sampleIndex / SR;
                    sampleIndex++;

                    // Amplitude modulation: pulsing heartbeat rhythm
                    // Speed up the pulse as proximity increases (1.0 Hz → 3.5 Hz)
                    double pulseRate = 1.0 + proximity * 2.5;
                    double ampMod = 0.4 + 0.6 * Math.abs(Math.sin(Math.PI * pulseRate * t));

                    // Base drone: deep bass + harmonic
                    double bassTone = 0.6 * Math.sin(2 * Math.PI * 55 * t);
                    double harmonic = 0.25 * Math.sin(2 * Math.PI * 110 * t);
                    double subBass  = 0.15 * Math.sin(2 * Math.PI * 30 * t);

                    double sample = (bassTone + harmonic + subBass) * ampMod * vol * 0.35;

                    // Clamp
                    sample = Math.max(-0.95, Math.min(0.95, sample));
                    short pcm = (short) (sample * Short.MAX_VALUE);
                    buf[i * 2]     = (byte) (pcm & 0xFF);
                    buf[i * 2 + 1] = (byte) ((pcm >> 8) & 0xFF);
                }

                line.write(buf, 0, buf.length);
            }

            line.drain();
        } catch (Exception ignored) {
            // Audio unavailable
        }
    }

    /**
     * Compute proximity from player position and a list of obstacles.
     * Call this every tick from the game loop.
     *
     * @param playerX   player pixel X
     * @param playerY   player pixel Y
     * @param obstacles list of obstacles (only MovingGhost instances matter)
     * @param maxDist   distance at which proximity = 0 (in pixels)
     */
    public void updateFromObstacles(float playerX, float playerY,
                                     java.util.List<Obstacle> obstacles,
                                     float maxDist) {
        float minDist = maxDist;
        for (Obstacle o : obstacles) {
            if (o instanceof MovingGhost ghost) {
                float dx = playerX - ghost.getCenterX();
                float dy = playerY - ghost.getCenterY();
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist < minDist) minDist = dist;
            }
        }
        // Convert distance to 0–1 proximity (closer = higher)
        float p = 1f - (minDist / maxDist);
        setProximity(Math.max(0f, p));
    }
}
