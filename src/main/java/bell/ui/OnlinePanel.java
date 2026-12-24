package bell.ui;

import bell.Catalog;
import bell.Cutline;
import bell.DuelGame;
import bell.OnlineRace;
import bell.Session;
import bell.net.Board;
import com.badlogic.gdx.Input.Keys;
import java.util.Locale;

import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;

/** Breakline's race control, plus the Well 1v1 duel. Invitations and access keys never appear on screen. */
public final class OnlinePanel {
    private OnlinePanel() {}

    private static boolean over(OnlineRace r,Board b){
        return r.duel ? b.a()>=DuelGame.KILLS || b.b()>=DuelGame.KILLS : b.complete();
    }

    public static void draw(Canvas c,Cutline a) {
        OnlineRace r=a.online;
        Board b=r.board;
        boolean seated=r.seat>=0 && b!=null;
        boolean done=seated && over(r,b);
        c.background(Session.PORT);
        c.gradient(c.left,c.top,790-c.left,c.height,GOLD,.56f,0,false);
        c.text(TITLE,r.duel?"THE WELL":"BREAKLINE",80,124,109,BLACK,LEFT,577);
        c.slash(79,208,85,39,8,BLACK,1);
        c.text(MONO,"1v1",125,227,20,GOLD,MID,64);
        c.text(LABEL,r.duel?a.t("ONLINE DUEL","锁魂井   /   1v1 单挑"):a.t("ONLINE RACE","断层   /   双机竞速"),192,227,26,BLACK,LEFT,303);
        if(seated) {
            c.text(MONO,"R"+Catalog.number(Math.max(1,b.round())),641,227,20,BLACK,RIGHT,110);
        }
        c.slash(44,279,631,456,53,BLACK,.97f);
        c.slash(98,269,512,7,1,BLACK,1);
        for(int i=0;i<5;i++)c.slash(627+20*i,269,12,7,1,BLACK,1);
        if(seated || r.hostAllowed && !joining(r)){
            course(c,a,r,!seated && !r.busy);
        } else {
            c.text(LABEL,a.t("JOIN A RACE","加入竞速"),143,326,31,WHITE,LEFT,356);
            c.text(LABEL,a.t("Host picks the track","房主选择赛道"),666,326,17,GOLD,RIGHT,206);
        }
        c.rect(126,368,535,2,WHITE,.22f);
        if(seated) {
            if(done) result(c,a,b,r.seat);
            else roomCode(c,r.code,a.t("ROOM CODE","房间码"),GOLD);
            participant(c,a,r,b,0,530);
            participant(c,a,r,b,1,600);
        } else {
            entry(c,a,r);
        }
        String hint;
        if(r.reconnecting)hint=a.t("Reconnecting to your seat...","正在重新连接房间...");
        else if(r.busy)hint=a.t("Connecting to the race server...","正在连接竞速服务器...");
        else if(r.message!=null && !r.message.isBlank())hint=r.message;
        else if(!seated) {
            if(r.inviteLoaded)hint=a.t("Invitation loaded. Press Enter to join.","邀请已读取，按回车加入");
            else if(joining(r))hint=a.t("Type all eight characters. Backspace erases one.","输入八位房间码，按退格键删除");
            else if(r.hostAllowed)hint=a.t("Create a room, then press C to copy the invite.","建房后按 C 复制邀请，发给对方");
            else hint=a.t("Ask your host to copy the invitation with C.","请房主按 C 复制邀请，发到这台电脑");
        } else if((b.present()&3)!=3 && (done || r.seat==1)) {
            hint=a.t("Your rival left. Press Esc to leave this room.","对手已离开，按 Esc 退出房间");
        } else if(!b.online(1-r.seat)) {
            hint=(b.present()&2)==0?a.t("Press C to invite a second player.","按 C 复制邀请，发给另一名玩家")
                    :a.t("Waiting for your rival to reconnect...","等待对手重新连接...");
        } else if(b.start()!=0 && !done) {
            hint=a.t("Waiting for the other runner to finish.","等待对方冲线");
        } else {
            hint=done?a.t("Both players can vote for a rematch.","双方都选择再来一局后重新起跑")
                    :a.t("The countdown starts when both are ready.","双方都准备好后开始倒计时");
        }
        c.rect(97,654,531,2,WHITE,.21f);
        c.text(LABEL,hint,96,692,18,r.message!=null&&!r.message.isBlank()?GOLD:WHITE,LEFT,537);
        actions(c,a,r,seated);
        c.slash(24,836,628,40,8,BLACK,.96f);
        c.text(LABEL,r.duel?a.t("First to 6 kills. Drop your rival in the Well.","先杀 6 次获胜，把对手打倒"):
                a.t("Skip any checkpoint. Cross the finish gate to win.","中间门可以跳过，必须穿过终点门"),
                52,856,18,WHITE,LEFT,581);
        c.slash(1338,790,182,48,10,BLACK,.96f);
        c.text(LABEL,a.t("ESC    LEAVE","ESC    退出"),1434,814,20,WHITE,MID,157);
        if(seated)ping(c,a,r,1502,92);
    }

