from common import *
RW,RH=128,200
def quad2(c):
    """four card corners from lines fitted along the four edges, so a finger over one corner does not matter"""
    P=c[:,0,:].astype(np.float32); hull=cv2.convexHull(c); rect=cv2.minAreaRect(hull); best=cv2.boxPoints(rect)
    for it in range(3):
        L_=[]
        for i in range(4):
            a,b=best[i],best[(i+1)%4]; d=b-a; n=np.linalg.norm(d)+1e-6; u=d/n; nv=np.array([-u[1],u[0]]); t=(P-a)@u/n; e=(P-a)@nv
            inw=np.sign((best.mean(0)-a)@nv); e=e*inw                       # positive = inside the card
            k=(t>.1)&(t<.9)&(np.abs(e)<(.14,.08,.05)[it]*n)
            if k.sum()<12: L_.append((a,u)); continue
            Q=P[k]; ek=e[k]; lo=np.percentile(ek,20); Q=Q[ek<lo+(.05,.03,.02)[it]*n] if it==0 else Q
            v=cv2.fitLine(Q,cv2.DIST_HUBER,0,.01,.01).ravel(); L_.append((v[2:],v[:2]))
        nb=[]
        for i in range(4):
            (p,u),(q,w)=L_[i-1],L_[i]; A=np.array([u,-w]).T
            if abs(np.linalg.det(A))<.3: nb.append(best[i]); continue
            nb.append(p+u*np.linalg.solve(A,q-p)[0])
        best=np.float32(nb)
    return best
def rectcrop(f,r,box=(RW,RH),pad=.03):
    """test-time view: turn the card upright, long side vertical, everything off the card blanked, white=200"""
    fill,c=r; mo=cv2.morphologyEx(fill,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(11,11)))
    if mo.any():
        cs=cv2.findContours(mo,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE)[0]; c=max(cs,key=cv2.contourArea)
    h=cv2.convexHull(c); (cx,cy),(w0,h0),a=cv2.minAreaRect(h)
    if w0>h0: w0,h0,a=h0,w0,a+90
    if a>90:a-=180
    if min(w0,h0)<12:return None
    W1,H1=box; k=min(W1/(w0*(1+2*pad)),H1/(h0*(1+2*pad)),); t=np.deg2rad(a); C,S_=np.cos(t)*k,np.sin(t)*k
    M=np.float32([[C,S_,W1/2-C*cx-S_*cy],[-S_,C,H1/2+S_*cx-C*cy]])      # quarter-scale coordinates
    M4=M.copy(); M4[:,:2]/=4; M4[:,2]-=M4[:,:2]@[1.5,1.5]
    g=f if k/4>.6 else cv2.GaussianBlur(f,(0,0),.35*4/k); im=cv2.warpAffine(g,M4,box,flags=cv2.INTER_LINEAR)
    hu=np.zeros(box[::-1],np.uint8); hq=(h[:,0,:].astype(np.float32)@M[:,:2].T+M[:,2]).round().astype(np.int32); cv2.fillConvexPoly(hu,hq,1); hu=cv2.dilate(hu,np.ones((5,5),np.uint8))
    m=cv2.warpAffine(fill,M,box)
    if (m>0).sum()<200:return None
    wh=np.percentile(im[m>0],85,axis=0)+1; return np.clip(im/wh*200,0,255).astype(np.uint8)*hu[...,None],h0/w0,min(w0,h0)
