"""Writes the four corner networks (ONNX, as used by the Android app) as weight files for cardnet.c.  usage: export_models.py ASSETS OUT"""
import onnx,numpy as np,sys,struct
from onnx import numpy_helper as nh
def entry(w,b,s,relu):
    co,ci,k,_=w.shape; c8=(co+7)//8*8; W=np.zeros((c8,ci,k,k),np.float32); W[:co]=w; B=np.zeros(c8,np.float32); B[:co]=b
    return struct.pack('<5i',ci,co,k,s,relu)+W.reshape(c8//8,8,ci,k,k).transpose(0,3,4,2,1).astype('<f4').tobytes()+B.astype('<f4').tobytes()
def layers(f):
    g=onnx.load(f).graph; T={i.name:nh.to_array(i) for i in g.initializer}; relu={n.input[0] for n in g.node if n.op_type=='Relu'}; L={}
    for n in g.node:
        if n.op_type=='Conv':
            s=[a.ints[0] for a in n.attribute if a.name=='strides'][0]; L[n.input[1]]=entry(T[n.input[1]],T[n.input[2]],s,int(n.output[0] in relu))
        if n.op_type=='Gemm':
            w,b=T[n.input[1]],T[n.input[2]]
            w=w.reshape(96,64,8,6).transpose(0,2,3,1).reshape(96,3072,1,1) if w.shape[1]==3072 else w[:,:,None,None]
            L[n.input[1]]=entry(w,b,1,int(n.output[0] in relu))
    return L
def save(f,L): open(f,'wb').write(struct.pack('<i',len(L))+b''.join(L)); print(f,len(L),'layers')
A,O=sys.argv[1:]
for m in ('corner','fan'):
    L=layers(f'{A}/{m}_detector.onnx'); c=[k for k in L if k.startswith('onnx')]
    order=c[:11]+['m.l3.weight',c[11],'m.l2.weight',c[12],'m.l1.weight','m.l0.weight',c[13],'m.o.1.weight']
    save(f'{O}/{m}_detector.bin',[L[k] for k in order]); L=layers(f'{A}/{m}_classifier.onnx'); save(f'{O}/{m}_classifier.bin',list(L.values()))