    private static void course(Canvas c,Cutline a,OnlineRace r,boolean choose) {
        String name=r.course==6?"THE WELL · 1v1":
                a.catalog.preview(Session.PORT,r.course).title(a.options.zh).toUpperCase(Locale.ROOT);
        c.text(MONO,r.course==6?"DUEL":Catalog.number(r.course+1),141,326,23,GOLD,LEFT,60);
        c.text(LABEL,name,205,325,30,WHITE,LEFT,choose?245:427);
        if(choose) {
            c.arrow(476,326,8,false,GOLD);
            c.text(LABEL,a.t("ARROW KEYS","方向键切换"),565,326,17,GOLD,MID,131);
            c.arrow(653,326,8,true,GOLD);
        }
    }

    private static boolean joining(OnlineRace r) {
        return r.inviteLoaded || r.typed!=null && !r.typed.isEmpty();
    }

    private static void entry(Canvas c,Cutline a,OnlineRace r) {
        boolean entered=joining(r);
        if(entered || r.configured) {
            roomCode(c,r.typed,r.inviteLoaded?a.t("INVITE","邀请"):a.t("ROOM CODE","房间码"),ICE);
        } else {
            c.text(LABEL,a.t("INVITE","邀请"),123,429,20,ICE,LEFT,134);
            c.text(MONO,"CTRL + V",637,429,35,WHITE,RIGHT,355);
        }
        boolean host=r.hostAllowed && !entered;
        c.slash(97,495,546,60,9,host?GOLD:ICE,1);
        c.text(LABEL,host?a.t("HOST","房主"):a.t("GUEST","来宾"),120,525,19,BLACK,LEFT,96);
        String action=host?a.t("Choose a track and create a room","选好赛道，按回车建房"):
                entered?a.t("Join with this code","使用这个房间码加入"):a.t("Paste the host's invitation","粘贴房主发来的邀请");
        c.text(LABEL,action,622,525,21,BLACK,RIGHT,389);
        String detail=entered?a.t("Press Enter to join. Ready up inside the room.","按回车加入，进房后再按回车准备"):
                r.configured?a.t("To join, paste an invite or type a room code.","要加入比赛，粘贴邀请或直接输入房间码"):
                a.t("Press Enter after pasting the invitation.","粘贴完整邀请后按回车加入");
        c.text(LABEL,detail,113,602,20,WHITE,LEFT,516);
    }

    private static void roomCode(Canvas c,String text,String label,int accent) {
        c.text(LABEL,label,125,429,20,accent,LEFT,127);
        String raw=text==null?"":text.replace("-","").replace(" ","");
        if(raw.length()>8)raw="";
        for(int i=0;i<8;i++) {
            float x=287+45*i+(i<4?0:38);
            if(i<raw.length())c.text(MONO,String.valueOf(raw.charAt(i)),x,429,37,WHITE,MID,38);
            else c.rect(x-14,442,28,4,i==raw.length()?ICE:MUTED,.8f);
        }
        c.rect(454,426,18,5,accent);
    }

