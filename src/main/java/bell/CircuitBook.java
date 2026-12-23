package bell;

import java.io.*;
import java.nio.file.*;
import static java.nio.file.StandardCopyOption.*;

/** Full-world personal bests have their own files. Individual course records
 * remain useful even when the player steps out of a circuit early. */
public final class CircuitBook {
    private static final int MAGIC=0x43524331; // CRC1
    private final Path home,folder;
    private final Result[] best=new Result[Catalog.MODES];
    public boolean writable=true;

    public static final class Result {
        private final double[] times;
        private final int[] attempts;
        private final double total;
        private final int runs;

        Result(double[] times,int[] attempts) {
            this.times=times.clone();
            this.attempts=attempts.clone();
            double sum=0;
            int count=0;
            for(int i=0;i<times.length;i++) {
                sum+=times[i];
                count+=attempts[i];
            }
            // Moving a retry to a different leg can change the last bits of
            // the sum even when both runs used the very same number of ticks.
            total=Math.round(sum*1_000_000_000d)/1_000_000_000d;
            runs=count;
        }
        public double leg(int index){return times[index];}
        public int attempts(int index){return attempts[index];}
        public int retries(){return runs-times.length;}
        public double total(){return total;}
    }

    public CircuitBook(Path home) {
        this.home=home;
        folder=home.resolve("circuits");
        for(int i=0;i<best.length;i++)best[i]=read(i);
    }
    public Result best(int mode){return best[mode];}
    public Circuit start(int mode){return new Circuit(mode,best[mode]);}

    public boolean submit(Circuit run) {
        if(!run.complete())return false;
        return ScoreLock.update(home,canWrite->submit(run,canWrite));
    }

    private boolean submit(Circuit run,boolean canWrite) {
        int m=run.mode;
        Result r=run.result();
        Result disk=read(m);
        if(disk!=null && (best[m]==null || disk.total()<best[m].total()))best[m]=disk;
        if(best[m]!=null && best[m].total()<=r.total())return false;
        best[m]=r;
        run.record=true;
        writable=canWrite && write(m,r);
        return true;
    }

    private Path file(int mode){return folder.resolve(Catalog.circuitName(mode)+".bin");}

    private boolean write(int mode,Result run) {
        Path temp=null;
        try {
            Files.createDirectories(folder);
            temp=Files.createTempFile(folder,"circuit-", ".tmp");
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))){
                out.writeInt(MAGIC);
                out.writeInt(mode);
                out.writeInt(run.times.length);
                for(int i=0;i<run.times.length;i++) {
                    out.writeDouble(run.leg(i));
                    out.writeInt(run.attempts(i));
                }
            }
            try{Files.move(temp,file(mode),ATOMIC_MOVE,REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(temp,file(mode),REPLACE_EXISTING);}
            return true;
        } catch(IOException ex){
            System.err.println("Could not save circuit. "+ex.getMessage());
            return false;
        } finally {
            if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException ignored){}
        }
    }

    private Result read(int mode) {
        Path path=file(mode);
        if(!Files.isRegularFile(path))return null;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
            if(in.readInt()!=MAGIC || in.readInt()!=mode || in.readInt()!=Catalog.COUNTS[mode])return null;
            double[] times=new double[Catalog.COUNTS[mode]];
            int[] attempts=new int[times.length];
            for(int i=0;i<times.length;i++){
                times[i]=in.readDouble();
                attempts[i]=in.readInt();
                if(!(times[i]>0 && times[i]<1e7) || attempts[i]<1 || attempts[i]>1_000_000)return null;
            }
            if(in.read()!=-1)return null;
            return new Result(times,attempts);
        } catch(IOException e){return null;}
    }
}
