"""Build the double-sided CUTLINE desk guide from the game's own images.
Run in the source tree with Python 3.12, reportlab, Pillow, fontTools and pypdf.
Supply the regular NotoSansSC variable TTF as the first argument.
"""
from pathlib import Path
import sys,re,hashlib,string
from reportlab.pdfgen.canvas import Canvas
from reportlab.lib.pagesizes import A4, landscape
from reportlab.lib.colors import HexColor
from reportlab.pdfbase import pdfmetrics as fm
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.utils import ImageReader
from fontTools.ttLib import TTFont as Face
from fontTools.subset import Subsetter
from fontTools.varLib.instancer import instantiateVariableFont
from pypdf import PdfReader

root=Path.cwd()
work=Path(sys.argv[2]) if len(sys.argv)>2 else Path('build/desk')
work.mkdir(parents=True, exist_ok=True)
dest=work/'CUTLINE-Desk.pdf'
src=root/'src/main/resources'
pic=root/'docs/images'
font=src/'fonts'
body=Path(__file__).read_text(encoding='utf8')
needed=''.join(sorted(set(body+string.printable)-set('\r\n\t\x0b\x0c')))
glyphs={}
def face(name,path):
    glyphs[name]=set(Face(path).getBestCmap())
    fm.registerFont(TTFont(name,str(path)))
for weight in (510,780):
    key=hashlib.sha256((needed+str(weight)+'-v3').encode()).hexdigest()[:10]
    f=work/f'sc-{key}.ttf'
    if not f.exists():
        base=Face(sys.argv[1],recalcTimestamp=False)
        s=Subsetter()
        s.populate(text=needed)
        s.subset(base)
        instantiateVariableFont(base,{'wght':weight},inplace=True)
        face_name='CutlineDeskSC-'+str(weight)
        for rec in list(base['name'].names):
            if rec.nameID in {1,3,4,6,16,17}:
                v={1:'Cutline Desk SC',3:face_name,4:'Cutline Desk SC '+str(weight),6:face_name,16:'Cutline Desk SC',17:str(weight)}[rec.nameID]
                rec.string=v.encode(rec.getEncoding())
        # Deterministic TrueType timestamps keep the PDF stable across runs.
        base.recalcTimestamp=False
        base['head'].modified=base['head'].created
        base.save(f)
    face('Text' if weight==510 else 'Bold',f)
face('Mono',font/'SpaceMono-Bold.ttf')
face('Tit',font/'Anton-Regular.ttf')
face('Race',font/'BarlowCondensed-BoldItalic.ttf')
W,H=landscape(A4)
pad=26
black='#101821'
red='#ff482f'
cyan='#3cdef4'
sun='#ffdb24'
muted='#455665'
rule='#bdc6ca'
cloud='#eef3f5'
white='#ffffff'
accent=(red,cyan,sun)
repo='https://github.com/superboynick/perspicacous'
c=Canvas(str(dest),pagesize=(W,H),initialFontName='Text',pageCompression=1,invariant=1)
c.setTitle('CUTLINE  /  速查卡与同屏练习  /  Desk guide')
c.setAuthor('CUTLINE')
c.setSubject('18 courses, two players, one keyboard')
c.setCreator('CUTLINE  /  First moves')
c.showOutline()
def txt(x,y,value,sz=10.5,ft='Text',ink=black,anchor='l',bound=None):
    missing=''.join(sorted(set(ch for ch in value if ord(ch) not in glyphs[ft])))
    if missing:raise RuntimeError(('font',ft,missing,value))
    width=fm.stringWidth(value,ft,sz)
    if bound is not None and width>bound:
        print('TIGHT',value,round(width/bound,3))
        sz*=bound/width
        width=bound
    xx=x-{'l':0,'r':1,'c':.5}[anchor]*width
    if xx<pad-1.0 or xx+width>W-pad+1 or y>H-17:raise ValueError((value,x,y,width))
    c.setFillColor(HexColor(ink));c.setFont(ft,sz)
    c.drawString(xx,H-y,value)
    return width
