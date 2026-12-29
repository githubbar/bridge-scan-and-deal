from dev import *; from labels4 import *; import pickle,os,time
GATE=.045   # frames this close to the empty view are ignored
def predict(VV,tag,stop=10**9):
    from neg import last,lg,changed
    b=last(VV); net=load(); cap=cv2.VideoCapture(VV); X=[];I=[];PP=[];i=0
    while i<stop:
        ok,f=cap.read()
        if not ok:break
        if changed(b,lg(f))>=GATE:
            r=seg(f); c=rectcrop(f,r) if r else None
            if c: X.append(c[0]); I.append(i)
        i+=1
        if len(X)>=128: PP.append(probs(net,X)); X=[]
    if X: PP.append(probs(net,X))
    out=(i,I,np.concatenate(PP)); pickle.dump(out,open(f'pred_{tag}.pkl','wb')); return out
def decode(n,I,P,window=12):
    """Log a card once enough frames within `window` agree: 3 confident ones (>.85), or 4 with total confidence 2.6.
    Each card can be dealt only once. Three weaker agreeing frames are reported as unsure instead."""
    N=L+['none']; hist={}; dealt=[]; seen=set(); unsure={}
    for i,p in zip(I,P):
        k=int(p.argmax()); c=N[k]; q=float(p[k])
        if c=='none' or c in seen or q<.5: continue
        h=[x for x in hist.get(c,[]) if i-x[0]<=window]+[(i,q)]; hist[c]=h
        if sum(x[1]>.85 for x in h)>=3 or (len(h)>=4 and sum(x[1] for x in h)>=2.6): dealt.append((c,i)); seen.add(c); unsure.pop(c,None)
        elif len(h)>=3: unsure[c]=(i,round(sum(x[1] for x in h),2))
    return dealt,unsure
def score(name,truth,d,weak):
    from difflib import SequenceMatcher
    a=[c for c,_ in d]; t=[c for c in truth]
    print(f'{name}: logged {len(a)}, truth {len(t)}, wrong cards {[x for x in d if x[0] not in t]}, missed {[c for c in t if c not in a]}, same order {a==t}'); 
    if a!=t: print('  differences',[(o,t[i1:i2],a[j1:j2]) for o,i1,i2,j1,j2 in SequenceMatcher(None,t,a).get_opcodes() if o!='equal'])
    print('  flagged unsure',weak)
if __name__=='__main__':
    for tag,VV,t,stop in dict(train=[('first',V,L,10**9),('slow',VA,[c for c,x in A if x<1900],1905)],exam=[('exam',VB,[c for c,_ in B],10**9)])[sys.argv[1]]:
        n,I,PP=predict(VV,tag,stop); score(tag,t,*decode(n,I,PP))
