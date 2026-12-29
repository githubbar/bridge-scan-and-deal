import json,maketest_f as M,numpy as np,cv2,random,math
from fangen import *
R=random.Random(21); deck=real_deck('bellot'); ph=load_photos(); order=list(range(52)); R.shuffle(order); out=[]; name=lambda c:SUITS[c[2][1]]+('T' if RANKS[c[2][0]]=='10' else RANKS[c[2][0]]); byn={}
for c in deck: byn.setdefault(name(c),c)
for h in range(4):
    want=[deck[i] for i in order[h*13:h*13+13]]
    while True:
        S=scene(R,want,ph,13); S['fing']=False; _,o=render(S,0,0,.25,400,300)
        if len({x[4] for x in o if x[3]>.7})==13: break
    S['blur']=min(S['blur'],1.5); S['gain']=max(S['gain'],.55); base=[m.copy() for m in S['M']]
    for k in range(12):
        a=R.gauss(0,.05); c,s=math.cos(a),math.sin(a); T=np.array([[c,-s,800+R.gauss(0,25)],[s,c,600+R.gauss(0,25)],[0,0,1]])@np.array([[1,0,-800],[0,1,-600],[0,0,1.]]); spread=math.exp(R.gauss(0,.05)); S['M']=[]
        for j,m in enumerate(base):
            e=(j-6)*math.radians(6.5)*(spread-1); r_=np.array([[math.cos(e),-math.sin(e),0],[math.sin(e),math.cos(e),0],[0,0,1.]]); C=np.array([[1,0,W/2],[0,1,H/2+370],[0,0,1.]]); S['M'].append(T@m@C@r_@np.linalg.inv(C))
        S['seed']=R.randrange(1<<30); S['mot']=0; im,_=render(S,0,0,1,1600,1200); cv2.imwrite(f'/tmp/sim/fan/{h}_{k}.jpg',np.rot90(im)[...,::-1],[1,90])
    out.append(sorted(name(c) for c in S['cs']))
json.dump(out,open('/tmp/sim/fan.json','w')); print([len(set(x)) for x in out],len(set(sum(out,[]))))
