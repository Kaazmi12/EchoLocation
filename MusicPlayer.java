import javax.sound.sampled.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class MusicPlayer {

    private static final String MUSIC_FILE = "menu_music.wav";

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean enabled = new AtomicBoolean(true);
    private Thread musicThread;

    public void start() {
        if (running.get())
            return;
        running.set(true);
        musicThread = new Thread(this::playLoop, "EchoLocation-Music");
        musicThread.setDaemon(true);
        musicThread.start();
    }

    public void stop() {
        running.set(false);
        if (musicThread != null)
            musicThread.interrupt();
    }

    /** Toggle mute/unmute. Returns true when music is now ON. */
    public boolean toggle() {
        boolean on = !enabled.get();
        enabled.set(on);
        return on;
    }

    public boolean isEnabled() {
        return enabled.get();
    }

    // Playback loop
    private void playLoop() {
        File musicFile = new File(MUSIC_FILE);
        if (!musicFile.exists()) {
            // Look next to the class files
            File alt = new File(System.getProperty("user.dir"), MUSIC_FILE);
            if (alt.exists())
                musicFile = alt;
            else
                return; // no file – run silently
        }

        final File file = musicFile;

        while (running.get()) {
            if (!enabled.get()) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    break;
                }
                continue;
            }
            try (AudioInputStream rawStream = AudioSystem.getAudioInputStream(file)) {
                AudioFormat srcFmt = rawStream.getFormat();
                AudioFormat pcmFmt = toPCM(srcFmt);
                AudioInputStream pcm = AudioSystem.getAudioInputStream(pcmFmt, rawStream);

                DataLine.Info info = new DataLine.Info(SourceDataLine.class, pcmFmt);
                try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info)) {
                    line.open(pcmFmt, pcmFmt.getFrameSize() * 4096);
                    line.start();

                    byte[] buf = new byte[4096];
                    int n;
                    while (running.get() && !Thread.interrupted()
                            && (n = pcm.read(buf, 0, buf.length)) != -1) {
                        if (!enabled.get())
                            java.util.Arrays.fill(buf, (byte) 0);
                        line.write(buf, 0, n);
                    }
                    line.drain();
                }
            } catch (Exception e) {
                break; // file unreadable / format unsupported / thread stopped
            }
            if (Thread.interrupted())
                break; // honour stop() while looping
        }
    }

    /**
     * Convert any supported format to signed 16-bit PCM so SourceDataLine can play
     * it.
     */
    private static AudioFormat toPCM(AudioFormat src) {
        return new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                src.getSampleRate() > 0 ? src.getSampleRate() : 44100f,
                16,
                src.getChannels() > 0 ? src.getChannels() : 2,
                src.getChannels() > 0 ? src.getChannels() * 2 : 4,
                src.getSampleRate() > 0 ? src.getSampleRate() : 44100f,
                false);
    }
}
