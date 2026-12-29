"""Phone lies face-up on a desk; a card is held above the front camera.
Pinhole model of a selfie camera: 95 deg diagonal FOV => f~733 px for a 1280x960 frame."""
import math,random,numpy as np,cv2
from cards import W as CW,H as CH
FW,FH=1280,960
SKIN=[(236,188,160),(224,172,140),(198,134,98),(160,102,70),(110,70,50),(74,46,36),(245,205,185)]
def background(R,photos):
    u=R.random(); h,w=240,320
    if u<.45:   # ceiling with lamps, seen from below
        b=np.empty((h,w,3),np.float32); g0=R.uniform(50,225); ch=.25 if R.random()<.2 else .07; b[:]=[g0*R.uniform(1-ch,1+ch) for _ in range(3)]
        gx=np.linspace(-1,1,w)[None,:,None]; gy=np.linspace(-1,1,h)[:,None,None]; b*=1+R.uniform(-.35,.35)*gx+R.uniform(-.35,.35)*gy
        for _ in range(R.randint(0,3)):
            c=(R.randint(0,w),R.randint(0,h)); 
            if R.random()<.5: cv2.circle(b,c,R.randint(8,45),(255,252,240),-1)
            else: cv2.fillPoly(b,[cv2.boxPoints((c,(R.randint(20,140),R.randint(8,60)),R.uniform(0,180))).astype(np.int32)],(255,255,250))
        for _ in range(R.randint(0,4)): cv2.line(b,(R.randint(-50,w+50),R.randint(-50,h+50)),(R.randint(-50,w+50),R.randint(-50,h+50)),tuple(R.uniform(20,220) for _ in range(3)),R.randint(1,10))
        b=cv2.GaussianBlur(b,(0,0),R.uniform(.5,5))
    else:
        p=photos[R.randrange(len(photos))]; k=R.uniform(.35,1); ph,pw=int(p.shape[0]*k),int(p.shape[1]*k); y,x=R.randint(0,p.shape[0]-ph),R.randint(0,p.shape[1]-pw)
        b=cv2.resize(p[y:y+ph,x:x+pw],(w,h),interpolation=cv2.INTER_LINEAR).astype(np.float32)
        if R.random()<.5: b=np.rot90(b,2).copy()
        if R.random()<.5: b=cv2.GaussianBlur(b,(0,0),R.uniform(.3,4))
    return np.clip(b,0,255)
def pose(R):
    f=R.uniform(700,1000); z=R.uniform(45,130) if R.random()<.6 else R.uniform(100,240)
    a=R.uniform(0,2*math.pi); tx,ty=R.gauss(0,.24),R.gauss(0,.24); tx,ty=np.clip([tx,ty],-.65,.65)
    Rz=np.array([[math.cos(a),-math.sin(a),0],[math.sin(a),math.cos(a),0],[0,0,1]])
    Rx=np.array([[1,0,0],[0,math.cos(tx),-math.sin(tx)],[0,math.sin(tx),math.cos(tx)]]); Ry=np.array([[math.cos(ty),0,math.sin(ty)],[0,1,0],[-math.sin(ty),0,math.cos(ty)]])
    return f,z,Rx@Ry@Rz
