#!/usr/bin/env python3
"""Deterministic ORIGINAL UNREVIEWED practice geometry.
No font outline, image, dataset or existing artwork is used as input.
These simplified guides are not certified calligraphy instruction.
"""
from pathlib import Path
import json,math
ROOT=Path(__file__).resolve().parents[1]
PACKS=ROOT/'app/src/main/assets/packs'
LETTERS=[('alif','ا',0),('ba','ب',1),('ta','ت',1),('tha','ث',1),('jim','ج',2),('ha','ح',2),('kha','خ',2),('dal','د',3),('dhal','ذ',3),('ra','ر',3),('zay','ز',3),('sin','س',4),('shin','ش',4),('sad','ص',5),('dad','ض',5),('tah','ط',6),('zah','ظ',6),('ayn','ع',7),('ghayn','غ',7),('fa','ف',8),('qaf','ق',8),('kaf','ك',9),('lam','ل',0),('mim','م',10),('nun','ن',1),('heh','ه',11),('waw','و',12),('ya','ي',1)]
NAMES={letter:name for name,letter,_ in LETTERS}
NON_JOINING=set('ادذرزو')
BASE={'ta':'ba','tha':'ba','ha':'jim','kha':'jim','dhal':'dal','zay':'ra','shin':'sin','dad':'sad','zah':'tah','ghayn':'ayn'}
KUFIC={
'alif':[[(8,2),(8,8)]],
'ba':[[(10,6),(10,8),(3,8),(3,6)]],
'jim':[[(9,4),(4,4),(7,6),(3,8),(3,10),(8,10)]],
'dal':[[(8,3),(10,5),(8,8),(3,8)]],
'ra':[[(9,5),(9,8),(6,10),(3,10)]],
'sin':[[(10,5),(10,8),(8,8),(8,5),(6,5),(6,8),(4,8),(4,6),(2,6),(2,10),(5,10)]],
'sad':[[(10,8),(10,5),(7,5),(5,8),(10,8)],[(5,8),(3,8),(3,10),(1,10),(1,8)]],
'tah':[[(10,8),(10,6),(8,5),(5,5),(3,8),(10,8)],[(7,7),(7,2)]],
'ayn':[[(9,3),(6,3),(4,5),(8,5),(4,8),(4,10),(9,10)]],
'fa':[[(9,6),(9,4),(7,4),(7,6),(9,6),(10,8),(3,8),(3,6)]],
'qaf':[[(9,6),(9,4),(7,4),(7,6),(9,6),(10,8),(9,10),(3,10),(2,8),(2,6)]],
'kaf':[[(10,2),(10,8),(3,8),(3,6)],[(7,3),(5,5),(7,5)]],
'lam':[[(9,2),(9,8),(7,10),(3,10),(2,8)]],
'mim':[[(9,8),(9,6),(6,6),(6,8),(9,8)],[(6,8),(3,8),(3,11)]],
'nun':[[(10,6),(10,9),(8,10),(4,10),(2,8),(2,6)]],
'heh':[[(9,8),(10,6),(8,4),(5,4),(3,6),(4,8),(9,8)]],
'waw':[[(9,7),(9,4),(6,4),(6,7),(9,7),(9,9),(6,10),(3,10)]],
'ya':[[(9,4),(6,4),(6,6),(9,6),(9,9),(7,10),(3,10),(2,8)]],
}
RUQAH={
'alif':[[(8.1,2.8),(7.9,4.4),(7.5,6.4),(7.2,8)]],
'ba':[[(10,6.4),(9.8,7.3),(8.7,8),(6.4,8.15),(3.9,7.9),(2.4,7.2)]],
'jim':[[(9.6,4.8),(8.2,4.5),(6.3,4.9),(7.8,5.8),(5.6,6.8),(3.8,8.6),(4.1,10.1),(6.5,10.4),(9.2,9.6)]],
'dal':[[(8.4,4.3),(9.5,5.7),(8.3,7.5),(6.4,8.2),(3.8,7.9)]],
'ra':[[(8.9,6),(8.6,7.7),(7.3,9),(5.2,9.8),(3.1,9.7)]],
'sin':[[(10.2,6),(9.5,7.7),(8.7,6.5),(7.9,7.9),(6.9,6.7),(5.9,8.1),(4.9,7.1),(3.4,8.3),(3.8,9.8),(5.6,10),(7.2,9.3)]],
'sad':[[(10,7.9),(9.7,5.8),(8.3,5.2),(6.7,6.2),(5.5,7.8),(7.8,8.2),(10,7.9)],[(5.5,7.8),(4.4,8.3),(3.4,9.5),(4.5,10.2),(6.2,9.6)]],
'tah':[[(9.7,8),(9.4,6),(7.8,5.6),(5.3,6.4),(3.3,8),(6.6,8.3),(9.7,8)],[(6.7,7.4),(7,5.2),(7.5,2.5)]],
'ayn':[[(9,4),(7.3,3.7),(5.8,4.5),(7.3,5.5),(5.6,6.6),(4.3,8.5),(4.9,10),(7.1,10.3),(9.1,9.5)]],
'fa':[[(9.1,6.5),(9.3,5),(8.2,4.6),(7.3,5.6),(8.2,6.7),(9.1,6.5),(9.5,7.8),(7.4,8.2),(4.6,8.1),(2.6,7.2)]],
'qaf':[[(9,6.4),(9.2,4.9),(8.1,4.5),(7.2,5.6),(8.2,6.6),(9,6.4),(9.3,8),(7.8,9.8),(5.1,10.2),(3,9.2),(2.8,7.4)]],
'kaf':[[(10.1,3.3),(8.1,5),(6.6,6.2),(8.2,7.3),(9.5,7.8),(6.8,8.2),(3.3,8.1)],[(7.6,3.8),(5.8,5.3)]],
'lam':[[(8.7,2.4),(8.4,5.2),(8.1,7.8),(6.8,9.5),(4.9,10),(3.2,9.1),(3,7.8)]],
'mim':[[(9,7.9),(8.6,6.1),(7,6.1),(6.4,7.4),(8,8),(9,7.9)],[(6.4,7.4),(4.8,8.3),(4.4,10.7)]],
'nun':[[(9.7,6.7),(9.2,8.9),(7.5,10),(5.1,10),(3.1,9.1),(2.6,7.3)]],
'heh':[[(9.1,7.9),(9.4,6.4),(8.4,5.3),(6.5,5.2),(4.8,6.1),(4.7,7.5),(6.2,8.3),(9.1,7.9)]],
'waw':[[(9.1,7.1),(9.4,5.3),(8.3,4.5),(6.8,5.1),(6.9,6.8),(9.1,7.1),(8.5,8.9),(6.2,10),(3.7,10)]],
'ya':[[(9.3,5),(7.5,4.5),(6.1,5.3),(7.4,6.3),(9.2,6.7),(8.6,8.8),(6.7,10.1),(4.1,10),(2.7,8.6)]],
}
DOTS={'ba':[(6,10)],'ta':[(6.7,4.1),(5.1,4.1)],'tha':[(6.7,4.3),(5.1,4.3),(5.9,2.8)],'jim':[(6,8.2)],'kha':[(6.1,2.1)],'dhal':[(7.9,1.8)],'zay':[(8.7,3.7)],'shin':[(8.2,3.4),(6.6,3.4),(7.4,1.9)],'dad':[(7.8,3)],'zah':[(9.8,3)],'ghayn':[(7.8,1.8)],'fa':[(8.1,2.5)],'qaf':[(8.9,2.4),(7.3,2.4)],'nun':[(6.1,4.8)],'ya':[(6.8,11.1),(5.2,11.1)]}
def clone(paths):return [[tuple(p) for p in s] for s in paths]
def curve(points,samples=5):
 if len(points)<3:return points
 out=[];p=[points[0]]+points+[points[-1]]
 for i in range(1,len(p)-2):
  a,b,c,d=p[i-1:i+3]
  for j in range(samples):
   t=j/samples
   out.append(tuple(.5*((2*b[k])+(-a[k]+c[k])*t+(2*a[k]-5*b[k]+4*c[k]-d[k])*t*t+(-a[k]+3*b[k]-3*c[k]+d[k])*t*t*t) for k in (0,1)))
 out.append(points[-1]);return [(round(x,4),round(y,4)) for x,y in out]
