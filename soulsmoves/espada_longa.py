#!/usr/bin/env python3
"""Animações SÓ da espada longa (com e sem escudo). Rode: python3 espada_longa.py  (precisa de numpy e scipy)
Cada quadro-chave diz ONDE ESTÁ A ESPADA; os braços são calculados para as mãos ficarem no cabo.
Quadro: (tick, mão(direita, cima, frente em pixels), lâmina(azimute +direita, elevação), tronco(yaw, pitch),
         avanço, pernas(frente_dir, frente_esq, abertura))"""
import json, math
import numpy as np
from scipy.interpolate import PchipInterpolator
from scipy.optimize import least_squares
from scipy.spatial.transform import Rotation as Rot

OUT='src/main/resources/assets/soulsmoves/player_animation/'
def rx(a): return Rot.from_euler('x',a,degrees=True).as_matrix()
def ry(a): return Rot.from_euler('y',a,degrees=True).as_matrix()
def zyx(p,y,r): return Rot.from_euler('xyz',[p,y,r],degrees=True).as_matrix()   # Rz·Ry·Rx, como o ModelPart
HAND=rx(-90)@ry(180)                      # ItemInHandLayer
GRIP={1:HAND@np.array([1,2,-10.]),-1:HAND@np.array([-1,2,-10.])}   # +1 braço direito, -1 esquerdo
SHOULDER={1:np.array([-5,2,0.]),-1:np.array([5,2,0.])}
BLADE=rx(-5)                              # display thirdperson da espada longa

def point(h): return np.array([-h[0],2-h[1],-h[2]],float)          # -> espaço do modelo
def direction(az,el):
    a,e=math.radians(az),math.radians(el)
    return np.array([-math.cos(e)*math.sin(a),-math.sin(e),-math.cos(e)*math.cos(a)])

def arm(side,target,prev,weight=1.0):
    """pitch, yaw, roll e deslocamento do ombro (até ~3 px) para a mão chegar no alvo"""
    P=SHOULDER[side]
    def res(v):
        M=zyx(v[0],v[1],v[2])
        return np.r_[(P+v[3:]+M@GRIP[side]-target)*weight, v[2]*.06, v[3:]*.28, (v[:2]-prev[:2])*.012]
    lo=[-215,-100,-35,-3.5,-3,-3.5]; hi=[60,100,35,3.5,3,3.5]
    v=least_squares(res,np.clip(prev,lo,hi),bounds=(lo,hi)).x
    return v, P+v[3:]+zyx(*v[:3])@GRIP[side]

def item_euler(M,d,edge,prev,blade=None):
    z=np.cross(edge,d); z/=np.linalg.norm(z); x=np.cross(d,z)
    want=np.column_stack([x,d,z])                       # largura da lâmina, lâmina, espessura
    local=(M@HAND).T@want@(BLADE if blade is None else blade).T
    e=Rot.from_matrix(local).as_euler('xyz',degrees=True)
    options=[e,np.array([e[0]+180,180-e[1],e[2]+180])]
    options=[o-360*np.round((o-prev)/360) for o in options]  # sem saltos de 360 entre ticks
    return min(options,key=lambda o:np.abs(o-prev).sum())

def curve(ts,vals,t): return PchipInterpolator(ts,np.array(vals,float),axis=0)(t)

def feet_low(body,legs):
    low=-9
    for px,l in zip((-1.9,1.9),legs):
        for dx in (-2,2):
            for dz in (-2,2):
                v=np.array([px,12,0.])+zyx(*l)@np.array([dx,12,dz.__float__()])
                w=v*[-1,-1,1]/16*.9375; w[1]+=1.501*.9375     # espaço do jogador (blocos)
                w=zyx(body[1],body[0],0)@(w-[0,.7,0])+[0,.7,0]
                low=max(low,-w[1])
    return low

