import cv2,numpy as np,pickle
from common import L
RW,RH=128,200
cv2.setNumThreads(1)
SRC,REAL=pickle.load(open('src2.pkl','rb')); h,w=299,200; MG=12
al=np.zeros((h,w),np.uint8); a,b=MG+1,MG+9; cv2.rectangle(al,(b,a),(w-b,h-a),255,-1); cv2.rectangle(al,(a,b),(w-a,h-b),255,-1)
for x,y in((b,b),(w-b,b),(b,h-b),(w-b,h-b)): cv2.circle(al,(x,y),8,255,-1)
core=cv2.erode(al,np.ones((7,7),np.uint8)); P={};HANDS=[]
el=lambda k:np.ones((k,k),np.uint8)
for c in L:
    P[c]=[]
    for _,im,m,_ in SRC[c]:
        if (m>127).sum()<1000: continue
        wh=np.percentile(im[m>127],85,axis=0); im=np.clip(im/wh*200,0,255).astype(np.uint8)
        hid=cv2.morphologyEx(((m<200)&(core>0)).astype(np.uint8),cv2.MORPH_OPEN,el(5))
        if hid.sum()>300: HANDS.append((im,cv2.GaussianBlur(cv2.dilate(hid,el(3)).astype(np.float32),(0,0),1)))
        h2=cv2.dilate(hid,el(11)); ok=1-cv2.dilate(hid,el(5))[::-1,::-1]; k=cv2.GaussianBlur(h2.astype(np.float32),(0,0),1.5)[...,None]
        P[c].append(np.clip(im*(1-k)+np.where(ok[...,None]>0,im[::-1,::-1],im)*k,0,255).astype(np.uint8))
