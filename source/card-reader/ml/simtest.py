"""End-to-end test through the app's Kotlin code on 1280x960 frames.
 still:  independent frames of the unseen deck.   real: photos of a real deck.   deal: simulated dealing sequences."""
import sys,random,math,subprocess,numpy as np,cv2,os,csv,collections,glob
import scene as S
from cards import *; from gen import pool
F='/tmp/frames'; os.makedirs(F,exist_ok=True); R0=RANKS
def run(lines,once=False):
    p=subprocess.run(['java','-cp',os.path.join(os.path.dirname(os.path.abspath(__file__)),'harness','h.jar'),'HarnessKt',MODELS]+(['once'] if once else []),input='\n'.join(lines)+'\n',text=True,capture_output=True,env={**os.environ,'JAVA_TOOL_OPTIONS':'','_JAVA_OPTIONS':''})
    print([l for l in p.stderr.splitlines() if 'frames' in l or 'rror' in l][:3]); return p.stdout.splitlines()
def save(im,n): np.dstack([im,np.full(im.shape[:2],255,np.uint8)]).tofile(f'{F}/{n}'); return f'{F}/{n}'
def parse(l): return [dict(zip(('card','conf','x','y','h','ux','uy'),[int(t.split(':')[0])]+[float(v) for v in t.split(':')[1:]])) for t in l.split()[2:]]
name=lambda i:RANKS[i%13]+SUITS[i//13]
MODELS=sys.argv[2]
def still(n):
    R=random.Random(99); P,ph=pool(R,0,True); A=np.eye(3); lines=[];gt=[]
    for i in range(n):
        s=S.make(R,P[i%52],ph,R.choice(P) if R.random()<.35 else None); f=save(S.render(s,A,1280,960),f's{i}'); lines.append(f'{f} 1280 960 {i} 1'); gt.append(s)
    o=[parse(l) for l in run(lines) if l[0]=='R']; st=collections.Counter(); byh=collections.defaultdict(lambda:[0,0,0]); keep=[]; pw=[]
    for i,(r,s) in enumerate(zip(o,gt)):
        used=set()
        for c in s['cor']:
            t=c['lab'][1]*13+c['lab'][0]; m=[k for k,q in enumerate(r) if math.hypot(q['x']-c['c'][0],q['y']-c['c'][1])<.35*c['h']]; used|=set(m)
            if c['vis']>.93 and c['h']>24:
                b=min(int(c['h']//40),4)*40; byh[b][0]+=1; st['vis']+=1
                if m: ok=any(r[k]['card']==t for k in m); st['read_ok']+=ok; st['wrong']+=not ok; hi=any(r[k]['conf']>=.8 for k in m); st['conf_ok']+=ok and hi; st['conf_wrong']+=(not ok) and hi; byh[b][1]+=ok; byh[b][2]+=(not ok) and hi
                if (not m or not any(r[k]['card']==t for k in m)): keep.append((i,name(t),[name(r[k]['card']) for k in m]))
            elif m: st['partial_seen']+=1; bw=[k for k in m if r[k]['conf']>=.8 and r[k]['card']!=t]; oth={q['lab'][1]*13+q['lab'][0] for q in s['cor']}; st['partial_conf_wrong']+=any(r[k]['card'] not in oth for k in bw); st['partial_is_other_card']+=any(r[k]['card'] in oth for k in bw); [pw.append((i,name(t),name(r[k]['card']),round(c['vis'],2))) for k in bw if r[k]['card'] not in oth]
        fp=[k for k in range(len(r)) if k not in used]; st['false']+=len(fp); st['false_conf']+=sum(r[k]['conf']>=.8 for k in fp)
    print(dict(st)); print('by index height px [n, right, confident-wrong]',{k:v for k,v in sorted(byh.items())}); print(keep[:25]); print('partial wrong',pw)
def real():
    D=glob.glob(EXT+'/TensorFlow*/images')[0]; q={'ace':0,'nine':8,'ten':9,'jack':10,'queen':11,'king':12}; lines=[];gt=[];ims=[]
    for sp in ('test','train'):
        for r in csv.DictReader(open(f'{D}/{sp}_labels.csv')):
            im=cv2.imread(f"{D}/{sp}/{r['filename']}"); 
            if im is None: continue
            im=cv2.cvtColor(im,cv2.COLOR_BGR2RGB); b=[int(r[k]) for k in ('xmin','ymin','xmax','ymax')]
            if im.shape[1]!=int(r['width']): k=im.shape[1]/int(r['width']); b=[v*k for v in b]
            k=560/max(b[2]-b[0],b[3]-b[1]); cx,cy=(b[0]+b[2])/2,(b[1]+b[3])/2; M=np.array([[k,0,640-k*cx],[0,k,480-k*cy]]); o=cv2.warpAffine(im,M,(1280,960),flags=cv2.INTER_CUBIC,borderMode=cv2.BORDER_REPLICATE)
            f=save(o,f'r{len(lines)}'); lines.append(f'{f} 1280 960 0 1'); gt.append((q[r['class']],(b[2]-b[0])*k/2,(b[3]-b[1])*k/2,k,r['filename']))
    o=[parse(l) for l in run(lines) if l[0]=='R']; st=collections.Counter(); sh=[]; bad=[]
    for i,(r,g) in enumerate(zip(o,gt)):
        inb=[c for c in r if abs(c['x']-640)<g[1]*1.02 and abs(c['y']-480)<g[2]*1.02]; h=[c for c in inb if c['conf']>=.8]; st['cards']+=1
        ans=collections.defaultdict(lambda:1.)
        for c in inb: ans[c['card']]*=1-c['conf']
        sure=[c for c,v in ans.items() if 1-v>=.8]; ok=[c for c in sure if c%13==g[0]]; no=[c for c in sure if c%13!=g[0]]
        st['read right']+=bool(ok) and not no; st['mixed']+=bool(ok) and bool(no); st['wrong only']+=bool(no) and not ok; st['no answer']+=not sure
        im=np.fromfile(f'{F}/r{i}',np.uint8).reshape(960,1280,4)[...,2::-1].copy()
        for c in inb: cv2.putText(im,name(c['card'])+f" {c['conf']:.2f}",(int(c['x'])-90,int(c['y'])),0,1.7,(0,200,0) if c['card']%13==g[0] else (0,0,255),5)
        t=cv2.resize(im[100:860,260:1020],(190,190),interpolation=cv2.INTER_AREA); (sh if ok and not no else bad).append(t)
    print(dict(st)); from sheet import sheet
    for j in range(0,len(sh),100): sheet(sh[j:j+100],10,190,190,f'/tmp/real_ok{j//100}.jpg')
    if bad: sheet(bad[:100],10,190,190,'/tmp/real_bad.jpg')
def deal(n,seed=5):
    """52-card deals from a held pack: hold ~0.5 s, then the bottom card slides off while the next is revealed"""
    R=random.Random(seed); P,ph=pool(R,0,True); A=np.eye(3); fps=20; tot=collections.Counter()
    for d in range(n):
        order=list(range(52)); R.shuffle(order); byid={c[2][1]*13+c[2][0]:c for c in P}; base=None
        while base is None:
            s=S.make(R,byid[order[0]],ph)
            v=[c['vis']>.93 for c in s['cor']]
            if 90<733/s['mm']<200 and s['L']['foc']<3 and v[0] and s['L']['gain']>.3: base=s
        lines=[]; k=0; t=0; H0=base['H']; slide=R.choice([-1,1])*1.0; first=[]
        for i in range(52):
            cur,nx=byid[order[i]],byid[order[i+1]] if i<51 else None; hold=R.randint(7,14); mv=R.randint(4,8); first.append(k)
            for j in range(hold+mv):
                u=max(0,j-hold+1)/mv; w=[R.gauss(0,4) for _ in range(3)]
                W0=np.array([[1,w[2]*.0015,w[0]],[-w[2]*.0015,1,w[1]],[0,0,1.]]); a=slide*u*.25; Mv=np.array([[math.cos(a),-math.sin(a),slide*u*62*8],[math.sin(a),math.cos(a),u*70],[0,0,1.]])
                s=dict(base); s['seed']=R.randrange(1<<30); s['L']=dict(base['L'],mot=R.uniform(3,14) if u>0 else base['L']['mot']); s['img']=cur[0]; s['H']=H0@W0@Mv; s['back']=nx[0] if nx else None; s['H2']=H0@W0
                f=save(S.render(s,A,1280,960),f'd{k}'); lines.append(f'{f} 1280 960 {k*1000//fps} {int(k==0)}'); k+=1
            if i==25 and d==0: cv2.imwrite('/tmp/deal.png',np.hstack([cv2.resize(np.fromfile(f'{F}/d{k-1-z}',np.uint8).reshape(960,1280,4)[...,2::-1],(480,360)) for z in (8,3,1)]))
        ev=[(int(l.split()[1].split('/d')[-1]),int(l.split()[2])) for l in run(lines,True) if l[0]=='E']; seq=[c for _,c in ev]
        lat=[(f-first[order.index(c)])/fps for f,c in ev]
        tot['deals']+=1; tot['cards']+=52; tot['announced']+=len(seq); tot['right order']+=seq==order; tot['missed']+=len(set(order)-set(seq)); extra=[i for i,(f,c) in enumerate(ev) if not first[order.index(c)]-8<=f<=(first+[k])[order.index(c)+1]]; tot['wrong announcements']+=len(extra)
        print('deal',d,'missed',[name(c) for c in set(order)-set(seq)],'wrong',[(name(ev[i][1])) for i in extra],'median delay s',round(float(np.median(lat)),2),'mm',round(733/base['mm']),{q:(round(v,1) if isinstance(v,float) else v) for q,v in base['L'].items() if q in('gain','foc','noise','mot','glare')})
    print(dict(tot))
{'still':lambda:still(int(sys.argv[3])),'real':real,'deal':lambda:deal(int(sys.argv[3]))}[sys.argv[1]]()
