"""net4.pt -> cards.onnx and labels.txt, the whole-card model used by Recognizer.kt. python3 export_whole.py <output folder>"""
import sys,os,torch,numpy as np,onnxruntime as ort
from net import *
from common import L
out=sys.argv[1]; os.makedirs(out,exist_ok=True)
class S(nn.Module):
    def __init__(s,n): super().__init__(); s.n=n
    def forward(s,x): return s.n(x).softmax(1)
n=Net(); n.load_state_dict(torch.load('net4.pt')); m=S(n).eval(); x=torch.randn(1,3,200,128); p=f'{out}/cards.onnx'
torch.onnx.export(m,(x,),p,input_names=['x'],output_names=['p'],opset_version=18,dynamo=True,external_data=False)
print('max difference from PyTorch',np.abs(ort.InferenceSession(p).run(None,{'x':x.numpy()})[0]-m(x).detach().numpy()).max())
open(f'{out}/labels.txt','w').write('\n'.join(L+['none']))
