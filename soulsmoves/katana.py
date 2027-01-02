#!/usr/bin/env python3
"""Animações SÓ da katana (sempre duas mãos). Rode: python3 katana.py [pasta_do_mod_armas]
Usa o mesmo cálculo de braços do espada_longa.py; com a pasta do mod "armas" também gera as animações dele."""
import os, sys
import espada_longa as E

def K(t,hand,blade,torso=(0,0),step=0.0,legs=(20,-20,4)): return (t,hand,blade,torso,step,legs)
def at(t,k): return (t,)+k[1:]
LUNGE=(44,-40,6); DEEP=(54,-36,12); WIDE=(24,-22,15)
G =K(0,(1,-7,7),(-4,30),(-10,-3))                       # chudan: ponta na altura do rosto
A1=K(0,(-3,-9,6),(-95,-30),(30,-16),.30,LUNGE)
A2=K(0,(3.5,-2,6),(86,40),(-30,-4),.26,LUNGE)
A3=K(0,(-3,-5,7),(-105,-2),(38,-10),.32,LUNGE)
moves={
 # 1: kesa-giri, do ombro direito ao quadril esquerdo
 'katana_1':(18,[G,K(4,(3.5,0,4.5),(55,68),(-26,2),-.03,WIDE),K(6,(4,1,4),(108,55),(-36,4),-.05,WIDE),
    K(9,(0,-5,9),(0,-2),(6,-14),.30,LUNGE),K(11,A1[1],A1[2],A1[3],.33,LUNGE),at(13,A1),at(18,G)]),
 # 2: gyaku-kesa, sobe do quadril esquerdo ao ombro direito
 'katana_2':(18,[A1,K(5,(-3,-9,5),(-124,-32),(40,-15),.22,LUNGE),K(9,(0,-5,9),(0,6),(0,-9),.34,LUNGE),
    K(11,A2[1],A2[2],A2[3],.34,LUNGE),at(13,A2),at(18,G)]),
 # 3: yoko-giri, corte horizontal aberto
 'katana_3':(20,[A2,K(5,(4,-5,4),(128,6),(-52,-6),.06,WIDE),K(7,(4,-5,3.5),(136,4),(-56,-6),.04,WIDE),
    K(10,(1,-5,9.5),(4,0),(2,-14),.42,LUNGE),K(12,A3[1],A3[2],(36,-10),.45,LUNGE),at(15,A3),at(20,G)]),
 # 4: estocada (tsuki) seguida do corte de cima (shomen)
 'katana_4':(28,[A3,K(5,(4,-5,3),(-4,2),(-40,-2),.0,WIDE),K(9,(2,-5,8.5),(-3,0),(4,-16),.48,LUNGE),
    K(13,(4,3,4),(-14,96),(-18,8),.18,WIDE),K(15,(4,5,3.5),(-22,128),(-16,14),.14,WIDE),
    K(19,(1,-7,9),(0,-18),(6,-24),.55,DEEP),K(22,(1,-9,6.5),(2,-36),(8,-24),.55,DEEP),at(28,G)]),
 # pesado: iaijutsu - recolhe junto ao quadril, corta num só lance e sacode a lâmina
 'katana_heavy':(34,[G,K(5,(-2.5,-8,5),(-135,-12),(34,-12),-.05,LUNGE),K(10,(-3.5,-8.5,3.5),(-158,-18),(48,-18),-.10,DEEP),
    K(15,(-3.5,-8.5,3.5),(-162,-20),(52,-20),-.12,DEEP),K(16,(-2,-7,8),(-85,-9),(28,-20),.30,DEEP),
    K(18,(2,-4,9),(10,5),(-12,-18),.80,DEEP),K(20,(5,-2,6),(112,20),(-46,-10),.92,DEEP),
    K(25,(5,-2,6),(118,22),(-48,-9),.92,DEEP),K(29,(4,-7,6),(38,-42),(-20,-6),.55,LUNGE),at(34,G)]),
}
# animações do mod "armas" (valem mesmo sem o Souls Moves)
armas={
 'katana_1':moves['katana_1'],'katana_2':moves['katana_2'],'katana_3':moves['katana_3'],
 # agachado + ataque: salto curto com corte pesado em cruz
 'katana_pesado':(20,[G,K(4,(4,4,4),(-20,108),(-18,12),-.05,WIDE),K(7,(4.5,5,3.5),(-24,130),(-18,14),-.06,WIDE),
    K(10,(0,-7,9),(0,-14),(8,-24),.55,DEEP),K(14,(-3,-9,6),(-85,-30),(26,-20),.55,DEEP),at(20,G)]),
}
def flurry():
    """botão direito: seis cortes rápidos, acertos nos ticks 3, 6, 9, 12, 15 e 19"""
    R=((4,1,4),(100,50));  L=((-3,0,5),(-80,50)); RL=((3.5,-5,5),(105,0)); LL=((-3,-5,6),(-105,0))
    LD=((-3,-9,6),(-95,-32)); RD=((4,-8,6),(85,-32))
    key=lambda t,p,y: K(t,p[0],p[1],(y,-8))
    mid=lambda t,e,y=-5: K(t,(0,-5,9),(0,e),(y,-12))
    return (24,[G,key(1.5,R,-30) if False else key(1,R,-30),mid(3,0),key(4,LD,28),mid(6,8),key(7,RL,-32),mid(9,0),
        key(10,LL,34),mid(12,0),key(13,RD,-28),mid(15,-4),key(16,L,22),K(17,(4,4,4),(-20,118),(-8,6)),
        mid(19,-14),key(20,LD,24),at(24,G)])
armas['katana_cortes']=flurry()

def posture(name,out,guard=False):
    E.OUT=out
    h,b=((3,-3,8),(-68,34)) if guard else (G[1],G[2])
    E.build(name,40,[K(0,h,b),K(20,(h[0],h[1]-.3,h[2]),(b[0],b[1]-2)),K(40,h,b)],False,loop=True,full=False)

if __name__=='__main__':
    souls=E.OUT
    for name,(length,keys) in moves.items(): E.build(name,length,keys,False)
    posture('katana_idle',souls); posture('katana_guard',souls,True)
    if len(sys.argv)>1:
        out=os.path.join(sys.argv[1],'src/main/resources/assets/armas/player_animation/')
        E.OUT=out
        for name,(length,keys) in armas.items(): E.build(name,length,keys,False,full=name!='katana_cortes')
        posture('katana_pose',out)
    print('ok')
