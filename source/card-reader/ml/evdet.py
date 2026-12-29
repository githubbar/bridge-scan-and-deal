import torch,numpy as np,cv2,sys
from nets import *; torch.set_num_threads(1)
m=Detector(); m.load_state_dict(torch.load('det.pt')); m.eval()
for n in ('dtv','dth'):
    X=np.concatenate([np.load(f'data/{n}_x{p}.npy') for p in '01']); Y=np.concatenate([np.load(f'data/{n}_y{p}.npy') for p in '01']); tp=n_=fp=0; ang=[];he=[];ce=[];miss=[]; bh={}
    for i in range(0,len(X),20):
        with torch.no_grad(): o=m(torch.from_numpy(X[i:i+20]).permute(0,3,1,2).float()).numpy()
        for j in range(len(o)):
            q=o[j]; p=1/(1+np.exp(-q[0])); pk=(p==cv2.dilate(p,np.ones((3,3))))&(p>.3); ys,xs=np.where(pk); used=set(); D=[]
            for y,x in sorted(zip(ys,xs),key=lambda t:-p[t]):
                d=((x+.5+q[1,y,x])*4,(y+.5+q[2,y,x])*4,16*np.exp(q[3,y,x]),q[4,y,x],q[5,y,x])
                if all(np.hypot(d[0]-e[0],d[1]-e[1])>.4*max(d[2],e[2]) for e in D): D.append(d)
            for c in Y[i+j]:
                if not c[6]: continue
                k=[a for a,d in enumerate(D) if np.hypot(d[0]-c[0],d[1]-c[1])<.35*c[4]]
                if c[5]>.93 and c[4]>7:
                    n_+=1; b=bh.setdefault(min(int(c[4]//10)*10,60),[0,0]); b[0]+=1
                    if k:
                        d=D[k[0]]; tp+=1; b[1]+=1; ang.append(abs((np.degrees(np.arctan2(d[4],d[3])-np.arctan2(c[3],c[2]))+180)%360-180)); he.append(d[2]/c[4]); ce.append(np.hypot(d[0]-c[0],d[1]-c[1])/c[4])
                used|=set(k)
            fp+=len(D)-len(used)
    ang=np.array(ang); print(n,'recall',round(tp/n_,4),'fp/img',round(fp/len(X),3),'angle med/95/99',np.percentile(ang,[50,95,99]).round(1),'flips>120',(ang>120).mean().round(4),'h ratio',np.percentile(he,[5,50,95]).round(2),'centre',np.percentile(ce,[50,95]).round(3),{k:(v[0],round(v[1]/v[0],3)) for k,v in sorted(bh.items())})