    private static void participant(Canvas c,Cutline a,OnlineRace r,Board b,int i,float y) {
        float x=i==0?101:93;
        boolean mine=i==r.seat;
        int col=mine?GOLD:ICE;
        int score=b.finish(i);
        boolean empty=(b.present()&(1<<i))==0;
        c.slash(x,y-30,541,60,7,NAVY,1);
        c.slash(x,y-30,9,60,7,col,1);
        String who=mine?a.t("YOU","你"):a.t("RIVAL","对手");
        String role=i==0?a.t("HOST","房主"):a.t("GUEST","来宾");
        c.text(LABEL,who,x+28,y,23,col,LEFT,100);
        c.text(LABEL,role,x+133,y,16,MUTED,LEFT,95);
        if(r.duel){
            String state;
            if(empty)state=a.t("OPEN","等待加入");
            else if(!b.online(i))state=a.t("RECONNECTING","重连中");
            else if(b.start()>0)state=score+" "+a.t("KILLS","击杀");
            else state=b.ready(i)?a.t("READY","已准备"):a.t("NOT READY","未准备");
            c.text(b.start()>0?MONO:LABEL,state,x+516,y,21,empty?MUTED:WHITE,RIGHT,196);
            return;
        }
        String state;
        if(b.complete() || b.start()>0 && score!=-2){
            state=score==-1?a.t("DNF","退赛"):Catalog.time(score*.001);
            if(b.ready(i))c.text(LABEL,a.t("READY","已准备"),x+304,y,15,MINT,RIGHT,84);
        } else if(empty)state=a.t("OPEN","等待加入");
        else if(!b.online(i))state=a.t("RECONNECTING","重连中");
        else if(b.start()>0)state=a.t("RACING","比赛中");
        else state=b.ready(i)?a.t("READY","已准备"):a.t("NOT READY","未准备");
        c.text(score>0?MONO:LABEL,state,x+516,y,21,b.ready(i)?MINT:empty?MUTED:WHITE,RIGHT,196);
    }

    private static void result(Canvas c,Cutline a,Board b,int me){
        if(a.online!=null && a.online.duel){
            int mine=b.finish(me),theirs=b.finish(1-me);
            boolean win=mine>theirs;
            c.text(TITLE,win?a.t("YOU WIN","你赢了"):a.t("RIVAL WINS","对手获胜"),
                    125,429,49,win?GOLD:WHITE,LEFT,303);
            c.text(MONO,mine+" : "+theirs,640,430,22,win?MINT:WHITE,RIGHT,201);
            return;
        }
        int mine=b.finish(me),theirs=b.finish(1-me);
        boolean win=mine>0 && (theirs<0 || mine<theirs);
        String heading=mine<0?a.t("RETIRED","退赛"):
                mine==theirs?a.t("TIE","平局"):win?a.t("YOU WIN","你赢了"):a.t("SECOND","第二名");
        c.text(TITLE,heading,125,429,49,win?GOLD:WHITE,LEFT,303);
        String margin=mine>0 && theirs>0 ? Catalog.diff((mine-theirs)*.001)+"s":
                mine==theirs?a.t("NO FINISH","无人完赛"):a.t("DNF","一方退赛");
        c.text(MONO,margin,640,430,22,win?MINT:WHITE,RIGHT,201);
    }

    private static boolean canConfirm(OnlineRace r,boolean seated) {
        if(!seated)return joining(r) || r.hostAllowed;
        Board b=r.board;
        return b.start()==0 && (b.present()&1)!=0 || over(r,b) && b.present()==3;
    }

    private static int secondary(OnlineRace r,boolean seated) {
        if(!seated)return joining(r)?Keys.BACKSPACE:Keys.V;
        return r.board.start()==0 && (r.board.present()&1)!=0?Keys.C:-1;
    }

