package bell;

import bell.game.Maze;
import bell.game.Run;
import bell.game.Stage;
import bell.workshop.Challenges;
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
import java.util.HashMap;
import java.util.Map;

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
        private final Map<String,Session> pendingBest=new HashMap<>();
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
        boolean needsBackup(){
            verifyCopy();
            if(atRisk())return true;
            if(starter() || source().equals(exported) || draft.generated())return false;
            // On restart the slot file is plain text. Treat every unknown layout as handmade.
            return Challenges.find(source())<0 && !source().equals(campaign());
        }
        void verifyCopy(){
            if(status==Storage.CONFLICT || status==Storage.UNREADABLE)checkIdentical();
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
            retryBest();
            boolean improved=records.record(run);
            if(improved){
                if(records.writable)pendingBest.remove(id);
                else pendingBest.put(id,run);
            }
            return improved;
        }
        private RecordBook loadRecords(String layout){
            return new RecordBook(store.folder().resolve("records").resolve(layout));
        }
        // Keep the original layout id through edits and undo. Another window
        // may have set a faster record while this folder was unavailable.
        private void retryBest(){
            Session best=pendingBest.get(id);
            if(best!=null && trySaving(id,best))pendingBest.remove(id);
        }
        private boolean trySaving(String layout,Session best){
            RecordBook fresh=loadRecords(layout);
            fresh.record(best);
            if(layout.equals(id))records=fresh;
            return fresh.writable && fresh.best(index)!=null && fresh.best(index).time()<=best.time();
        }
        boolean retainedScore(){return !pendingBest.isEmpty();}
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
            if(pendingBest.containsKey(id))retryBest();
            else records=loadRecords(id);
            return true;
        }

        boolean generate(){
            for(int i=0;i<32;i++){
                String next=MazeMaker.create(index,++lastSeed);
                if(!next.equals(source()))return draft.replace(next,true);
            }
            return false;
        }

        boolean useCampaign(){return draft.replace(campaign());}

        private String campaign(){
            Maze m=stage.maze();
            var map=new StringBuilder();
            for(int z=0;z<m.depth;z++){
                for(int x=0;x<m.width;x++)map.append(m.at(x,z));
                map.append('\n');
            }
            return map.toString();
        }

        void save(){
            draft.finish();
            refresh();
            if(status==Storage.UNREADABLE || status==Storage.CONFLICT){
                checkIdentical();
                return;
            }
            if(source().equals(disk))return;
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

        private void checkIdentical(){
            try{
                if(source().equals(store.load(index))){
                    disk=source();
                    status=Storage.STORED;
                }
            }catch(IOException | SecurityException unavailable){ /* Never overwrite an unknown slot. */ }
        }

        Path export() throws IOException {return copy(false);}
        Path copy(boolean backup) throws IOException {
            Path path=backup?store.backup(index,source()):store.export(index,source());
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
        for(Slot slot:slots)if(slot!=null){
            slot.verifyCopy();
            slot.pendingBest.entrySet().removeIf(e->slot.trySaving(e.getKey(),e.getValue()));
        }
    }
    boolean unsavedScores(){
        for(Slot slot:slots)if(slot!=null && slot.retainedScore())return true;
        return false;
    }
    int risk(){
        for(Slot slot:slots)if(slot!=null && (slot.atRisk()||slot.retainedScore()))return slot.index;
        return -1;
    }
    int riskMask(){
        int mask=0;
        for(Slot slot:slots)if(slot!=null && (slot.atRisk()||slot.retainedScore()))mask|=1<<slot.index;
        return mask;
    }
}
