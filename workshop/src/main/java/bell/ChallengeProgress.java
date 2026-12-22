package bell;

import bell.game.Commands;
import bell.game.Run;
import bell.workshop.Challenges;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/**
 * A player earns four independent marks on the three original challenges.
 * Separate files let two players complete different objectives concurrently.
 */
final class ChallengeProgress {
    private static final String[] FILES={"keyhole", "fork-left", "fork-right", "skyline"};
    private static final int[] REQUIRED={1, 2|4, 8};
    private final Path folder;
    private int earned;

    ChallengeProgress(Path root){
        folder=root.resolve("challenges");
        refresh();
    }

    void refresh(){
        for(int i=0;i<FILES.length;i++){
            try {
                if(Files.isRegularFile(folder.resolve(FILES[i]),NOFOLLOW_LINKS))earned|=1<<i;
            }catch(SecurityException blocked){return;}
        }
    }

    boolean complete(int i){return (earned&REQUIRED[i])==REQUIRED[i];}
    boolean have(int mark){return (earned&mark)!=0;}
    int count(){return Integer.bitCount(earned);}

    boolean mark(int bit){
        int i=Integer.numberOfTrailingZeros(bit);
        if(i>=FILES.length || Integer.bitCount(bit)!=1)return false;
        earned|=bit;
        Path target=folder.resolve(FILES[i]);
        try{
            Files.createDirectories(folder);
            if(!Files.isDirectory(folder,NOFOLLOW_LINKS))return false;
            if(!Files.exists(target,NOFOLLOW_LINKS))Files.createFile(target);
            return Files.isRegularFile(target,NOFOLLOW_LINKS);
        }catch(IOException | SecurityException unavailable){
            try{return Files.isRegularFile(target,NOFOLLOW_LINKS);}
            catch(SecurityException blocked){return false;}
        }
    }

    static final class Attempt {
        final int id;
        boolean onlyDashAndFire=true;
        int award;
        boolean saved;

        Attempt(String source){id=Challenges.find(source);}

        void capture(Commands c){
            if(id!=0)return;
            if(c.forward!=0 || c.strafe!=0 || c.slide || c.jump || c.transform || c.grapple || c.turn)
                onlyDashAndFire=false;
        }

        int evaluate(Run run){
            if(run.state!=Run.State.CLEARED)return 0;
            return switch(id){
                case 0 -> onlyDashAndFire && run.dashes>0 && run.shots>0?1:0;
                case 1 -> run.time()<577./Run.HZ && run.trace.splits.size()==2 ?
                        (run.trace.splits.get(0).seal()==0 ? 2 : 4):0;
                case 2 -> run.shots==0 && run.kills==2?8:0;
                default -> 0;
            };
        }
    }
}
