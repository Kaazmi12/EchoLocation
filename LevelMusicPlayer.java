import javax.sound.sampled.*;

public class LevelMusicPlayer {

    private static final int SR = 44100;
    private static final int BUFFER_FRAMES = 2048;

    private volatile boolean running = false;
    private volatile boolean enabled = true;
    private volatile int currentTier = -1;
    private Thread musicThread;

    // Tier definitions
    /** Musical parameters for each difficulty tier. */
    private static class TierParams {
        final double[] notes; // frequency set (Hz)
        final double tempo; // notes per second
        final double fadeTime; // note envelope decay (seconds)
        final double droneFreq; // background drone frequency
        final double droneVol; // drone volume (0–1)
        final double noteVol; // note volume (0–1)
        final double filterCutoff; // low-pass effect (0–1, higher = brighter)

        TierParams(double[] notes, double tempo, double fadeTime,
                double droneFreq, double droneVol, double noteVol, double filterCutoff) {
            this.notes = notes;
            this.tempo = tempo;
            this.fadeTime = fadeTime;
            this.droneFreq = droneFreq;
            this.droneVol = droneVol;
            this.noteVol = noteVol;
            this.filterCutoff = filterCutoff;
        }
    }

    // Pentatonic-based scales for different moods
    private static final TierParams[] TIERS = {
            // EASY: C major pentatonic, slow, calm
            new TierParams(
                    new double[] { 261.6, 293.7, 329.6, 392.0, 440.0, 523.3 },
                    1.8, 1.2, 65.0, 0.06, 0.25, 0.5),
            // MEDIUM: D minor, moderate
            new TierParams(
                    new double[] { 293.7, 329.6, 349.2, 392.0, 440.0, 466.2 },
                    2.5, 0.8, 73.4, 0.10, 0.22, 0.55),
            // HARD: diminished scale, faster, tense
            new TierParams(
                    new double[] { 277.2, 311.1, 349.2, 370.0, 415.3, 466.2 },
                    3.5, 0.5, 82.4, 0.14, 0.20, 0.6),
            // EXTREME: chromatic cluster, rapid, dissonant
            new TierParams(
                    new double[] { 246.9, 261.6, 277.2, 293.7, 311.1, 329.6, 349.2 },
                    5.0, 0.35, 55.0, 0.18, 0.18, 0.7),
    };

    // Public API
    /**
     * Start playing music for the given level index.
     * Automatically selects the appropriate tier.
     */
    public void play(int levelIndex) {
        int tier = tierForLevel(levelIndex);
        if (tier == currentTier && running)
            return; // already playing this tier
        stop();
        currentTier = tier;
        running = true;
        musicThread = new Thread(() -> generateAndPlay(TIERS[tier]), "EchoLocation-LevelMusic");
        musicThread.setDaemon(true);
        musicThread.start();
    }

    public void stop() {
        running = false;
        if (musicThread != null) {
            musicThread.interrupt();
            try {
                musicThread.join(200);
            } catch (InterruptedException ignored) {
            }
        }
        currentTier = -1;
    }

    public void setEnabled(boolean on) {
        this.enabled = on;
    }

    public boolean isPlaying() {
        return running;
    }

    // Tier selection
    private static int tierForLevel(int levelIndex) {
        return switch (levelIndex) {
            case 0, 1 -> 0; // Easy
            case 2 -> 1; // Medium
            case 3 -> 2; // Hard
            default -> 3; // Extreme (levels 4, 5)
        };
    }

    // Procedural generation loop
    private void generateAndPlay(TierParams p) {
        AudioFormat fmt = new AudioFormat(SR, 16, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
            line.open(fmt, BUFFER_FRAMES * 4);
            line.start();

            byte[] buf = new byte[BUFFER_FRAMES * 2];
            long sampleIndex = 0;
            int noteIndex = 0;
            double notePhase = 0;
            java.util.Random rng = new java.util.Random(42);

            // Pre-select a sequence of notes (repeating pattern for each tier)
            int seqLen = p.notes.length * 4;
            double[] sequence = new double[seqLen];
            for (int i = 0; i < seqLen; i++) {
                sequence[i] = p.notes[rng.nextInt(p.notes.length)];
            }

            double prevSample = 0; // for simple low-pass filter

            while (running && !Thread.interrupted()) {
                for (int i = 0; i < BUFFER_FRAMES; i++) {
                    double t = (double) sampleIndex / SR;
                    sampleIndex++;

                    // Current note in the sequence
                    double beatPos = t * p.tempo;
                    int currentNote = ((int) beatPos) % seqLen;
                    double noteT = beatPos - (int) beatPos; // 0–1 within the note
                    double freq = sequence[currentNote];

                    // Note envelope: attack + decay
                    double attack = Math.min(1.0, noteT * 20.0); // fast attack
                    double decay = Math.exp(-noteT / (p.fadeTime * p.tempo));
                    double noteEnv = attack * decay;

                    // Note tone (sine + soft triangle harmonics)
                    notePhase += freq / SR;
                    double noteSample = 0.7 * Math.sin(2 * Math.PI * notePhase)
                            + 0.2 * Math.sin(4 * Math.PI * notePhase)
                            + 0.1 * Math.sin(6 * Math.PI * notePhase);
                    noteSample *= noteEnv * p.noteVol;

                    // Background drone (sub-bass sine)
                    double drone = p.droneVol * Math.sin(2 * Math.PI * p.droneFreq * t);

                    // Combine
                    double sample = noteSample + drone;

                    // Simple one-pole low-pass filter
                    sample = prevSample + p.filterCutoff * (sample - prevSample);
                    prevSample = sample;

                    // Volume gate when disabled
                    if (!enabled)
                        sample = 0;

                    // Clamp and write
                    sample = Math.max(-0.95, Math.min(0.95, sample));
                    short pcm = (short) (sample * Short.MAX_VALUE);
                    buf[i * 2] = (byte) (pcm & 0xFF);
                    buf[i * 2 + 1] = (byte) ((pcm >> 8) & 0xFF);
                }
                line.write(buf, 0, buf.length);
            }

            line.drain();
        } catch (Exception ignored) {
            // Audio unavailable
        }
    }
}
