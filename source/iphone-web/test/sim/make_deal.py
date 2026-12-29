"""A held pack over the camera at 30 pictures a second: each card is held, then slides off while the next appears."""
import sys,random,math,json,numpy as np,cv2; sys.path.insert(0,'/home/claude/ml')
import scene as S; from cards import *; from gen import pool
from multiprocessing import Pool
R=random.Random(11); P,ph=pool(R,0,True); A=np.eye(3); order=list(range(52)); R.shuffle(order); byid={c[2][1]*13+c[2][0]:c for c in P}; base=None
while base is None:
    s=S.make(R,byid[order[0]],ph); v=[c['vis']>.93 for c in s['cor']]
    if 90<733/s['mm']<200 and s['L']['foc']<3 and v[0] and s['L']['gain']>.3: base=s
J=[]; H0=base['H']
for i in range(52):
    cur,nx=byid[order[i]],byid[order[i+1]] if i<51 else None; hold=R.randint(13,22); mv=R.randint(6,11)
    for j in range(hold+mv):
        u=max(0,j-hold+1)/mv; w=[R.gauss(0,3) for _ in range(3)]; W0=np.array([[1,w[2]*.0015,w[0]],[-w[2]*.0015,1,w[1]],[0,0,1.]]); a=u*.25
        Mv=np.array([[math.cos(a),-math.sin(a),u*62*8],[math.sin(a),math.cos(a),u*70],[0,0,1.]]); s=dict(base); s['seed']=R.randrange(1<<30); s['L']=dict(base['L'],mot=R.uniform(3,14) if u>0 else base['L']['mot']); s['img']=cur[0]; s['H']=H0@W0@Mv; s['back']=nx[0] if nx else None; s['H2']=H0@W0; J.append(s)
def f(k): im=S.render(J[k],A,1280,960); cv2.imwrite(f'/tmp/sim/deal/{k}.jpg',np.rot90(im)[...,::-1],[1,88]); return 0
if __name__=='__main__':
    with Pool() as p: list(p.imap_unordered(f,range(len(J)),8))
    json.dump(dict(n=len(J),order=['CDHS'[c//13]+'A23456789TJQK'[c%13] for c in order]),open('/tmp/sim/deal.json','w')); print(len(J))