def contextual_body(name,script):
 r=script=='ruqah';n=BASE.get(name,name)
 if name in ('ba','ta','tha','nun','ya'):return [[(9.5,5.8),(9,7.3),(7.8,8),(4.4,8),(0,8)]] if r else [[(9,5),(9,8),(0,8)]]
 if n=='jim':return [[(10,4.7),(8.2,4.4),(6.5,4.9),(8,5.8),(5.4,7.1),(3,8),(0,8)]] if r else [[(10,4),(5,4),(8,6),(4,8),(0,8)]]
 if n=='sin':return [[(10,6),(9.3,7.8),(8.5,6.6),(7.7,8),(6.8,6.8),(5.8,8),(3.4,8),(0,8)]] if r else [[(10,5),(10,8),(8,8),(8,5),(6,5),(6,8),(0,8)]]
 if n in ('sad','tah'):
  p=clone((RUQAH if r else KUFIC)[n]);p=[p[0]] if n=='sad' else p
  return p+[[(5.5,7.8),(3,8),(0,8)] if r else [(5,8),(0,8)]]
 if n=='ayn':return [[(9.5,5),(7.5,4.6),(5.9,5.5),(7.1,7.1),(9,7.8),(5.5,8),(0,8)]] if r else [[(10,4),(6,4),(6,6),(10,8),(0,8)]]
 if n in ('fa','qaf'):return [[(9.2,6.3),(9.4,4.8),(8.2,4.4),(7.3,5.5),(8.3,6.6),(9.2,6.3),(9,7.9),(6,8),(0,8)]] if r else [[(10,6),(10,4),(7,4),(7,6),(10,6),(10,8),(0,8)]]
 if n=='kaf':return [[(10,3),(7.5,5.2),(5.7,6.5),(8.7,7.9),(5,8),(0,8)]] if r else [[(10,2),(5,5),(9,8),(0,8)]]
 if n=='lam':return [[(8.7,2.5),(8.4,5.1),(8,7.8),(5,8.1),(0,8)]] if r else [[(9,2),(9,8),(0,8)]]
 if n=='mim':return [[(9,7.9),(8.6,6.1),(7,6.1),(6.4,7.4),(8,8),(9,7.9)],[(6.4,7.4),(4,8.1),(0,8)]] if r else [[(9,8),(9,6),(6,6),(6,8),(9,8)],[(6,8),(0,8)]]
 if n=='heh':return [[(10,7.8),(8.8,5.4),(7.3,4.9),(6.2,6.1),(7.9,7.2),(8.7,8.7),(7.1,9.1),(5.9,7.7),(3,8),(0,8)]] if r else [[(10,8),(8,4),(6,4),(6,6),(9,8),(9,10),(6,10),(6,8),(0,8)]]
 raise ValueError(name)
