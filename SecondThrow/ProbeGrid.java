package bell.whiteout;

import bell.game.Commands;
import static java.lang.Math.*;

public final class ProbeGrid {
    private static int readouts, cues;
    private static void verify(Whiteout w,boolean locked){
        CombatSight sight=new CombatSight();
        sight.scan(w,71,16f/9);
        String zh=w.secondThrow(true,"UP","PGUP");
        String en=w.secondThrow(false,"W","G");
        boolean visibleHint=zh!=null && zh.contains("再按 PGUP");
        if(locked!=sight.hurl || visibleHint!=locked || locked!=(en!=null && en.contains("Press G")))
            throw new AssertionError("cue "+readouts+" "+w.ticks+" "+en+" "+locked);
        readouts++;
        if(locked)cues++;
    }
    public static void main(String[] args){
        Scan.verify=ProbeGrid::verify;
        BridgeGrid.main(args);
        if(readouts!=16200 || cues!=14739)
            throw new AssertionError(readouts+" rows "+cues+" prompts");
        System.err.println("Matched "+readouts+" reticles in zh and en, "+cues+" affirmative prompts.");
        int checks=0;
        for(int variant=0;variant<10;variant++){
            Whiteout w=new Whiteout(0);
            Commands c=new Commands();
            c.grapple=true;c.forward=1;
            for(int i=0;i<147;i++)w.advance(c);
            c.clear();
            if(w.secondThrow(false,"W","G")==null)throw new AssertionError("setup");
            switch(variant){
                case 0 -> w.player.look(.3f,0);
                case 1 -> w.player.look(-1.5f,0);
                case 2 -> w.player.look(0,.4f);
                case 3 -> w.player.look(0,-.4f);
                case 4 -> c.fire=true;
                case 5 -> c.grapple=true;
                case 6 -> c.dash=true;
                case 7 -> c.slide=true;
                case 8 -> c.strafe=1;
                case 9 -> c.forward=1;
            }
            for(int i=0;i<(variant>=8?48:1);i++)w.advance(c);
            if(w.secondThrow(false,"W","G")!=null)throw new AssertionError("retained "+variant);
            checks++;
        }
        System.err.println("Exited advice in "+checks+" alternative routes.");
    }
}
