from rect import *; from labels4 import *; import pickle
def lg(f): return cv2.resize(cv2.cvtColor(f,cv2.COLOR_BGR2GRAY),(36,48),interpolation=cv2.INTER_AREA).astype(np.float32)
def changed(b,x):
    r=(x+8)/(b+8); r=r/np.median(r); return float((np.abs(np.log(r))>.35).mean())
def last(VV):
    c=cv2.VideoCapture(VV); n=int(c.get(7)); c.set(1,n-4); ok,f=c.read(); return lg(f)
if __name__=='__main__':
    out=[]; st=[]
    for VV,lab in ((V,None),(VA,None),(DATA+'/exp2/20261225-171640-deal-N/deal.mp4',None),(DATA+'/exp2/20261225-171254-deal-N/deal.mp4',None)):
        b=last(VV); cap=cv2.VideoCapture(VV); i=0;k=0
        while True:
            ok=cap.grab()
            if not ok:break
            if i%4==0:
                _,f=cap.retrieve(); ch=changed(b,lg(f)); st.append(ch)
                if ch<.03:
                    r=seg(f); c=rectcrop(f,r) if r else None
                    if c: out.append(c[0]);k+=1
            i+=1
        print(VV[-30:],k,flush=True)
    pickle.dump(out,open('neg.pkl','wb')); print(len(out),np.histogram(st,[0,.01,.02,.03,.045,.06,.1,.2,1]))
