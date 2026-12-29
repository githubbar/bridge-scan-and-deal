from rect import *; from labels4 import *; import pickle
# high-resolution flattened cards (8 px/mm) from the slow deck, for building simulated fans
W8,H8=456,712; own={i:c for c,x in B for i in range(x-14,x+15)}; best={}
cap=cv2.VideoCapture(VB);i=0
while True:
    ok=cap.grab()
    if not ok:break
    if i in own:
        _,f=cap.retrieve(); r=seg(f)
        if r:
            fill,c=r; mo=cv2.morphologyEx(fill,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(11,11)))
            if mo.any(): c=max(cv2.findContours(mo,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE)[0],key=cv2.contourArea)
            x,y,w,h=cv2.boundingRect(c)
            if x>1 and y>1 and x+w<fill.shape[1]-1 and y+h<fill.shape[0]-1:
                q=order(quad2(c)); e=np.linalg.norm(q-np.roll(q,1,0),axis=1); asp=(e[0]+e[2])/(e[1]+e[3])
                if 1.45<asp<1.68:
                    im=cv2.warpPerspective(f,cv2.getPerspectiveTransform(q*4+1.5,np.float32([[0,0],[W8,0],[W8,H8],[0,H8]])),(W8,H8),flags=cv2.INTER_CUBIC)
                    s=cv2.Laplacian(cv2.cvtColor(im[20:300,15:130],cv2.COLOR_BGR2GRAY),cv2.CV_32F).std()+cv2.contourArea(c)/5000
                    if own[i] not in best or s>best[own[i]][0]: best[own[i]]=(s,im)
    i+=1
print(len(best)); pickle.dump({k:v[1] for k,v in best.items()},open('hiresB.pkl','wb'))
t=[cv2.putText(cv2.resize(best[c][1],(150,234),interpolation=cv2.INTER_AREA),c,(60,30),0,.8,(0,160,0),2) if c in best else np.zeros((234,150,3),np.uint8) for c,_ in B]
cv2.imwrite('/tmp/hiB.jpg',np.vstack([np.hstack(t[k:k+13]) for k in range(0,52,13)]))
