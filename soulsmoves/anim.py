#!/usr/bin/env python3
"""Gera as animações (Player Animator) e o Move.java. Rode: python3 anim.py
Canais: b=corpo inteiro (p y r, Y=subir, Z=avanço negativo), h=cabeça, ra/la=braços, rl/ll=pernas,
ri=arma na mão (p negativo estica a lâmina na linha do braço). p=pitch y=yaw r=roll b=dobra (bendy-lib).
Cada pose é um quadro-chave; entre eles usa-se uma curva suave, amostrada a cada tick."""
import json, math, os

NAMES={'b':'body','h':'head','ra':'rightArm','la':'leftArm','rl':'rightLeg','ll':'leftLeg','ri':'rightItem'}
AXES={'p':'pitch','y':'yaw','r':'roll','b':'bend','X':'x','Y':'y','Z':'z'}
REST='b;h;ra p-18;la;rl;ll;ri'
G='rl p-20 r4 b12;ll p18 r-4 b16;'                 # base de guarda
LUNGE='rl p-48 r4 b28;ll p40 r-4 b10;'             # avanço longo
WIDE='rl p-18 r16 b30;ll p14 r-16 b30;'            # base aberta

def parse(s):
    o={}
    for chunk in s.split(';'):
        t=chunk.split()
        if t: o[NAMES[t[0]]]={AXES[a[0]]:float(a[1:]) for a in t[1:]}
    return o

def channels(part):
    if part=='body': return ['pitch','yaw','roll','x','y','z']
    if part in ('head','rightItem'): return ['pitch','yaw','roll']
    return ['pitch','yaw','roll','bend']

def pchip(xs,ys,x):
    """cúbica monotônica: velocidade contínua, sem passar do ponto, para nos extremos"""
    if x<=xs[0]: return ys[0]
    if x>=xs[-1]: return ys[-1]
    n=len(xs); d=[(ys[i+1]-ys[i])/(xs[i+1]-xs[i]) for i in range(n-1)]
    m=[0.0]*n
    for i in range(1,n-1):
        if d[i-1]*d[i]>0:
            w1=2*(xs[i+1]-xs[i])+(xs[i]-xs[i-1]); w2=(xs[i+1]-xs[i])+2*(xs[i]-xs[i-1])
            m[i]=(w1+w2)/(w1/d[i-1]+w2/d[i])
    i=max(k for k in range(n-1) if xs[k]<=x); h=xs[i+1]-xs[i]; t=(x-xs[i])/h
    return (ys[i]*(2*t**3-3*t**2+1)+m[i]*h*(t**3-2*t**2+t)+ys[i+1]*(-2*t**3+3*t**2)+m[i+1]*h*(t**3-t**2))

def sample(length,keys):
    parsed=[(t,parse(s)) for t,s in keys]
    frames=[{} for _ in range(length+1)]
    for part in NAMES.values():
        ks=[(t,p[part]) for t,p in parsed if part in p]
        if not ks: continue
        for ax in channels(part):
            xs=[t for t,_ in ks]; ys=[v.get(ax,0.0) for _,v in ks]
            for t in range(length+1):
                # atraso leve no braço livre e na cabeça (ação sobreposta)
                lag=0.6 if part in ('leftArm','head') and 0<t<length else 0.0
                frames[t].setdefault(part,{})[ax]=pchip(xs,ys,t-lag)
    return frames

def feet_height(pose):
    """altura do pé mais baixo (blocos), para manter os pés no chão sem precisar do bendy-lib"""
    def rot(v,ax,deg):
        a=math.radians(deg); c,s=math.cos(a),math.sin(a); v=list(v)
        i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[ax]
        v[i],v[j]=c*v[i]-s*v[j], s*v[i]+c*v[j]
        return v
    b=pose.get('body',{}); low=9
    for name,px in (('rightLeg',-1.9),('leftLeg',1.9)):
        l=pose.get(name,{})
        for dx in (-2,2):
            for dz in (-2,2):
                v=[dx/16,12/16,dz/16]
                v=rot(rot(rot(v,'x',l.get('pitch',0)),'y',l.get('yaw',0)),'z',l.get('roll',0))
                v=[v[0]+px/16, v[1]+12/16, v[2]]
                v=[-v[0]*.9375, -(v[1]-1.501)*.9375, v[2]*.9375]
                v=[v[0],v[1]-0.7,v[2]]
                v=rot(rot(rot(v,'x',b.get('pitch',0)),'y',b.get('yaw',0)),'z',b.get('roll',0))
                low=min(low,v[1]+0.7)
    return low

