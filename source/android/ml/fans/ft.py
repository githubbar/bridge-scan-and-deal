import torch,numpy as np,glob,time,math,sys
from nets import *
torch.manual_seed(0); torch.set_num_threads(2); Z=[np.load(f) for f in ('d101.npz','d102.npz')]
Xs=[np.load(f'x{s}.npy',mmap_mode='r') for s in (101,102)]
class XX:
    def __len__(s): return sum(len(a) for a in Xs)
    def __getitem__(s,i): return np.asarray(Xs[0][i]) if i<len(Xs[0]) else np.asarray(Xs[1][i-len(Xs[0])])
X=XX()
Y=np.concatenate([z['Y'] for z in Z]);CX=np.concatenate([z['CX'] for z in Z]);CY=np.concatenate([z['CY'] for z in Z]); print(len(X),CX.shape,(CY[:,0]==13).mean(),flush=True)
GX,GY=np.meshgrid(np.arange(96)+.5,np.arange(72)+.5)
def target(y):
    h=np.zeros((72,96),np.float32); w=np.ones((72,96),np.float32); g=np.zeros((5,72,96),np.float32); mk=np.zeros((72,96),np.float32); cnt=0
    for cx,cy,ux,uy,hh,v,u in y:
        if not u: continue
        A,B=cx/4,cy/4; d2=(GX-A)**2+(GY-B)**2; s=max(.9,hh/4*.13)
        if v>.70 and hh>9:
            h=np.maximum(h,np.exp(-d2/(2*s*s))); cnt+=1; near=(d2<=max(1.5**2,(s*1.3)**2)); mk[near]=1
            for k,t in enumerate((A-GX,B-GY,np.full_like(GX,math.log(hh/16)),np.full_like(GX,ux),np.full_like(GX,uy))): g[k][near]=t[near]
        elif v>.42 or (v>.70 and hh<=9): w[d2<max(1.5,hh/4*.3)**2]=0
    w[h>.01]=1; return h.astype(np.float32),w,g,mk,np.float32(cnt)
def batch(ii):
    x=[];t=[]
    for b in ii:
        im=X[b]; y=Y[b].copy()
        if np.random.rand()<.5: im=im[::-1,::-1]; y[:,0]=384-y[:,0]; y[:,1]=288-y[:,1]; y[:,2:4]*=-1
        x.append(im); t.append(target(y))
    x=torch.from_numpy(np.ascontiguousarray(np.stack(x))).permute(0,3,1,2).float(); B=len(ii); x=((x-128)*(1+torch.randn(B,1,1,1)*.12)+128+torch.randn(B,3,1,1)*7).clamp(0,255); return (x,)+tuple(torch.from_numpy(np.stack(q)) for q in zip(*t))
if 'det' in sys.argv:
    m=Detector(); m.load_state_dict(torch.load('det.pt')); m=m.to(memory_format=torch.channels_last); B=16; T=int(4*len(X)/B); opt=torch.optim.AdamW(m.parameters(),1.5e-3,weight_decay=.01); sch=torch.optim.lr_scheduler.OneCycleLR(opt,1.5e-3,total_steps=T,pct_start=.1); t0=time.time(); L=np.zeros(4); perm=[]
    for it in range(T):
        if len(perm)<B: perm=list(np.random.permutation(len(X)))
        x,h,w,g,mk,cn=batch([perm.pop() for _ in range(B)]); o=m(x.contiguous(memory_format=torch.channels_last)); p=o[:,0]; ps=torch.sigmoid(p); n=max(1.,float(cn.sum())); ce=F.binary_cross_entropy_with_logits(p,h,reduction='none')
        lh=((h-ps).abs()**2*ce*w).sum()/n; nm=max(1.,float(mk.sum())); a=(o[:,1:]-g).abs()*mk[:,None]; lo=a[:,:2].sum()/nm; ls=a[:,2].sum()/nm; ld=a[:,3:].sum()/nm
        l=lh+.5*lo+ls+1.5*ld; opt.zero_grad(); l.backward(); torch.nn.utils.clip_grad_norm_(m.parameters(),10.); opt.step(); sch.step(); L+=[lh.item(),lo.item(),ls.item(),ld.item()]
        if it%200==199: print(it+1,T,(L/200).round(3),f'{time.time()-t0:.0f}s',flush=True); L[:]=0; torch.save(m.state_dict(),'det_fan.pt')
    torch.save(m.state_dict(),'det_fan.pt'); print('DET DONE',flush=True)
if 'cls' in sys.argv:
    m=Classifier(); m.load_state_dict(torch.load('cls.pt')); m=m.to(memory_format=torch.channels_last); E,B=5,128; N=len(CX)//B; opt=torch.optim.AdamW(m.parameters(),1.2e-3,weight_decay=.02); sch=torch.optim.lr_scheduler.OneCycleLR(opt,1.2e-3,total_steps=E*N,pct_start=.1); t0=time.time()
    for e in range(E):
        p=np.random.permutation(len(CX)); Ls=0; ac=0;na=0
        for i in range(N):
            j=np.sort(p[i*B:i*B+B]); x=torch.from_numpy(CX[j]).permute(0,3,1,2).float(); y=torch.from_numpy(CY[j]).long()
            a=torch.randn(B)*.1; k=torch.exp(torch.randn(B)*.06); ca,sa=torch.cos(a)*k,torch.sin(a)*k; tx,ty=torch.randn(2,B)*.05; th=torch.stack([torch.stack([ca,-sa*64/48,tx],1),torch.stack([sa*48/64,ca,ty],1)],1); x=F.grid_sample(x,F.affine_grid(th,x.shape,align_corners=False),padding_mode='border',align_corners=False)
            x=(x*(1+torch.randn(B,3,1,1)*.06)+torch.randn(B,1,1,1)*10).clamp(0,255).contiguous(memory_format=torch.channels_last); o=m(x); l=F.cross_entropy(o[:,:14],y[:,0],label_smoothing=.03)+F.cross_entropy(o[:,14:],y[:,1],ignore_index=-1,label_smoothing=.03); opt.zero_grad(); l.backward(); opt.step(); sch.step(); Ls+=l.item(); ac+=(o[:,:14].argmax(1)==y[:,0]).float().sum().item(); na+=B
        print(e,round(Ls/N,3),round(ac/na,4),f'{time.time()-t0:.0f}s',flush=True); torch.save(m.state_dict(),'cls_fan.pt')
    print('CLS DONE',flush=True)
