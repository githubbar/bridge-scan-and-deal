import os
# Folder holding the user's unpacked recordings; see HANDOFF.md, 'Recordings'.
DATA=os.environ.get('CARDSCAN_DATA',os.path.join(os.path.dirname(os.path.abspath(__file__)),'recordings'))
import cv2,numpy as np,json
V=DATA+'/exp3/20261225-172720-deal-N/deal.mp4'
L="QD 8H KS 7S 6H 6D 6C TD JH KD 2H 3C 2S TH JC KC JD 4D 2D 4H 5S 4S 9S TC AS 9C 8S AC KH AD AH X1 2C QS 3D 5C 5D JS 5H 9H 6S 7C QC 8C 8D X2 3H 3S 4C TS 7D 7H 9D QH".split()
assert len(set(L))==54
RUNS=json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'data','runs_172720.json')))
W,H=320,500
def seg(f):
    """card mask at quarter scale: brighter and much cooler (screen-lit) than the warm room"""
    s=cv2.resize(f,None,fx=.25,fy=.25,interpolation=cv2.INTER_AREA).astype(np.float32)+4
    r=s[:,:,0]/s[:,:,2]; gr=s[:,:,1]/s[:,:,2]; lum=s.max(2)
    lit=lum>40  # threshold halfway (log) between room and screen-lit card, so color-balance drift cancels
    a,b=np.percentile(r[lit],[12,97]); ga,gb=np.percentile(gr[lit],[12,97])
    m=((r>max(np.sqrt(a*b),a*1.35))&(gr>max(ga**.6*gb**.4,ga*1.06))&(lum>max(34,.22*np.percentile(lum,97)))).astype(np.uint8)
    m=cv2.morphologyEx(m,cv2.MORPH_OPEN,np.ones((3,3),np.uint8))
    n,l,st,_=cv2.connectedComponentsWithStats(m,connectivity=4)
    if n<2:return None
    k=1+int(np.argmax(st[1:,4])); 
    if st[k,4]<1200:return None
    c,_=cv2.findContours((l==k).astype(np.uint8),cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE)
    c=max(c,key=cv2.contourArea); fill=np.zeros_like(m); cv2.drawContours(fill,[c],-1,1,-1)
    return fill,c
def quad(c):
    h=cv2.convexHull(c)[:,0,:].astype(np.float32); rect=cv2.minAreaRect(h); (w0,h0)=rect[1]
    box=cv2.boxPoints(rect); asp=max(w0,h0)/max(1,min(w0,h0)); area=cv2.contourArea(c)/max(1,w0*h0)
    # snap to real corners: hull point farthest toward each box corner
    ctr=box.mean(0); q=np.array([h[np.argmax((h-ctr)@((b-ctr)/np.linalg.norm(b-ctr)))] for b in box])
    s=q.sum(1); d=q[:,0]-q[:,1]
    return q,asp,area
def order(q):
    q=q[np.argsort(q[:,1])]; t=q[:2][np.argsort(q[:2,0])]; b=q[2:][np.argsort(q[2:,0])]
    return np.array([t[0],t[1],b[1],b[0]],np.float32)