def line(x,y,x2,y2,thick=.65,stroke=rule):
    c.setStrokeColor(HexColor(stroke));c.setLineWidth(thick)
    c.line(x,H-y,x2,H-y2)
def block(x,y,w,h,col,rad=0):
    c.setFillColor(HexColor(col))
    if rad:c.roundRect(x,H-y-h,w,h,rad,fill=1,stroke=0)
    else:c.rect(x,H-y-h,w,h,fill=1,stroke=0)
def path(pts):
    p=c.beginPath()
    p.moveTo(pts[0][0],H-pts[0][1])
    for x,y in pts[1:]: p.lineTo(x,H-y)
    p.close()
    return p
def poly(pts,col):
    c.setFillColor(HexColor(col));c.drawPath(path(pts),fill=1,stroke=0)
def flag(x,y,w,h,col,sl=5):
    poly([(x+sl,y),(x+w,y),(x+w-sl,y+h),(x,y+h)],col)
def photo(file,x,y,w,h,points=None,sub=(0,0,1,1),focus=(.5,.5)):
    c.saveState()
    c.clipPath(path(points or [(x,y),(x+w,y),(x+w,y+h),(x,y+h)]),stroke=0)
    iw,ih=ImageReader(str(file)).getSize()
    ox,oy,sw,sh=sub
    z=max(w/(sw*iw),h/(sh*ih))
    px=x+(w-sw*iw*z)*focus[0]-ox*iw*z
    py=y+(h-sh*ih*z)*focus[1]-oy*ih*z
    c.drawImage(file.relative_to(root).as_posix(),px,H-py-ih*z,iw*z,ih*z)
    c.restoreState()
def capname(k):
    if k in ('←','↑','↓','→'):return 'Bold'
    return 'Mono'
def chord(x,y,seq,ink=black,bg=white,align='l',sz=10.3,h=17):
    # A plus sign joins simultaneous keys. Spaces mark separate physical keys.
    parts=re.findall(r'[^+ >]+|[+>]',seq)
    widths=[(9 if q=='+' else 12) if q in ('+','>') else max(h,fm.stringWidth(q,capname(q),sz)+8) for q in parts]
    wide=sum(widths)+2*(len(parts)-1)
    x-=wide*{'l':0,'r':1,'c':.5}[align]
    for q,w in zip(parts,widths):
        if q in ('+','>'):
            txt(x+w/2,y+h*.5+3.5,q if q=='+' else '→',10.2,'Bold',ink,'c')
        else:
            block(x,y,w,h,ink,2.25)
            block(x+.85,y+.85,w-1.7,h-3,bg,1.7)
            txt(x+w/2,y+h*.5+sz*.31-1.1,q,sz,capname(q),ink,'c')
        x+=w+2
    return wide
def go(url,x,y,w,h):
    c.linkURL(url,(x,H-y-h,x+w,H-y),relative=0,thickness=0)
def loc(cn,en):return cn if zh else en
def header(duel):
    named=('cn' if zh else 'en')+str(int(duel))
    title=loc('双人同跑','One keyboard') if duel else loc('单人开局','First moves')
    c.bookmarkPage(named)
    c.addOutlineEntry(loc('中文','English')+'   /   '+title,named)
    for i,col in enumerate(accent):
        flag(pad+10*i,23,17,29,col,10)
    txt(pad+43,52,'CUTLINE',32,'Tit')
    go(repo,pad,20,138,40)
    line(171,23,171,54,1)
    txt(186,50,title if zh else title.upper(),22 if zh else 25,'Bold' if zh else 'Tit')
    tag='Versus.exe' if duel else 'CUTLINE.exe'
    flag(W-pad-123,23,123,30,black,8)
    txt(W-pad-61,42,tag,12.6,'Mono',white,'c')
    hint=loc('同一块键盘，两人同时起跑。','Race side by side on one keyboard.') if duel else loc('先按世界编号，再按 1。等计时归零，保持开局朝向。','Pick a world, then 1. Wait for 00:00.000. Keep your aim steady.')
    txt(W-pad-135,42,hint,10.5,'Text',black,'r',W-pad-135-343)
    go(repo+'/archive/refs/heads/windows.zip',W-pad-124,22,124,33)
