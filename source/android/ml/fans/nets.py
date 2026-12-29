import torch,torch.nn as nn,torch.nn.functional as F
def cbr(i,o,k=3,s=1,g=1): return nn.Sequential(nn.Conv2d(i,o,k,s,k//2,groups=g,bias=False),nn.BatchNorm2d(o),nn.ReLU(True))
class Detector(nn.Module):
    """RGB 288x384 (0..255) -> 6x72x96: heat, dx, dy, log(h/16), up_x, up_y"""
    def __init__(s,c=(16,24,48,64,96)):
        super().__init__(); C=cbr
        s.s=C(3,c[0],5,2); s.a=nn.Sequential(C(c[0],c[1],3,2),C(c[1],c[1])); s.b=nn.Sequential(C(c[1],c[2],3,2),C(c[2],c[2]),C(c[2],c[2])); s.c=nn.Sequential(C(c[2],c[3],3,2),C(c[3],c[3]),C(c[3],c[3])); s.d=nn.Sequential(C(c[3],c[4],3,2),C(c[4],c[4]))
        s.l3=nn.Conv2d(c[4],c[3],1); s.l2=nn.Conv2d(c[3],c[2],1); s.l1=nn.Conv2d(c[2],32,1); s.l0=nn.Conv2d(c[1],32,1); s.m3=C(c[3],c[3]); s.m2=C(c[2],c[2]); s.o=nn.Sequential(C(32,40),nn.Conv2d(40,6,1)); s.o[1].bias.data[0]=-4
    def forward(s,x):
        x=s.s((x-128.)/64.); a=s.a(x); b=s.b(a); c=s.c(b); d=s.d(c); up=lambda t:F.interpolate(t,scale_factor=2.,mode='nearest')
        c=s.m3(c+up(s.l3(d))); b=s.m2(b+up(s.l2(c))); return s.o(s.l0(a)+up(s.l1(b)))
class Classifier(nn.Module):
    """RGB 64x48 crops (0..255) -> 14 rank logits (13 = not an index) + 4 suit logits. Self-normalising for exposure."""
    def __init__(s):
        super().__init__(); s.f=nn.Sequential(cbr(3,16),cbr(16,32,3,2),cbr(32,32),cbr(32,56,3,2),cbr(56,56),cbr(56,96,3,2),cbr(96,96),cbr(96,64,1)); s.h=nn.Sequential(nn.Flatten(),nn.Dropout(.2),nn.Linear(64*8*6,96),nn.ReLU(True),nn.Dropout(.2),nn.Linear(96,18))
    def forward(s,x):
        m=x.mean((1,2,3),keepdim=True); d=x-m; sd=torch.sqrt((d*d).mean((1,2,3),keepdim=True)+25.); return s.h(s.f(d/sd))
