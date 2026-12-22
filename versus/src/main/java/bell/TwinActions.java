package bell;

import bell.game.Commands;
import bell.ui.Canvas;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.StringJoiner;

import static bell.ui.Canvas.*;
import static java.lang.Math.*;

/** A regular tape records actions after key mapping. Only the two built-in
 * keyboard lessons have a second, literal record of the pressed keys. */
final class TwinActions {
    private static final String CODES="WSADZXTBQEHCVFG";
    private static final String[][] NAMES={
        {"W","S","A","D","Z","X","T","B","Q","E","SPACE","C","L SHIFT","F","G"},
        {"I","K","J","L","N","M","UP","DOWN","U","O","COMMA","/","R SHIFT",".","ENTER"}
    };
    private final Tape.InputTrack tape;
    private final int side,mode;
    private final String[] keys;
    private final int[] changes;
    private final Commands cmd=new Commands();

    TwinActions(Tape source,String tag,int side){
        this.side=side;
        mode=source.mode();
        tape=source.inputs();
        String bank=switch(tag){case "ROOKIE"->"Rookie";case "PUSH"->"Push";default->null;};
        keys=bank==null?null:read(bank,source);
        int[] list=new int[tape.ticks()];
        int n=0,previous=0;
        for(int i=1;i<=tape.ticks();i++){
            if(keys!=null){
                if(!keys[i].equals(keys[i-1]))list[n++]=i;
            }else{
                tape.read(i,cmd);
                int now=bits(cmd);
                if((now&~previous)!=0)list[n++]=i;
                previous=now;
            }
        }
        changes=Arrays.copyOf(list,n);
    }

    private static int bits(Commands input){
        return (input.fire?1:0)|(input.grapple||input.heldRight?2:0)|(input.jump||input.heldJump?4:0)
                |(input.dash||input.heldShift?8:0)|(input.slide?16:0)|(input.transform?32:0)|(input.turn?64:0);
    }

    private static String[] read(String bank,Tape source){
        String file="/versus/Relay/"+bank+"/Input/"+(source.mode()+1)+"-"+(source.index()+1)+".tsv";
        String[] out=new String[source.ticks()+1];
        try(InputStream in=TwinActions.class.getResourceAsStream(file)){
            if(in==null)throw new IOException("Missing input index");
            BufferedReader rows=new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            rows.readLine();
            int start=0;
            String held="";
            for(String row;(row=rows.readLine())!=null;){
                String[] fields=row.split("\t",-1);
                int at=Integer.parseInt(fields[0]);
                if(at<=start||at>=out.length)throw new IOException("Unordered keys");
                Arrays.fill(out,start,at,held);
                start=at;
                held=fields[4];
                for(int j=0;j<held.length();j++)
                    if(CODES.indexOf(held.charAt(j))<0)throw new IOException("Unknown key");
            }
            Arrays.fill(out,start,out.length,held);
        }catch(IOException err){throw new IllegalStateException(file,err);}
        return out;
    }

    // Binary search is independent of how long the previous scan or seek took.
    double nearest(double relative,int direction){
        int lo=0,hi=changes.length;
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            double stamp=tape.timeAt(changes[mid]);
            boolean before=direction>0?stamp<=relative+1e-8:stamp<relative-1e-8;
            if(before)lo=mid+1;
            else hi=mid;
        }
        int found=direction>0?lo:lo-1;
        if(found<0)return Double.NEGATIVE_INFINITY;
        if(found>=changes.length)return Double.POSITIVE_INFINITY;
        return tape.timeAt(changes[found]);
    }

    boolean literal(){return keys!=null;}

    String label(int tick,boolean zh){
        if(keys!=null){
            StringJoiner out=new StringJoiner(" + ");
            for(int j=0;j<keys[tick].length();j++)
                out.add(NAMES[side][CODES.indexOf(keys[tick].charAt(j))]);
            return out.length()==0?(zh?"松开":"RELEASE"):out.toString();
        }
        StringJoiner out=new StringJoiner("  ");
        tape.read(tick,cmd);
        if(cmd.forward!=0)out.add(cmd.forward>0?"↑":"↓");
        if(cmd.strafe!=0)out.add(cmd.strafe>0?"→":"←");
        boolean port=mode==Session.PORT;
        if(cmd.fire&&!port)out.add(zh?"开火":"FIRE");
        if(!port&&(cmd.grapple||cmd.heldRight))
            out.add(mode==0?(zh?"钩索":"HOOK"):(zh?"投掷":"THROW"));
        if(cmd.jump||cmd.heldJump||port&&cmd.fire)out.add(zh?"跳":"JUMP");
        if(cmd.dash||cmd.heldShift||port&&(cmd.grapple||cmd.heldRight))out.add(zh?"冲":"DASH");
        if(cmd.slide)out.add(zh?"滑":"SLIDE");
        if(cmd.turn)out.add(zh?"掉头":"TURN");
        if(cmd.transform)out.add(mode==0?(zh?"化魔":"DEMON"):mode==1?(zh?"回收":"PULL"):(zh?"复位":"RESET"));
        return out.length()==0?(zh?"无动作":"NEUTRAL"):out.toString();
    }

    void draw(Canvas c,Session s,boolean zh){
        int tick=s.bell==null?s.other.ticks:s.bell.ticks;
        float u=min(c.span/804,c.height/534);
        u=min(c.atLeastPixels(u,.58f),min(c.span/550,c.height/320));
        float w=346*u;
        boolean wide=c.span>1030*u;
        float x=wide?800-w*.5f+38*u:c.right-w-24*u;
        float y=c.top+(wide?18:70)*u;
        int ink=side==0?ICE:GOLD;
        c.slash(x,y,w,38*u,7*u,BLACK,.91f);
        c.slash(x,y,97*u,38*u,7*u,ink,.98f);
        c.text(Face.MONO,"#"+tick,x+51*u,y+19*u,17*u,BLACK,MID,85*u);
        c.text(Face.LABEL,label(tick,zh),x+224*u,y+19*u,19*u,WHITE,MID,222*u);
    }
}
