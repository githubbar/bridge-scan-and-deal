import sys,random,numpy as np,cv2,math
from multiprocessing import Process
from cards import *; import scene as S
cv2.setNumThreads(1)
DW,DH=384,288; QP=float(os.environ.get('QP','0'))
def pool(R,n_decks,heldout=False):
    ph=load_photos()
    if heldout: return real_deck('letele'),ph
    real=real_deck('vpc')+real_deck('bellot'); arts=[c[0][60:-60,80:-80] for c in real if c[2][0]>=10]
    for f in glob.glob(EXT+'/npm/node_modules/deck-of-cards/example/faces/*_1[123].svg'): arts.append(flat(svg(f,W,H))[65:-65,60:-60])
    m=Maker(ph,arts); out=[]
    for _ in range(n_decks):
        D=m.deck(R)
        for _ in range(26): out.append(m.card(D,11 if R.random()<QP else R.randrange(13),R.randrange(4),R))
    return real+out,ph
def work(kind,part,n,seed,heldout,name):
    R=random.Random(seed*1000+part); P,ph=pool(R,45,heldout); nreal=0 if heldout else 104
    pick=lambda: P[R.randrange(nreal)] if nreal and R.random()<.2 else P[R.randrange(len(P))]
    if kind=='det':
        X=np.lib.format.open_memmap(f'{name}_x{part}.npy','w+',np.uint8,(n,DH,DW,3)); Y=np.zeros((n,8,7),np.float32)  # cx,cy,upx,upy,h,vis,used
        k=2.; A=np.diag([k*DW/S.FW,k*DW/S.FW,1.])
        for i in range(n):
            s=S.make(R,pick(),ph,pick() if R.random()<.35 else None)
            if R.random()<.06: s['H']=s['H']@np.array([[1,0,1e6],[0,1,0],[0,0,1.]]); s['cor']=[]; s['palm']=False; s['back']=None   # empty scene
            im=S.render(s,A,int(DW*k),int(DH*k),1.3); X[i]=cv2.resize(im,(DW,DH),interpolation=cv2.INTER_AREA)
            for j,o in enumerate(s['cor']): q=o['c']*DW/S.FW; Y[i,j]=(*q,*o['up'],o['h']*DW/S.FW,o['vis'],1)
        X.flush(); np.save(f'{name}_y{part}.npy',Y)
    else:
        X=np.lib.format.open_memmap(f'{name}_x{part}.npy','w+',np.uint8,(n,S.CH_,S.CW_,3)); Y=np.zeros((n,2),np.int64); i=0   # rank (13=none), suit(-1)
        while i<n:
            s=S.make(R,pick(),ph,pick() if R.random()<.35 else None); cand=[]
            for o in s['cor']:
                if o['vis']>.93 and 14<o['h']<330:
                    fl=R.random()<.2; cand.append((o['c'],o['up'],o['h'],fl,(R.gauss(0,.035),R.gauss(0,.035),math.exp(R.gauss(0,.09)),R.gauss(0,.11)),*o['lab']))
                elif o['vis']<.45 and 14<o['h']<330: cand.append((o['c'],o['up'],o['h'],False,(0,0,1,0),13,-1))
            if R.random()<.45:     # random place on card/scene: pips, art, background
                H=s['H']; p=cv2.perspectiveTransform(np.float32([[[R.uniform(0,W),R.uniform(0,CHH)]]]),H)[0,0]; a=R.uniform(0,6.283); h=s['mm']*R.uniform(10,24)
                if all(np.hypot(*(p-o['c']))>.75*o['h'] for o in s['cor']) and 0<p[0]<S.FW and 0<p[1]<S.FH and h>14: cand.append((p,(math.sin(a),-math.cos(a)),h,False,(0,0,1,0),13,-1))
            if R.random()<.12 and s['cor']:    # only half of the index in the crop
                o=s['cor'][0]; d=o['up']*o['h']*R.choice([-1,1])*R.uniform(.5,.8); 
                if o['vis']>.9: cand.append((o['c']+d,o['up'],o['h'],False,(0,0,1,0),13,-1))
            for c,up,h,fl,jit,r,su in cand:
                if i>=n: break
                M=S.crop_matrix(c,up,h,fl,jit); rad=int(h*1.0)+6; x0,y0=int(c[0])-rad,int(c[1])-rad
                q=min(1.,150/ (2*rad)) if rad>150 else 1.   # very close cards: render ROI at reduced scale
                A=np.array([[q,0,-x0*q],[0,q,-y0*q],[0,0,1.]]); sz=int(2*rad*q); roi=clip_frame(S.render(s,A,sz,sz),A)
                # crop from ROI; same area-averaging rule as the app (2x2 supersampling)
                M3=np.vstack([M,[0,0,1]])@np.linalg.inv(A); X[i]=S_warp(roi,M3); Y[i]=(r,su); i+=1
        X.flush(); np.save(f'{name}_y{part}.npy',Y)
CHH=H
def clip_frame(roi,A):
    """pixels outside the camera frame do not exist: replicate the frame edge like the app's sampler"""
    h,w=roi.shape[:2]; q=A[0,0]; ix=np.arange(w); iy=np.arange(h)
    ix=np.clip(ix,min(w-1,max(0,math.ceil(A[0,2]))),max(0,min(w-1,int(A[0,2]+S.FW*q)-1))); iy=np.clip(iy,min(h-1,max(0,math.ceil(A[1,2]))),max(0,min(h-1,int(A[1,2]+S.FH*q)-1)))
    return roi[iy][:,ix]
def S_warp(src,M3):
    """warp to crop with SS x SS supersampling, bilinear taps (mirrors CropMath.kt)"""
    k=3; Up=np.array([[k,0,(k-1)/2],[0,k,(k-1)/2],[0,0,1.]]); b=cv2.warpAffine(src,(Up@M3)[:2],(S.CW_*k,S.CH_*k),flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE)
    return cv2.resize(b,(S.CW_,S.CH_),interpolation=cv2.INTER_AREA)
if __name__=='__main__':
    kind,n,seed,held,name=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),sys.argv[4]=='1',sys.argv[5]
    ps=[Process(target=work,args=(kind,p,n//2,seed,held,name)) for p in range(2)]; [p.start() for p in ps]; [p.join() for p in ps]