def letter_geometry(name,script,form='isolated'):
 paths=clone((RUQAH if script=='ruqah' else KUFIC)[BASE.get(name,name)])
 if form in ('initial','medial'):paths=contextual_body(name,script)
 dots=DOTS.get(name,[])
 if form in ('initial','medial'):
  if name=='nun':dots=[(8.8,3.8)]
  elif name=='ya':dots=[(8.5,10),(6.9,10)]
  elif name=='jim':dots=[(6.4,9.6)]
 if script=='ruqah':paths=[curve(p) for p in paths];dots=[(x-.15,y+.1) for x,y in dots]
 # Explicit provisional join meets an actual sampled-body baseline point.
 if form in ('medial','final'):
  crossings=[]
  for path in paths:
   for a,b in zip(path,path[1:]):
    if a[1]==b[1]==8:crossings.extend([a,b])
    elif a[1]!=b[1] and min(a[1],b[1])<=8<=max(a[1],b[1]):
     f=(8-a[1])/(b[1]-a[1]);crossings.append((a[0]+f*(b[0]-a[0]),8))
  entry=max(crossings,key=lambda p:p[0]) if crossings else min((p for path in paths for p in path),key=lambda p:(abs(p[1]-8),-p[0]))
  paths.insert(0,[(12,8),(round((12+entry[0])/2,4),8),entry])
 for x,y in dots:paths.append([(x+.18,y-.18),(x-.18,y+.18)])
 return paths
def letter_roles(name,paths):
 n=len(DOTS.get(name,[]));return ['body']*(len(paths)-n)+['dot']*n
def template(script,identifier,letter,form,paths,*,level=1,family=0,width=12,height=12,roles=None):
 roles=roles if roles is not None else ['body']*len(paths);assert len(paths)==len(roles)
 return {'schema':1,'script':script,'glyphId':f'{script}.{identifier}','letter':letter,'form':form,'unit':1.0,'box':{'w':width,'h':height},'baselineY':8.0,
 'strokes':[{'id':f's{i+1}','order':i+1,'dir':'path','role':roles[i],'points':[[round(x,4),round(y,4)] for x,y in path],'tolerance':.42 if script=='ruqah' else .35,'snapAngles':[] if script=='ruqah' else [0,45,90,135,180,225,270,315]} for i,path in enumerate(paths)],
 'dots':[],'keypoints':{},'ratios':[],'nib':{'angleDeg':35 if script=='ruqah' else 45,'widthUnits':.42 if script=='ruqah' else .5},'tips':{'ar':[],'en':[]},
 'provenance':{'author':'Midad project — original practice geometry','reviewedBy':None,'license':'own','date':'2026-11-16','reviewStatus':'unreviewed'},'level':level,'family':family}
