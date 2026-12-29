"""Rank glyphs drawn with strokes, in the narrow styles printed on real cards (flat-top 3, tailed Q, footed K ...)."""
import math,numpy as np,cv2
def arc(cx,cy,rx,ry,a0,a1,n=2.):
    o=[]
    for a in np.linspace(math.radians(a0),math.radians(a1),40):
        c,s=math.cos(a),math.sin(a); o.append((cx+rx*np.sign(c)*abs(c)**(2/n),cy+ry*np.sign(s)*abs(s)**(2/n)))
    return o
def style(R): return dict(n=R.uniform(2,3.6),flat3=R.random()<.6,serif=R.random()<.55,jbar=R.random()<.6,t=R.uniform(.055,.17),asp=R.uniform(.42,.78),open4=R.random()<.3,qt=R.choice([0,1,2,3,3,3,4,4,5]),qj=[R.uniform(-.09,.09) for _ in range(4)],one=R.random()<.3,w=R.uniform(.9,1.1),thin=R.uniform(.45,1.))
def glyph(ch,st,H=200):
    n=st['n']; six=[[(.86,.04),(.55,.0+.02),(.2,.2),(.02,.5),(0,.7)],arc(.5,.7,.5,.3,0,360,n)]
    q=st['qj']
    P={'A':[[(0,1),(.5,0),(1,1)],[(.18,.67),(.82,.67)]],'2':[arc(.5,.27,.5,.27,185,380,n)+[(0,1),(1,1)]],
       '3':[[(.02,0),(.97,0),(.42,.41)]+arc(.45,.7,.53,.3,-90,155,n)] if st['flat3'] else [arc(.47,.24,.45,.24,200,450,n),arc(.47,.73,.53,.27,-90,155,n)],
       '4':[[(.74,1),(.74,0),(0,.7),(1,.7)]] if not st['open4'] else [[(.45,0),(0,.68),(1,.68)],[(.72,.35),(.72,1)]],'5':[[(.93,0),(.14,0),(.08,.46)]+arc(.47,.69,.52,.31,-140,155,n)],
       '6':six,'9':[[(1-x,1-y) for x,y in s] for s in six],'7':[([(0,.14)] if st['serif'] else [])+[(0,0),(1,0),(.55,.5),(.38,1)]],'8':[arc(.5,.24,.42,.24,0,360,n),arc(.5,.74,.5,.26,0,360,n)],
       '0':[arc(.5,.5,.5,.5,0,360,max(n,2.4))],'1':[([(.25,.16)] if st['one'] else [])+[(.5,0),(.5,1)]],
       'J':[[(.8,0),(.8,.68)]+arc(.42,.7,.38,.3,0,165,n)]+([[(.45,0),(1.1,0)]] if st['jbar'] else []),
       'Q':[arc(.5,.48,.5,.48,0,360,n),[[(.5,.7),(1.02,1.03)],[(.3,.78),(.5,.7),(.75,.95),(1.05,.98)],[(.62,.62),(.95,1.08)],[(-.14,.8+q[0]),(.14,.68+q[1]),(.42,.7+q[1]),(.75,.86+q[2]),(1.14,.84+q[3])],[(-.16,.76+q[0]),(1.16,.78+q[1])],[(-.05,.84+q[0]),(.2,.66+q[1]),(.45,.72),(.62,.9),(.8,1.04),(1.12,.98)]][st['qt']]],
       'K':[[(.08,0),(.08,1)],[(1,0),(.08,.6)],[(.36,.42),(1,1)]]}[ch]
    if st['serif']: P=P+{'A':[[(-.13,1),(.2,1)],[(.8,1),(1.13,1)]],'K':[[(-.1,0),(.28,0)],[(-.1,1),(.28,1)],[(.78,0),(1.13,0)],[(.78,1),(1.13,1)]],'4':[[(.52,1),(.96,1)]],'1':[[(.3,1),(.7,1)]]}.get(ch,[])
    a=st['asp']*(.62 if ch=='1' else 1); w=int(H*a*1.7)+80; im=np.zeros((H+100,w),np.uint8); t=max(3,int(st['t']*H)); 
    for i,s in enumerate(P):
        q=np.int32([[40+int(.2*H*a)+x*H*a,50+y*H] for x,y in s]); cv2.polylines(im,[q],False,255,max(2,int(t*(st['thin'] if len(s)==2 and i>0 else 1))),cv2.LINE_AA)
    xs=np.where(im.max(0)>90)[0]; return im[:,xs.min():xs.max()+1]
def text(t,st,track):
    g=[glyph(c,st) for c in t]; 
    if len(g)>1: g=[g[0],np.zeros((g[0].shape[0],max(4,int(track))),np.uint8),g[1]]
    return np.hstack(g)
