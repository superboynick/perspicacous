"""Check the chapter boundaries, key state timeline, video and soundtrack."""
from fractions import Fraction
import csv,sys,collections,hashlib,json,itertools,wave
from pathlib import Path
from subprocess import check_output
import numpy as np
root=Path(sys.argv[1]).resolve()
movie=root/'Keys-Only.mp4' if len(sys.argv)==2 else Path(sys.argv[2]).resolve()
def probe(*args):
    return json.loads(check_output(['ffprobe','-v','error','-of','json',*args,str(movie)]))
def check(*args):
    return check_output(['ffmpeg','-v','error','-threads','4','-filter_threads','2','-i',*args])
meta=probe('-show_streams','-show_format','-show_chapters')
v=next(s for s in meta['streams'] if s['codec_type']=='video')
a=next(s for s in meta['streams'] if s['codec_type']=='audio')
assert v['width']==1920 and v['height']==1080 and v['codec_name']=='h264' and v['pix_fmt']=='yuv420p'
assert [v[k] for k in ['color_range','color_space','color_primaries','color_transfer']]==['tv','bt709','bt709','bt709']
assert v['r_frame_rate']==v['avg_frame_rate']=='60/1' and int(v['nb_frames'])==6000
assert a['codec_name']=='aac' and a['channels']==2 and int(a['sample_rate'])==44100
assert all(float(s['duration'])==100 for s in (v,a,meta['format']))
starts=[0,1740,3060,5280,6000]
assert len(meta['chapters'])==4
for i,c in enumerate(meta['chapters']):
    for k in (0,1):assert float(c[['start_time','end_time'][k]])==starts[i+k]/60
    print(round(float(c['start_time'])),c['tags']['title'])
packets=probe('-select_streams','v:0','-show_packets','-show_entries','packet=pts,duration,flags')['packets']
keys=[]
basis=Fraction(v['time_base'])
assert len(packets)==6000
for i,p in enumerate(sorted(packets,key=lambda x:int(x['pts']))):
    assert int(p['pts'])*basis==Fraction(i,60) and int(p['duration'])*basis==Fraction(1,60)
    if 'K' in p['flags']:keys.append(i)
assert all(x in keys for x in starts[:-1]) and max(y-x for x,y in itertools.pairwise(keys+[6000]))<=120
print(len(packets),'timestamps, all chapter cuts on keyframes')
def read(name):return list(csv.DictReader((root/name).open(encoding='utf-8-sig')))
rows=read('frames.csv')
events=read('events.csv')
audio=(root/'audio.tsv').read_text().splitlines()
assert len(rows)==6000 and len(audio)==len(events)+5
for (lo,hi),world,count,n in zip(itertools.pairwise(starts),(2,3,1,2),(5,6,3,5),(1988,1995,3271,1057)):
    tick=0
    for i in range(lo,hi):
        r=rows[i]
        step=int(r['advance'])
        assert step in (0,1,2)
        tick+=step
        assert (int(r['frame']),int(r['world']),int(r['step']))==(i,world,tick)
        if tick==0 or step==0:assert r['held']=='-'
    assert tick==n and int(r['progress'])==count
for e,a in zip(events,[line for line in audio if '\tfx\t' in line],strict=True):
    f=int(e['frame'])
    assert f==int(a.split('\t')[0])
    t=int(e['step'])
    assert int(rows[f-1]['step'])<t<=int(rows[f]['step'])
assert [int(line.split('\t')[0]) for line in audio if '\tbeat\t' in line]==starts[:-1]
print(len(events),'effects aligned with the simulated steps')
assert len([e for e in events if e['event']=='HURT'])==0
pts=sorted(int(p.stem) for p in (root/'stills').glob('*.png'))
assert len(pts)>=25
filter_='select='+'+'.join('eq(n\\,%d)'%f for f in pts)+',scale=640:360:in_color_matrix=bt709:flags=area,format=rgb24'
decoded=check(str(movie),'-an','-vf',filter_,'-fps_mode','passthrough','-f','rawvideo','-')
arr=np.frombuffer(decoded,dtype=np.uint8).reshape((len(pts),360,640,3))
diff=[]
for k,n in enumerate(pts):
    b=check(str(root/f'stills/{n}.png'),'-vf','scale=640:360:flags=area,format=rgb24','-f','rawvideo','-')
    other=np.frombuffer(b,dtype=np.uint8).reshape(360,640,3)
    diff.append(np.abs(arr[k].astype(np.float32)-other).mean())
assert max(diff)<6,(max(diff),pts[int(np.argmax(diff))])
print('Decoded frame comparisons',len(pts),'mean absolute RGB distance',round(float(np.mean(diff)),3),'max',round(float(max(diff)),3))
with wave.open(str(root/'track.wav'),'rb') as w:
    assert w.getnchannels()==2 and w.getframerate()==44100 and w.getsampwidth()==2 and w.getnframes()==4410000
    ref=np.frombuffer(w.readframes(4410000),dtype='<i2').reshape(-1,2)/32768
snd=check(str(movie),'-vn','-map','0:a:0','-f','f32le','-')
pcm=np.frombuffer(snd,dtype='<f4').reshape(-1,2)
assert 0<=len(pcm)-len(ref)<=1024
pcm=pcm[:len(ref)]
corr=[]
for lo,hi in itertools.pairwise(starts):
    for c in (0,1):
        sl=slice(lo*735,hi*735)
        corr.append(np.corrcoef(pcm[sl,c],ref[sl,c])[0,1])
assert min(corr)>.95 and np.abs(pcm).max()<1 and np.abs(pcm[:,0]-pcm[:,1]).mean()>.0001
print('Minimum per-chapter channel correlation',round(min(corr),5),'decoded peak',round(float(np.abs(pcm).max()),4))
print(hashlib.sha256(movie.read_bytes()).hexdigest(),movie.stat().st_size)