def build(length,keys,auto=True,ground=True):
    frames=sample(length,keys)
    if auto:
        head_keyed=any('h ' in s for _,s in keys)
        for f in frames:
            b=f.get('body',{}); yaw=(b.get('yaw',0)+180)%360-180; pitch=b.get('pitch',0)
            spinning=abs(yaw)>100
            if not head_keyed:
                f['head']={'pitch':pitch*0.8,'yaw':0 if spinning else max(-65,min(65,yaw)),'roll':0}
            for leg in ('rightLeg','leftLeg'):
                if leg in f:
                    f[leg]['pitch']+=pitch*0.8
                    if not spinning: f[leg]['yaw']+=yaw*0.6
    if ground:
        for f in frames:
            if 'body' in f: f['body']['y']+= -feet_height(f)
    return frames

def save(name,frames,spin):
    length=len(frames)-1
    moves=[{'tick':t,'easing':'LINEAR',part:{k:round(v,3) for k,v in vals.items()}}
           for t,f in enumerate(frames) for part,vals in f.items()]
    # giros terminam em 360: sem cauda de saída, senão o boneco "desgira"
    json.dump({'version':3,'name':name,'emote':{'beginTick':0,'endTick':length,'stopTick':length if spin else length+4,
        'isLoop':False,'returnTick':0,'degrees':True,'moves':moves}},
        open(f'src/main/resources/assets/soulsmoves/player_animation/{name}.json','w'),separators=(',',':'))

MOVES=[]
def move(name,length,keys,chain,cancel,hits=(),trail=(0,0),dmg=1.0,arc=130,reach=3.4,lunge=0.0,lunge_at=0,
         knock=0.4,lift=0.0,spin=False,auto=True,ground=True,end=None,hop=()):
    # fluidez: tudo um pouco mais rapido e encadeando mais cedo, sem perder o peso
    esc=0.82
    length=max(6,round(length*esc))
    keys=[(round(t*esc),pose) for t,pose in keys]
    chain=max(3,round(chain*esc)-1); cancel=max(3,round(cancel*esc)-1)
    hits=tuple(max(1,round(h*esc)) for h in hits)
    trail=(round(trail[0]*esc),round(trail[1]*esc))
    lunge_at=round(lunge_at*esc)
    hop=[(round(t*esc),h) for t,h in hop]
    end=end or REST
    if spin: end=end.replace('b;','b y360;',1)
    frames=build(length,keys+[(length,end)],auto,ground)
    # poses mais expressivas: tronco gira mais, braco do golpe abre mais o arco,
    # braco livre contra-balanca e pernas abrem a base no impacto
    for i,f in enumerate(frames):
        fase=i/max(1,length)
        forca=math.sin(math.pi*fase)
        b=f.get('body',{})
        if abs(b.get('yaw',0))<180: b['yaw']=b.get('yaw',0)*1.18
        b['pitch']=b.get('pitch',0)*1.15
        ra=f.get('rightArm',{})
        ra['pitch']=ra.get('pitch',0)-10*forca
        ra['yaw']=ra.get('yaw',0)*1.12
        la=f.get('leftArm',{})
        la['pitch']=la.get('pitch',0)+14*forca
        la['roll']=la.get('roll',0)-10*forca
        for leg,sign in (('rightLeg',1),('leftLeg',-1)):
            l=f.get(leg,{})
            l['roll']=l.get('roll',0)+sign*5*forca
    # pegada natural: a arma gira no pulso durante o golpe em vez de ficar travada no cabo
    for i,f in enumerate(frames):
        ri=f.setdefault('rightItem',{'pitch':0,'yaw':0,'roll':0})
        fase=i/max(1,length)
        ri['roll']=ri.get('roll',0)+28*math.sin(math.pi*fase)
        ri['yaw']=ri.get('yaw',0)-14*math.sin(math.pi*fase)
    for t,h in hop:  # (tick, altura) somado depois de apoiar os pés
        frames[t]['body']['y']+=h
    MOVES.append(dict(name=name,length=length,chain=chain,cancel=cancel,hits=list(hits),trail=trail,dmg=dmg,arc=arc,
        reach=reach,lunge=lunge,lunge_at=lunge_at,knock=knock,lift=lift,spin=spin,frames=frames))
    save(name,frames,spin)

