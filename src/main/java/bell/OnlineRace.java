package bell;

import bell.breakline.Breakline;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import bell.net.*;
import com.badlogic.gdx.Gdx;
import static bell.Controls.pressed;
import static com.badlogic.gdx.Input.Keys.*;

/** One player, one local simulation. The room owns the start and the two scores. */
public final class OnlineRace implements AutoCloseable {
    public int course,seat=-1,ping=-1,opponentGates,gates;
    public String code="",typed="",message="";
    public boolean configured,busy,reconnecting,hostAllowed,inviteLoaded;
    public Board board;
    final Cutline.Page previousPage;
    final int previousMode,previousLevel,previousChoice;
    private final RelayAddress local;
    private RelayAddress address;
    private final LinkClock clock=new LinkClock();
    private final LiveTrail trail=new LiveTrail();
    private RelayLink link;
    private String token="",finishLine="",lastSample="";
    private int attempt=1,resetCount,finished;
    private long connectedAt,start,nextPing,nextSample,expires,disconnected,again,heard;
    private int frameMillis,lastSentMillis;
    private boolean seated;
    private static final String ALPHABET="ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public OnlineRace(Cutline a,int selected){
        previousPage=a.page;
        previousMode=a.mode;
        previousLevel=a.level;
        previousChoice=a.choice;
        course=selected;
        local=RelayAddress.local();
        clearInvite();
    }

    private void clearInvite(){
        typed="";
        inviteLoaded=false;
        address=local;
        configured=address!=null;
        hostAllowed=configured && address.host();
    }

    private void note(String text){
        message=text;
        expires=RelayLink.now()+3200;
    }

    private void paste(Cutline a){
        try{
            String s=Gdx.app.getClipboard().getContents();
            if(s==null || s.length()>768)throw new IllegalArgumentException();
            s=s.strip();
            if(s.startsWith("CUT1 ")){
                RelayAddress loaded=RelayAddress.invite(s);
                typed=loaded.room;
                address=loaded;
                inviteLoaded=true;
            }else if(local!=null){
                String id=RoomCode.format(s);
                clearInvite();
                typed=id;
            }else throw new IllegalArgumentException();
            message="";
        }catch(RuntimeException bad){
            clearInvite();
            note(a.t("Paste the full invitation from your host.","请粘贴房主复制的完整邀请"));
        }
    }

    private void connect(){
        if(token.isEmpty())clock.clear();
        long now=RelayLink.now();
        String hello=token.isEmpty()?address.hello(typed,course):"HELLO port1 BACK "+code+" "+token;
        link=new RelayLink(address,hello);
        connectedAt=heard=now;
        seated=false;
        busy=true;
        message="";
    }

    void action(Cutline a,int click){
        boolean enter=pressed(ENTER)||pressed(NUMPAD_ENTER)||click==ENTER;
        if(reconnecting || busy)return;
        if(seat>=0){
            if(pressed(C) || click==C){
                try{
                    Gdx.app.getClipboard().setContents(address.share(code));
                    note(a.t("Invite copied. Send it to your rival.","已复制邀请，发给对手即可"));
                }catch(RuntimeException e){note(a.t("Could not copy invite","复制失败"));}
            }
            if(enter && board!=null && (board.start()==0 || board.complete())){
                link.send("R "+board.round()+" "+(board.ready(seat)?0:1));
                message="";
            }
            return;
        }
        if(click==V || pressed(V) && (Gdx.input.isKeyPressed(CONTROL_LEFT)||Gdx.input.isKeyPressed(CONTROL_RIGHT))){
            paste(a);
            return;
        }
        if(pressed(BACKSPACE)||click==BACKSPACE||pressed(FORWARD_DEL)){
            if(inviteLoaded || typed.length()<=1)clearInvite();
            else typed=typed.substring(0,typed.length()-1);
            message="";
            return;
        }
        if(configured && !inviteLoaded && typed.length()<8){
            for(int i=0;i<ALPHABET.length() && typed.length()<8;i++){
                char c=ALPHABET.charAt(i);
                if(pressed(c>='A'?A+c-'A':NUM_0+c-'0'))typed+=c;
            }
        }
        if(typed.isEmpty() && hostAllowed){
            if(pressed(LEFT)||pressed(UP)||click==LEFT)course=(course+5)%6;
            if(pressed(RIGHT)||pressed(DOWN)||click==RIGHT)course=(course+1)%6;
        }
        if(enter){
            if(address==null || typed.isEmpty() && !hostAllowed){paste(a);return;}
            if(!typed.isEmpty() && typed.length()!=8){note(a.t("Enter all eight characters","请输入八位房间码"));return;}
            connect();
        }
    }

    public int elapsed(){
        if(start==0)return 0;
        return finished>0?finished:(int)Math.min(600000,RelayLink.now()-start);
    }

    private void handle(RelayLink.Message m){
        String[] f=m.line().split(" ");
        long t=m.at();
        heard=t;
        switch(f[0]){
            case "SEAT" -> {
                if(f.length!=6 || !f[3].matches("[a-zA-Z0-9_-]{32}"))throw new IllegalArgumentException();
                String id=RoomCode.format(f[1]);
                int slot=Integer.parseInt(f[2]),map=Integer.parseInt(f[5]);
                if(slot<0||slot>1||map<0||map>5||!code.isEmpty()&&(!id.equals(code)||slot!=seat||course!=map))
                    throw new IllegalArgumentException();
                code=id;seat=slot;token=f[3];course=map;
                gates=new Breakline(map).gateCount();
                clock.sample(link.helloTime(),t,Long.parseLong(f[4]));
                seated=true;
                nextPing=0;
            }
            case "T" -> {
                long sent=Long.parseLong(f[1]);
                if(sent<connectedAt || sent>t)throw new IllegalArgumentException();
                int previousPing=clock.ping();
                clock.sample(sent,t,Long.parseLong(f[2]));
                ping=clock.ping();
                // Refine only while runners are held at the line. Keep GO fixed
                // for the last second and the full race, even on a reconnect.
                if(board!=null && start>t+1250 && ping<previousPing){
                    long refined=t+board.start()-clock.serverTime(t);
                    if(refined>t+1000 && Math.abs(refined-start)<=500)start=refined;
                }
            }
            case "ROOM" -> {
                if(!seated)throw new IllegalArgumentException();
                Board b=Board.parse(f);
                if(b.start()>0 && (board==null || board.round()!=b.round() || start==0)){
                    if(!clock.synced())throw new IllegalArgumentException();
                    start=t+b.start()-clock.serverTime(t);
                    trail.clear();
                    opponentGates=0;
                    attempt=1;
                    resetCount=finished=lastSentMillis=0;
                    finishLine=lastSample="";
                    nextSample=0;
                    message="";
                }else if(b.start()==0){
                    start=0;
                    finished=0;
                    finishLine=lastSample="";
                    trail.clear();
                }
                board=b;
                if(reconnecting && !finishLine.isEmpty() && b.finish(seat)==-2){
                    if(!lastSample.isEmpty())link.send(lastSample);
                    link.send(finishLine);
                }
                busy=reconnecting=false;
                disconnected=0;
            }
            case "S" -> {
                Echo e=Echo.parse(f);
                if(board!=null && board.round()==e.round() && e.gates()<=gates){
                    opponentGates=e.gates();
                    trail.add(e.sample(),e.attempt());
                }
            }
            default -> throw new IllegalArgumentException();
        }
    }

    private void failed(Cutline a,String reason){
        if(link!=null)link.abort();
        link=null;
        seat=-1;board=null;start=0;
        ping=-1;
        if(reason.equals("GONE")||reason.equals("EXPIRED")||reason.equals("FULL"))clearInvite();
        busy=reconnecting=seated=false;
        code=token=finishLine=lastSample="";
        disconnected=0;
        finished=0;
        trail.clear();
        note(switch(reason){
            case "GONE","EXPIRED" -> a.t("Room expired or not found.","房间已关闭或不存在");
            case "FULL" -> a.t("Both seats are taken.","房间已满");
            case "VERSION" -> a.t("Both players need the same release.","请使用相同版本的游戏");
            case "KEY" -> a.t("The host profile has expired.","建房配置已失效");
            case "TIME" -> a.t("Clock mismatch. Please rejoin.","计时不同步，请重新加入");
            default -> a.t("No connection. Check the invite or network.","联机失败，请检查邀请或网络");
        });
    }

    void update(Cutline a){
        long now=RelayLink.now();
        if(now>expires)message="";
        if(link==null)return;
        RelayLink.Message m;
        for(int budget=64;budget>0 && (m=link.poll())!=null;budget--){
            if(m.line().startsWith("ERR ")){failed(a,m.line().substring(4));return;}
            try{handle(m);}
            catch(RuntimeException invalid){failed(a,"FORMAT");return;}
        }
        // A successful BACK may already be queued when a slow frame ends.
        if(disconnected>0 && now-disconnected>=12000){failed(a,"GONE");return;}
        if(link.closed() || now-heard>(seated?3200:6500)){
            link.abort();
            if(token.isEmpty()){failed(a,"LINK");return;}
            if(disconnected==0){disconnected=now;again=now+230;}
            reconnecting=true;
            if(now>=again){again=now+900;connect();}
            return;
        }
        if(seated && now>=nextPing){
            nextPing=now+(now-connectedAt<2000 || start>now+1250?230:1100);
            link.send("P "+now);
        }
    }

    boolean playing(){return board!=null && board.start()>0 && seat>=0 && board.finish(seat)==-2 && finishLine.isEmpty();}
    Trace.Sample rival(){
        if(board==null || !board.online(1-seat) || board.finish(1-seat)!=-2)return null;
        return trail.at((elapsed()-Math.max(95,Math.min(280,ping+65)))*.001f);
    }

    void restart(){attempt=Math.min(9999,attempt+1);resetCount=0;nextSample=0;}

    /** Timestamp the input frame once, before any catch-up steps. */
    int beginFrame(){
        frameMillis=elapsed();
        return frameMillis;
    }

    /** The player may cross the finish on the first of several fixed steps. */
    void crossFinish(double unusedTicks){
        frameMillis=finishMillis(frameMillis,unusedTicks);
    }

    static int finishMillis(int elapsed,double unusedTicks){
        return Math.max(1,(int)Math.round(elapsed-unusedTicks*1000/Run.HZ));
    }

    void sample(Breakline run,boolean finish){
        int ms=frameMillis;
        long t=RelayLink.now();
        if(!playing() || !finish && t<nextSample)return;
        if(ms<0)return;
        if(run.falls+run.resets!=resetCount){
            resetCount=run.falls+run.resets;
            attempt=Math.min(9999,attempt+1);
        }
        // Millisecond rounding must never put the final gate before the
        // last non-terminal sample from a fast render loop.
        ms=Math.max(ms,lastSentMillis);
        lastSentMillis=ms;
        Runner p=run.player;
        nextSample=t+49;
        lastSample="S "+board.round()+" "+ms+" "+attempt+" "+run.gates+" "+Trace.Sample.poseOf(p)
                +" "+p.x+" "+p.y+" "+p.z+" "+p.yaw;
        if(!reconnecting)link.send(lastSample);
        if(finish || ms>=600000){
            finished=ms;
            finishLine=finish?"F "+board.round()+" "+ms:"D "+board.round();
            if(!reconnecting)link.send(finishLine);
        }
    }

    @Override public void close(){if(link!=null)link.close();}
}
