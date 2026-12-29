from fangen import *
def B(p): 
    d=[(im[::-1,::-1].copy(),c,l) for im,c,l in own(p,('3H','7D','6S','TC','7C'))]; return d
def held(R,deck,ph):
    while True:
        S=scene(R,deck,ph,13); S['fing']=False; _,o=render(S,0,0,.25,400,300)
        if len({x[4] for x in o if x[3]>.7})==13: return S
def run(name,deck,ph,n,looks,seed):
    os.makedirs(f'/tmp/{name}',exist_ok=True); R=random.Random(seed); v=[]
    for i in range(n):
        S=held(R,deck,ph) if name.endswith('held') else scene(R,deck,ph,13); S['fing']=False; S['blur']=min(S['blur'],1.8); S['gain']=max(S['gain'],.45); base=[m.copy() for m in S['M']]; nm='-'.join(('T' if RANKS[c[2][0]]=='10' else RANKS[c[2][0]])+SUITS[c[2][1]] for c in S['cs'])
        for k in range(looks):
            a=R.gauss(0,.05); z=math.exp(R.gauss(0,.03)); c,s=math.cos(a)*z,math.sin(a)*z; T=np.array([[c,-s,800+R.gauss(0,25)],[s,c,600+R.gauss(0,25)],[R.gauss(0,4e-5),R.gauss(0,4e-5),1]])@np.array([[1,0,-800],[0,1,-600],[0,0,1.]])
            spread=math.exp(R.gauss(0,.05)); S['M']=[]
            for j,m in enumerate(base):                                  # the fan opens and closes a little between looks
                e=(j-6)*math.radians(6.5)*(spread-1); r_=np.array([[math.cos(e),-math.sin(e),0],[math.sin(e),math.cos(e),0],[0,0,1.]]); C=np.array([[1,0,W/2],[0,1,H/2+370],[0,0,1.]]); S['M'].append(T@m@C@r_@np.linalg.inv(C))
            S['seed']=R.randrange(1<<30); S['mot']=R.uniform(2,8) if R.random()<.3 else 0; im,_=render(S,0,0,1,1600,1200)
            np.dstack([im,np.full(im.shape[:2],255,np.uint8)]).tofile(f'/tmp/{name}/{i:02d}_{k}_{nm}.rgba')
            if k==0: v.append(cv2.resize(im,(400,300),interpolation=cv2.INTER_AREA))
    cv2.imwrite(f'/tmp/{name}.jpg',np.vstack([np.hstack(v[:4]),np.hstack(v[4:8])])[...,::-1])
ph=load_photos(); import sys
run('fan_yours_held',B('../hiresB.pkl'),ph,24,8,5); run('fan_unseen_held',real_deck('bellot'),ph,24,8,6)