def foot(duel):
    line(pad,543,W-pad,543,1.25,black)
    if duel:
        pairs=[('F1',loc('测试组合键','Test keys')),('F2',loc('中英文','Language')),('F4',loc('上下分屏','Switch layout')),('Esc',loc('暂停','Pause'))]
        label=loc('看双人实机','Watch a race')
        url=repo+'/raw/refs/heads/lessons/Versus.mp4'
    else:
        pairs=[('R',loc('先松手再重试','Release keys, then retry')),('Tab',loc('按住看地图','Hold for map')),('← →',loc('转向','Turn')),('A D',loc('横移','Strafe')),('L',loc('中英文','Language'))]
        label=loc('看三关开局','First moves')
        url=repo+'/raw/refs/heads/media/First-Moves.mp4'
    x=pad
    for hot,what in pairs:
        x+=chord(x,554,hot,sz=9.5,h=16)+6
        x+=txt(x,566.2,what,9.7,'Text')+20
    dot=W-pad-183
    assert x<dot+5,(x,dot)
    poly([(dot,555),(dot+10,561.5),(dot,568)],black)
    txt(dot+17,565.7,label,9.8,'Bold')
    go(url,dot-4,550,104,24)
    txt(W-pad,565.7,('ZH' if zh else 'EN')+'   '+('02' if duel else '01')+' / 02',9.5,'Mono',muted,'r')
    c.showPage()

