"""Fanned hands for training and testing. Renders a window of a 1600x1200 frame at full detail; returns index corners with visibility."""
import os,sys,random,math,pickle,numpy as np,cv2
os.environ.setdefault('DECKS',os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','decks'))
from cards import *
cv2.setNumThreads(1); FW,FH=1600,1200; CW_,CH_,FILL=48,64,.75
al=np.zeros((H,W),np.uint8); r=26; cv2.rectangle(al,(r,3),(W-r,H-3),255,-1); cv2.rectangle(al,(3,r),(W-3,H-r),255,-1)
for x,y in((r,r),(W-r,r),(r,H-r),(W-r,H-r)): cv2.circle(al,(x,y),r-3,255,-1)
def own(p,bad=()):
    O=[]
    for k,im in pickle.load(open(p,'rb')).items():
        if k in bad: continue
        w=np.percentile(im.reshape(-1,3),80,axis=0); im=np.clip(im/w*238,0,255).astype(np.uint8)[...,::-1].copy()
        ten=k[0]=='T'; cx=(.088 if ten else .075)*W; O.append((im,[(cx,.15*H,.205*H,0.),(W-cx,H-.15*H,.205*H,math.pi)],(RANKS.index('10' if ten else k[0]),SUITS.index(k[1]))))
    return O
def decks(R,n):
    vpc=real_deck('vpc'); arts=[c[0][60:-60,80:-80] for c in vpc if c[2][0]>=10]; ph=load_photos(); m=Maker(ph,arts); D=[own('../hires.pkl',('8D','6D','3S'))]*max(1,n//3)+[vpc]*max(1,n//8)
    for _ in range(n):
        d=m.deck(R); D.append([m.card(d,a,b,R) for a,b in random.Random(R.random()).sample([(a,b) for a in range(13) for b in range(4)],26)])
    return D,ph
def scene(R,deck,ph,n=None):
    rng=np.random.default_rng(R.randrange(1<<30)); u=R.uniform; n=n or R.choice([13]*6+[12,11,9,5])
    cs=R.sample(deck,min(n,len(deck))); n=len(cs)
    if u(0,1)<.65: cs.sort(key=lambda c:(-c[2][1],-c[2][0]))
    st=math.radians(u(4.8,8.8)); Rr=u(290,450); an=(np.arange(n)-(n-1)/2)*st+rng.normal(0,math.radians(.8),n)
    if u(0,1)<.12: an=an[::-1]                      # fanned the other way: other corners show
    P=[]
    for a in an:
        c,s=math.cos(a),math.sin(a); rr=Rr+rng.normal(0,15); P.append(np.array([[c,-s,0],[s,c,0],[0,0,1.]])@np.array([[1,0,-W/2],[0,1,-H/2-rr],[0,0,1.]]))
    q=np.concatenate([cv2.perspectiveTransform(np.float32([[[0,0],[W,0],[W,H],[0,H]]]),p)[0] for p in P]); mn,mx=q.min(0),q.max(0); ct=(mn+mx)/2
    b=R.choice([0,0,0,1,2,3])*math.pi/2+rng.normal(0,.18); c,s=math.cos(b),math.sin(b); w,h=mx-mn; bw,bh=abs(c)*w+abs(s)*h,abs(s)*w+abs(c)*h
    k=min(FW/bw,FH/bh)*u(.62,1.12); A=np.array([[k*c,-k*s,FW/2+u(-60,60)],[k*s,k*c,FH/2+u(-60,60)],[0,0,1]])@np.array([[1,0,-ct[0]],[0,1,-ct[1]],[0,0,1.]])
    t=rng.normal(0,.0001,2); A=np.array([[1,0,0],[0,1,0],[t[0],t[1],1-t[0]*FW/2-t[1]*FH/2]])@A
    sk=np.array(R.choice([(236,188,160),(224,172,140),(198,134,98),(160,102,70),(110,70,50)]))*u(.6,1.05)
    return dict(cs=cs,M=[A@p for p in P],k=k,hand=(A@np.array([rng.normal(0,30),-u(40,120),1.]),u(170,250)*k,u(120,190)*k),skin=sk,bg=ph[R.randrange(len(ph))],
      gain=u(.35,1.08),tint=(u(.8,1.1),u(.93,1.05),u(.8,1.1)),blur=max(.2,rng.normal(.8,.6)),mot=u(2,9) if u(0,1)<.35 else 0,ma=u(0,180),noise=u(1,8),sh=u(.15,.5),grad=(u(-.3,.3),u(-.3,.3)),seed=R.randrange(1<<30),gam=u(.8,1.25),fing=u(0,1)<.5,fx=u(-.45,.45))
def render(S,x0,y0,s,w,h):
    """window at (x0,y0) of the frame, s output px per frame px"""
    V=np.array([[s,0,-x0*s],[0,s,-y0*s],[0,0,1.]]); b=cv2.resize(S['bg'],(FW//4,FH//4)); im=cv2.warpPerspective(b,V@np.diag([4,4,1.]),(w,h),borderMode=cv2.BORDER_REPLICATE).astype(np.float32)*.8
    top=np.full((h,w),-1,np.int16)
    for i,((img,cor,lb),M0) in enumerate(zip(S['cs'],S['M'])):
        M=V@M0; q=cv2.perspectiveTransform(np.float32([[[0,0],[W,0],[W,H],[0,H]]]),M)[0]
        if q[:,0].max()<-9 or q[:,0].min()>w+9 or q[:,1].max()<-9 or q[:,1].min()>h+9: continue
        kk=1; a0=al
        while S['k']*s*kk<.6: img=cv2.pyrDown(img); a0=cv2.pyrDown(a0); kk*=2
        M=M@np.diag([kk,kk,1.]); c=cv2.warpPerspective(img,M,(w,h)).astype(np.float32); m=cv2.warpPerspective(a0,M,(w,h)); f=m[...,None]/np.float32(255)
        sh=cv2.blur(m,(9,9))[...,None]/np.float32(255); im=im*(1-S['sh']*sh)*(1-f)+c*f; top[m>127]=i
    p=V@S['hand'][0]; p=p/p[2]; k=np.zeros((h,w),np.uint8); cv2.ellipse(k,(int(p[0]),int(p[1])),(int(S['hand'][1]*s),int(S['hand'][2]*s)),0,0,360,255,-1)
    if S['fing']:
        q=V@S['M'][len(S['M'])//2]@np.array([W*(.5+S['fx']),H*.5,1.]); q=q/q[2]; cv2.line(k,(int(p[0]),int(p[1])),(int(q[0]),int(q[1])),255,max(3,int(130*S['k']*s)))
    top[k>0]=99; f=cv2.GaussianBlur(k,(0,0),1.2)[...,None]/np.float32(255); im=im*(1-f)+np.float32(S['skin'])*f
    gx=((np.arange(w)/s+x0)/FW-.5)[None,:,None]*2; gy=((np.arange(h)/s+y0)/FH-.5)[:,None,None]*2; im=im*(S['gain']*(1+S['grad'][0]*gx+S['grad'][1]*gy)).astype(np.float32)*np.float32(S['tint'])
    if S['blur']*s>.3: im=cv2.GaussianBlur(im,(0,0),S['blur']*s)
    if S['mot']*s>1.5:
        l=int(S['mot']*s)|1; K=np.zeros((l,l),np.float32); K[l//2]=1; K=cv2.warpAffine(K,cv2.getRotationMatrix2D((l//2,l//2),S['ma'],1),(l,l)); im=cv2.filter2D(im,-1,K/max(K.sum(),1e-3))
    im=255*np.power(np.clip(im/255,0,1),S['gam']); im=im+np.random.RandomState(S['seed']).normal(0,S['noise'],(h,w,1)).astype(np.float32); out=[]
    for i,((_,cor,lb),M0) in enumerate(zip(S['cs'],S['M'])):
        M=V@M0
        for cx,cy,hh,ang in cor:
            up=np.array([math.sin(ang),-math.cos(ang)]); pt=np.float32([[[cx,cy],[cx+up[0]*hh/2,cy+up[1]*hh/2],[cx-up[0]*hh/2,cy-up[1]*hh/2]]]); q=cv2.perspectiveTransform(pt,M)[0]; d=q[1]-q[2]; L=float(np.hypot(*d))
            bx=np.float32([[[cx+a*.21*hh,cy+b*.48*hh] for a in np.linspace(-1,1,7) for b in np.linspace(-1,1,9)]]); g=cv2.perspectiveTransform(bx,M)[0].round().astype(int)
            ok=(g[:,0]>1)&(g[:,0]<w-2)&(g[:,1]>1)&(g[:,1]<h-2); v=np.zeros(len(g),bool); v[ok]=top[g[ok,1],g[ok,0]]==i
            out.append((q[0],d/max(L,1e-6),L,float(v.mean()),lb))
    return np.clip(im,0,255).astype(np.uint8),out