def make(R,card,photos,back=None):
    img,cor,lab=card
    for _ in range(40):
        f,z,M=pose(R); s=R.uniform(1,1.1)/8            # mm per card px; some decks are poker width
        c=cor[R.randrange(len(cor))]                    # aim so that this corner is in view
        T=np.array([[s*R.uniform(.97,1.08),0,0],[0,s,0],[0,0,1.]]); C0=np.array([[1,0,-CW/2],[0,1,-CH/2],[0,0,1.]])
        u,v=R.uniform(.08,.92)*FW,R.uniform(.08,.92)*FH
        P=np.column_stack([M[:,0],M[:,1],[0,0,z]]); K=np.array([[f,0,FW/2],[0,f,FH/2],[0,0,1]])
        p=C0@[c[0],c[1],1]; p=T@p; q=M[:,0]*p[0]+M[:,1]*p[1]
        t=np.array([(u-FW/2)/f*z-q[0],(v-FH/2)/f*z-q[1],z-q[2]]); P=np.column_stack([M[:,0],M[:,1],t]); HM=K@P@T@C0
        qd=cv2.perspectiveTransform(np.float32([[[0,0],[CW,0],[CW,CH],[0,CH]]]),HM)[0]
        w=(P@T@C0@np.array([[0,CW,CW,0],[0,0,CH,CH],[1,1,1,1.]]))[2]
        if w.min()>18 and np.abs(qd).max()<9000: break
    mmpx=f/z
    # fingers: pinch from the card edges / thumb over the face
    fin=[]
    for _ in range(R.choice([0,1,1,2,2,3])):
        side=R.randrange(4); e=R.uniform(.05,.95); d=R.uniform(4,38)*8
        bx,by,dx,dy=[(e*CW,0,0,1),(CW,e*CH,-1,0),(e*CW,CH,0,-1),(0,e*CH,1,0)][side]; j=R.uniform(-.7,.7); dx,dy=dx*math.cos(j)-dy*math.sin(j),dx*math.sin(j)+dy*math.cos(j)
        fin.append(((bx+dx*d,by+dy*d),(bx-dx*500,by-dy*500),R.uniform(12,20)*mmpx))
    sk=np.array(R.choice(SKIN))*R.uniform(.6,1.05)
    L=dict(gain=R.uniform(.22,1.08),warm=R.uniform(-.13,.13),tint=R.uniform(-.05,.05),grad=(R.uniform(-.35,.35),R.uniform(-.35,.35)),gam=R.uniform(.75,1.35),blk=R.uniform(0,28),
        noise=R.choice([1,2,3,5,8,11]),foc=max(0,R.gauss(1.2,1.6)),mot=R.choice([0,0,0,R.uniform(1,5),R.uniform(3,11)]),ma=R.uniform(0,180),glare=R.random()<.18,gp=(R.uniform(0,FW),R.uniform(0,FH)),gr=R.uniform(40,260),ga=R.uniform(.3,1),sharp=R.random()<.35)
    if L['foc']>4.2: L['foc']=4.2
    # corner labels in frame coords
    out=[]; H2=None
    if back is not None:
        a=math.radians(R.gauss(0,7)); dx,dy=R.choice([(R.uniform(-45,45),R.uniform(-6,6)),(R.uniform(-6,6),R.uniform(-60,60)),(R.uniform(-3,3),R.uniform(-3,3)),(R.uniform(-45,45),R.uniform(-60,60))]); ca,sa=math.cos(a),math.sin(a)
        H2=HM@np.array([[ca,-sa,CW/2+dx*8-ca*CW/2+sa*CH/2],[sa,ca,CH/2+dy*8-sa*CW/2-ca*CH/2],[0,0,1.]])
    allc=[(c,HM,lab,0) for c in cor]+([(c,H2,back[2],1) for c in back[1]] if back is not None else [])
    for (cx,cy,h,ang),HM_,lb,isb in allc:
        up=np.array([math.sin(ang),-math.cos(ang)]); pts=np.float32([[[cx,cy],[cx+up[0]*h/2,cy+up[1]*h/2],[cx-up[0]*h/2,cy-up[1]*h/2]]]); q=cv2.perspectiveTransform(pts,HM_)[0]
        d=q[1]-q[2]; hh=float(np.hypot(*d)); 
        bw=.5*h; bx=np.float32([[[cx+i*bw/2,cy+j*h/2] for i in np.linspace(-1,1,7) for j in np.linspace(-1,1,9)]]); b=cv2.perspectiveTransform(bx,HM_)[0]
        ins=(b[:,0]>2)&(b[:,0]<FW-2)&(b[:,1]>2)&(b[:,1]<FH-2)
        if isb: g=cv2.perspectiveTransform(b[None].astype(np.float32),np.linalg.inv(HM))[0]; ins&=~((g[:,0]>-4)&(g[:,0]<CW+4)&(g[:,1]>-4)&(g[:,1]<CH+4))
        out.append(dict(lab=lb,c=q[0],up=d/max(hh,1e-6),h=hh,b=b,vis=ins))
    S=dict(back=None if back is None else back[0],H2=H2,H=HM,img=img,fin=fin,skin=sk,L=L,cor=out,lab=lab,bg=background(R,photos),r=R.uniform(2,4)*8,palm=R.random()<.5,seed=R.randrange(1<<30),mm=mmpx)
    if len(fin):   # occlusion test by drawing fingers alone
        m=np.zeros((FH//4,FW//4),np.uint8); fingers(S,m,np.array([[.25,0,0],[0,.25,0],[0,0,1.]]),255)
        for o in out:
            ix=np.clip((o['b']/4).astype(int),0,[FW//4-1,FH//4-1]); o['vis']=o['vis']&(m[ix[:,1],ix[:,0]]==0)
    for o in out: o['vis']=float(o['vis'].mean())
    return S
def fingers(S,canvas,A,col,k=1.0):
    sc=A[0,0]
    for tip,base,w in S['fin']:
        q=cv2.perspectiveTransform(np.float32([[tip,base]]),A@S['H'])[0]
        if not np.isfinite(q).all(): continue
        d=q[1]-q[0]; n=np.hypot(*d); q1=q[0]+d/max(n,1)*min(n,3000); cv2.line(canvas,tuple(int(v) for v in q[0]),tuple(int(v) for v in q1),col,max(2,int(w*sc*k)),cv2.LINE_AA)
def render(S,A,w,h,finalscale=1.0):
    """A maps frame coords -> output; similarity with scale A[0,0]."""
    sc=A[0,0]; L=S['L']; rs=np.random.RandomState(S['seed']&0x7fffffff)
    B=A@np.array([[FW/320,0,0],[0,FH/240,0],[0,0,1.]]); im=cv2.warpPerspective(S['bg'],B,(w,h),flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE)
    M=A@S['H']; 
    if S['palm']:
        q=cv2.perspectiveTransform(np.float32([[[CW/2,CH*1.05]]]),M)[0,0]; 
        if np.abs(q).max()<1e4: cv2.circle(im,tuple(int(v) for v in q),int(45*S['mm']*sc),(S['skin']*L['gain']*.8).tolist(),-1)
    Ai=np.linalg.inv(A); gx=((np.arange(w)*Ai[0,0]+Ai[0,2])/FW-.5)[None,:]*2; gy=((np.arange(h)*Ai[1,1]+Ai[1,2])/FH-.5)[:,None]*2
    lit=(L['gain']*(1+L['grad'][0]*gx+L['grad'][1]*gy)).astype(np.float32)[...,None]
    acc=0
    for img,Hc in ([(S['back'],S['H2'])] if S['back'] is not None else [])+[(S['img'],S['H'])]:
        M=A@Hc; loc=S['mm']*sc/8; k=1          # choose a mip level to avoid aliasing
        while loc*k<.6 and k<8: img=cv2.pyrDown(img); k*=2
        M2=M@np.diag([k,k,1.]); ch,cw=img.shape[:2]
        c=cv2.warpPerspective(img,M2,(w,h),flags=cv2.INTER_LINEAR).astype(np.float32)
        mk=np.zeros((ch,cw),np.uint8); r=int(S['r']/k); cv2.rectangle(mk,(r,0),(cw-r,ch),255,-1); cv2.rectangle(mk,(0,r),(cw,ch-r),255,-1)
        for x,y in ((r,r),(cw-r-1,r),(r,ch-r-1),(cw-r-1,ch-r-1)): cv2.circle(mk,(x,y),r,255,-1)
        a=(cv2.warpPerspective(mk,M2,(w,h),flags=cv2.INTER_LINEAR)/255.)[...,None].astype(np.float32)
        if not isinstance(acc,int): sh=cv2.GaussianBlur(a,(0,0),max(.6,S['mm']*sc*.8)).reshape(h,w,1); im=im*(1-.45*sh)   # contact shadow / edge
        im=im*(1-a)+c*lit*a; acc=np.maximum(acc,a)
    a=acc
    if L['glare']:
        X=(gx/2+.5)*FW-L['gp'][0]; Y=(gy/2+.5)*FH-L['gp'][1]; g=np.exp(-(X*X+Y*Y)/(2*L['gr']**2)).astype(np.float32)[...,None]*L['ga']*a; im=im*(1-g)+250*g
    sk=S['skin']*max(L['gain'],.35)
    for k2,m in ((1,.72),(.8,.88),(.5,1.0)): fingers(S,im,A,(sk*m).tolist(),k2)
    if L['foc']*sc>.35:
        r=L['foc']*sc; n=int(math.ceil(r))*2+1; yy,xx=np.mgrid[:n,:n]-n//2; ker=np.clip(r+.5-np.hypot(xx,yy),0,1).astype(np.float32); im=cv2.filter2D(im,-1,ker/ker.sum(),borderType=cv2.BORDER_REPLICATE)
    if L['mot']*sc>1.2:
        n=int(L['mot']*sc)|1; n=max(n,3); ker=np.zeros((n,n),np.float32); ker[n//2]=1; ker=cv2.warpAffine(ker,cv2.getRotationMatrix2D((n//2,n//2),L['ma'],1),(n,n)); im=cv2.filter2D(im,-1,ker/max(ker.sum(),1e-3),borderType=cv2.BORDER_REPLICATE)
    im=im*np.float32([1+L['warm'],1+L['tint'],1-L['warm']])
    im=255*np.power(np.clip(im/255.,0,1),L['gam'])*(1-L['blk']/255)+L['blk']
    nz=rs.normal(0,L['noise']*finalscale,im.shape[:2]+(1,)).astype(np.float32)+rs.normal(0,L['noise']*finalscale*.5,im.shape).astype(np.float32); im=im+cv2.GaussianBlur(nz.reshape(h,w,3),(0,0),.6)*1.4
    if L['sharp'] and sc>.8: im=im+.6*(im-cv2.GaussianBlur(im,(0,0),1.2))
    return np.clip(im,0,255).astype(np.uint8)
CW_,CH_=48,64; FILL=.75     # crop size; index height occupies 75% of crop height
def crop_matrix(c,up,h,flip=False,jit=(0,0,1,0)):
    """2x3 matrix frame->crop; same math as CropMath.kt"""
    a=math.atan2(up[0],-up[1])+jit[3]+(math.pi if flip else 0); k=CH_*FILL/h*jit[2]; ca,sa=math.cos(a)*k,math.sin(a)*k
    M=np.array([[ca,sa,0],[-sa,ca,0]]); M[:,2]=np.array([CW_/2+jit[0]*CH_,CH_/2+jit[1]*CH_])-M[:,:2]@np.asarray(c,float); return M
