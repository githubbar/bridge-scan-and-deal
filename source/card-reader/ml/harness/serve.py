import sys,struct,numpy as np,onnxruntime as ort
d=sys.argv[1]; o=ort.SessionOptions(); o.intra_op_num_threads=2; S=[ort.InferenceSession(f'{d}/corner_{n}.onnx',o,providers=['CPUExecutionProvider']) for n in ('detector','classifier')]
i,w=sys.stdin.buffer,sys.stdout.buffer
while True:
    h=i.read(8)
    if len(h)<8: break
    k,n=struct.unpack('>ii',h); sh=(1,288,384,3) if k==0 else (n,64,48,3); x=np.frombuffer(i.read(int(np.prod(sh))),np.uint8).reshape(sh)
    w.write(S[k].run(None,{'rgb':x})[0].astype('<f4').tobytes()); w.flush()
