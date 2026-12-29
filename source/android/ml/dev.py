# development check: tonight's EARLIER videos (already used to diagnose problems, so not a fair exam)
from rect import *; from synth2 import *; from net import *; import torch,sys
from train3 import prep
def load(p='net4.pt'):
    n=Net(); n.load_state_dict(torch.load(p)); n.eval(); return n
def probs(net,X):
    with torch.no_grad(): return torch.cat([net(prep(torch.from_numpy(np.stack(X[i:i+64])))).softmax(1) for i in range(0,len(X),64)]).numpy()
if __name__=='__main__':
    net=load(); g={}
    for tag,runs,tr in [('171640',[(7,50),(81,108),(132,168),(191,224),(245,275),(296,327),(353,384),(405,434),(456,483),(508,530),(551,573)],"4D KC JD JC TH 3C 2S 2H KD JH TD".split()),('171254',[(0,21),(107,257),(289,405),(464,523)],"AS TS KS 2C".split())]:
        cap=cv2.VideoCapture(DATA+f'/exp2/20261225-{tag}-deal-N/deal.mp4');i=0; w={j:n for n,(a,b) in enumerate(runs) for j in range(a,b+1,2)}
        while True:
            ok=cap.grab()
            if not ok:break
            if i in w:
                _,f=cap.retrieve(); r=seg(f); c=rectcrop(f,r) if r else None
                if c: g.setdefault(tag+' '+tr[w[i]],[]).append(c[0])
            i+=1
    N=L+['none']; tot=ok=cf=cr=k1=0
    for k,X in g.items():
        t=N.index(k.split()[1]); p=probs(net,X); a=p.argmax(1); q=p.max(1); s=(p[:,:54]**2).sum(0); k1+=s.argmax()==t; tot+=len(a); ok+=(a==t).sum(); c=(q>.85)&(a<54); cf+=c.sum(); cr+=(a[c]==t).sum()
        print(k,'->',N[s.argmax()],f'{(a==t).sum()}/{len(a)}',f'conf {c.sum()} right {(a[c]==t).sum()}')
    print('cards',k1,'/',len(g),'frames',ok/tot,'confident',cf,'right',cr)
