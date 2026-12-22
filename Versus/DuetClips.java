package bell;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Frame-indexed, silent replacement for the VERSUS sound device.
 * Assign frame before sending input. Call TwinAudio.dispose(), then close().
 * Retain row order for simultaneous stop and play commands. */
public final class DuetClips implements TwinAudio.Clips, AutoCloseable {
    public int frame;
    private int last=-1;
    private long voices;
    private boolean closed;
    private final BufferedWriter file;

    public DuetClips(Path dir) {
        try {
            Files.createDirectories(dir);
            file=Files.newBufferedWriter(dir.resolve("duet.tsv"),StandardOpenOption.CREATE_NEW);
            file.write("frame\tevent\tid\tvoice\tgain\tpitch\tpan\n");
            file.flush();
        } catch(IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private void row(String type,String id,long voice,float gain,float pitch,float pan) {
        if(closed||frame<0||frame<last)throw new AssertionError("Invalid sound frame "+frame+" after "+last);
        if(!Float.isFinite(gain)||!Float.isFinite(pitch)||!Float.isFinite(pan))
            throw new AssertionError("Non-finite sound controls");
        last=frame;
        try {
            file.write(frame+"\t"+type+"\t"+id+"\t"+voice+"\t"+gain+"\t"+pitch+"\t"+pan+"\n");
        } catch(IOException failure) {
            // TwinAudio handles unavailable hardware. An offline write error must surface.
            throw new AssertionError("Cannot record sound commands at frame "+frame,failure);
        }
    }

    @Override public Sound sound(String id) {
        if(DuetClips.class.getResource("/audio/"+id+".wav")==null)return null;
        return (Sound)Proxy.newProxyInstance(Sound.class.getClassLoader(),new Class<?>[]{Sound.class},
                (self,method,args)->switch(method.getName()){
                    case "hashCode" -> id.hashCode();
                    case "equals" -> self==args[0];
                    case "toString" -> "Captured sound "+id;
                    case "play" -> {
                        float gain=args==null?1f:(float)args[0];
                        float pitch=args!=null&&args.length==3?(float)args[1]:1f;
                        float pan=args!=null&&args.length==3?(float)args[2]:0f;
                        row("play",id,++voices,gain,pitch,pan);
                        yield voices;
                    }
                    case "stop" -> {
                        row("stop",id,args==null?0L:(long)args[0],0,1,0);
                        yield null;
                    }
                    case "dispose" -> null; // TwinAudio has already stopped every active sound.
                    default -> throw new AssertionError("Unexpected Sound call "+method);
                });
    }

    /** Track the game's changes as production notes. The finished edit has one score. */
    @Override public Music music(String id) {
        String track=DuetClips.class.getResource("/audio/"+id+".ogg")==null?"menu":id;
        return new Music(){
            private boolean playing,loop;
            private float volume=1f,pan,position;
            private int started;
            private void note(String event){row(event,track,0,volume,1,pan);}
            public void play(){
                if(!playing)started=frame;
                playing=true;note("music_play");
            }
            public void pause(){position=getPosition();playing=false;note("music_pause");}
            public void stop(){playing=false;position=0;note("music_stop");}
            public boolean isPlaying(){return playing;}
            public void setLooping(boolean on){loop=on;note(on?"music_loop":"music_once");}
            public boolean isLooping(){return loop;}
            public void setVolume(float value){volume=value;note("music_volume");}
            public float getVolume(){return volume;}
            public void setPan(float value,float gain){pan=value;volume=gain;note("music_pan");}
            public void setPosition(float seconds){
                position=seconds;started=frame;row("music_seek",track,0,volume,seconds,pan);
            }
            public float getPosition(){return position+(playing?(frame-started)/60f:0);}
            public void setOnCompletionListener(OnCompletionListener listener){
                if(listener!=null)throw new AssertionError("Offline playback has no callbacks");
            }
            public void dispose(){playing=false;note("music_dispose");}
        };
    }

    @Override public void close(){
        if(closed)return;
        try {
            row("end","-",voices,0,1,0);
        } finally {
            closed=true;
            try{file.close();}
            catch(IOException failure){throw new UncheckedIOException(failure);}
        }
    }
}