def safe_tail(moves,length):
    """O Player Animator volta à pose normal interpolando o ângulo cru: um giro que termina em 360°
    "desgiraria". Segura o último tick e troca o ângulo pelo equivalente entre -180 e 180."""
    extra=[]
    for m in moves:
        if m['tick']!=length: continue
        for part,vals in m.items():
            if not isinstance(vals,dict): continue
            for ch in ('pitch','yaw','roll'):
                v=vals.get(ch,0)
                if abs(v)<=180: continue
                for prev in moves:
                    if prev['tick']==length-1 and ch in prev.get(part,{}): del prev[part][ch]
                extra.append({'tick':length-1,'easing':'CONSTANT',part:{ch:v}})
                vals[ch]=round((v+180)%360-180,3)
    moves.extend(extra); moves.sort(key=lambda m:m['tick'])
    return moves

def build(name,length,keys,shield,loop=False,spin=False,full=True):
    ts=[k[0] for k in keys]; T=np.arange(length+1)
    hand=curve(ts,[k[1] for k in keys],T); blade=curve(ts,[k[2] for k in keys],T)
    torso=curve(ts,[k[3] for k in keys],T); step=curve(ts,[k[4] for k in keys],T)
    legs=curve(ts,[k[5] for k in keys],T)
    dirs=[direction(*b) for b in blade]
    tips=[point(h)+26*d for h,d in zip(hand,dirs)]
    pr=np.array([-50,-15,0,0,0,0.]); pl=np.array([-55,35,0,0,0,0.]); pi=np.zeros(3); edge=np.array([0,1,0.])
    moves=[]
    for t in T:
        d=dirs[t]; H=point(hand[t])
        pr,Hr=arm(1,H,pr)
        if shield:
            # braço do escudo: guarda à frente, acompanha de leve o giro do tronco
            yaw=torso[t][0] if not spin else 0
            lp=-52-0.10*min(0,torso[t][1])+6*math.sin(math.pi*t/length); ly=46+max(-18,min(18,yaw*.35))
            left={'pitch':lp,'yaw':ly,'roll':-4,'x':5,'y':2,'z':0}
        else:
            # mão esquerda desliza no cabo (2,5 a 4,5 px abaixo da direita)
            best=None
            for s in (2.5,3.5,4.5):
                v,Hl=arm(-1,Hr-s*d,pl); err=np.linalg.norm(Hl-(Hr-s*d))+.15*abs(s-3.5)
                if best is None or err<best[0]: best=(err,v)
            pl=best[1]; P=SHOULDER[-1]+pl[3:]
            left={'pitch':pl[0],'yaw':pl[1],'roll':pl[2],'x':P[0],'y':P[1],'z':P[2]}
        # o fio da lâmina vai na frente do corte
        vel=tips[min(t+1,length)]-tips[max(t-1,0)]; vel=vel-d*(vel@d)
        if np.linalg.norm(vel)>5:
            n=vel/np.linalg.norm(vel)
            if n@edge<0: n=-n                              # lâmina de dois gumes
            edge=edge*.35+n*.65
        edge=edge-d*(edge@d)
        if np.linalg.norm(edge)<1e-3: edge=np.cross(d,[1,0,0.])
        edge/=np.linalg.norm(edge)
        pi=item_euler(zyx(*pr[:3]),d,edge,pi)
        P=SHOULDER[1]+pr[3:]
        parts={'rightArm':{'pitch':pr[0],'yaw':pr[1],'roll':pr[2],'x':P[0],'y':P[1],'z':P[2],'bend':0},
               'leftArm':dict(left,bend=0),
               'rightItem':{'pitch':pi[0],'yaw':pi[1],'roll':pi[2]}}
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
    json.dump({'version':3,'name':name,'emote':{'beginTick':0,'endTick':length,'stopTick':length if spin else length+4,
        'isLoop':loop,'returnTick':0,'degrees':True,'moves':moves}},open(OUT+name+'.json','w'),separators=(',',':'))

