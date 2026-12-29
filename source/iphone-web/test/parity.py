"""Runs the same generated pictures through the Android models (ONNX Runtime, reference pixel code) and through the web reader."""
import sys,json,subprocess,random,math,numpy as np,os,time
sys.path.insert(0,'/home/claude/out/BridgeCardReader/ml'); os.chdir('/home/claude/ml'); sys.path.insert(0,'/home/claude/ml')
import scene as S; from gen import pool; from cards import *
R=random.Random(99); P,ph=pool(R,0,True); A=np.eye(3); os.makedirs('/tmp/pf',exist_ok=True); L=[]
for i in range(int(sys.argv[1])):
    s=S.make(R,P[i%52],ph,R.choice(P) if R.random()<.35 else None); im=S.render(s,A,1280,960); f=f'/tmp/pf/{i}'
    np.dstack([im,np.full(im.shape[:2],255,np.uint8)]).tofile(f)
    L.append(dict(f=f,cor=[dict(code='A23456789TJQK'[c['lab'][0]]+'CDHS'[c['lab'][1]],x=float(c['c'][0]),y=float(c['c'][1]),h=float(c['h']),vis=float(c['vis'])) for c in s['cor']]))
json.dump(L,open('/tmp/pf/list.json','w')); print(len(L),RANKS,SUITS)