def front():
    header(False)
    gap=16
    col=(W-2*pad-2*gap)/3
    worlds=[
        ('LAST BELL','终钟','朱门落照','Red Gate','start-bell.jpg',
         loc('破开三枚青印，再冲进金色钟门。','Break three cyan seals. Reach the gold gate.'),
         [('F+G',loc('按住两键钩向青印，打到 1/3 再松。','Hold both through the second shot. Let go at 1/3.')),
          ('W>A>S>A',loc('立刻换 W。每次走到速度为 0 再换键。','Switch to W. Hold each key until speed hits zero.')),
          ('G',loc('看到钩索提示时点一下，拿到第二枚。','Tap at the hook prompt for the second seal.'))],
         loc('拿两枚青印，按 E 化魔 5.5 秒。','Two seals. E gives 5.5 s as a demon.'),
         loc('按住 D 到墙边，化魔后跳过矮墙。','Hold D to the wall. Use E and jump.')),
        ('WHITEOUT','雪盲','缆车口','Lift Pass','second-throw.jpg',
         loc('击落五架红色无人机，穿过绿门。','Down five red drones. Exit at the green gate.'),
         [('W+G',loc('保持开局朝向，按住两键跑动投枪。','Keep your starting aim. Hold to run and throw.')),
          ('W+G',loc('翻上横木就松开两键，等脚下停稳。','Release both keys as you vault the log. Come to a stop.')),
          ('←>G',loc('向左转约 0.3 秒。看准星两侧，双箭头变金就点 G。','Turn left for about 0.3 s. Tap G when the arrows by the reticle turn gold.'))],
         loc('按 E 把落在远处的武器吸回来。','Use E to pull weapons back.'),
         loc('下一次出手前，记得先松开 G。','Release G before the next throw.')),
        ('BREAKLINE','断层','晨风栈道','Salt Run','start-port.jpg',
         loc('按顺序过六道门，冲过黑白方格。','Hit six gates in order. Cross the finish line.'),
         [('W+Space',loc('按住两键，沿黄边自动起跳。','Hold both. Jump automatically at yellow edges.')),
          ('E',loc('继续按住。每过一门点 E，到 5/6 为止。','Keep holding. Tap E once at each count from 1/6 through 5/6.')),
          ('W+Space',loc('保持前进，冲过方格终点再松开。','Keep going. Release both after the checkered finish.'))],
         loc('E 会回到上一门，朝向下一门。','E resets you at the last gate.'),
         loc('计时会继续。下次试试自己转弯。','The clock runs on. Try steering.'))]
    for i,(en,cn,cc,ce,still,goal,steps,hint,detail) in enumerate(worlds):
        x=pad+i*(gap+col)
        ac=accent[i]
        top=72
        # The source stills of the tutorials contain a sidebar. Only display
        # the viewport and keep the original aspect ratio.
        piece=(0,0,1,1) if i==1 else (0,0,.8,.8)
        photo(pic/still,x,top,col,136,sub=piece)
        block(x,top+136,col,3,ac)
        block(x,top+139,col,41,black)
        txt(x+10,top+168,en,22,'Tit',white)
        if zh:
            txt(x+col-9,top+165,cn,16,'Bold',ac if i else '#ff7867','r')
        else:
            txt(x+col-9,top+165,ce.upper(),13,'Race',ac if i else '#ff7867','r')
        go(repo+'/blob/main/docs/'+('ROUTES','WHITEOUT','BREAKLINE')[i]+'.md',x,top,col,180)
        label=loc(cc,'Course 01')
        cw=chord(x,263,f'{i+1}>1',bg=ac,h=19,sz=11.0)
        txt(x+cw+9,277,label,11.0,'Bold')
        txt(x,301,goal,10.5,'Bold',bound=col)
        line(x,311,x+col,311)
        for j,(shortcut,desc) in enumerate(steps):
            y=323+j*48
            cw=chord(x,y+1,shortcut,sz=9.4,h=16)
            start=122 if i==0 and j==1 else 76
            assert cw<=start-6,(shortcut,cw,start)
            maxwidth=col-start
            bodylines=wrap(desc,maxwidth,10.15)
            if len(bodylines)>3:raise RuntimeError(('column',bodylines))
            for k,s in enumerate(bodylines):
                txt(x+start,y+10+k*13.25,s,10.15)
        y=462; cut=x+col-62; end=x+col
        region=[(.062,.205,.151,.288),(.350,.167,.188,.350),(.662,.192,.151,.269)][i]
        block(x,y,col,65,cloud)
        block(x,y,3,65,ac)
        photo(pic/'worlds.jpg',cut,y,62,65,[(cut+13,y),(end,y),(end,y+65),(cut,y+65)],sub=region)
        flag(cut-3,y,17,65,ac,13)
        items=[(s,f) for msg,f in [(hint,'Bold'),(detail,'Text')] for s in wrap(msg,col-79,9.5,f)]
        assert len(items)<=4,(i,items)
        for k,(s,f) in enumerate(items):
            txt(x+10,y+36+12.4*(k-(len(items)-1)/2),s,9.5,f)
    foot(False)

def wrap(s,width,size=10.2,ft='Text'):
    # Keep numbers and shortcut chords together.
    tokens=re.findall(r'[0-9A-Za-z./+]+|.',s) if zh else re.findall(r'\S+\s*',s)
    cur='';lines=[]
    for v in tokens:
        if cur and fm.stringWidth((cur+v).rstrip(),ft,size)>width:
            if v in '。！。，？' and len(cur)>2:
                lines.append(cur[:-1]);cur=cur[-1]
            else:
                lines.append(cur.strip());cur=''
        cur+=v
    if cur.strip():lines.append(cur.strip())
    return lines