if __name__=='__main__':
    def K(t,hand,blade,torso=(0,0),step=0.0,legs=(18,-18,4)): return (t,hand,blade,torso,step,legs)
    def at(t,k): return (t,)+k[1:]
    LUNGE=(46,-40,5); WIDE=(24,-22,15); LOW=(52,-34,14)

    # ===================== SEM ESCUDO: DUAS MÃOS =====================
    G =K(0,(1,-7,7.5),(-6,38),(-8,-3))                       # guarda média
    A1=K(0,(-3,-9,6),(-112,-22),(34,-14),.28,LUNGE)          # fim do corte 1: baixo à esquerda
    A2=K(0,(4,-5,7),(108,6),(-34,-9),.24,LUNGE)              # fim do corte 2: aberta à direita
    A3=K(0,(1,-10,6.5),(6,-42),(6,-26),.32,LOW)              # fim do corte 3: lâmina cravando
    two={
     # 1: diagonal pesada do ombro direito até o quadril esquerdo
     'longsword_1':(26,[G,K(5,(3,-2,6),(80,48),(-28,4),-.04,WIDE),K(9,(3,2,3.5),(138,48),(-46,10),-.08,WIDE),
        K(12,(2,2,5),(120,50),(-40,8),-.06,WIDE),K(15,(0,-4,9),(2,4),(6,-14),.26,LUNGE),
        K(17,(-3,-8,7),(-92,-20),(32,-15),.30,LUNGE),at(20,A1),K(23,(-1,-9,7),(-55,6),(16,-9),.16),at(26,G)],{}),
     # 2: revés horizontal muito aberto, da esquerda para a direita
     'longsword_2':(28,[A1,K(5,(-3,-6,6),(-128,2),(48,-6),.12,WIDE),K(11,(-3,-4,5),(-142,14),(56,-2),.04,WIDE),
        K(14,(-2,-4,8),(-80,6),(30,-8),.14,LUNGE),K(17,(0,-5,9.5),(0,2),(-4,-12),.30,LUNGE),
        K(19,(3,-5,8),(82,4),(-32,-10),.30,LUNGE),at(22,A2),K(25,(3,-7,7),(50,22),(-20,-6),.14),at(28,G)],{}),
     # 3: ergue sobre a cabeça e desce num corte vertical
     'longsword_3':(28,[A2,K(5,(4,0,6.5),(30,72),(-18,2),.05,WIDE),K(10,(4.5,5,3),(-22,128),(-6,16),-.08,(20,-20,8)),
        K(13,(4.5,5,3.5),(-22,136),(-4,19),-.10,(20,-20,8)),K(15,(2,3,8),(-6,72),(0,0),.08,LUNGE),
        K(17,(0,-6,9.5),(2,-8),(4,-22),.34,LOW),at(20,A3),K(23,(1,-10,6.5),(6,-40),(6,-25),.32,LOW),at(28,G)],{}),
     # 4: giro completo com dois cortes e parada firme
     'longsword_4':(32,[A3,K(5,(-2,-8,6),(-105,-14),(-40,-12),.06,LOW),K(9,(3,-5,7),(95,4),(-62,-6),.0,WIDE),
        K(12,(3,-4,8),(72,6),(20,-6),.06,WIDE),K(16,(1,-4,9.5),(16,0),(170,-8),.18,WIDE),
        K(20,(2,-4,8.5),(58,6),(270,-6),.22,WIDE),K(23,(0,-6,9.5),(2,-6),(362,-18),.40,LOW),
        K(25,(-3,-8,7),(-80,-20),(385,-18),.40,LOW),K(28,(-2,-9,7),(-70,-12),(372,-14),.24),K(32,(1,-7,7.5),(-6,38),(360,0))],dict(spin=True)),
     # pesado: carrega atrás da cabeça, avança e esmaga o chão
     'longsword_heavy':(36,[G,K(6,(3.5,-2,6),(40,62),(-26,6),-.06,WIDE),K(10,(5,2.5,4.5),(-2,104),(-23,14),-.11,WIDE),K(12,(4.5,4,3),(-20,128),(-22,18),-.14,WIDE),
        K(18,(4.5,5,2.5),(-24,142),(-26,22),-.18,WIDE),K(21,(3,5,6),(-16,92),(-10,6),.05,LUNGE),
        K(24,(0,-7,9),(0,-16),(8,-30),.55,LOW),K(26,(0,-10,6.5),(2,-36),(10,-34),.58,LOW),
        K(30,(0,-10,6.5),(3,-34),(9,-32),.56,LOW),K(33,(1,-9,7),(-2,6),(0,-16),.28),at(36,G)],{}),
    }
    # ===================== COM ESCUDO: UMA MÃO =====================
    S =K(0,(7,-7,5),(14,34),(-18,-4))
    B1=K(0,(0,-9,8),(-85,-24),(28,-13),.28,LUNGE)
    B2=K(0,(10,-5,4),(112,8),(-36,-8),.24,LUNGE)
    B3=K(0,(6,-10,5.5),(10,-46),(8,-22),.30,LUNGE)
    one={
     'longsword_1':(26,[S,K(5,(8,-1,3),(95,50),(-32,4),-.04,WIDE),K(9,(8,2,0),(150,42),(-50,8),-.08,WIDE),
        K(12,(8,2,2),(128,50),(-44,6),-.06,WIDE),K(15,(4,-4,9),(6,4),(4,-12),.26,LUNGE),
        K(17,(1,-8,8.5),(-68,-22),(28,-14),.30,LUNGE),at(20,B1),K(23,(3,-9,7),(-40,8),(8,-8),.16),at(26,S)],{}),
     'longsword_2':(28,[B1,K(5,(0,-6,8),(-108,4),(38,-6),.12,WIDE),K(11,(0,-4,7.5),(-130,14),(46,-2),.04,WIDE),
        K(14,(2,-4,9),(-70,6),(24,-8),.14,LUNGE),K(17,(5,-4,9),(6,2),(-6,-10),.30,LUNGE),
        K(19,(9,-4,6),(85,4),(-34,-9),.30,LUNGE),at(22,B2),K(25,(8,-6,5),(55,22),(-26,-6),.14),at(28,S)],{}),
     # estocada armada atrás do escudo e corte de cima para baixo
     'longsword_3':(28,[B2,K(5,(9,-1,3),(55,80),(-26,2),.05,WIDE),K(10,(7,3,1),(12,135),(-22,12),-.08,(20,-20,8)),
        K(13,(7,3,1.5),(8,142),(-20,14),-.10,(20,-20,8)),K(15,(6,2,7),(2,70),(-8,0),.08,LUNGE),
        K(17,(4,-6,9.5),(2,-10),(10,-18),.34,LOW),at(20,B3),K(23,(6,-10,5.5),(10,-44),(8,-22),.30,LOW),at(28,S)],{}),
     'longsword_4':(32,[B3,K(5,(2,-8,8),(-80,-14),(-40,-10),.06,LOW),K(9,(9,-5,5),(100,4),(-60,-6),.0,WIDE),
        K(12,(9,-4,6),(78,6),(20,-6),.06,WIDE),K(16,(6,-3,9),(20,0),(170,-8),.18,WIDE),
        K(20,(9,-4,6),(65,6),(270,-6),.22,WIDE),K(23,(4,-6,9.5),(2,-6),(362,-16),.40,LOW),
        K(25,(1,-8,8.5),(-70,-20),(385,-16),.40,LOW),K(28,(3,-9,7),(-45,-8),(372,-12),.24),K(32,(7,-7,5),(14,34),(360,0))],dict(spin=True)),
     # pesado com escudo: recolhe junto ao quadril e estoca com o corpo todo
     'longsword_heavy':(36,[S,K(8,(8,-7,0),(12,4),(-38,2),-.10,WIDE),K(16,(8,-6,-3),(6,2),(-56,6),-.18,WIDE),
        K(20,(8,-6,-2),(5,2),(-54,4),-.16,WIDE),K(24,(4,-3,10),(0,0),(26,-20),.62,LOW),
        K(29,(4,-3,10),(-1,-2),(29,-21),.64,LOW),K(33,(6,-7,6),(6,18),(0,-10),.28),at(36,S)],{}),
    }
    for suffix,table,shield in (('',two,False),('_shield',one,True)):
        for name,(length,keys,opts) in table.items():
            build(name+suffix,length,keys,shield,**opts)
        # posturas paradas (só braços e espada, as pernas seguem o andar do jogo) e defesa
        base=S if shield else G
        h,b=base[1],base[2]
        build('longsword_idle'+suffix,40,[K(0,h,b),K(20,(h[0],h[1]-.35,h[2]),(b[0],b[1]-2.5)),K(40,h,b)],shield,loop=True,full=False)
    build('longsword_guard',20,[K(0,(3,-3,8),(-68,28)),K(20,(3,-3,8),(-68,28))],False,loop=True,full=False)
    print('ok')