def arc_hop(a,b,h):
    return [(t,h*math.sin(math.pi*(t-a)/(b-a))) for t in range(a,b+1)]

# ---------------- ESPADA: combo de 5 golpes ----------------
# 1: corte horizontal, direita -> esquerda
F1='b y48 p-10 Z-0.2;ra p-82 y-70 r-10 b10;ri p-75;la p25 r-35 b30;'+G
move('sword_1',17,[(0,REST),
    (3,'b y-48 p4;ra p-88 y92 r10 b40;ri p-45;la p-60 y-25 r-10 b55;'+G),
    (6,'b y2 p-9 Z-0.18;ra p-92 y8 b0;ri p-85;la p0 r-25 b30;'+LUNGE),
    (9,F1),(12,'b y40 p-7 Z-0.15;ra p-62 y-65 b30;ri p-60;la p15 r-25 b30;'+G)],
    chain=10,cancel=9,hits=(6,),trail=(4,9),dmg=1.0,arc=140,lunge=0.28,lunge_at=4)
# 2: volta de revés, subindo
F2='b y-48 p5 Z-0.25;ra p-138 y72 r30 b10;ri p-80;la p30 r-45 b20;'+G
move('sword_2',17,[(0,F1),
    (3,'b y55 p-14;ra p-30 y-62 r-15 b55;ri p-55;la p-35 r-20 b50;'+WIDE),
    (6,'b y-2 p-5 Z-0.2;ra p-90 y4 r15 b0;ri p-85;la p0 r-30;'+LUNGE),
    (9,F2),(12,'b y-38 p3 Z-0.2;ra p-118 y66 r28 b30;ri p-55;la p15 r-30;'+G)],
    chain=10,cancel=9,hits=(6,),trail=(4,9),dmg=1.05,arc=140,lunge=0.28,lunge_at=4)
# 3: diagonal por cima
F3='b y38 p-24 Z-0.3;ra p-22 y-48 r-20 b10;ri p-70;la p35 r-30 b20;'+LUNGE
move('sword_3',19,[(0,F2),
    (4,'b y-38 p14;ra p-170 y38 r28 b70;ri p-20;la p-85 y15 r-20 b50;'+G),
    (7,'b y8 p-14 Z-0.25;ra p-88 y-8 b0;ri p-85;la p-25 r-30;'+LUNGE),
    (10,F3),(14,'b y32 p-18 Z-0.28;ra p-24 y-42 b30;ri p-55;la p25 r-25;'+LUNGE)],
    chain=12,cancel=10,hits=(7,),trail=(5,10),dmg=1.15,arc=110,lunge=0.35,lunge_at=5)
# 4: giro completo com a lâmina estendida
F4='b y360 p-8;ra p-82 y-45 b10;ri p-80;la p5 r-55 b15;'+G
move('sword_4',22,[(0,F3),
    (4,'b y-70 p-8;ra p-80 y100 r15 b35;ri p-55;la p-55 y30 b50;'+WIDE),
    (7,'b y40 p-6;ra p-90 y60 b0;ri p-85;la p-20 r-65;'+WIDE),
    (10,'b y200 p-6;ra p-92 y35 b0;ri p-90;la p-10 r-80;'+WIDE),
    (13,'b y345 p-10;ra p-85 y-25 b5;ri p-85;la p0 r-60;'+G),
    (16,F4)],
    chain=15,cancel=13,hits=(9,),trail=(5,14),dmg=1.25,arc=360,lunge=0.3,lunge_at=6,knock=0.6,spin=True,
    hop=arc_hop(5,13,0.16))