    /** Return the equivalent key. V from a click always pastes the invitation. */
    public static int hit(Canvas c,Cutline a,int screenX,int screenY) {
        OnlineRace r=a.online;
        if(r==null)return -1;
        float x=c.mouseX(screenX),y=c.mouseY(screenY);
        if(y>=790 && y<=838 && x>=1338 && x<=1530)return Keys.ESCAPE;
        if(r.busy || r.reconnecting)return -1;
        boolean seated=r.board!=null && r.seat>=0;
        if(!seated && r.hostAllowed && !joining(r) && y>=293 && y<=359 && x>=452 && x<=681)
            return x<565?Keys.LEFT:Keys.RIGHT;
        if(y<756 || y>826)return -1;
        float edge=x-14*(826-y)/70;
        boolean confirm=canConfirm(r,seated);
        if(confirm && edge>=36 && edge<=331)return Keys.ENTER;
        int start=confirm?344:36;
        return edge>=start && edge<=start+312?secondary(r,seated):-1;
    }

    private static void actions(Canvas c,Cutline a,OnlineRace r,boolean seated) {
        if(r.reconnecting || r.busy)return;
        boolean confirm=canConfirm(r,seated);
        if(confirm) {
            String left;
            if(seated)left=r.board.ready(r.seat)?a.t("ENTER    CANCEL","回车    取消准备"):over(r,r.board)?
                    a.t("ENTER    REMATCH","回车    再来一局"):a.t("ENTER    READY","回车    准备");
            else left=joining(r)?a.t("ENTER    JOIN","回车    加入"):a.t("ENTER    CREATE","回车    建房");
            c.slash(36,756,295,70,14,BLACK,1);
            c.slash(42,762,283,58,12,GOLD,1);
            c.text(LABEL,left,189,791,22,BLACK,MID,255);
        }
        int key=secondary(r,seated);
        if(key!=-1){
            String right=key==Keys.C?a.t("C    COPY INVITE","C    复制邀请"):
                    key==Keys.BACKSPACE?a.t("BACKSPACE    ERASE","退格键    删除"):a.t("CTRL + V    PASTE INVITE","CTRL + V    粘贴邀请");
            float x=confirm?344:36;
            c.slash(x,756,312,70,14,BLACK,.98f);
            c.text(LABEL,right,x+163,791,20,ICE,MID,282);
        }
    }

    private static void ping(Canvas c,Cutline a,OnlineRace r,float right,float bottom){
        int color=r.reconnecting?RED:r.ping>180?GOLD:MINT;
        int bars=r.reconnecting || r.ping<0?0:r.ping>180?1:r.ping>80?2:3;
        c.slash(right-155,bottom-31,149,31,6,BLACK,.9f);
        for(int i=0;i<3;i++)c.rect(right-137+i*7,bottom-17-4*i,5,8+4*i,color,i<bars?1:.25f);
        String text=r.reconnecting?a.t("RETRYING","重连中"):r.ping<0?"-- ms":r.ping+" ms";
        c.text(MONO,text,right-20,bottom-16,14,color,RIGHT,90);
    }

