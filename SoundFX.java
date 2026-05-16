import javax.sound.sampled.*;
import java.util.Random;

//     SoundFX.ping()         – sonar chirp (Space key)
//     SoundFX.hit()          – impact thud (struck by ghost / spike)
//     SoundFX.levelComplete()– rising chime (exit reached)
//    SoundFX.extraLife()    – sparkle up (heart pickup)
//     SoundFX.scoreBoost()   – coin jingle (star pickup)
public class SoundFX {

    private static final int SR = 44100;
    private static final float VOL = 0.55f;

    // Public entry-points
    public static void ping() {
        play(buildPing());
    }

    public static void hit() {
        play(buildHit());
    }

    public static void levelComplete() {
        play(buildLevelComplete());
    }

    public static void extraLife() {
        play(buildExtraLife());
    }

    public static void scoreBoost() {
        play(buildScoreBoost());
    }

    // Synthesis helpers
    /**
     * Upward sonar chirp: sine sweep 400 → 2000 Hz over 200 ms with exponential
     * decay.
     */
    private static byte[] buildPing() {
        int len = ms(200);
        byte[] buf = new byte[len * 2];
        for (int i = 0; i < len; i++) {
            double t = (double) i / SR;
            double frac = (double) i / len;
            double freq = 400 + 1600 * frac;
            double env = 0.7 * Math.exp(-6.0 * frac);
            short v = pcm(env * Math.sin(2 * Math.PI * freq * t));
            write(buf, i, v);
        }
        return buf;
    }

    /** Impact: short low-freq thud + pink-noise burst. */
    private static byte[] buildHit() {
        int len = ms(320);
        byte[] buf = new byte[len * 2];
        Random rng = new Random();
        for (int i = 0; i < len; i++) {
            double t = (double) i / SR;
            double env = Math.exp(-9.0 * t);
            double s = 0.55 * env * Math.sin(2 * Math.PI * 75 * t) // thud
                    + 0.35 * env * (rng.nextDouble() * 2 - 1); // noise
            write(buf, i, pcm(s));
        }
        return buf;
    }

    /** Rising major triad chime: C5 → E5 → G5, each 160 ms. */
    private static byte[] buildLevelComplete() {
        double[] notes = { 523.25, 659.25, 783.99 };
        int noteLen = ms(160);
        byte[] buf = new byte[notes.length * noteLen * 2];
        for (int n = 0; n < notes.length; n++) {
            for (int i = 0; i < noteLen; i++) {
                double t = (double) i / SR;
                double env = Math.exp(-4.5 * t);
                double s = 0.5 * env * Math.sin(2 * Math.PI * notes[n] * t)
                        + 0.15 * env * Math.sin(2 * Math.PI * notes[n] * 2 * t); // overtone
                write(buf, n * noteLen + i, pcm(s));
            }
        }
        return buf;
    }

    /** Sparkle up: two quick ascending sine notes. */
    private static byte[] buildExtraLife() {
        double[] notes = { 660.0, 1046.5 };
        int noteLen = ms(130);
        byte[] buf = new byte[notes.length * noteLen * 2];
        for (int n = 0; n < notes.length; n++) {
            for (int i = 0; i < noteLen; i++) {
                double t = (double) i / SR;
                double env = Math.exp(-6.0 * t);
                write(buf, n * noteLen + i, pcm(0.5 * env * Math.sin(2 * Math.PI * notes[n] * t)));
            }
        }
        return buf;
    }

    /** Coin jingle: short triplet of high notes. */
    private static byte[] buildScoreBoost() {
        double[] notes = { 880.0, 1108.7, 1318.5 };
        int noteLen = ms(100);
        byte[] buf = new byte[notes.length * noteLen * 2];
        for (int n = 0; n < notes.length; n++) {
            for (int i = 0; i < noteLen; i++) {
                double t = (double) i / SR;
                double env = Math.exp(-8.0 * t);
                write(buf, n * noteLen + i, pcm(0.45 * env * Math.sin(2 * Math.PI * notes[n] * t)));
            }
        }
        return buf;
    }

    // PCM utilities
    private static int ms(int millis) {
        return (int) (SR * millis / 1000.0);
    }

    private static short pcm(double s) {
        return (short) (Math.max(-0.95, Math.min(0.95, s * VOL)) * Short.MAX_VALUE);
    }

    private static void write(byte[] buf, int sampleIndex, short v) {
        buf[sampleIndex * 2] = (byte) (v & 0xFF);
        buf[sampleIndex * 2 + 1] = (byte) ((v >> 8) & 0xFF);
    }

    // Playback
    private static final java.util.concurrent.ConcurrentLinkedQueue<byte[]> playQueue = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static volatile boolean mixerRunning = true; // Assume true to queue early sounds

    static {
        Thread mixerThread = new Thread(() -> {
            AudioFormat fmt = new AudioFormat(SR, 16, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
                line.open(fmt, 4096);
                line.start();

                byte[] outBuf = new byte[2048]; // 1024 samples
                int[] mixBuf = new int[1024];

                java.util.List<byte[]> active = new java.util.ArrayList<>();
                java.util.List<Integer> activePos = new java.util.ArrayList<>();

                while (true) {
                    byte[] newSound;
                    while ((newSound = playQueue.poll()) != null) {
                        active.add(newSound);
                        activePos.add(0);
                    }

                    java.util.Arrays.fill(mixBuf, 0);

                    for (int i = active.size() - 1; i >= 0; i--) {
                        byte[] s = active.get(i);
                        int pos = activePos.get(i);

                        int samplesToMix = Math.min(1024, (s.length - pos) / 2);
                        for (int j = 0; j < samplesToMix; j++) {
                            int p = pos + j * 2;
                            short v = (short) ((s[p] & 0xFF) | (s[p + 1] << 8));
                            mixBuf[j] += v;
                        }

                        pos += samplesToMix * 2;
                        if (pos >= s.length) {
                            active.remove(i);
                            activePos.remove(i);
                        } else {
                            activePos.set(i, pos);
                        }
                    }

                    for (int j = 0; j < 1024; j++) {
                        int v = mixBuf[j];
                        if (v > Short.MAX_VALUE)
                            v = Short.MAX_VALUE;
                        if (v < Short.MIN_VALUE)
                            v = Short.MIN_VALUE;
                        outBuf[j * 2] = (byte) (v & 0xFF);
                        outBuf[j * 2 + 1] = (byte) ((v >> 8) & 0xFF);
                    }

                    line.write(outBuf, 0, 2048);
                }
            } catch (Exception ignored) {
                // Audio unavailable or device disconnected
            } finally {
                mixerRunning = false;
                playQueue.clear();
            }
        }, "EchoLocation-Mixer");
        mixerThread.setDaemon(true);
        mixerThread.start();
    }

    private static void play(byte[] samples) {
        if (mixerRunning) {
            playQueue.add(samples);
        }
    }
}