# 5: finalizador, salto e corte vertical com as duas mãos
move('sword_5',28,[(0,F4.replace('y360','y0')),
    (4,'b p8;ra p-110 y-5 b60;ri p-40;la p-105 y25 b60;'+WIDE),
    (9,'b p18 y-8;ra p-198 y-10 b55;ri p-25;la p-190 y28 b55;rl p-45 b65;ll p5 b50'),
    (12,'b p-2;ra p-135 y-14 b10;ri p-75;la p-135 y30 b10;rl p-55 b50;ll p25 b25'),
    (14,'b p-30 Z-0.45;ra p-42 y-16 b0;ri p-60;la p-42 y32 b0;rl p-68 b70;ll p42 b40'),
    (20,'b p-33 Z-0.47;ra p-34 y-16;ri p-55;la p-34 y32;rl p-68 b72;ll p42 b42'),
    (24,'b p-10 Z-0.2;ra p-40 b20;ri p-40;la p-20;'+G)],
    chain=23,cancel=17,hits=(14,),trail=(10,16),dmg=1.75,arc=90,reach=3.8,lunge=0.55,lunge_at=7,knock=0.9,
    hop=arc_hop(6,13,0.5))
# pesado: recolhe, carrega e estoca
HV='b y32 p-20 Z-0.6;ra p-91 y-30 b0;ri p-90;la p40 r-48;'+LUNGE
move('sword_heavy',30,[(0,REST),
    (7,'b y-55 p3 Z0.1;ra p-62 y58 r20 b95;ri p-65;la p-90 y25 b15;'+WIDE),
    (13,'b y-68 p6 Z0.18;ra p-52 y68 r24 b115;ri p-60;la p-96 y32 b5;'+WIDE),
    (16,HV),(22,'b y34 p-22 Z-0.62;ra p-88 y-32;ri p-90;la p44 r-52;'+LUNGE),
    (26,'b y15 p-8 Z-0.25;ra p-55 b35;ri p-45;la p10;'+G)],
    chain=19,cancel=20,hits=(13,16,18),trail=(13,19),dmg=2.0,arc=110,reach=4.6,lunge=0.85,lunge_at=13,knock=1.0)
# continuação do pesado (aperte R de novo): corte ascendente que lança o alvo
move('sword_launch',24,[(0,HV),
    (5,'b y45 p-26;ra p-8 y-45 b25;ri p-75;la p-30 r-30;rl p-55 b70;ll p35 b60'),
    (9,'b y0 p0 Z-0.2;ra p-105 y0 b0;ri p-85;la p10 r-40;'+G),
    (12,'b y-30 p16 Z-0.2;ra p-188 y30 r15 b10;ri p-60;la p30 r-50;rl p-35 b40;ll p10 b20'),
    (18,'b y-22 p8;ra p-170 y30 b35;ri p-35;la p15 r-30;'+G)],
    chain=17,cancel=14,hits=(9,),trail=(6,13),dmg=1.5,arc=100,lunge=0.25,lunge_at=6,knock=0.15,lift=0.62,
    hop=arc_hop(7,17,0.28))
# corrida: investida deslizando com corte largo
move('sword_run',23,[(0,'b p-18;ra p30 y20 b20;ri p-60;la p-40;'+LUNGE),
    (5,'b y-60 p-22;ra p-40 y105 r20 b30;ri p-70;la p-70 y-20 b40;rl p-55 b55;ll p45 b20'),
    (9,'b y5 p-22 Z-0.3;ra p-80 y15 b0;ri p-90;la p10 r-45;rl p-62 b45;ll p55 b15'),
    (13,'b y65 p-18 Z-0.3;ra p-92 y-75 b0;ri p-80;la p35 r-55;rl p-62 b45;ll p55 b15'),
    (18,'b y45 p-10;ra p-65 y-60 b30;ri p-55;la p15 r-25;'+G)],
    chain=16,cancel=14,hits=(9,),trail=(6,13),dmg=1.4,arc=150,reach=3.8,lunge=1.0,lunge_at=3,knock=0.7)
