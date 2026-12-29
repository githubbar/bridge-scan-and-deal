import sys; from fangen import *
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
def crop(im,c,up,h):
    a=math.atan2(up[0],-up[1]); k=CH_*FILL/h; ca,sa=math.cos(a)*k,math.sin(a)*k; M=np.array([[ca,sa,0],[-sa,ca,0]]); M[:,2]=np.array([CW_/2,CH_/2])-M[:,:2]@np.asarray(c,float)
    U=np.array([[3,0,1.],[0,3,1.]]); M3=U[:,:2]@M; M3[:,2]+=1; return cv2.resize(cv2.warpAffine(im,M3,(CW_*3,CH_*3),flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE),(CW_,CH_),interpolation=cv2.INTER_AREA)
seed,ns=int(sys.argv[1]),int(sys.argv[2]); R=random.Random(seed); D,ph=decks(R,24); Xm=np.lib.format.open_memmap(f'x{seed}.npy','w+',np.uint8,(ns*3,288,384,3)); Y=[];CX=[];CY=[]
for i in range(ns):
    S=scene(R,R.choice(D),ph)
    for v in range(3):
        if R.random()<.8: z=R.uniform(.8,1.25); w0=800*z; x0,y0=R.uniform(-40,FW-w0+40),R.uniform(-40,FH-w0*.75+40)
        else: w0=1600; x0=y0=0
        s=768/w0; im,out=render(S,x0,y0,s,768,576); y=np.zeros((28,7),np.float32); n=0
        for c,up,h,vis,lb in out:
            if -20<c[0]<788 and -20<c[1]<596 and vis>.05 and n<28: y[n]=(c[0]/2,c[1]/2,*up,h/2,vis,1); n+=1
            if w0<1300 and h>26:
                e=(R.gauss(0,.04)*h,R.gauss(0,.04)*h); cc=c+np.array(e); a=R.gauss(0,.1); u2=np.array([up[0]*math.cos(a)-up[1]*math.sin(a),up[0]*math.sin(a)+up[1]*math.cos(a)]); h2=h*math.exp(R.gauss(0,.08))
                if vis>.70: CX.append(crop(im,cc,u2,h2)); CY.append(lb)
                elif vis<.42 and R.random()<.25 and 0<c[0]<768 and 0<c[1]<576: CX.append(crop(im,c,up,h)); CY.append((13,-1))
        if R.random()<.5:                                                 # places that are not an index
            p=np.array([R.uniform(0,768),R.uniform(0,576)]); h=R.uniform(50,150); a=R.uniform(0,6.28)
            if all(np.hypot(*(p-o[0]))>.5*o[2] or o[3]<.1 for o in out): CX.append(crop(im,p,(math.sin(a),-math.cos(a)),h)); CY.append((13,-1))
        Xm[i*3+v]=cv2.resize(im,(384,288),interpolation=cv2.INTER_AREA); Y.append(y)
    if i%100==99: print(i+1,len(CX),flush=True)
Xm.flush(); np.savez(f'd{seed}.npz',Y=np.array(Y),CX=np.array(CX),CY=np.array(CY)); print(seed,'saved',len(CX))
