from rect import *; from labels4 import *; import pickle
CW,CH,MG=176,275,12; SZ2=(CW+2*MG,CH+2*MG); dst=np.float32([[MG,MG],[MG+CW,MG],[MG+CW,MG+CH],[MG,MG+CH]])
SRC={c:[] for c in L}; REAL=[]; NONE=[]
def feed(V,own,free):
    cap=cv2.VideoCapture(V);i=0
    while True:
        ok=cap.grab()
        if not ok:break
        if i in own or (i in free):
            _,f=cap.retrieve(); r=seg(f)
            if r:
                fill,c=r; rc=rectcrop(f,r); mo=cv2.morphologyEx(fill,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(11,11)))
                if mo.any(): c=max(cv2.findContours(mo,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE)[0],key=cv2.contourArea); fill=np.zeros_like(mo); cv2.drawContours(fill,[c],-1,1,-1)
                if i in free:
                    if rc: NONE.append(rc[0])
                else:
                    x,y,w,h=cv2.boundingRect(c); inside=x>1 and y>1 and x+w<fill.shape[1]-1 and y+h<fill.shape[0]-1
                    if inside:
                        q=order(quad2(c)); e=np.linalg.norm(q-np.roll(q,1,0),axis=1); asp=(e[0]+e[2])/(e[1]+e[3])
                        if 1.4<asp<1.7:
                            im=cv2.warpPerspective(f,cv2.getPerspectiveTransform(q*4+1.5,dst),SZ2,flags=cv2.INTER_AREA); m=cv2.warpPerspective(fill*255,cv2.getPerspectiveTransform(q,dst),SZ2)
                            core=m[MG+6:MG+CH-6,MG+6:MG+CW-6]; SRC[own[i]].append(((core>127).mean()-abs(asp-1.555)*.5,im,m,cv2.Laplacian(cv2.cvtColor(im,cv2.COLOR_BGR2GRAY),cv2.CV_32F)[MG+9:-MG-9,MG+9:-MG-9].std()))
                            if rc: REAL.append((rc[0],own[i]))
        i+=1
feed(VA,{i:c for c,x in A for i in range(x-22,x+23,3)},set())
first=len(REAL)
feed(V,{i:L[n] for n,(a,b) in enumerate(RUNS) for i in range(int(a+.3*(b-a)),int(a+.8*(b-a)),2)},set())
print('real crops',first,len(REAL)-first)
for c in SRC: SRC[c]=sorted(SRC[c],key=lambda z:-z[0]-.004*z[3])[:10]
print({c:len(v) for c,v in SRC.items()}); pickle.dump((SRC,REAL),open('src2.pkl','wb'))
t=[cv2.putText(cv2.resize(SRC[c][0][1],(120,180)),c,(45,20),0,.7,(0,200,0),2) for c in L]; t+=[np.zeros_like(t[0])]*2
t2=[x[0] for x in REAL[::len(REAL)//17][:17]]
a=np.vstack([np.hstack(t[i:i+14]) for i in range(0,56,14)]); b=np.hstack([cv2.resize(z,(98,153)) for z in t2])[:, :a.shape[1]]; b=np.hstack([b,np.zeros((153,a.shape[1]-b.shape[1],3),np.uint8)])
cv2.imwrite('/tmp/s2.jpg',np.vstack([a,b]))
