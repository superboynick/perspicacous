package bell;
import static bell.Interop.*;
import static bell.Workshop.*;
import static bell.WorkshopRace.Source.*;
import static bell.Cutline.Page.*;
import bell.workshop.*;
import java.nio.file.*;
import java.util.*;
import com.badlogic.gdx.Input;
public class SharingMatrix {
    public static void main(String[]args)throws Exception{
        dir=Files.createTempDirectory(Path.of(System.getProperty("java.io.tmpdir")),"matrix-").toAbsolutePath();
        bindMock();fixtures();
        Path file=dir.resolve("交换 (1) [已下载].MAZERUN");
        Path profile=dir.resolve("PROFILE");
        String[] saved=new String[6];
        int pair=0,text=0,skips=0;
        try(App a=new App(profile)){
            for(var p:runs.values())for(var q:runs.values()){
                a.accept(p);
                Files.copy(q,file,StandardCopyOption.REPLACE_EXISTING);
                var other=MapReplay.load(q);
                a.drop(file);
                ok(a.page==COURSES,"No confirmation");
                boolean same=a.maps.peek(other.slot()).source().equals(other.source());
                ok(a.sameLayout()==same,"Compared active slot instead of destination");
                a.command(YES);
                a.command(INSPECT);
                a.ready();
                ok(a.race.source==GUEST&&a.race.route==a.review.tape,"Background route stole rival");
                Path export=a.export(EXPORT_RUN);
                ok(Files.mismatch(q,export)==-1,"Wrong challenge after overwrite");
                a.command(Workshop.BACK);pair++;
                ok(a.maps.goals.count()==0&&a.slot.best()==null,"record bleed");
                a.filesDropped(new String[]{file.toString()});
                receive.invoke(a);
                edge.add(Input.Keys.ESCAPE);
                checkImport.invoke(a);edge.clear();
                ok(a.page==HOME&&a.incoming==null&&loading.get(a)==null,"Cancel did not release import");
                ok(a.race.source==GUEST&&a.race.route.ticks()==other.ticks(),"Cancel stole guest");skips++;
            }
            for(int i=0;i<6;i++)for(Path p:maps.values()){
                a.command(SLOT+i);a.ready();
                String target=DraftStore.read(p);
                if(target.equals(a.slot.source())){a.command(RESTORE);a.ready();}
                a.accept(p);text++;
                ok(a.level==i&&a.slot.index==i&&a.slot.source().equals(target),"wrong target for text");
                ok(a.slot.best()==null&&a.maps.goals.count()==0,"text contamination");
                ok(a.race.route==null||a.race.route.slot()==i&&a.race.route.source().equals(target),"stale race route");
                saved[i]=target;
            }
            ok(a.closeWindow(),"close with no risk");
        }
        try(App a=new App(profile)){
            for(int i=0;i<6;i++){
                a.command(SLOT+i);a.ready();ok(a.slot.source().equals(saved[i]),"wrong source on restart");
                ok(a.slot.best()==null&&a.race.source==EXPERT,"reopened score");
            }
            ok(a.maps.goals.count()==0,"reopened marks");
        }
        System.out.printf("JDK %s: %d ordered rival pairs, %d canceled async offers, %d text insertions across 6 slots. %d checks%n",System.getProperty("java.version"),pair,skips,text,count);
    }
}