# depois do rolamento: subida rápida
move('sword_roll',19,[(0,'b p-30;ra p-10 y-30 b60;ri p-40;la p-30 b40;rl p-60 b80;ll p25 b60'),
    (3,'b y45 p-28;ra p5 y-40 b30;ri p-80;la p-40 r-20;rl p-60 b75;ll p35 b55'),
    (7,'b y-5 p-4 Z-0.25;ra p-100 y8 b0;ri p-85;la p10 r-35;'+LUNGE),
    (10,'b y-40 p10 Z-0.25;ra p-165 y45 r20 b10;ri p-65;la p30 r-45;'+G)],
    chain=11,cancel=10,hits=(7,),trail=(4,11),dmg=1.2,arc=110,lunge=0.4,lunge_at=4,lift=0.25)

# ---------------- MACHADO: combo de 4 golpes pesados ----------------
A1='b y52 p-24 Z-0.25;ra p-12 y-60 r-22 b15;ri p-75;la p-15 y-5 b30;'+LUNGE
move('axe_1',25,[(0,REST),
    (5,'b y-35 p8;ra p-140 y50 r35 b60;ri p-30;la p-100 y30 b60;'+WIDE),
    (9,'b y-55 p14;ra p-170 y48 r42 b75;ri p-20;la p-115 y38 b70;'+WIDE),
    (12,'b y10 p-16 Z-0.25;ra p-78 y-14 r0 b0;ri p-85;la p-68 y22 b20;'+LUNGE),
    (15,A1),(19,'b y42 p-18 Z-0.22;ra p-16 y-48 b35;ri p-55;la p-15 b35;'+LUNGE)],
    chain=18,cancel=16,hits=(12,),trail=(10,15),dmg=1.15,arc=120,lunge=0.3,lunge_at=10,knock=0.6)
A2='b y-58 p-5 Z-0.2;ra p-95 y88 r20 b10;ri p-80;la p15 r-40 b25;'+G
move('axe_2',25,[(0,A1),
    (6,'b y68 p-14;ra p-60 y-82 r-10 b50;ri p-55;la p-55 y-20 b60;'+WIDE),
    (11,'b y-4 p-10 Z-0.22;ra p-92 y6 b0;ri p-88;la p-20 r-35;'+LUNGE),
    (15,A2),(19,'b y-45 p-4 Z-0.18;ra p-80 y75 b35;ri p-55;la p5 r-25;'+G)],
    chain=17,cancel=15,hits=(11,),trail=(8,15),dmg=1.2,arc=150,lunge=0.3,lunge_at=9,knock=0.6)
A3='b y30 p18 Z-0.2;ra p-192 y-30 r-15 b15;ri p-65;la p25 r-45;rl p-30 b20;ll p18 b15'
move('axe_3',27,[(0,A2),
    (7,'b y-48 p-30;ra p10 y45 r25 b35;ri p-70;la p-30 r-25 b50;rl p-55 b75;ll p30 b65'),
    (12,'b y-2 p-2 Z-0.2;ra p-100 y2 b0;ri p-88;la p0 r-40;'+LUNGE),
    (16,A3),(20,'b y25 p12;ra p-180 y-25 b40;ri p-40;la p10 r-30;'+G)],
    chain=19,cancel=17,hits=(12,),trail=(9,16),dmg=1.35,arc=110,lunge=0.3,lunge_at=10,knock=0.4,lift=0.4,
    hop=arc_hop(11,19,0.18))
