"""det_fan.pt, cls_fan.pt -> fan_detector.onnx, fan_classifier.onnx, used by FanReader.kt. python3 export_fan.py <output folder>"""
import sys,os,torch,torch.nn as nn,numpy as np,onnxruntime as ort
from nets import *
out=sys.argv[1]; os.makedirs(out,exist_ok=True)
class D(nn.Module):
    def __init__(s,m): super().__init__(); s.m=m
    def forward(s,rgb): return s.m(rgb.permute(0,3,1,2).float())
class C(D):
    def forward(s,rgb): o=s.m(rgb.permute(0,3,1,2).float()); return torch.cat([o[:,:14].softmax(1),o[:,14:].softmax(1)],1)
for n,N,Wr,p,sh in (('detector',Detector,D,'det_fan.pt',(1,288,384,3)),('classifier',Classifier,C,'cls_fan.pt',(2,64,48,3))):
    m=N(); m.load_state_dict(torch.load(p)); w=Wr(m).eval(); x=torch.randint(0,255,sh,dtype=torch.uint8); f=f'{out}/fan_{n}.onnx'
    torch.onnx.export(w,(x,),f,input_names=['rgb'],output_names=['out'],opset_version=17,dynamic_axes={'rgb':{0:'n'},'out':{0:'n'}} if n=='classifier' else None,dynamo=False)
    print(n,'max difference from PyTorch',np.abs(ort.InferenceSession(f).run(None,{'rgb':x.numpy()})[0]-w(x).detach().numpy()).max())
