"""Writes the trained networks as flat weight files for standalone/native/cardnet.c.  usage: export_native.py OUTDIR"""
import torch,numpy as np,sys,struct
from nets import *
def fuse(c,bn):
    w=c.weight; k=bn.weight/torch.sqrt(bn.running_var+bn.eps); return w*k[:,None,None,None],bn.bias-bn.running_mean*k
def entry(w,b,s,relu):
    w,b=w.detach().numpy(),b.detach().numpy(); co,ci,k,_=w.shape; c8=(co+7)//8*8; W=np.zeros((c8,ci,k,k),np.float32); W[:co]=w; B=np.zeros(c8,np.float32); B[:co]=b
    return struct.pack('<5i',ci,co,k,s,relu)+W.reshape(c8//8,8,ci,k,k).transpose(0,3,4,2,1).astype('<f4').tobytes()+B.astype('<f4').tobytes()
def layer(m):
    if isinstance(m,nn.Conv2d): return entry(m.weight,m.bias,m.stride[0],0)
    return entry(*fuse(m[0],m[1]),m[0].stride[0],1)
def save(f,L): open(f,'wb').write(struct.pack('<i',len(L))+b''.join(L)); print(f,len(L),'layers')
out=sys.argv[1]
d=Detector(); d.load_state_dict(torch.load('det.pt')); d.eval()
save(out+'/detector.bin',[layer(m) for m in (d.s,*d.a,*d.b,*d.c,*d.d,d.l3,d.m3,d.l2,d.m2,d.l1,d.l0,*d.o)])
c=Classifier(); c.load_state_dict(torch.load('cls.pt')); c.eval(); h=c.h; w=h[2].weight.reshape(96,64,8,6).permute(0,2,3,1).reshape(96,3072,1,1)   # flatten order CHW -> HWC
save(out+'/classifier.bin',[layer(m) for m in c.f]+[entry(w,h[2].bias,1,1),entry(h[5].weight[:,:,None,None],h[5].bias,1,0)])
