import json
# canais: b=corpo inteiro, h=cabeça, ra/la=braços, rl/ll=pernas. p=pitch y=yaw r=roll
N={'b':'body','h':'head','ra':'rightArm','la':'leftArm','rl':'rightLeg','ll':'leftLeg'}
K={'p':'pitch','y':'yaw','r':'roll','b':'bend','X':'x','Y':'y','Z':'z'}
def pose(s):
    o={}
    for part in s.split(';'):
        t=part.split()
        if t:o[N[t[0]]]={K[a[0]]:float(a[1:]) for a in t[1:]}
    return o
ZERO='b p0 y0 r0 X0 Y0 Z0;h p0 y0;ra p0 y0 r0 b0;la p0 y0 r0 b0;rl p0 y0 r0 b0;ll p0 y0 r0 b0'
STANCE='rl p-22 r4 b14;ll p20 r-4 b18;'
def anim(name,length,keys):
    moves=[]
    for tick,ease,s in [(0,'LINEAR',ZERO)]+keys+[(length,'EASEINOUTSINE',ZERO)]:
        for part,v in pose(s).items():moves.append({'tick':tick,'easing':ease,part:v})
    json.dump({'version':3,'name':name,'emote':{'beginTick':0,'endTick':length,'stopTick':length+3,'isLoop':False,'returnTick':0,'degrees':True,'moves':moves}},
        open(f'src/main/resources/assets/soulsmoves/player_animation/{name}.json','w'),indent=1)
def swing(name,length,keys):  # antecipação -> golpe -> continuação -> recuperação
    anim(name,length,[(t,e,STANCE+s) for t,e,s in keys])
S,IN,OUT='EASEINOUTSINE','EASEINCUBIC','EASEOUTCUBIC'
# espada: corte horizontal direita->esquerda
swing('sword_1',14,[(4,OUT,'b y-40 Y-0.08;h y30;ra p-85 y80 r10 b35;la p-30 y-20 r-20 b40'),
 (6,IN,'b y5 p-8 Z-0.15;h y0;ra p-92 y5 r0 b5;la p10 r-25'),(8,OUT,'b y42 p-10;h y-32;ra p-80 y-65 r-10 b15;la p25 r-30'),(11,S,'b y32;ra p-60 y-55 b30')])
# volta com o dorso, de baixo para cima
swing('sword_2',14,[(4,OUT,'b y38 Y-0.14 p-10;h y-28;ra p-25 y-70 r-15 b45;la p-20 r-20'),
 (6,IN,'b y0 p-4 Z-0.15;h y0;ra p-85 y0 r15 b5'),(8,OUT,'b y-42 p6;h y30;ra p-140 y65 r35 b10;la p20 r-35'),(11,S,'b y-30;ra p-120 y60 r30 b25')])
# finalizador: salto curto e corte vertical com as duas mãos
swing('sword_3',20,[(7,OUT,'b p12 Y0.18 y-10;h p-10;ra p-185 y-8 r8 b60;la p-170 y25 r-8 b60;rl p-35 b40'),
 (10,IN,'b p-22 Y-0.28 Z-0.35 y4;h p15;ra p-55 y-14 b0;la p-55 y30 b10;rl p-55 b55;ll p35 b30'),
 (14,OUT,'b p-26 Y-0.3;ra p-30 y-14;la p-30 y28'),(17,S,'b p-12 Y-0.12;ra p-25')])
# pesado da espada: recolhe, segura e estoca
swing('sword_heavy',30,[(10,OUT,'b y-55 Y-0.22 Z0.15;h y48;ra p-55 y55 r20 b100;la p-88 y25 b10'),
 (14,S,'b y-62 Y-0.26 Z0.2;h y55;ra p-50 y62 r22 b112;la p-92 y30'),
 (17,IN,'b y25 p-16 Y-0.28 Z-0.7;h y-22 p8;ra p-92 y-24 r0 b0;la p30 r-45;rl p-65 b55;ll p48 b10'),
 (23,OUT,'b y28 p-18 Y-0.28 Z-0.72;h y-25;ra p-90 y-26;la p35 r-48;rl p-65 b55;ll p48')])
# machado: diagonal pesada, com o peso puxando o corpo
swing('axe_1',22,[(9,OUT,'b y-48 p10 Y-0.05;h y36;ra p-165 y45 r40 b70;la p-100 y35 b65'),
 (12,IN,'b y12 p-18 Y-0.2 Z-0.25;h y-8 p8;ra p-75 y-15 r0 b10;la p-70 y20 b25'),
 (15,OUT,'b y48 p-24 Y-0.3;h y-34 p12;ra p-15 y-55 r-20 b20;la p-20 y-5 b30'),(19,S,'b y30 p-14 Y-0.18;ra p-20 y-35 b30')])
# machado: rachar lenha por cima, com impacto cravado
swing('axe_2',28,[(12,OUT,'b p20 Y0.06 Z0.15;h p-18;ra p-205 y-10 b85;la p-195 y28 b85'),
 (16,IN,'b p-34 Y-0.45 Z-0.35;h p24;ra p-38 y-16 b0;la p-38 y32 b0;rl p-70 b75;ll p30 b55'),
 (22,OUT,'b p-36 Y-0.47 Z-0.35;h p26;ra p-32 y-16;la p-32 y32;rl p-70 b75;ll p30 b55'),(25,S,'b p-14 Y-0.18;ra p-45')])
# machado pesado: giro completo
anim('axe_heavy',36,[(12,OUT,STANCE+'b y-75 Y-0.25;h y55;ra p-75 y95 r25 b30;la p-60 y45 b50'),
 (16,S,STANCE+'b y-85 Y-0.3;h y62;ra p-70 y100 r25 b35'),(19,IN,STANCE+'b y40 Y-0.18;h y0;ra p-90 y35 r55 b0;la p-40 r-70'),
 (23,'LINEAR',STANCE+'b y220;ra p-90 y10 r65 b0;la p-20 r-80'),(27,OUT,STANCE+'b y385 p-18 Y-0.3;h y-20;ra p-45 y-45 r10 b10;la p0 r-40'),
 (32,S,STANCE+'b y368 p-8 Y-0.15;ra p-30 y-30 b25'),(35,S,'b y360;h y0')])
# termina o giro em 360 (visualmente igual a 0) sem desgirar
f='src/main/resources/assets/soulsmoves/player_animation/axe_heavy.json';d=json.load(open(f))
for m in d['emote']['moves']:
    if m['tick']==36 and 'body' in m:m['body']['yaw']=360
json.dump(d,open(f,'w'),indent=1)
# rolamento para a frente (pitch negativo = para a frente)
T='ra p-70 y-20 b95;la p-70 y20 b95;rl p-85 b115;ll p-75 b105;h p30;'
anim('roll',14,[(2,OUT,T+'b p-40 Y-0.35'),(5,'LINEAR',T+'b p-150 Y-0.55'),(8,'LINEAR',T+'b p-260 Y-0.55'),
 (11,OUT,'b p-360 Y-0.3;h p5;ra p-35 r20 b30;la p-35 r-20 b30;rl p-60 b80;ll p20 b60')])
f='src/main/resources/assets/soulsmoves/player_animation/roll.json';d=json.load(open(f))
for m in d['emote']['moves']:
    if m['tick']==14 and 'body' in m:m['body']['pitch']=-360
json.dump(d,open(f,'w'),indent=1)
