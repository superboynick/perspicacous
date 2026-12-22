package bell;
import static bell.Interop.*;
import static bell.Workshop.*;
import static bell.Cutline.Page.*;
import bell.workshop.DraftStore;
import bell.workshop.Draft;
import bell.workshop.Challenges;
import com.badlogic.gdx.Input;
import java.nio.file.*;
import java.io.IOException;
import java.util.List;

/** Hold the old map, close, launch again, replace, undo and redo. No native input. */
public final class AfterClass {
    static int cases, recovered, failures, exports, checks;
    static final String[] labels={"clean","moved","keep","overwritten","blocked","blockedUndo"};
    static int copies(Path folder,int index,String text) throws IOException {
        if (!Files.isDirectory(folder))return 0;
        try (var files=Files.list(folder)) {
            int matches=0;
            for(Path p:files.toList()){
                if(!p.getFileName().toString().contains("-slot-"+(index+1)+"-"))continue;
                if(text.equals(DraftStore.read(p)))matches++;
            }
            return matches;
        }
    }
    static String hand(int index) {
        var d=new Draft(bell.workshop.MazeMaker.create(index,42));
        int changed=0;
        for(int y=1;y<d.height()-1;y++)for(int x=2;x<d.width()-1;x++){
            if(d.at(x,y)=='.'&& d.paint(x,y,'+'))changed++;
            if(changed==7)return d.source();
        }
        throw new AssertionError("not enough floor cells");
    }

    static void change(App a,int action,Path payload)throws Exception{
        switch(action) {
            case 0 -> a.command(RANDOM);
            case 1 -> a.command(ORIGINAL);
            case 2 -> a.command(RESTORE);
            case 3 -> {
                a.command(GALLERY);
                edge.add(Input.Keys.NUM_2);
                method("galleryKeys").invoke(a);edge.clear();
                ok(a.page==COURSES,"challenge preview");
                a.command(YES);
            }
            case 4 -> a.accept(maps.get("03-Skyline"));
            case 5 -> {
                a.command(SLOT+(a.slot.index+1)%6);
                a.accept(payload);
            }
        }
    }

    static void caseTest(int index,int action,int style,Path payload)throws Exception{
        Path folder=Files.createDirectories(dir.resolve("用户 "+(index+1)+"-"+action+"-"+labels[style]));
        Path exportsPath=folder.resolve("exports");
        String old=hand(index);
        Path manual=null;
        try(App setup=new App(folder)){
            setup.command(SLOT+index);
            setup.slot.draft.replace(old);setup.slot.save();
            ok(setup.slot.storage()==WorkshopMaps.Storage.STORED&&setup.closeWindow(),"save draft");
            if(style>=1&&style<=3){
                manual=setup.export(EXPORT);
                if(style==1)Files.move(manual,folder.resolve("Moved.txt"));
                if(style==3)Files.writeString(manual,setup.slot.starter);
            }
        }
        try(App loaded=new App(folder)){
            loaded.command(SLOT+index);
            ok(loaded.slot.source().equals(old)&&!loaded.slot.draft.canUndo(),"reopened wrong draft");
            if(style==4){
                Files.writeString(exportsPath,"not a directory");
                change(loaded,action,payload);
                ok(loaded.slot.index==index&&loaded.slot.source().equals(old)&&!loaded.slot.draft.canUndo(),"blocked backup erased old map");
                ok(new WorkshopMaps(folder).select(index).source().equals(old),"blocked backup erased disk file");
                Files.move(exportsPath,folder.resolve("preserved.txt"));
                failures++;
            }
            change(loaded,action,payload);
            String next=loaded.slot.source();
            ok(loaded.slot.index==index&&!next.equals(old),"failed replacement");
            ok(copies(exportsPath,index,old)==1,"missing old");
            if(style==2)ok(DraftStore.read(manual).equals(old),"manual export altered");
            if(style==3)ok(DraftStore.read(manual).equals(loaded.slot.starter),"manual overwrite changed");
            if(style>=1&&style<=3)exports++;
            loaded.command(UNDO);
            ok(loaded.slot.source().equals(old)&&loaded.slot.draft.canRedo(),"did not restore");
            if(style==5){
                Files.move(exportsPath,folder.resolve("Old folder"));
                Files.writeString(exportsPath,"blocked");
                loaded.command(REDO);
                ok(loaded.slot.source().equals(old)&&loaded.slot.draft.canRedo(),"redo ran without backup");
                Files.move(exportsPath,folder.resolve("preserved.txt"));
                failures++;
            }
            for(int n=0;n<4;n++){
                loaded.command(REDO);ok(loaded.slot.source().equals(next),"redo");
                loaded.command(UNDO);ok(loaded.slot.source().equals(old),"undo");
                ok(copies(exportsPath,index,old)==1,"duplicate");
            }
            loaded.command(REDO);
            ok(loaded.slot.source().equals(next)&&loaded.closeWindow(),"cannot close");
        }
        try(App reopen=new App(folder)){
            reopen.command(SLOT+index);ok(!reopen.slot.source().equals(old),"wrong second opening");
            Path saved=null;
            try(var listed=Files.list(exportsPath)){
                for(Path p:listed.toList())if(DraftStore.read(p).equals(old))saved=p;
            }
            ok(saved!=null,"no recoverable backup");
            reopen.accept(saved);ok(reopen.slot.source().equals(old),"cannot import original");
            ok(copies(exportsPath,index,old)==1,"duplicate before re-visit");
            change(reopen,action,payload);
            ok(copies(exportsPath,index,old)==1,"duplicate on re-visit");
            recovered++;
        }
        cases++;
    }

    static void markerSweep(int index){
        String old=hand(index);
        Draft d=new Draft(old);
        int w=d.width(),h=d.height();
        for(char move:new char[]{'@','E'}){
            for(int x=0;x<w;x++)for(int z=0;z<h;z++){
                d.begin();
                for(int offset=-3;offset<=3;offset++)d.dragMarker(x+offset,z-offset,move);
                d.dragMarker(x,z,move);
                Draft test=new Draft(old);
                boolean moved=test.paint(x,z,move);
                ok(test.source().equals(d.source()),"intervening cell lost");
                d.finish();
                if(moved)ok(d.undo()&&d.source().equals(old),"failed marker undo");
                else ok(old.equals(d.source()),"invalid move changed map");
                checks++;
            }
        }
    }

    public static void main(String[] args)throws Exception{
        dir=Files.createTempDirectory(Path.of(System.getProperty("java.io.tmpdir")),"after-").toAbsolutePath();
        bindMock();fixtures();
        for(int index=0;index<6;index++){
            markerSweep(index);
            Path payload=Challenges.expert(index,1).export(dir);
            for(int action=0;action<6;action++)
                for(int style=0;style<labels.length;style++)caseTest(index,action,style,payload);
            System.out.printf("slot %d, cumulative pairs=%d checks=%d%n",index+1,cases,count);
        }
        System.out.printf("JDK %s, recovered %d/%d after restart, blocked writes protected %d, moved/valid/edited exports %d, marker endpoints %d, assertions %d%n",
            System.getProperty("java.version"),recovered,cases,failures,exports,checks,count);
    }
}
