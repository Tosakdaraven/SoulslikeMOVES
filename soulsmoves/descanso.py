#!/usr/bin/env python3
"""Pose da espada longa apoiada no ombro (mod "armas"). Rode: python3 descanso.py <pasta_do_mod_armas>
Só o braço direito é animado: o esquerdo e as pernas seguem o andar e a corrida do jogo."""
import json, os, sys
import espada_longa as E

E.OUT=os.path.join(sys.argv[1],'src/main/resources/assets/armas/player_animation/')
def k(t,dy,de): return (t,(6,-4+dy,8.5),(179,39+de),(0,0),0.0,(0,0,0))
E.build('descanso_longa',40,[k(0,0,0),k(20,-.25,-.8),k(40,0,0)],True,loop=True,full=False)
f=E.OUT+'descanso_longa.json'; d=json.load(open(f))
d['emote']['moves']=[m for m in d['emote']['moves'] if 'leftArm' not in m]
json.dump(d,open(f,'w'),separators=(',',':'))
print('ok')
