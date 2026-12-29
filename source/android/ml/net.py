import torch,torch.nn as nn,torch.nn.functional as F
SZ=144
class Res(nn.Module):
    def __init__(s,a,b,st):
        super().__init__(); s.c1=nn.Conv2d(a,b,3,st,1,bias=False);s.b1=nn.BatchNorm2d(b);s.c2=nn.Conv2d(b,b,3,1,1,bias=False);s.b2=nn.BatchNorm2d(b)
        s.sk=nn.Sequential(nn.Conv2d(a,b,1,st,bias=False),nn.BatchNorm2d(b)) if st>1 or a!=b else nn.Identity()
    def forward(s,x): return F.relu(s.b2(s.c2(F.relu(s.b1(s.c1(x)))))+s.sk(x))
class Net(nn.Module):
    def __init__(s,n=55):
        super().__init__(); s.stem=nn.Sequential(nn.Conv2d(3,20,5,2,2,bias=False),nn.BatchNorm2d(20),nn.ReLU())
        s.b=nn.Sequential(Res(20,32,2),Res(32,64,2),Res(64,96,2),Res(96,128,2)); s.d=nn.Dropout(.2)
        s.f=nn.Linear(128*2,n)
    def forward(s,x):
        x=s.b(s.stem(x)); return s.f(s.d(torch.cat([x.mean((2,3)),x.amax((2,3))],1)))
