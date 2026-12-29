"""Card face library: real SVG decks + procedurally designed 'custom' decks.
Every card is (rgb uint8 HxWx3, corner list, label) where a corner is (cx,cy,h,ang) in px;
ang = rotation of the index's up-direction (0 = upright)."""
import os,glob,subprocess,random,math
import numpy as np, cv2
import strokes
from PIL import Image,ImageDraw,ImageFont
EXT=os.environ.get('DECKS','decks'); W,H=456,712           # 8 px per mm, bridge size 57x89
RANKS=['A','2','3','4','5','6','7','8','9','10','J','Q','K']; SUITS=['C','D','H','S']
def rgba(p,w=None):
    i=cv2.imread(p,-1)
    if i.ndim==2: i=cv2.cvtColor(i,cv2.COLOR_GRAY2BGR)
    if i.shape[2]==3: i=np.dstack([i,np.full(i.shape[:2],255,np.uint8)])
    return cv2.cvtColor(i,cv2.COLOR_BGRA2RGBA)
def svg(p,w,h):
    o='/tmp/svgc/'+p.replace('/','_')+f'_{w}.png'; os.makedirs('/tmp/svgc',exist_ok=True)
    if not os.path.exists(o): subprocess.run(['rsvg-convert','-w',str(w),'-h',str(h),p,'-o',o],check=True)
    return rgba(o)
def flat(i,bg=255):
    a=i[...,3:]/255.; return (i[...,:3]*a+bg*(1-a)).astype(np.uint8)
def finish(img,roi,label):
    x0,x1,y0,y1=int(roi[0]*W),int(roi[1]*W),int(roi[2]*H),int(roi[3]*H)
    ink=img[y0:y1,x0:x1].min(2)<150; ys,xs=np.where(ink)
    a,b,c,d=x0+xs.min(),x0+xs.max(),y0+ys.min(),y0+ys.max()
    cx,cy,h=(a+b)/2,(c+d)/2,d-c+1
    return img,[(cx,cy,h,0.),(W-cx,H-cy,h,math.pi)],label
def real_deck(name):
    out=[]
    for si,s in enumerate(SUITS):
        for ri,r in enumerate(RANKS):
            if name=='vpc': i=svg(f'{EXT}/vector-playing-cards/cards-svg/{r}{s}.svg',W,H); roi=(.012,.128 if r!='10' else .175,.015,.25)
            elif name=='bellot':
                rn={'A':'1','J':'jack','Q':'queen','K':'king'}.get(r,r); sn={'C':'club','D':'diamond','H':'heart','S':'spade'}[s]
                i=cv2.resize(rgba(f'{EXT}/SVG-cards/png/2x/{sn}_{rn}.png'),(W,H),interpolation=cv2.INTER_CUBIC); roi=(.03,.137,.012,.25)
            else: i=svg(f'{EXT}/letele/{s}{r if len(r)>1 or r.isdigit() else r.lower()}.svg',W,H); roi=(.03,.14,.03,.225)
            out.append(finish(flat(i),roi,(ri,si)))
    return out
# ---------- procedural decks
FONT_BAD=('CJK','Emoji','Porson','IPA','Unifont','OpenSymbol','Math','Zen','Chorus','GFS')
def fonts():
    fs=[]
    for l in subprocess.check_output(['fc-list',':','file','family'],text=True).splitlines():
        p,f=l.split(':',1)
        if p.endswith(('.ttf','.otf','.pfb')) and not any(b in f for b in FONT_BAD) and 'Italic' not in p and 'Oblique' not in p: fs.append(p)
    ok=[]
    for p in sorted(set(fs)):
        try:
            f=ImageFont.truetype(p,60); ms=[f.getmask(c).getbbox() for c in '0123456789AJQK']
            if all(ms) and len({bytes(f.getmask(c)) for c in 'AJQK269'})==7: ok.append(p)
        except Exception: pass
    return ok
def suit_masks():
    """alpha masks of suit symbols cut from decks and fonts"""
    m={s:[] for s in range(4)}
    def add(s,a):
        ys,xs=np.where(a>100); a=a[ys.min():ys.max()+1,xs.min():xs.max()+1]; m[s].append(cv2.resize(a,(160,int(160*a.shape[0]/a.shape[1])),interpolation=cv2.INTER_AREA))
    for s in range(4):
        c=flat(svg(f'{EXT}/vector-playing-cards/cards-svg/4{SUITS[s]}.svg',1000,1454)).min(2); add(s,255-c[130:460,180:480])
        c=flat(rgba(f'{EXT}/npm/node_modules/deck-of-cards/x.png')) if 0 else flat(svg(f'{EXT}/npm/node_modules/deck-of-cards/example/faces/{[2,3,1,0][s]}_1.svg',1440,1980)).min(2); add(s,255-c[700:1300,450:990])
    b={0:'club',1:'diamond',2:'heart',3:'spade'}
    for s in range(4):
        i=rgba(f'{EXT}/SVG-cards/png/2x/suit-{b[s]}.png'); add(s,i[...,3])
    for p in ['DejaVuSans','DejaVuSerif','DejaVuSans-Bold','FreeSerif','FreeSans','FreeMono','LiberationSans-Regular','LiberationSerif-Regular']:
        for q in glob.glob('/usr/share/fonts/**/'+p+'.*',recursive=True)[:1]:
            f=ImageFont.truetype(q,300)
            for s,ch in enumerate('♣♦♥♠'):
                mk=f.getmask(ch); a=np.array(mk).reshape(mk.size[1],mk.size[0])
                if a.size>5000: add(s,a.astype(np.uint8))
    return m
