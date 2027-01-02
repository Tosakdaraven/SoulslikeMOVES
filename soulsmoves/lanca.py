#!/usr/bin/env python3
"""Animações SÓ da lança (com e sem escudo). Rode: python3 lanca.py  (precisa de numpy e scipy)
Quadro: (tick, mão direita(direita, cima, frente), lança(azimute, elevação), tronco(yaw, pitch), avanço,
         pernas(frente_dir, frente_esq, abertura), deslize da haste na mão (negativo = segura perto da base))"""
import json, math
import numpy as np
from espada_longa import (OUT,rx,zyx,HAND,GRIP,SHOULDER,point,direction,arm,item_euler,curve,feet_low,safe_tail)

SPEAR=rx(-12)                              # display thirdperson da lança
def at(t,k): return (t,)+k[1:]

def hits(h,d,slide):
    p=point(h)+np.linspace(-17.5-slide,21.6-slide,80)[:,None]*d
    torso=(np.abs(p[:,0])<4.4)&(p[:,1]>-.3)&(p[:,1]<11.8)&(np.abs(p[:,2])<2.4)
    head=(np.abs(p[:,0])<4.3)&(p[:,1]>-8.3)&(p[:,1]<=-.3)&(np.abs(p[:,2])<4.3)
    return (torso|head).any()

OFFSETS=sorted([(r,u,f) for r in np.arange(0,4.6,.5) for u in (0,-1,1) for f in np.arange(0,5.1,.5)],
               key=lambda o:o[0]**2+o[2]**2+2*o[1]**2)

def clear_body(hand,dirs,slide):
    """afasta a mão direita o mínimo necessário para a haste não atravessar o corpo, sem trancos"""
    off=np.array([next((o for o in OFFSETS if not hits(h+np.array(o),d,s)),(2,0,2)) for h,d,s in zip(hand,dirs,slide)],float)
    raw=off.copy()
    for _ in range(2):
        off=np.array([off[max(0,i-1):i+2].mean(0)*.5+off[i]*.5 for i in range(len(off))])
    off[:,[0,2]]=np.maximum(off[:,[0,2]],raw[:,[0,2]])
    return hand+off

def build(name,length,keys,shield,loop=False,spin=False,full=True):
    ts=[k[0] for k in keys]; T=np.arange(length+1)
    hand,blade,torso,step,legs,slide=[curve(ts,[k[i] for k in keys],T) for i in range(1,7)]
    dirs=[direction(*b) for b in blade]
    pr=np.array([-30,-5,0,0,0,0.]); pl=np.array([-70,30,0,0,0,0.]); pi=np.zeros(3); edge=np.array([1,0,0.])
    hand=clear_body(hand,dirs,slide)
    moves=[]
    for t in T:
        d=dirs[t]
        pr,Hr=arm(1,point(hand[t]),pr)
        if shield:
            yaw=0 if spin else torso[t][0]
            left={'pitch':-52-0.10*min(0,torso[t][1])+6*math.sin(math.pi*t/length),
                  'yaw':46+max(-18,min(18,yaw*.35)),'roll':-4,'x':5,'y':2,'z':0}
        else:
            # mão esquerda à frente na haste (4 a 10 px adiante da direita)
            best=None
            for s in (4,5.5,7,8.5,10):
                v,Hl=arm(-1,Hr+s*d,pl); err=np.linalg.norm(Hl-(Hr+s*d))+.04*abs(s-7)+.004*np.linalg.norm(v[:2]-pl[:2])
                if best is None or err<best[0]: best=(err,v)
            pl=best[1]; P=SHOULDER[-1]+pl[3:]
            left={'pitch':pl[0],'yaw':pl[1],'roll':pl[2],'x':P[0],'y':P[1],'z':P[2]}
        # ponta chata da lança: mantém a lâmina "deitada" de forma estável
        edge=edge-d*(edge@d)
        if np.linalg.norm(edge)<1e-3: edge=np.cross(d,[0,1,0.])
        edge/=np.linalg.norm(edge)
        M=zyx(*pr[:3])
        pi=item_euler(M,d,edge,pi,SPEAR)
        pos=(M@HAND).T@(-slide[t]*d)       # desliza a haste pela mão
        P=SHOULDER[1]+pr[3:]
        parts={'rightArm':{'pitch':pr[0],'yaw':pr[1],'roll':pr[2],'x':P[0],'y':P[1],'z':P[2],'bend':0},
               'leftArm':dict(left,bend=0),
               'rightItem':{'pitch':pi[0],'yaw':pi[1],'roll':pi[2],'x':pos[0],'y':pos[1],'z':pos[2]}}
        if full:
            yaw,pitch=torso[t]; r,l,open_=legs[t]
            wy=(yaw+180)%360-180
            legR=(-r+pitch*.8, 0 if spin else wy*.5, open_); legL=(-l+pitch*.8, 0 if spin else wy*.5, -open_)
            parts['body']={'pitch':pitch,'yaw':yaw,'roll':0,'x':0,'z':-step[t],'y':-feet_low((yaw,pitch),(legR,legL))}
            parts['head']={'pitch':pitch*.8,'yaw':0 if spin else max(-60,min(60,yaw)),'roll':0}
            for n,lg,b in (('rightLeg',legR,r),('leftLeg',legL,l)):
                parts[n]={'pitch':lg[0],'yaw':lg[1],'roll':lg[2],'bend':6+abs(b)*.4}
        for part,vals in parts.items():
            moves.append({'tick':int(t),'easing':'LINEAR',part:{k:round(float(v),3) for k,v in vals.items()}})
    safe_tail(moves,length)
    json.dump({'version':3,'name':name,'emote':{'beginTick':0,'endTick':length,'stopTick':length+(0 if spin else 4),
        'isLoop':loop,'returnTick':0,'degrees':True,'moves':moves}},open(OUT+name+'.json','w'),separators=(',',':'))