def drills(script):
 shapes=[('dot','◆',[[(6.45,5.55),(5.55,6.45)]]),('horizontal','—',[[(10,6),(2,6)]]),('vertical','│',[[(6,2),(6,10)]]),('diagonal','╲',[[(9,3),(3,9)]]),('corner','┘',[[(9,3),(9,8),(3,8)]]),('circle','○',[[(6+3*math.cos(t*2*math.pi/64),6+3*math.sin(t*2*math.pi/64)) for t in range(65)]]),('zigzag','〰',[[(10,4),(8,8),(6,4),(4,8),(2,4)]])]
 for name,symbol,paths in shapes:
  if script=='ruqah' and name=='zigzag':paths=[curve(p) for p in paths]
  yield template(script,f'drill.{name}',symbol,'drill',paths,level=0,roles=['dot'] if name=='dot' else None)
def connected_form(chars,i):
 right=i>0 and chars[i-1] not in NON_JOINING;left=i<len(chars)-1 and chars[i] not in NON_JOINING
 return 'medial' if right and left else 'final' if right else 'initial' if left else 'isolated'
def word_template(script,name,word):
 paths=[];roles=[];forms=[];anchors=[]
 for i,letter in enumerate(word):
  form=connected_form(word,i);forms.append(form);offset=(len(word)-i-1)*12
  lp=letter_geometry(NAMES[letter],script,form);roles.extend(letter_roles(NAMES[letter],lp))
  _,si,pi=min((abs(y-8)*100+abs(x-6),si,pi) for si,path in enumerate(lp) for pi,(x,y) in enumerate(path))
  lengths=[math.dist(a,b) for a,b in zip(lp[si],lp[si][1:])];fraction=sum(lengths[:pi])/sum(lengths)
  anchors.append({'strokeId':f's{len(paths)+si+1}','fraction':round(fraction,6)})
  paths.extend([[(x+offset,y) for x,y in p] for p in lp])
 result=template(script,f'word.{name}',word,'word',paths,level=3,width=len(word)*12,roles=roles)
 result['composition']={'direction':'rtl','letters':list(word),'forms':forms,'status':'experimental composition; not expert-reviewed'};result['anchors']=anchors
 return result
def build_pack(script):
 result=list(drills(script))
 for name,letter,family in LETTERS:
  forms=['isolated','final'] if letter in NON_JOINING else ['isolated','initial','medial','final']
  for form in forms:
   paths=letter_geometry(name,script,form)
   result.append(template(script,f'{name}.{form}',letter,form,paths,roles=letter_roles(name,paths),level=1 if form=='isolated' else 2,family=family))
 paths=[[(9,2),(8.4,5),(7,8),(4,9),(3,7)],[(4,2.5),(5,5),(7,8)]] if script=='ruqah' else [[(9,2),(9,7),(6,10),(3,10),(3,8)],[(3,2),(5,5),(8,8)]]
 if script=='ruqah':paths=[curve(p) for p in paths]
 result.append(template(script,'lam_alif.ligature','لا','ligature',paths,level=2))
 for name,word in [('qalam','قلم'),('salam','سلام'),('nur','نور'),('midad','مداد')]:result.append(word_template(script,name,word))
 return result
def main():
 PACKS.mkdir(parents=True,exist_ok=True)
 for script,ar,en in [('kufic','الكوفي — أدلة ممارسة','Kufic practice guides'),('ruqah','الرقعة — أدلة تجريبية',"Experimental Ruq'ah practice guides")]:
  folder=PACKS/script;folder.mkdir(exist_ok=True);records=build_pack(script);expected={t['glyphId']+'.json' for t in records}
  for p in folder.glob('*.json'):
   if p.name not in expected and p.name!='pack.json':p.unlink()
  for t in records:(folder/(t['glyphId']+'.json')).write_text(json.dumps(t,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
  manifest={'schema':1,'id':script,'version':1,'titleAr':ar,'titleEn':en,'scripts':[script],'glyphCount':len(records),'minAppVersion':1,'free':True,'reviewStatus':'unreviewed','reviewedBy':None,'contentStatus':'experimental practice guides','templates':[t['glyphId']+'.json' for t in records],'inventory':{'drill':7,'isolated':28,'initial':22,'medial':22,'final':28,'ligature':1,'word':4}}
  (folder/'pack.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n',encoding='utf-8');print(script,len(records),'original unreviewed templates')
 (PACKS/'index.json').write_text(json.dumps({'schema':1,'packs':['kufic/pack.json','ruqah/pack.json']},indent=2)+'\n')
if __name__=='__main__':main()