PIPS={1:[(0,0)],2:[(0,-1),(0,1)],3:[(0,-1),(0,0),(0,1)],4:[(-1,-1),(1,-1),(-1,1),(1,1)],5:[(-1,-1),(1,-1),(-1,1),(1,1),(0,0)],
6:[(-1,-1),(1,-1),(-1,1),(1,1),(-1,0),(1,0)],7:[(-1,-1),(1,-1),(-1,1),(1,1),(-1,0),(1,0),(0,-.5)],8:[(-1,-1),(1,-1),(-1,1),(1,1),(-1,0),(1,0),(0,-.5),(0,.5)],
9:[(-1,-1),(1,-1),(-1,1),(1,1),(-1,-.33),(1,-.33),(-1,.33),(1,.33),(0,0)],10:[(-1,-1),(1,-1),(-1,1),(1,1),(-1,-.33),(1,-.33),(-1,.33),(1,.33),(0,-.67),(0,.67)]}
def paste(img,mask,cx,cy,col,flip=False):
    if flip: mask=mask[::-1,::-1]
    h,w=mask.shape; x,y=int(round(cx-w/2)),int(round(cy-h/2)); x0,y0=max(x,0),max(y,0); x1,y1=min(x+w,img.shape[1]),min(y+h,img.shape[0])
    if x1<=x0 or y1<=y0: return
    a=mask[y0-y:y1-y,x0-x:x1-x,None]/255.; img[y0:y1,x0:x1]=(img[y0:y1,x0:x1]*(1-a)+np.array(col)*a).astype(np.uint8)