def back():
    header(True)
    left=pad
    w=333
    right=left+w+21
    rw=W-pad-right
    def keyrow(y,a,b,label):
        chord(left+52,y,a,align='c',sz=10.3,bg=white,h=17)
        txt(left+w/2,y+12,label,10.4,'Text',anchor='c',bound=w-195)
        chord(left+w-52,y,b,align='c',sz=10.3,bg=white,h=17)
    # The player columns follow the visual order of the two screens.
    block(left,72,w,32,black)
    flag(left,72,97,32,cyan)
    flag(left+w-97,72,97,32,sun)
    txt(left+48,93,loc('P1  左 / 上','P1  LEFT / TOP'),10.7 if zh else 12,'Bold' if zh else 'Race',anchor='c')
    txt(left+w-49,93,loc('P2  右 / 下','P2 RIGHT / BOTTOM'),10.7 if zh else 12,'Bold' if zh else 'Race',anchor='c',bound=83)
    txt(left+w/2,93,loc('动作','ACTION'),12,'Bold',white,'c')
    pairs=[
        ('W S','I K',loc('前进 / 后退','Forward / back')),
        ('A D','J L',loc('左转 / 右转','Turn left / right')),
        ('Z X','N M',loc('向左 / 向右横移','Strafe left / right')),
        ('T B','↑ ↓',loc('抬头 / 低头','Look up / down')),
        ('Space',',',loc('跳跃','Jump')),
        ('C','/',loc('滑铲','Slide')),
        ('LShift','RShift',loc('冲刺','Dash')),
        ('Q','U',loc('转身 180°','Turn 180°')),
        ('F','.',loc('开火','Fire')),
        ('G','Enter',loc('钩索 / 投枪','Hook / throw')),
        ('E','O',loc('化魔 / 回收 / 复位','Demon / pull / reset'))]
    for i,(a,b,label) in enumerate(pairs):
        y=109+i*25.5
        if i in (0,4,8):block(left,y-4,w,24.8,cloud)
        keyrow(y,a,b,label)
        line(left,y+21,left+w,y+21,.5)
    note=loc('P2 用字母 I、O，英文标点和主键盘回车。','P2 uses I, O, punctuation and the main Enter key.')
    txt(left,407,note,9.9,'Bold',bound=w)
    line(left,420,left+w,420,1.6,black)
    txt(left,442,loc('重开与换关','RESTART & REMATCH'),14.6,'Bold' if zh else 'Tit')
    for j,(key,desc) in enumerate([
        ('R>R',loc('比赛中按两次，双方重新起跑。','During a race, press twice to restart both.')),
        ('Enter',loc('结算后再战，按 N 换到下一关。','At results, race again. N advances a course.')),
        ('Esc',loc('结算后回选关。比赛中按则暂停。','Leave results for the lobby. Pauses a race.'))]):
        chord(left,454+j*25,key,sz=9.4,h=16)
        txt(left+64,466+j*25,desc,10.1,bound=w-65)
    # A new game launches in the two-player event.
    txt(right,90,loc('第一场，选断层','START WITH BREAKLINE'),18 if zh else 19,'Bold' if zh else 'Tit')
    chord(W-pad,72,'3>Enter',align='r',bg=sun,sz=11,h=21)
    txt(right,111,loc('选择“双人同跑”。松开回车，倒计时开始后按住各自的起步键。','Choose Two Players. Release Enter, then hold the start keys during the countdown.'),10.2,bound=rw)
    for i,((a,b),en,cn,say) in enumerate(zip([('F+G','.+Enter'),('W+G','I+Enter'),('W+Space','I+,')],
              ['1-1','2-1','3-1'],['终钟','雪盲','断层'],
              [loc('破开第一枚青印再松。','Release at the first seal.'),
               loc('翻上横木时松开两键。','Let go on the log.'),
               loc('前五门，P1 点 E，P2 点 O。','Gates 1-5. P1 taps E, P2 taps O.')])):
        y=124+31*i
        line(right,y-4,W-pad,y-4,.55)
        flag(right,y,52,21,accent[i],4)
        txt(right+26,y+14,loc(cn+' '+en,en),10.1,'Bold',anchor='c')
        txt(right+57,y+14,'P1',8.7,'Race',muted)
        txt(right+155,y+14,'P2',8.7,'Race',muted)
        chord(right+106,y+2,a,align='c',bg=cyan,sz=9.0,h=17)
        chord(right+204,y+2,b,align='c',bg=sun,sz=9.0,h=17)
        txt(right+256,y+14,say,9.9,bound=rw-256)
    txt(right,229,loc('在选关页按 F1 试组合键，看两边的按键是否都能亮起。','In the lobby press F1 and try both sets of keys together. Check that both sides light up.'),9.6,'Text',muted,bound=rw)
    line(right,241,W-pad,241,1.6,black)
    txt(right,265,loc('往前一步，为何少了近三秒？','ONE TICK LATER. WHERE DID THE TIME GO?'),15.8 if zh else 16.8,'Bold' if zh else 'Tit',bound=rw-110)
    txt(W-pad,263,'2-1  /  120 Hz',10.5,'Mono',muted,'r')
    # The two numbers come from the live left-hand VERSUS lesson.
    gap=10
    pane=(rw-gap)/2
    for j,(combo,stamp,tick,goal) in enumerate([
        ('2>F6>B','03.942','855',4),
        ('Backspace>.>B','00.975','856',5)]):
        x=right+j*(pane+gap)
        chord(x,277,combo,sz=9.5,h=17)
        block(x,302,pane,59,black)
        txt(x+10,323,loc('第 '+tick+' 步','TICK '+tick),10.3,'Bold',white)
        txt(x+10,345,loc('第 '+str(goal)+' 次命中','HIT '+str(goal)),10.3,'Text',white)
        txt(x+pane-9,344,stamp,28,'Tit',cyan if j==0 else sun,'r')
    tip=loc('从选关页开始，看左路原用时。回放中只点一次英文句号。','Start in the lobby. Read the left time. Tap the period key just once in replay.')
    txt(right,380,tip,10.1,'Bold',bound=rw)
    p=loc('第 855 步刚好命中，B 仍练刚结束的一段。第 856 步已经进入下一段。两人都会回到所选分段的同一个起点。','Tick 855 is the hit itself. B still selects the leg that just ended. At 856 it selects the next leg. Both players start from the same state.')
    for j,s in enumerate(wrap(p,rw,10.25)):txt(right,398+14*j,s,10.25)
    block(right,437,rw,91,cloud)
    block(right,437,3,91,cyan)
    txt(right+12,456,loc('Java 练习   /   第四次到第五次命中','JAVA LAB   /   FROM HIT FOUR TO HIT FIVE'),10.8,'Bold')
    go(repo+'/archive/refs/heads/classroom.zip',right,437,rw,25)
    txt(right+12,474,loc('在课堂包 VersusLab.java 里改成 from = 3，保留 to = 4。','In VersusLab.java in the classroom ZIP, set from = 3. Leave to = 4.'),10.0,bound=rw-21)
    txt(right+12,492,r'.\Lab.cmd split',10.8,'Mono')
    txt(right+148,492,'Rookie - Push = 385 - 117 = 268',10.6,'Mono',black,bound=rw-158)
    txt(right+12,517,loc('为什么 268 / 120 得到 2，而 268 / 120.0 得到约 2.233？','Why does 268 / 120 give 2 while 268 / 120.0 gives about 2.233?'),10.2,'Bold',bound=rw-24)
    foot(True)

for zh in (True,False):
    front()
    back()
c.save()
pdf=PdfReader(dest)
assert len(pdf.pages)==4
for i,p in enumerate(pdf.pages):
    test=p.extract_text()
    assert len(p.get('/Annots',[]))>=4 and abs(float(p.mediabox.width)-W)<.2
    for phrase in (['单人开局','翻上横木','金色钟门'] if i==0 else ['双人同跑','03.942','00.975'] if i==1 else ['FIRST MOVES','WHITEOUT','BREAKLINE'] if i==2 else ['ONE KEYBOARD','03.942','00.975']):
        assert phrase in test,(i,phrase)
print('Four A4 pages with matching language, labels and hyperlinks.',dest.stat().st_size,'bytes')