    /** An extra gate row directly below the player's counter, clear of the crosshair. */
    public static void hud(Canvas c,Cutline a) {
        OnlineRace r=a.online;
        if(r==null || r.board==null || r.seat<0)return;
        if(r.duel){ duelHud(c,a,r); return; }
        Board b=r.board;
        int other=1-r.seat;
        int finish=b.finish(other);
        String progress;
        if(finish==-1)progress=a.t("DNF","退赛");
        else if(finish>0)progress=Catalog.time(finish*.001);
        else if(!b.online(other))progress=a.t("OFFLINE","掉线");
        else progress=r.opponentGates+" / "+r.gates;
        float y=c.top+75;
        int color=finish==-1 || !b.online(other)?MUTED:ICE;
        c.slash(689,y,211,32,7,BLACK,.92f);
        c.slash(689,y,6,32,7,color,1);
        c.text(LABEL,a.t("RIVAL","对手"),713,y+16,15,color,LEFT,65);
        c.text(MONO,progress,891,y+16,14,WHITE,RIGHT,111);
        ping(c,a,r,c.right-23,c.top+136);
        int elapsed=r.elapsed();
        if(elapsed>=600 || b.start()==0)return;
        boolean go=elapsed>=0;
        float pulse=go?1-elapsed/600f:((-elapsed-1)%1000)/1000f;
        float y0=go?250:335;
        c.slash(705,y0-65,164,130,26,BLACK,.94f);
        c.slash(697,y0-65,5,130,26,go?ICE:GOLD,1);
        String numeral=go?"GO":elapsed < -3000?"SET":String.valueOf((-elapsed+999)/1000);
        c.text(TITLE,numeral,800,y0,
                70+pulse*20,go?ICE:GOLD,MID,138);
        c.rect(705,y0+65,164*pulse,5,go?ICE:GOLD);
        if(!go) {
            c.slash(541,681,508,73,12,BLACK,.94f);
            c.text(LABEL,a.t("HOLD FORWARD TO LAUNCH","按住前进键，倒计时结束后起跑"),800,703,20,WHITE,MID,465);
            c.text(LABEL,a.t("Checkpoints optional. Finish gate required.","中间门可以跳过，终点门必过"),800,735,17,GOLD,MID,465);
        }
    }

    private static void duelHud(Canvas c,Cutline a,OnlineRace r){
        Board b=r.board;
        int me=r.seat, other=1-me;
        DuelGame d=r.duelGame;
        ping(c,a,r,c.right-23,c.top+136);
        c.slash(600,c.top+26,420,46,10,BLACK,.92f);
        c.slash(600,c.top+26,7,46,10,ICE,1);
        c.text(LABEL,a.t("YOU","你"),626,c.top+50,17,ICE,LEFT,60);
        c.text(MONO,String.valueOf(b.finish(me)),735,c.top+52,26,WHITE,MID,50);
        c.text(MONO,":",800,c.top+52,24,MUTED,MID,20);
        c.text(MONO,String.valueOf(b.finish(other)),865,c.top+52,26,WHITE,MID,50);
        c.text(LABEL,a.t("RIVAL","对手"),974,c.top+50,17,GOLD,RIGHT,60);
        if(d!=null){
            float w=260,y=c.bottom-78,h=14;
            c.slash(800-w/2-6,y-6,w+12,h+12,6,BLACK,.9f);
            float pct=Math.max(0,Math.min(1,d.hp/(float)DuelGame.MAX_HP));
            c.rect(800-w/2,y,w*pct,h,pct>.5f?MINT:pct>.25f?GOLD:RED,.95f);
            c.text(LABEL,a.t("HP","生命")+" "+d.hp,800,y-18,15,WHITE,MID,200);
            if(d.dead){
                c.slash(623,368,354,92,12,BLACK,.92f);
                c.text(TITLE,a.t("YOU ARE DOWN","你被击倒"),800,410,44,RED,MID,320);
                c.text(LABEL,a.t("Respawning...","正在复活…"),800,450,18,WHITE,MID,320);
            }
        }
        int elapsed=r.elapsed();
        if(elapsed>=600 || b.start()==0)return;
        boolean go=elapsed>=0;
        float pulse=go?1-elapsed/600f:((-elapsed-1)%1000)/1000f;
        float y0=go?250:335;
        c.slash(715,y0-65,170,130,26,BLACK,.94f);
        c.slash(707,y0-65,5,130,26,go?ICE:GOLD,1);
        String numeral=go?"GO":elapsed<-3000?"SET":String.valueOf((-elapsed+999)/1000);
        c.text(TITLE,numeral,800,y0,70+pulse*20,go?ICE:GOLD,MID,138);
        c.rect(715,y0+65,170*pulse,5,go?ICE:GOLD);
        if(!go){
            c.slash(541,681,508,73,12,BLACK,.94f);
            c.text(LABEL,a.t("FIRST TO 6 KILLS","先杀 6 次获胜"),800,703,20,WHITE,MID,465);
            c.text(LABEL,a.t("Spawn at your end. Find a weapon.","在各自出生点开始，找武器"),800,735,17,GOLD,MID,465);
        }
    }
}