STROKE_P=float(os.environ.get('STROKE_P','.35'))
class Maker:
    def __init__(s,photos,arts):
        s.fonts=fonts(); s.suits=suit_masks(); s.photos=photos; s.arts=arts
        print('fonts',len(s.fonts),'suit shapes',[len(s.suits[k]) for k in range(4)])
    def glyph(s,txt,font,h,sx,track):
        if isinstance(font,dict):
            a=strokes.text(txt,font,track*1.6); ys,xs=np.where(a>90); a=a[ys.min():ys.max()+1,xs.min():xs.max()+1]
            return cv2.resize(a,(max(4,int(a.shape[1]*h/a.shape[0]*sx)),int(h)),interpolation=cv2.INTER_AREA)
        f=ImageFont.truetype(font,200); 
        if len(txt)==1: im=Image.new('L',(500,400)); ImageDraw.Draw(im).text((100,60),txt,255,font=f)
        else:
            im=Image.new('L',(700,400)); d=ImageDraw.Draw(im); x=100
            for c in txt:
                d.text((x-f.getbbox(c)[0],60),c,255,font=f); x+=f.getbbox(c)[2]-f.getbbox(c)[0]+track
        a=np.array(im); ys,xs=np.where(a>90); a=a[ys.min():ys.max()+1,xs.min():xs.max()+1]
        return cv2.resize(a,(max(4,int(a.shape[1]*h/a.shape[0]*sx)),int(h)),interpolation=cv2.INTER_AREA)
    def deck(s,R):
        mm=8; four=R.random()<.12
        red=(R.randint(170,235),R.randint(0,45),R.randint(5,50)); blk=(R.randint(0,35),)*3
        cols=[blk,red,red,blk]
        if four: cols=[(0,R.randint(90,140),R.randint(20,60)),(R.randint(0,40),R.randint(60,110),R.randint(180,230)),red,blk]
        return dict(font=strokes.style(R) if R.random()<STROKE_P else R.choice(s.fonts),rh=R.uniform(6.5,14)*mm,sx=R.uniform(.62,1.12),track=R.randint(4,26),sh=R.uniform(4.2,9.5)*mm,gap=R.uniform(.6,3)*mm,
            mx=R.uniform(3.4,7.5)*mm,my=R.uniform(2,5.5)*mm,cols=cols,four=R.random()<.3,bg=tuple(R.randint(238,255) for _ in range(3)) if R.random()<.5 else (255,255,255),
            sv=[R.randrange(len(s.suits[k])) for k in range(4)],ssx=R.uniform(.85,1.1),bold=R.choice([0,0,0,2,3]),psz=R.uniform(9,14)*mm,border=R.random()<.25)
    def card(s,D,ri,si,R):
        img=np.empty((H,W,3),np.uint8); img[:]=D['bg']; col=D['cols'][si]
        if D['border']: cv2.rectangle(img,(10,10),(W-11,H-11),(60,60,60),2)
        sm=s.suits[si][D['sv'][si]]; k=D['sh']/sm.shape[0]; sm1=cv2.resize(sm,(int(sm.shape[1]*k*D['ssx']),int(D['sh'])),interpolation=cv2.INTER_AREA)
        g=s.glyph(RANKS[ri],D['font'],D['rh'],D['sx']*(.8 if ri==9 else 1),D['track'])
        maxw=11.5*8
        if g.shape[1]>maxw: g=cv2.resize(g,(int(maxw),g.shape[0]))
        if D['bold']: g=cv2.dilate(np.pad(g,2),np.ones((D['bold'],)*2,np.uint8))
        iw=max(g.shape[1],sm1.shape[1]); cx=max(D['mx'],iw/2+8); hh=g.shape[0]+D['gap']+sm1.shape[0]; top=D['my']
        inner=int(cx+iw/2+R.uniform(1,2.5)*8)     # centre art starts right of the index
        # centre
        u=R.random(); art=None
        if ri>=10: art=s.arts[R.randrange(len(s.arts))] if u<.6 else s.photos[R.randrange(len(s.photos))] if u<.9 else None
        elif u<.22: art=s.photos[R.randrange(len(s.photos))]
        elif u<.3: art=s.arts[R.randrange(len(s.arts))]
        if art is not None:
            y0=int(R.uniform(2,10)*8); aw,ah=W-2*inner,H-2*y0
            if aw>40:
                ih,iwid=art.shape[:2]; k=max(aw/iwid,ah/ih); a=cv2.resize(art,(math.ceil(iwid*k),math.ceil(ih*k)),interpolation=cv2.INTER_AREA)
                ox,oy=(a.shape[1]-aw)//2,(a.shape[0]-ah)//2; img[y0:y0+ah,inner:inner+aw]=a[oy:oy+ah,ox:ox+aw]
                if R.random()<.6: cv2.rectangle(img,(inner,y0),(inner+aw,y0+ah),tuple(R.randint(0,150) for _ in range(3)),2)
                if ri>=10 and R.random()<.7:
                    k=8*8/sm.shape[0]; b=cv2.resize(sm,None,fx=k,fy=k,interpolation=cv2.INTER_AREA); paste(img,b,inner+45,y0+50,col); paste(img,b,W-inner-45,H-y0-50,col,True)
        elif ri<10 and R.random()<.93:
            k=D['psz']/sm.shape[0]*(1.6 if ri==0 else 1); b=cv2.resize(sm,None,fx=k,fy=k,interpolation=cv2.INTER_AREA)
            px=max(20,W/2-inner-b.shape[1]/2-2); py=R.uniform(23,31)*8
            for x,y in PIPS[ri+1]: paste(img,b,W/2+x*px,H/2+y*py,col,y>0)
        cs=[]
        pts=[(cx,False,False),(W-cx,True,True)]+([(W-cx,False,False),(cx,True,True)] if D['four'] else [])
        for x,fl,bot in pts:
            yr=top+g.shape[0]/2; ys=top+g.shape[0]+D['gap']+sm1.shape[0]/2
            if D['four']:   # keep the extra corners readable over centre art
                x0=int(x-iw/2-5); y0=0 if not bot else int(H-top-hh-6); cv2.rectangle(img,(max(x0,0),y0),(int(x+iw/2+5),int(y0+top+hh+6)),D['bg'],-1)
            if bot: yr,ys=H-yr,H-ys
            paste(img,g,x,yr,col,fl); paste(img,sm1,x,ys,col,fl)
            yc=top+hh/2; cs.append((x,H-yc if bot else yc,hh,math.pi if bot else 0.))
        return img,cs,(ri,si)
def load_photos():
    P=[]
    ex=('cards','chessboard','phantom','retina','micro','page','text.','Hist','acircles','logo','digits')
    fs=glob.glob(EXT+'/ocv/**/*.jpg',recursive=True)+glob.glob(EXT+'/ocv/**/*.png',recursive=True)
    import skimage; fs+=glob.glob(os.path.dirname(skimage.__file__)+'/data/*.[pj][np]g')
    import sklearn; fs+=glob.glob(os.path.dirname(sklearn.__file__)+'/datasets/images/*.jpg')
    for f in sorted(fs):
        if any(e in os.path.basename(f) for e in ex): continue
        i=cv2.imread(f)
        if i is None or min(i.shape[:2])<120: continue
        k=640/max(i.shape[:2]); i=cv2.resize(i,None,fx=k,fy=k,interpolation=cv2.INTER_AREA if k<1 else cv2.INTER_LINEAR); P.append(cv2.cvtColor(i,cv2.COLOR_BGR2RGB))
    return P
