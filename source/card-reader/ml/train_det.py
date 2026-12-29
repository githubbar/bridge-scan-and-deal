import torch,numpy as np,glob,time,math,sys
from nets import *
torch.manual_seed(0); torch.set_num_threads(2)
Xs=[np.load(f,mmap_mode='r') for f in sorted(glob.glob('data/det*_x?.npy'))]; Ys=[np.load(f) for f in sorted(glob.glob('data/det*_y?.npy'))]; idx=[(a,b) for a in range(len(Xs)) for b in range(len(Xs[a]))]; print(len(idx))
GX,GY=np.meshgrid(np.arange(96)+.5,np.arange(72)+.5)
def target(y):
    h=np.zeros((72,96),np.float32); w=np.ones((72,96),np.float32); g=np.zeros((5,72,96),np.float32); mk=np.zeros((72,96),np.float32); cnt=0
    for cx,cy,ux,uy,hh,v,u in y:
        if not u: continue
        X,Y=cx/4,cy/4; d2=(GX-X)**2+(GY-Y)**2; s=max(.9,hh/4*.13)
        if v>.93 and hh>5.5:
            G=np.exp(-d2/(2*s*s)); h=np.maximum(h,G); cnt+=1; near=d2<=max(1.5**2,(s*1.3)**2); mk[near]=1
            for k,t in enumerate((X-GX,Y-GY,np.full_like(GX,math.log(hh/16)),np.full_like(GX,ux),np.full_like(GX,uy))): g[k][near]=t[near]
        elif v>.45 or (v>.93 and hh<=5.5): w[d2<max(2,hh/4*.45)**2]=0
    return h.astype(np.float32),w,g,mk,np.float32(cnt)
def batch(ii,aug=True):
    x=[];t=[]
    for a,b in ii:
        im=np.asarray(Xs[a][b]); y=Ys[a][b].copy()
        if aug and np.random.rand()<.5: im=im[::-1,::-1]; y[:,0]=384-y[:,0]; y[:,1]=288-y[:,1]; y[:,2:4]*=-1
        x.append(im); t.append(target(y))
    x=torch.from_numpy(np.ascontiguousarray(np.stack(x))).permute(0,3,1,2).float()
    if aug: B=len(ii); x=((x-128)*(1+torch.randn(B,1,1,1)*.15)+128+torch.randn(B,3,1,1)*8).clamp(0,255)
    return (x,)+tuple(torch.from_numpy(np.stack(q)) for q in zip(*t))
m=Detector().to(memory_format=torch.channels_last); print('params',sum(p.numel() for p in m.parameters()))
E,B=float(sys.argv[1]),16; T=int(E*len(idx)/B); opt=torch.optim.AdamW(m.parameters(),3e-3,weight_decay=.01); sch=torch.optim.lr_scheduler.OneCycleLR(opt,3e-3,total_steps=T,pct_start=.1); t0=time.time(); L=np.zeros(4); perm=[]
for it in range(T):
    if len(perm)<B: perm=list(np.random.permutation(len(idx)))
    x,h,w,g,mk,cn=batch([idx[perm.pop()] for _ in range(B)]); o=m(x.contiguous(memory_format=torch.channels_last)); p=o[:,0]; ps=torch.sigmoid(p); n=max(1.,float(cn.sum())); ce=F.binary_cross_entropy_with_logits(p,h,reduction='none')
    lh=((h-ps).abs()**2*ce*w).sum()/n*1.; nm=max(1.,float(mk.sum())); a=(o[:,1:]-g).abs()*mk[:,None]; lo=a[:,:2].sum()/nm; ls=a[:,2].sum()/nm; ld=a[:,3:].sum()/nm
    l=lh+.5*lo+1.*ls+1.5*ld; opt.zero_grad(); l.backward(); torch.nn.utils.clip_grad_norm_(m.parameters(),10.); opt.step(); sch.step(); L+=[lh.item(),lo.item(),ls.item(),ld.item()]
    if it%100==99: print(it+1,T,(L/100).round(3),f'{time.time()-t0:.0f}s',flush=True); L[:]=0; torch.save(m.state_dict(),'det.pt')
print('DONE')
