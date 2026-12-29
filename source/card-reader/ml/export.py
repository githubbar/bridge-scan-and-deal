import torch,torch.nn as nn,numpy as np,onnxruntime as ort,sys,os
from nets import *
out=sys.argv[1]; os.makedirs(out,exist_ok=True)
class D(nn.Module):
    def __init__(s,m): super().__init__(); s.m=m
    def forward(s,rgb): return s.m(rgb.permute(0,3,1,2).float())
class C(D):
    def forward(s,rgb): o=s.m(rgb.permute(0,3,1,2).float()); return torch.cat([o[:,:14].softmax(1),o[:,14:].softmax(1)],1)
for n,N,W,p,sh in (('detector',Detector,D,'det.pt',(1,288,384,3)),('classifier',Classifier,C,'cls.pt',(2,64,48,3))):
    m=N(); m.load_state_dict(torch.load(p)); w=W(m).eval(); x=torch.randint(0,255,sh,dtype=torch.uint8); f=f'{out}/corner_{n}.onnx'
    torch.onnx.export(w,(x,),f,input_names=['rgb'],output_names=['out'],opset_version=17,dynamic_axes={'rgb':{0:'n'},'out':{0:'n'}} if n=='classifier' else None,dynamo=False)
    s=ort.InferenceSession(f); y=s.run(None,{'rgb':x.numpy()})[0]; print(n,y.shape,'max diff',np.abs(y-w(x).detach().numpy()).max(),os.path.getsize(f)//1024,'KB')