def S(t,hand,aim,torso=(0,0),step=0.0,legs=(18,-18,5),slide=-5.0): return (t,hand,aim,torso,step,legs,slide)
# pernas: pé ESQUERDO à frente (posição de lanceiro)
GUARD=(-18,22,8); LUNGE=(-42,48,6); DEEP=(-30,56,10); WIDE=(-22,26,16)

# ===================== SEM ESCUDO: DUAS MÃOS =====================
G =S(0,(5,-8.5,.5),(-42,8),(-42,-4),0,GUARD,-6)
TH=S(0,(3.5,-6,4),(-38,-2),(-36,-15),.40,LUNGE,-9.5)    # estocada estendida, de lado
two={
 # 1: estocada direta: arma no quadril e solta o corpo
 'spear_1':(16,[G,S(3,(6,-8,-1.5),(-54,8),(-56,0),-.10,GUARD,-5),S(5,(6.5,-8,-2),(-58,6),(-60,0),-.12,GUARD,-4),
    at(8,TH),S(10,(3.5,-6,4.5),(-37,-3),(-35,-16),.44,LUNGE,-10),S(13,(4.5,-8,2),(-41,4),(-41,-8),.18,GUARD,-6),at(16,G)],{}),
 # 2: estocada dupla: baixa na perna, recolhe e crava no peito
 'spear_2':(18,[G,S(4,(6,-7,-2),(-54,-4),(-56,0),-.08,GUARD,-4),S(9,(3.5,-7,4),(-38,-18),(-36,-16),.34,LUNGE,-9),
    S(11,(5.5,-5,-.5),(-50,10),(-50,-4),.10,GUARD,-4),S(13,(3.5,-3,4),(-34,10),(-32,-12),.48,LUNGE,-10),
    S(15,(4,-4,3),(-36,8),(-36,-9),.36,LUNGE,-8),at(18,G)],{}),
 # 3: ergue a lança sobre o ombro e desce com a haste inteira
 'spear_3':(24,[G,S(6,(5,-2,3),(-30,48),(-36,4),-.06,WIDE,-5),S(11,(4.5,4,2.5),(-20,82),(-22,16),-.12,WIDE,-4),
    S(13,(4.5,4.5,2.5),(-20,88),(-22,18),-.12,WIDE,-4),S(15,(3,2,7),(-14,48),(-14,0),.10,LUNGE,-5),
    S(17,(2.5,-7,6),(-16,-20),(-12,-28),.45,DEEP,-6),S(20,(2.5,-8,5.5),(-16,-22),(-12,-26),.45,DEEP,-6),at(24,G)],{}),
 # 4: o corpo gira 360 graus levando a lança, com dois acertos
 'spear_4':(24,[G,S(5,(4.5,-6,2),(-32,4),(-96,-6),.0,WIDE,-7),S(9,(3.5,-5,3),(-32,2),(-56,-8),.06,WIDE,-9),
    S(12,(2.5,-5,5),(-24,0),(-6,-8),.14,WIDE,-10),S(16,(4,-5,3),(-32,2),(190,-6),.18,WIDE,-10),
    S(20,(2.5,-5,5),(-24,0),(336,-10),.30,WIDE,-10),S(22,(3.5,-7,3),(-36,-4),(372,-12),.28,WIDE,-7),
    S(24,(5,-8.5,.5),(-42,8),(318,-4),.10,GUARD,-6)],dict(spin=True)),
 # pesado: carga longa bem recuada e investida com a ponta
 'spear_heavy':(26,[G,S(6,(7,-7,-3),(-60,4),(-64,2),-.14,WIDE,-3),S(11,(7.5,-6,-4),(-66,3),(-72,6),-.20,WIDE,-2),
    S(13,(7,-6,-3),(-58,2),(-62,2),-.12,WIDE,-3),S(16,(3.5,-5,4.5),(-32,-3),(-28,-26),.68,DEEP,-11),
    S(19,(3.5,-5,5),(-30,-4),(-28,-27),.74,DEEP,-12),S(22,(4,-7,3),(-36,0),(-34,-14),.40,LUNGE,-8),at(26,G)],{}),
}
# ===================== COM ESCUDO: UMA MÃO =====================
H =S(0,(7,-6,0),(-14,6),(-18,-4),0,GUARD,-2)
one={
 'spear_1':(16,[H,S(3,(7,-5,-6),(-34,6),(-40,0),-.10,GUARD,0),S(5,(7,-5,-6),(-34,4),(-42,0),-.12,GUARD,0),
    S(8,(4,-3,9),(16,-2),(16,-12),.38,LUNGE,-4),S(10,(4,-3,9.5),(18,-3),(18,-13),.42,LUNGE,-4.5),
    S(13,(7,-5,2),(-6,4),(-8,-7),.18,GUARD,-2),at(16,H)],{}),
 'spear_2':(18,[H,S(4,(7,-8,-4),(-34,-6),(-38,0),-.08,GUARD,0),S(9,(5,-8,7),(8,-14),(8,-16),.32,LUNGE,-4),
    S(11,(7.5,1,-3),(-26,-6),(-28,-2),.10,GUARD,0),S(13,(5,0,8.5),(14,-14),(14,-14),.46,LUNGE,-4),
    S(15,(6,-1,7),(8,-10),(6,-10),.36,LUNGE,-3),at(18,H)],{}),
 'spear_3':(24,[H,S(6,(8,-1,2),(-20,34),(-30,4),-.06,WIDE,-1),S(11,(7.5,6,0),(-14,72),(-24,14),-.12,WIDE,-1),
    S(13,(7.5,6.5,0),(-14,80),(-24,16),-.12,WIDE,-1),S(15,(6,4,6),(-8,40),(-12,0),.10,LUNGE,-2),
    S(17,(5,-6,8),(4,-26),(8,-24),.45,DEEP,-3),S(20,(5,-7,7),(5,-28),(8,-22),.45,DEEP,-3),at(24,H)],{}),
 'spear_4':(24,[H,S(5,(8,-5,1),(48,4),(-72,-6),.0,WIDE,-5),S(9,(9,-4,2),(82,2),(-20,-8),.06,WIDE,-8),
    S(12,(5,-4,9),(22,0),(60,-8),.14,WIDE,-9),S(16,(9,-4,5),(62,2),(200,-6),.18,WIDE,-9),
    S(20,(5,-4,9),(16,0),(330,-10),.30,WIDE,-9),S(22,(3,-6,8),(-30,-4),(372,-12),.28,WIDE,-6),
    S(24,(7,-6,0),(-14,6),(360,0),.10,GUARD,-2)],dict(spin=True)),
 # pesado: estocada por cima do escudo com o corpo inteiro
 'spear_heavy':(26,[H,S(6,(8,0,-3),(-36,-4),(-46,2),-.14,WIDE,1),S(11,(8.5,2,-5),(-44,-6),(-56,6),-.20,WIDE,2),
    S(13,(8,2,-4),(-36,-6),(-48,2),-.12,WIDE,1),S(16,(4,-1,9.5),(22,-9),(24,-24),.68,DEEP,-6),
    S(19,(4,-1,10),(24,-10),(26,-25),.74,DEEP,-7),S(22,(6,-4,5),(2,0),(-2,-14),.40,LUNGE,-4),at(26,H)],{}),
}
if __name__=='__main__':
    for suffix,table,shield in (('',two,False),('_shield',one,True)):
        for name,(length,keys,opts) in table.items():
            build(name+suffix,length,keys,shield,**opts)
        # posturas paradas: só braços e lança, as pernas seguem o andar do jogo
        h,a,sl=((7,-6,0),(2,14),-2) if shield else ((5,-8.5,.5),(-36,14),-6)
        build('spear_idle'+suffix,40,[S(0,h,a,slide=sl),S(20,(h[0],h[1]-.35,h[2]),(a[0],a[1]-2),slide=sl),S(40,h,a,slide=sl)],
              shield,loop=True,full=False)
    print('ok')