move('axe_4',34,[(0,A3),
    (6,'b p14;ra p-180 y-8 b60;ri p-30;la p-175 y28 b60;'+WIDE),
    (12,'b p26 Z0.15;ra p-215 y-10 b90;ri p-20;la p-205 y28 b90;'+WIDE),
    (14,'b p4;ra p-145 y-14 b20;ri p-70;la p-145 y30 b20;'+G),
    (17,'b p-40 Z-0.4;ra p-36 y-18 b0;ri p-60;la p-36 y34 b0;rl p-72 r8 b80;ll p40 r-8 b55'),
    (25,'b p-43 Z-0.42;ra p-28 y-18;ri p-55;la p-28 y34;rl p-72 r8 b82;ll p40 r-8 b57'),
    (30,'b p-14 Z-0.2;ra p-40 b25;ri p-40;la p-25 b20;'+G)],
    chain=28,cancel=22,hits=(17,),trail=(13,19),dmg=1.9,arc=90,reach=3.9,lunge=0.45,lunge_at=13,knock=1.1,
    hop=arc_hop(8,16,0.25))
# pesado: ciclone de dois giros
move('axe_heavy',44,[(0,REST),
    (8,'b y-65 p-6;ra p-75 y100 r25 b40;ri p-60;la p-60 y45 b55;'+WIDE),
    (14,'b y-88 p-10;ra p-68 y108 r28 b45;ri p-60;la p-65 y50 b60;'+WIDE),
    (18,'b y60 p-8;ra p-92 y50 r20 b0;ri p-88;la p-30 r-70;'+WIDE),
    (23,'b y290 p-8;ra p-92 y20 r25 b0;ri p-90;la p-20 r-85;'+WIDE),
    (28,'b y560 p-8;ra p-95 y15 r25 b0;ri p-90;la p-20 r-85;'+WIDE),
    (33,'b y725 p-22;ra p-45 y-50 b10;ri p-80;la p0 r-40;'+LUNGE),
    (38,'b y722 p-14;ra p-35 y-38 b25;ri p-50;la p-5 r-20;'+G)],
    chain=37,cancel=34,hits=(20,29),trail=(16,33),dmg=1.5,arc=360,reach=3.9,lunge=0.35,lunge_at=18,knock=1.0,
    spin=True,end=REST.replace('b;','b y360;'))
move('axe_run',31,[(0,'b p-18;ra p30 y20 b20;ri p-60;la p-40;'+LUNGE),
    (6,'b p12;ra p-160 y12 b55;ri p-30;la p-150 y18 b55;rl p-55 b70;ll p20 b45'),
    (11,'b p22 y-15;ra p-212 y8 b85;ri p-20;la p-200 y20 b85;rl p-65 b90;ll p-10 b80'),
    (15,'b p-38 Z-0.4;ra p-40 y-16 b0;ri p-60;la p-40 y32;rl p-70 b75;ll p42 b45'),
    (23,'b p-40 Z-0.4;ra p-32 y-16;ri p-55;la p-32 y32;rl p-70 b77;ll p42 b47'),
    (27,'b p-14 Z-0.15;ra p-40 b20;ri p-40;la p-20;'+G)],
    chain=26,cancel=20,hits=(15,),trail=(11,17),dmg=1.8,arc=120,reach=3.8,lunge=0.85,lunge_at=5,knock=1.1,
    hop=arc_hop(4,14,0.8))
move('axe_roll',23,[(0,'b p-30;ra p-10 y-30 b60;ri p-40;la p-30 b40;rl p-60 b80;ll p25 b60'),
    (5,'b y-70 p-28;ra p-35 y100 b20;ri p-80;la p-60 b50;rl p-55 b70;ll p40 b50'),
    (9,'b y0 p-26 Z-0.2;ra p-55 y10 b0;ri p-90;la p-10 r-45;'+LUNGE),
    (13,'b y68 p-22 Z-0.2;ra p-65 y-75 b0;ri p-80;la p20 r-55;'+LUNGE),
    (18,'b y45 p-10;ra p-50 y-55 b30;ri p-50;la p5;'+G)],
    chain=17,cancel=15,hits=(9,),trail=(6,13),dmg=1.25,arc=160,lunge=0.35,lunge_at=6,knock=0.7)

