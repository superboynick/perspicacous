"""Cut five actual 60 Hz captures of The Well into one control demo.

Capture each guide with Showreel. Use <prefix>-drop, <prefix>-kick,
<prefix>-steel, <prefix>-disarm and <prefix>-fists as the output paths.
Only the introductory shots play at half speed. Sounds follow the original
event frame with no pitch shift. The last run retains normal speed.
"""
import argparse
import json
from pathlib import Path
import shutil
import subprocess as sp
import sys

# name, first frame, exclusive end, repeats per frame, reference events
EDITS = [
    ('drop',   74, 191, 2, {133:'guard_fire',138:'stomp'}),
    ('kick',   73, 162, 2, {106:'fly_kick'}),
    ('steel',  84, 280, 2, {115:'toss_knife',147:'pick_knife',244:'slash'}),
    ('disarm',145, 259, 2, {170:'toss_gun',201:'hit',218:'pick_gun',236:'fire'}),
    ('fists', 142, 716, 1, {214:'punch',343:'toss_knife',396:'pick_gun',502:'fire',588:'win'})
]
# Cue numbers below refer to the original runs, so adjusting the cut doesn't
# make a subtitle wander off its action. Colours use ASS byte order.
WHITE='E7F7FF'
DARK='231410'
GOLD='32DAFF'
JADE='D8FF38'
ORANGE='3756FF'
LABELS = {
    'drop': [(74,191,'01','W    直跑踏击','敌人开火    余弹 05', GOLD)],
    'kick': [(73,162,'02','右键    飞踢','开火前夺枪    余弹 06', GOLD)],
    'steel': [(84,139,'03','左前方拿刀','右键    投刀',JADE),
              (139,280,'04','落地接回','左键    近身挥砍',JADE)],
    'disarm': [(145,211,'05','右键    投枪','打断    缴械',GOLD),
               (211,259,'06','接枪    开火','左键    射击',GOLD)],
    'fists': [(142,252,'07','滑铲冲拳','左键    出拳夺刀',ORANGE),
              (296,392,'08','穿过井底','右键    投刀',JADE),
              (396,535,'09','接枪    破印','左键    开火',GOLD)]
}
HEADER="""[Script Info]
ScriptType: v4.00+
PlayResX: 1920
PlayResY: 1080
WrapStyle: 2
ScaledBorderAndShadow: yes
YCbCr Matrix: TV.709
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Text,Noto Sans SC Thin,54,&H00FAFAFA,&H0,&H0,&H0,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1
Style: Num,Anton,57,&H00FAFAFA,&H0,&H0,&H0,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1
Style: Speed,Barlow Condensed,40,&H00FAFAFA,&H0,&H0,&H0,-1,1,0,0,100,100,1,0,1,0,0,7,0,0,0,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""

def stamp(frame):
    # Round down to the nearest centisecond, still after the previous frame.
    t=frame*100//60
    return f'{t//360000}:{t//6000%60:02}:{t//100%60:02}.{t%100:02}'

def label(a,b,num,move,hint,color,repeat):
    def cue(style,x,y,tint,content,layer=1,params=''):
        align='' if r'\an' in params else r'\an7'
        pre=rf'{{{align}\move({x-44},{y},{x},{y},0,84)\fad(42,50)\1c&H{tint}&{params}}}'
        return f'Dialogue: {layer},{stamp(a)},{stamp(b)},{style},,0,0,0,,{pre}{content}\n'
    def panel(x,y,w,h,tint,alpha='00'):
        shape=f'm 12 0 l {w+12} 0 {w} {h} 0 {h}'
        return cue('Text',x,y,tint,shape,0,rf'\1a&H{alpha}&\p1')
    x,y=43,270
    s=panel(x,y,471,131,DARK,'10')
    s+=panel(x,y,99,131,color)
    s+=cue('Num',x+55,y+64,DARK,num,params=r'\an5\fs84')
    s+=cue('Text',x+128,y+35,WHITE,move,params=r'\an4\fs61')
    s+=cue('Text',x+123,y+96,color,hint,params=r'\an4\fs48')
    if repeat==2:
        s+=panel(x-4,y+137,99,47,DARK,'0C')
        s+=cue('Speed',x+51,y+159,WHITE,'0.5x',params=r'\an5')
    return s

def timelines(prefix,dst):
    args=[]
    filters=[]
    audio=['0\tbeat\tchase\t0.80\t0.0']
    captions=HEADER
    clock=0
    for index,(route,first,last,repeat,anchors) in enumerate(EDITS):
        folder=Path(str(prefix)+'-'+route)
        video=folder/'cutline.mp4'
        events=[line.split('\t') for line in (folder/'cutline.tsv').read_text('utf-8').splitlines()]
        for frame,name in anchors.items():
            if not any(row[:3]==[str(frame),'fx',name] for row in events):
                raise ValueError(f'{route}: check the placement of {name} on frame {frame}')
        for row in events:
            frame=int(row[0])
            if row[1]=='fx' and first<=frame<last:
                audio.append('\t'.join([str(clock+(frame-first)*repeat),*row[1:]]))
        for lo,hi,*info in LABELS[route]:
            assert first<=lo<hi<=last
            captions+=label(clock+(lo-first)*repeat,clock+(hi-first)*repeat,*info,repeat)
        args+=['-threads','2','-i',str(video)]
        length=(last-first)*repeat
        filters.append(f'[{index}:v]trim=start_frame={first}:end_frame={last},'
                       f'setpts={repeat}*(PTS-STARTPTS),fps=60,tpad=stop_mode=clone:stop=2,'
                       f'trim=end_frame={length},settb=1/60,setpts=N[part{index}]')
        print(route,clock,length,flush=True)
        clock+=length
    audio.append(f'{clock}\tend\t-\t0.0\t0.0')
    (dst/'cutline.tsv').write_text('\n'.join(audio)+'\n','utf-8')
    (dst/'captions.ass').write_text(captions,'utf-8')
    parts=''.join(f'[part{i}]' for i in range(len(EDITS)))
    filters.append(f'{parts}concat=n={len(EDITS)}:v=1:a=0,settb=1/60,setpts=N,'
                   f"ass=filename=captions.ass:fontsdir=fonts,format=yuv420p[out]")
    return args,';'.join(filters),clock

def run():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('prefix',type=Path)
    ap.add_argument('destination',type=Path)
    ap.add_argument('--preview',action='store_true')
    p=ap.parse_args()
    dst=p.destination.resolve()
    dst.mkdir(parents=True,exist_ok=False)
    fonts=dst/'fonts'
    fonts.mkdir()
    for face in ('Anton-Regular.ttf','BarlowCondensed-BoldItalic.ttf','NotoSansSC.ttf'):
        shutil.copyfile(Path('src/main/resources/fonts')/face,fonts/face)
    inputs,fc,frames=timelines(p.prefix.resolve(),dst)
    sp.run([sys.executable,'tools/sound/reel.py',dst/'cutline.tsv',dst/'well.wav'],check=True)
    movie=dst/'Well-Arsenal.mp4'
    speed='veryfast' if p.preview else 'slow'
    size=['-s','960x540'] if p.preview else []
    cmd=['ffmpeg','-hide_banner','-nostdin','-loglevel','info','-n','-filter_complex_threads','2',*inputs,
         '-i','well.wav','-filter_complex',fc,'-map','[out]','-map',f'{len(EDITS)}:a',
         '-c:v','libx264','-preset',speed,'-crf','18','-pix_fmt','yuv420p','-maxrate','12M',
         '-bufsize','22M','-threads','4','-g','60','-colorspace','bt709','-color_trc','bt709',
         '-color_primaries','bt709','-color_range','tv','-c:a','aac','-b:a','192k',
         '-movflags','+faststart',*size,movie]
    with (dst/'encode.log').open('wb') as log:
        sp.run(cmd,cwd=dst,stderr=log,check=True)
    probe=json.loads(sp.check_output(['ffprobe','-v','error','-show_streams','-of','json',movie]))
    video,audio=probe['streams']
    assert all(abs(float(stream['duration'])-frames/60)<.001 for stream in (video,audio))
    assert video['avg_frame_rate']=='60/1' and int(video['nb_frames'])==frames
    assert audio['channels']==2 and audio['sample_rate']=='44100'
    assert all(float(stream['start_time'])==0 for stream in (video,audio))
    print(f'{movie.name}  {frames} frames  {frames/60:.3f} seconds  {movie.stat().st_size} bytes')

if __name__=='__main__':
    run()