RC={c:[x for x,y in REAL if y==c] for c in L}
prob=np.array([.25 if c[0]=='X' else 1. for c in L]); prob/=prob.sum(); BOX=(RW,RH)
import os
NEG=pickle.load(open('neg.pkl','rb')) if os.path.exists('neg.pkl') else []
def one(rng):
    u=rng.uniform; none=u()<.1; n=54
    if none:
        im=np.zeros((RH,RW,3),np.float32); q=np.float32([[RW/2+u(20,64)*np.cos(t)*1.0,RH/2+u(30,100)*np.sin(t)] for t in np.sort(rng.uniform(0,6.28,7))]).astype(np.int32)
        k=np.zeros((RH,RW),np.uint8); cv2.fillConvexPoly(k,cv2.convexHull(q),1); col=np.float32([u(140,210),u(140,210),u(150,230)]) 
        tex=cv2.resize(rng.normal(0,u(5,28),(int(u(4,12)),int(u(3,8)),1)).astype(np.float32),BOX,interpolation=cv2.INTER_CUBIC)[...,None]; im=(col+tex)*k[...,None]; keep=k.astype(np.float32)
        if NEG and u()<.65:
            src=NEG[rng.integers(len(NEG))]; src=src[:,::-1] if u()<.5 else src; src=src[::-1] if u()<.5 else src; M=cv2.getRotationMatrix2D((RW/2,RH/2),rng.normal(0,10),u(.8,1.6)); M[:,2]+=rng.normal(0,12,2)
            im=cv2.warpAffine(np.ascontiguousarray(src),M,BOX).astype(np.float32); keep=np.ones((RH,RW),np.float32)
    else:
        n=int(rng.choice(54,p=prob)); c=L[n]
        if RC[c] and u()<.3:
            src=RC[c][rng.integers(len(RC[c]))]; src=src[::-1,::-1] if u()<.5 else src; z=u(.92,1.04)
            M=cv2.getRotationMatrix2D((RW/2,RH/2),rng.normal(0,3),z); M[:,2]+=rng.normal(0,3,2); im=cv2.warpAffine(np.ascontiguousarray(src),M,BOX).astype(np.float32); keep=(cv2.dilate(im.max(2),el(3))>3).astype(np.float32)
        else:
            src=P[c][rng.integers(len(P[c]))]
            for _ in range(2):
                if u()<.45:
                    hi,hm=HANDS[rng.integers(len(HANDS))]; f1=(-1 if u()<.5 else 1); f2=(-1 if u()<.5 else 1); T=np.float32([[1,0,u(-25,25)],[0,1,u(-70,70)]])
                    hi=cv2.warpAffine(np.ascontiguousarray(hi[::f1,::f2]),T,(w,h)); hm=cv2.warpAffine(np.ascontiguousarray(hm[::f1,::f2]),T,(w,h))[...,None]; src=(src*(1-hm)+hi*hm).astype(np.uint8)
            A=np.deg2rad(rng.normal(0,5)+(180 if u()<.5 else 0)); q=np.float32([[-w/2,-h/2],[w/2,-h/2],[w/2,h/2],[-w/2,h/2]]); co,si=np.cos(A),np.sin(A); q=q@np.float32([[co,si],[-si,co]])
            z=.70*u(.93,1.04); cut=u()<.3; z*=u(1.0,1.4) if cut else 1; q=q*z*(1+rng.normal(0,.03,(4,2)))
            room=np.maximum(0,(np.ptp(q,0)-BOX)/2)*(1 if cut else .3)+3; q=q+np.float32([RW/2+u(-room[0],room[0]),RH/2+u(-room[1],room[1])])
            M=cv2.getPerspectiveTransform(np.float32([[0,0],[w,0],[w,h],[0,h]]),q.astype(np.float32))
            s=cv2.GaussianBlur(src,(0,0),.55); im=cv2.warpPerspective(s,M,BOX).astype(np.float32); keep=(cv2.dilate(cv2.warpPerspective(al,M,BOX),el(int(rng.integers(1,6))))>100).astype(np.float32)
            if u()<.4:
                t=u(0,6.28); yy,xx=np.mgrid[:RH,:RW]; ex=abs(np.cos(t))*64+abs(np.sin(t))*100; keep*=((xx-64)*np.cos(t)+(yy-100)*np.sin(t))<ex*u(.55,.95)
    g=np.linspace(1-u(0,.3),1+u(0,.15),RH if u()<.7 else RW,dtype=np.float32); g=g[::-1] if u()<.5 else g; g=g[:,None,None] if len(g)==RH else g[None,:,None]
    im=im*g*(np.float32([u(.85,1.15),u(.9,1.1),u(.85,1.15)])*u(.85,1.12)); mm=im.mean(2,keepdims=True); im=mm+(im-mm)*u(.7,1.25); bl=np.float32([u(-12,30),u(-12,30),u(-12,30)]); im=bl+im*(200-bl)/200; im=200*np.power(np.clip(im,0,400)/200,u(.8,1.25))
    r=u()
    if r<.3: im=cv2.GaussianBlur(im,(0,0),u(.4,1.7))
    elif r<.55:
        l=int(rng.integers(3,12)); K=np.zeros((l,l),np.float32); cv2.line(K,(0,int(rng.integers(l))),(l-1,int(rng.integers(l))),1.); K=K.T if u()<.5 else K; im=cv2.filter2D(im,-1,K/K.sum())
    im=im+rng.normal(0,u(1,7),im.shape).astype(np.float32); return np.clip(im*keep[...,None],0,255).astype(np.uint8),n
if __name__=='__main__':
    print({c:len(v) for c,v in P.items() if len(v)<6},len(HANDS)); r=np.random.default_rng(3); t=[cv2.putText(cv2.resize(P[c][0],BOX),c,(45,20),0,.7,(0,150,0),2) for c in L]+[one(r)[0] for _ in range(30)]
    cv2.imwrite('/tmp/s2.jpg',np.vstack([np.hstack(t[i:i+14]) for i in range(0,84,14)]))