# ---------------- AÉREOS (espada e machado) ----------------
AIR='b p14;ra p-200 y-10 b60;ri p-30;la p-192 y28 b60;rl p-60 b85;ll p5 b70'
SLAM='b p-36 Z-0.25;ra p-34 y-16 b0;ri p-60;la p-34 y32 b0;rl p-70 r10 b85;ll p42 r-10 b65'
for w,extra in (('sword',dict(dmg=1.6,reach=3.2,knock=0.8)),('axe',dict(dmg=2.0,reach=3.8,knock=1.1))):
    move(w+'_air',50,[(0,REST),(4,AIR),(49,AIR)],chain=50,cancel=50,arc=360,trail=(4,50),ground=False,end=AIR,**extra)
    move(w+'_land',20,[(0,AIR),(2,SLAM),(11,SLAM),(15,'b p-14;ra p-40 b25;ri p-40;la p-20;'+G)],
        chain=15,cancel=11,hits=(1,),trail=(0,3),arc=360,**extra)

# ---------------- ESQUIVAS ----------------
TUCK='ra p-70 y-20 b95;la p-70 y20 b95;rl p-85 b115;ll p-75 b105;h p30;ri p-40;'
move('roll',15,[(0,REST),(2,TUCK+'b p-45 Y-0.3'),(5,TUCK+'b p-155 Y-0.15'),(9,TUCK+'b p-280 Y-0.25'),
    (12,'b p-350 Y-0.3;h p10;ra p-35 r20 b30;la p-35 r-20 b30;rl p-60 b80;ll p20 b60;ri p-30')],
    chain=11,cancel=12,dmg=0,auto=False,ground=False,spin=True,end='b p-360;h;ra p-18;la;rl;ll;ri')
move('backstep',13,[(0,REST),
    (3,'b p14;ra p-55 y35 b35;ri p-50;la p-45 r-45 b30;rl p-50 b60;ll p-5 b45'),
    (7,'b p6;ra p-40 y30 b30;ri p-40;la p-30 r-35;rl p-30 b30;ll p30 b20'),
    (10,'b p-10;ra p-30 b30;ri p-25;la p-15;rl p-30 b50;ll p25 b45')],
    chain=9,cancel=10,dmg=0,hop=arc_hop(0,9,0.25))

def java():
    rows=[]
    for m in MOVES:
        hits=', '.join(map(str,m['hits']))
        rows.append(f"    {m['name'].upper()}({m['length']}, {m['chain']}, {m['cancel']}, {m['trail'][0]}, {m['trail'][1]}, "
            f"{m['dmg']:.2f}F, {m['arc']}, {m['reach']}, {m['lunge']}, {m['lunge_at']}, {m['knock']}, {m['lift']}, "
            f"{'true' if m['spin'] else 'false'}, new int[]{{{hits}}})")
    src='''package dev.souls.moves;

/** GERADO por anim.py (edite lá). Tempos em ticks (20 = 1 s). */
public enum Move {
'''+',\n'.join(rows)+''';

    public final int length, chain, cancel, trailStart, trailEnd, arc, lungeAt;
    public final float damage;
    public final double reach, lunge, knockback, lift;
    public final boolean spin;
    public final int[] hits;

    Move(int length, int chain, int cancel, int trailStart, int trailEnd, float damage, int arc, double reach,
         double lunge, int lungeAt, double knockback, double lift, boolean spin, int[] hits) {
        this.length = length; this.chain = chain; this.cancel = cancel;
        this.trailStart = trailStart; this.trailEnd = trailEnd; this.damage = damage; this.arc = arc;
        this.reach = reach; this.lunge = lunge; this.lungeAt = lungeAt; this.knockback = knockback;
        this.lift = lift; this.spin = spin; this.hits = hits;
    }

    public boolean isDodge() { return this == ROLL || this == BACKSTEP; }
    public boolean isAir() { return this == SWORD_AIR || this == AXE_AIR; }
    public boolean isLand() { return this == SWORD_LAND || this == AXE_LAND; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}
'''
    open('src/main/java/dev/souls/moves/Move.java','w').write(src)
java()
