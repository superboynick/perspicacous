import com.badlogic.gdx.backends.lwjgl3.audio.OggInputStream;
import com.badlogic.gdx.backends.lwjgl3.audio.Wav.WavInputStream;
import com.badlogic.gdx.files.FileHandle;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Smoke test the exact desktop decoders without opening a sound device. */
public final class CheckDecoder {
    private static final int RATE = 44100;
    private static final Map<String, Integer> LENGTHS = Map.of(
            "menu", 60 * RATE, "chase", 64 * RATE,
            "middle", 60 * RATE, "fury", 2520000,
            "cutline", 2352000, "snowfall", 64 * RATE, "avalanche", 2903040,
            "wake", 60 * RATE, "redline", 64 * RATE);

    public static void main(String[] args) throws Exception {
        Path dir = Path.of("src/main/resources/audio");
        int effects = 0;
        try (var files = Files.newDirectoryStream(dir, "*.wav")) {
            for (Path file : files) {
                try (var in = new WavInputStream(new FileHandle(file.toFile()))) {
                    int size = in.dataRemaining;
                    if (in.channels != 1 || in.bitDepth != 16 || in.sampleRate != RATE
                            || size < 1 || in.readAllBytes().length != size) {
                        throw new IllegalStateException("Invalid WAV " + file);
                    }
                    effects++;
                }
            }
        }
        if (effects != 72) throw new IllegalStateException("Expected 72 WAVs");
        System.out.println("Decoded " + effects + " mono WAV effects.");
        for (var entry : LENGTHS.entrySet()) {
            Path file = dir.resolve(entry.getKey() + ".ogg");
            try (var in = new OggInputStream(Files.newInputStream(file))) {
                if (in.getChannels() != 2 || in.getSampleRate() != RATE) {
                    throw new IllegalStateException("Invalid Ogg " + file);
                }
                var pcm = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.nativeOrder());
                int frames = pcm.limit() / 4;
                int delta = frames - entry.getValue();
                int discontinuity = 0;
                for (int c = 0; c < 4; c += 2) {
                    int start = pcm.getShort(c);
                    int end = pcm.getShort(pcm.limit() - 4 + c);
                    discontinuity = Math.max(discontinuity, Math.abs(start - end));
                }
                System.out.printf("%-8s %d frames (%+d), seam step %d / 32768%n",
                        entry.getKey(), frames, delta, discontinuity);
                if (delta != 0 || discontinuity > 100) {
                    throw new IllegalStateException("Check loop edge " + file);
                }
            }
        }
    }
}
