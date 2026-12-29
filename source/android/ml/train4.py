import torch,numpy as np,time,pickle,sys
from torch.utils.data import IterableDataset,DataLoader
from synth2 import *; from net import *
torch.manual_seed(1)
class D(IterableDataset):
    def __iter__(s):
        w=torch.utils.data.get_worker_info(); r=np.random.default_rng(5000+w.id if w else 1)
        while True:
            z=[one(r) for _ in range(64)]; yield torch.from_numpy(np.stack([a for a,_ in z])),torch.tensor([b for _,b in z])
def prep(x): return x.permute(0,3,1,2).float().div(100).sub(1.2)
if __name__=='__main__':
    # validation is also simulated: the real unseen recordings are scored only once training has finished
    r=np.random.default_rng(7); v=[one(r) for _ in range(1024)]; VX=torch.from_numpy(np.stack([a for a,_ in v]));VY=torch.tensor([b for _,b in v])
    net=Net(); net.load_state_dict(torch.load('net3.pt')); T=int(sys.argv[1]); opt=torch.optim.AdamW(net.parameters(),2e-3,weight_decay=.02); sch=torch.optim.lr_scheduler.OneCycleLR(opt,1.2e-3,total_steps=T,pct_start=.15)
    t0=time.time()
    for i,(x,y) in enumerate(DataLoader(D(),batch_size=None,num_workers=1,prefetch_factor=4)):
        if i>=T:break
        net.train(); l=F.cross_entropy(net(prep(x)),y,label_smoothing=.05); opt.zero_grad(); l.backward(); opt.step(); sch.step()
        if i%200==199:
            net.eval()
            with torch.no_grad(): p=torch.cat([net(prep(VX[j:j+128])).argmax(1) for j in range(0,1024,128)])
            print(i+1,round(time.time()-t0),'s loss',round(l.item(),3),'sim val',round((p==VY).float().mean().item(),4),flush=True); torch.save(net.state_dict(),'net4.pt')
    print('DONE',flush=True)
