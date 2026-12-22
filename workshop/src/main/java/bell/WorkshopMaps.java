package bell;

import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;
import bell.workshop.Draft;
import bell.workshop.DraftStore;
import bell.workshop.MazeMaker;
import bell.workshop.MapReplay;
import bell.workshop.RoutePlan;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Map text is the single source of truth for gameplay, preview, navigation and the local ghost. */
final class WorkshopMaps {
    static final long FIRST_SEED=42L;
    enum Storage { READY, STORED, DIRTY, CONFLICT, UNREADABLE, UNWRITABLE }
    final DraftStore store;
    final ChallengeProgress goals;
    final Slot[] slots=new Slot[DraftStore.SLOTS];
    private int selected;

    WorkshopMaps(Path home){
        store=new DraftStore(home);
        goals=new ChallengeProgress(home);
        select(0);
    }

    final class Slot {
        final int index;
        final Stage stage;
        final Draft draft;
        final String starter;
        private String disk, exported;
        private Path exportedFile;
        private String previewed;
        private String id;
        private RecordBook records;
        private Session started;
        private String startLayout;
        private Storage status=Storage.READY;
        long lastSeed=FIRST_SEED;
        RoutePlan walk, open;
        MapReplay latest, guest;

        Slot(int index){
            this.index=index;
            stage=Stage.values()[index];
            starter=MazeMaker.create(index,FIRST_SEED);
            try {
                disk=store.load(index);
                if(disk!=null)status=Storage.STORED;
            }catch(IOException | SecurityException ex){
                status=Storage.UNREADABLE;
            }
            draft=new Draft(disk==null?starter:disk);
            refresh();
        }

        String source(){return draft.source();}
        boolean starter(){return starter.equals(source());}
        Storage storage(){
            if(status==Storage.UNREADABLE || status==Storage.CONFLICT || status==Storage.UNWRITABLE)
                return status;
            if(source().equals(disk))return Storage.STORED;
            return disk==null && starter()?Storage.READY:Storage.DIRTY;
        }
        boolean atRisk(){
            if(starter() || source().equals(exported))return false;
            return status==Storage.CONFLICT || status==Storage.UNREADABLE || !source().equals(disk);
        }
        void verifyCopy(){
            if(starter())return;
            if(source().equals(exported)){
                try{
                    if(source().equals(DraftStore.read(exportedFile)))return;
                }catch(IOException | SecurityException unavailable){ /* Check the slot instead. */ }
                exported=null;
                exportedFile=null;
            }
            if(!source().equals(disk))return;
            try{
                if(!source().equals(store.load(index)))status=Storage.CONFLICT;
            }catch(IOException | SecurityException unavailable){
                status=Storage.UNREADABLE;
            }
        }
        String code(){return id.substring(0,6).toUpperCase(java.util.Locale.ROOT);}
        RecordBook.Best best(){return records.best(index);}
        boolean record(Session run){
            if(run!=started || !source().equals(startLayout) || !source().equals(previewed))
                throw new IllegalArgumentException("Course changed during a run");
            return records.record(run);
        }
        boolean scoreSaved(){return records.writable;}
        void mark(ChallengeProgress.Attempt goal,Session run){
            if(run!=started || !source().equals(startLayout))return;
            goal.award=goal.evaluate(run.bell);
            if(goal.award!=0)goal.saved=goals.mark(goal.award);
        }
        Session newRace(){
            startLayout=source();
            started=new Session(new Run(stage,new Maze(startLayout)));
            return started;
        }

        void plan(){
            walk=RoutePlan.solve(source(),false);
            open=draft.count('%')==0?walk:RoutePlan.solve(source(),true);
        }

        boolean refresh(){
            if(source().equals(previewed))return false;
            previewed=source();
            plan();
            id=identity(index,previewed);
            records=new RecordBook(store.folder().resolve("records").resolve(id));
            return true;
        }

        boolean generate(){
            for(int i=0;i<32;i++){
                String next=MazeMaker.create(index,++lastSeed);
                if(!next.equals(source()))return draft.replace(next);
            }
            return false;
        }

        boolean useCampaign(){
            Maze m=stage.maze();
            var map=new StringBuilder();
            for(int z=0;z<m.depth;z++){
                for(int x=0;x<m.width;x++)map.append(m.at(x,z));
                map.append('\n');
            }
            return draft.replace(map.toString());
        }

        void save(){
            draft.finish();
            refresh();
            if(status==Storage.UNREADABLE || status==Storage.CONFLICT || source().equals(disk))return;
            if(disk==null && starter())return;
            try {
                store.save(index,disk,source());
                disk=source();
                status=Storage.STORED;
            } catch(DraftStore.ConflictException conflict){
                status=Storage.CONFLICT;
            } catch(IOException | SecurityException failed){
                status=Storage.UNWRITABLE;
            }
        }

        Path export() throws IOException {
            Path path=store.export(index,source());
            exported=source();
            exportedFile=path;
            return path;
        }
    }

    // A geometry edit gets its own score. Undo restores access to the old ghost.
    private static String identity(int slot,String source){
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            digest.update((byte)slot);
            return HexFormat.of().formatHex(digest.digest(source.getBytes(StandardCharsets.US_ASCII)));
        }catch(NoSuchAlgorithmException impossible){
            throw new AssertionError(impossible);
        }
    }

    Slot peek(int index){
        if(index<0 || index>=slots.length)throw new IllegalArgumentException("Slot");
        if(slots[index]==null)slots[index]=new Slot(index);
        return slots[index];
    }

    Slot select(int index){
        Slot selectedSlot=peek(index);
        selected=index;
        return selectedSlot;
    }

    Slot slot(){return slots[selected];}
    void verifyCopies(){
        for(Slot slot:slots)if(slot!=null)slot.verifyCopy();
    }
    int risk(){
        for(Slot slot:slots)if(slot!=null && slot.atRisk())return slot.index;
        return -1;
    }
    int riskMask(){
        int mask=0;
        for(Slot slot:slots)if(slot!=null && slot.atRisk())mask|=1<<slot.index;
        return mask;
    }
}
