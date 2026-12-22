package bell;

import bell.game.Cue;
import bell.game.Run;
import bell.render.CameraOffset;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static com.badlogic.gdx.graphics.GL20.*;

/**
 * Capture a single imported ghost with the desktop renderer at 60 fps.
 * Frame n contains the view after min(2*n, ticks) physics steps. This
 * includes frame zero and a frame with the final result still in play.
 * Audio events can be mixed offline with CUTLINE's tools/sound/reel.py.
 */
public final class CaptureRival extends Cutline {
    private static final int WIDTH = 1280, HEIGHT = 720;
    private final CameraOffset eye = new CameraOffset();
    private final Tape tape;
    private final Tape.Player replay;
    private final Path output;
    private final StringBuilder sheet = new StringBuilder();
    private final byte[] pixels = new byte[WIDTH * HEIGHT * 4];
    private final ByteBuffer image = ByteBuffer.allocateDirect(pixels.length);
    private Process ffmpeg;
    private OutputStream stream;
    private FrameBuffer scene;
    private int frame, feet;
    private boolean done;

    private CaptureRival(Path directory, Tape source) {
        super(directory.resolve("profile"), new Options(), true);
        options.zh = true;
        options.quality = 2;
        output = directory;
        tape = source;
        replay = tape.player();
        mode = tape.mode();
        level = tape.index();
        game = replay.session();
        page = Page.PLAY;
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) throw new IllegalArgumentException("Use an input .ctape and a fresh directory");
        var recording = RaceExchange.read(Path.of(args[0]));
        Path out = Files.createDirectory(Path.of(args[1]).toAbsolutePath());
        var app = new CaptureRival(out, recording.tape());
        var cfg = Launcher.configuration(app, true, true);
        cfg.setWindowedMode(960, 540);
        new Lwjgl3Application(app, cfg);
        if (!app.done) throw new IOException("Capture interrupted");
    }

    @Override protected void captureMouse(boolean capture) {}

    @Override public void resize(int width, int height) {
        if (canvas != null) canvas.resize(WIDTH, HEIGHT);
    }

    @Override public void create() {
        super.create();
        scene = new FrameBuffer(Pixmap.Format.RGBA8888, WIDTH, HEIGHT, false);
        canvas.resize(WIDTH, HEIGHT);
        renderer.seek(game, options);
        hud.reset();
        eye.reset();
        audio("beat", Soundtrack.stageMusic(mode, level), .53f);
        try {
            ffmpeg = new ProcessBuilder("ffmpeg", "-v", "error", "-n", "-f", "rawvideo",
                    "-pixel_format", "rgba", "-video_size", WIDTH + "x" + HEIGHT, "-framerate", "60",
                    "-i", "pipe:0", "-vf", "vflip,scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p",
                    "-color_range", "tv", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709",
                    "-c:v", "libx264", "-threads", "4", "-preset", "veryfast", "-crf", "15",
                    "-movflags", "+faststart", output.resolve("master.mp4").toString())
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            stream = ffmpeg.getOutputStream();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    private void audio(String kind, String asset, float gain) {
        sheet.append(frame).append('\t').append(kind).append('\t').append(asset)
                .append('\t').append(gain).append("\t0\n");
    }

    private void step() {
        eye.beforeTick(game.player);
        if (!replay.step() || !replay.valid()) throw new AssertionError("Invalid step");
        eye.sample(game.player, 0);
        for (Cue cue : game.events) {
            String name = Soundtrack.effect(cue, game, feet);
            if (cue.kind() == Cue.Kind.FOOT) feet++;
            if (!Gdx.files.internal("audio/" + name + ".wav").exists()) name = Soundtrack.name(0, cue.kind());
            audio("fx", name, Soundtrack.gain(cue.kind()));
        }
        drainEvents();
    }

    @Override public void render() {
        if (done) return;
        int start = replay.tickNumber();
        while (replay.tickNumber() < frame * 2 && !replay.finished()) step();
        if (replay.tickNumber() != Math.min(tape.ticks(), 2 * frame)) throw new AssertionError("Clock");
        float dt = (replay.tickNumber() - start) * Run.STEP;
        age += dt;
        clock += dt;
        renderer.draw(game, options, null, dt, eye, scene);
        scene.begin();
        canvas.begin();
        hud.draw(this, renderer.camera, dt);
        canvas.end();
        image.clear();
        Gdx.gl.glPixelStorei(GL_PACK_ALIGNMENT, 1);
        Gdx.gl.glReadPixels(0, 0, WIDTH, HEIGHT, GL_RGBA, GL_UNSIGNED_BYTE, image);
        scene.end();
        if (Gdx.gl.glGetError() != GL_NO_ERROR) throw new AssertionError("OpenGL at " + frame);
        image.rewind().get(pixels);
        try {
            stream.write(pixels);
            frame++;
            if (!replay.finished()) return;
            stream.close();
            if (ffmpeg.waitFor() != 0) throw new IOException("FFmpeg failed");
            if (!replay.valid() || game.state() != Run.State.CLEARED || !game.grade(game.time()).equals("S")
                    || frame != 1 + (tape.ticks() + 1) / 2) throw new AssertionError("Result");
            audio("end", "-", 0);
            Files.writeString(output.resolve("master.tsv"), sheet, StandardOpenOption.CREATE_NEW);
            System.out.println("Verified " + tape.ticks() + " physics ticks and " + frame + " frames in " + output);
            done = true;
            Gdx.app.exit();
        } catch (IOException e) { throw new UncheckedIOException(e); }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override public void dispose() {
        if (scene != null) scene.dispose();
        if (ffmpeg != null && ffmpeg.isAlive()) ffmpeg.destroy();
        super.dispose();
    }
}
