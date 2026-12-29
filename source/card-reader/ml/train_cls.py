import torch,numpy as np,glob,time,math,sys,os
from nets import *
LR=float(sys.argv[2]) if len(sys.argv)>2 else 3e-3; torch.manual_seed(0); torch.set_num_threads(2)
X=np.concatenate([np.load(f) for f in sorted(glob.glob('data/cls*_x?.npy'))]); Y=np.concatenate([np.load(f) for f in sorted(glob.glob('data/cls*_y?.npy'))])
print(X.shape,(Y[:,0]==13).mean())
def ev(m,n):
    m.eval(); x=np.concatenate([np.load(f'data/{n}_x{p}.npy') for p in '01']); y=np.concatenate([np.load(f'data/{n}_y{p}.npy') for p in '01'])
    with torch.no_grad(): o=torch.cat([m(torch.from_numpy(x[i:i+500]).permute(0,3,1,2).float()) for i in range(0,len(x),500)]).numpy()
    r,s=o[:,:14].argmax(1),o[:,14:].argmax(1); pos=y[:,0]<13; m.train(); return f"{n}: rank {100*(r==y[:,0])[pos].mean():.2f} suit {100*(s==y[:,1])[pos].mean():.2f} card {100*((r==y[:,0])&(s==y[:,1]))[pos].mean():.2f} reject {100*(r==13)[~pos].mean():.2f}"
m=Classifier()
if os.path.exists('cls_start.pt'): m.load_state_dict(torch.load('cls_start.pt'))   # fine-tune
m=m.to(memory_format=torch.channels_last); print('params',sum(p.numel() for p in m.parameters())); E=int(sys.argv[1]); B=128; N=len(X)//B; opt=torch.optim.AdamW(m.parameters(),LR,weight_decay=.02); sch=torch.optim.lr_scheduler.OneCycleLR(opt,LR,total_steps=E*N,pct_start=.1); t=time.time()
for e in range(E):
    p=np.random.permutation(len(X)); L=0
    for i in range(N):
        j=np.sort(p[i*B:i*B+B]); x=torch.from_numpy(X[j]).permute(0,3,1,2).float().contiguous(memory_format=torch.channels_last); y=torch.from_numpy(Y[j])
        a=torch.randn(B)*.15*(torch.rand(B)<.7); k=torch.exp(torch.randn(B)*.08); ca,sa=torch.cos(a)*k,torch.sin(a)*k; tx,ty=torch.randn(2,B)*.07
        th=torch.stack([torch.stack([ca,-sa*64/48,tx],1),torch.stack([sa*48/64,ca,ty],1)],1); x=F.grid_sample(x,F.affine_grid(th,x.shape,align_corners=False),padding_mode='border',align_corners=False).contiguous(memory_format=torch.channels_last)
        x=x*(1+torch.randn(B,3,1,1)*.06)+torch.randn(B,1,1,1)*10; x=(x+torch.randn_like(x)*torch.rand(B,1,1,1)*4).clamp(0,255)
        o=m(x); l=F.cross_entropy(o[:,:14],y[:,0],label_smoothing=.03)+F.cross_entropy(o[:,14:],y[:,1],ignore_index=-1,label_smoothing=.03); opt.zero_grad(); l.backward(); opt.step(); sch.step(); L+=l.item()
    print(e,f'{L/N:.3f} {time.time()-t:.0f}s',ev(m,'clv'),'|',ev(m,'clh'),flush=True); torch.save(m.state_dict(),'cls.pt')
