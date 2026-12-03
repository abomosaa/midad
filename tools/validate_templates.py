#!/usr/bin/env python3
"""Strict offline JSON Schema, inventory, roles and geometric validation.
Uses jsonschema if installed, else a strict bundled validator for this schema's
vocabulary. No network or pip install is required; unsupported keywords fail.
"""
from pathlib import Path
from collections import Counter
import argparse,copy,json,math,re,sys
ROOT=Path(__file__).resolve().parents[1]
SCHEMA_PATH=ROOT/'schema/glyph-template.schema.json'
PACKS_PATH=ROOT/'app/src/main/assets/packs'
ALPHABET=set('ابتثجحخدذرزسشصضطظعغفقكلمنهوي')
NON_JOINING=set('ادذرزو')
INVENTORY={'drill':7,'isolated':28,'initial':22,'medial':22,'final':28,'ligature':1,'word':4}
DOT_COUNTS={'ب':1,'ت':2,'ث':3,'ج':1,'خ':1,'ذ':1,'ز':1,'ش':3,'ض':1,'ظ':1,'غ':1,'ف':1,'ق':2,'ن':1,'ي':2}
class Invalid(ValueError):pass
def require(condition,message):
 if not condition:raise Invalid(message)
def unique_object(pairs):
 result={}
 for key,value in pairs:
  require(key not in result,f'Duplicate JSON key: {key}');result[key]=value
 return result
def load_json(path):
 return json.loads(path.read_text(encoding='utf-8'),object_pairs_hook=unique_object,parse_constant=lambda x:(_ for _ in ()).throw(Invalid(f'Nonfinite JSON number:{x}')))
def finite(x):return isinstance(x,(int,float)) and not isinstance(x,bool) and math.isfinite(x)
def schema_validate(instance,schema,root_schema=None,path='$',*,force_fallback=False):
 if root_schema is None and not force_fallback:
  try:from jsonschema import Draft202012Validator
  except ImportError:pass
  else:
   Draft202012Validator.check_schema(schema);errors=sorted(Draft202012Validator(schema).iter_errors(instance),key=lambda e:str(e.path))
   require(not errors,'; '.join(f'{list(e.path)}:{e.message}' for e in errors[:3]));return
 root_schema=root_schema or schema
 known={'$schema','$id','title','$defs','$ref','type','const','enum','required','properties','additionalProperties','minLength','maxLength','pattern','minimum','maximum','exclusiveMinimum','exclusiveMaximum','minItems','maxItems','uniqueItems','items'}
 require(not set(schema)-known,f'Unsupported schema keys:{set(schema)-known}')
 if '$ref' in schema:
  ref=schema['$ref'];require(ref.startswith('#/'),f'External schema reference denied:{ref}');target=root_schema
  for component in ref[2:].split('/'):target=target[component.replace('~1','/').replace('~0','~')]
  return schema_validate(instance,target,root_schema,path,force_fallback=True)
 if 'const' in schema:require(instance==schema['const'] and type(instance) is type(schema['const']),f'{path}:const mismatch')
 if 'enum' in schema:require(instance in schema['enum'],f'{path}:enum mismatch')
 types=schema.get('type',[]);types=[types] if isinstance(types,str) else types
 matches={'object':isinstance(instance,dict),'array':isinstance(instance,list),'number':finite(instance),'integer':isinstance(instance,int) and not isinstance(instance,bool),'string':isinstance(instance,str),'null':instance is None,'boolean':isinstance(instance,bool)}
 require(not types or any(matches[t] for t in types),f'{path}:expected {types}')
 if isinstance(instance,dict):
  require(set(schema.get('required',[]))<=set(instance),f'{path}:missing required properties');props=schema.get('properties',{});extra=schema.get('additionalProperties',True)
  for key,value in instance.items():
   if key in props:schema_validate(value,props[key],root_schema,f'{path}.{key}',force_fallback=True)
   elif isinstance(extra,dict):schema_validate(value,extra,root_schema,f'{path}.{key}',force_fallback=True)
   else:require(extra is not False,f'{path}:extra property {key}')
 if isinstance(instance,list):
  require(len(instance)>=schema.get('minItems',0),f'{path}:too few items');require(len(instance)<=schema.get('maxItems',math.inf),f'{path}:too many items')
  if schema.get('uniqueItems'):require(len({json.dumps(x,sort_keys=True) for x in instance})==len(instance),f'{path}:duplicate item')
  for i,value in enumerate(instance):schema_validate(value,schema.get('items',{}),root_schema,f'{path}[{i}]',force_fallback=True)
 if isinstance(instance,str):
  require(len(instance)>=schema.get('minLength',0),f'{path}:string too short');require(len(instance)<=schema.get('maxLength',math.inf),f'{path}:string too long')
  if 'pattern' in schema:require(re.search(schema['pattern'],instance),f'{path}:pattern mismatch')
 if finite(instance):
  for key,test in [('minimum',lambda a,b:a>=b),('maximum',lambda a,b:a<=b),('exclusiveMinimum',lambda a,b:a>b),('exclusiveMaximum',lambda a,b:a<b)]:
   if key in schema:require(test(instance,schema[key]),f'{path}:{key} violation')
def validate_template(t,schema,*,force_fallback=False):
 schema_validate(t,schema,force_fallback=force_fallback);gid=t['glyphId'];script=t['script'];form=t['form']
 require(gid.startswith(script+'.'),f'{gid}:script/ID mismatch');require(0<=t['baselineY']<=t['box']['h'],f'{gid}:baseline outside box')
 require(t['level']=={'drill':0,'isolated':1,'initial':2,'medial':2,'final':2,'ligature':2,'word':3}[form],f'{gid}:incorrect curriculum level')
 strokes=t['strokes'];require([s['order'] for s in strokes]==list(range(1,len(strokes)+1)),f'{gid}:stroke order not contiguous');require(len({s['id'] for s in strokes})==len(strokes),f'{gid}:duplicate stroke ID')
 for s in strokes:
  require(any(p!=s['points'][0] for p in s['points'][1:]),f'{gid}:zero-length stroke')
  for x,y in s['points']:
   require(finite(x) and finite(y),f'{gid}:nonfinite point');require(0<=x<=t['box']['w'] and 0<=y<=t['box']['h'],f'{gid}:point {(x,y)} outside box')
  if s['role']=='dot':require(sum(math.dist(a,b) for a,b in zip(s['points'],s['points'][1:]))<=2,f'{gid}:dot too long')
 require(not t['dots'],f'{gid}:dots must be scored once,not two representations')
 expected_dots=(1 if gid.endswith('.drill.dot') else 0) if form=='drill' else sum(DOT_COUNTS.get(c,0) for c in t['letter'])
 require(sum(s['role']=='dot' for s in strokes)==expected_dots,f'{gid}:required scored dot count mismatch')
 p=t['provenance'];require(p['reviewStatus']=='unreviewed' and p['reviewedBy'] is None,f'{gid}:generated pack must not claim review')
 if form in ('isolated','initial','medial','final'):
  require(t['letter'] in ALPHABET,f'{gid}:invalid Arabic letter');require(not(t['letter'] in NON_JOINING and form in ('initial','medial')),f'{gid}:illegal joining form')
 if form=='word':
  c=t.get('composition');require(c is not None,f'{gid}:missing composition');letters,forms=c['letters'],c['forms']
  require(''.join(letters)==t['letter'] and len(letters)==len(forms),f'{gid}:word letters mismatch');anchors=t.get('anchors',[])
  require(len(anchors)==len(letters),f'{gid}:one baseline anchor required perletter');require(len({a['strokeId'] for a in anchors})==len(anchors),f'{gid}:duplicate anchorstroke');require(all(a['strokeId'] in {s['id'] for s in strokes} for a in anchors),f'{gid}:unknown anchorstroke')
  for i,letter in enumerate(letters):
   right=i>0 and letters[i-1] not in NON_JOINING;left=i<len(letters)-1 and letter not in NON_JOINING;expected='medial' if right and left else 'final' if right else 'initial' if left else 'isolated'
   require(forms[i]==expected,f'{gid}:incorrect RTL joining')
def validate_packs(path=PACKS_PATH,*,force_fallback=False):
 schema=load_json(SCHEMA_PATH);index=load_json(path/'index.json');require(index=={'schema':1,'packs':['kufic/pack.json','ruqah/pack.json']},'Index must list both script manifests');seen=set();all_templates=[]
 for script in ('kufic','ruqah'):
  folder=path/script;m=load_json(folder/'pack.json');require(m['id']==script and m['scripts']==[script],f'{script}:manifest script mismatch');require(m['free'] is True,f'{script}:pack must be free');require(m['reviewStatus']=='unreviewed' and m['reviewedBy'] is None,f'{script}:false reviewclaim');names=m['templates']
  require(len(set(names))==len(names),f'{script}:duplicate manifest entry');require(len(names)==m['glyphCount']==sum(INVENTORY.values()),f'{script}:glyphCount mismatch');require(set(names)=={p.name for p in folder.glob('*.json') if p.name!='pack.json'},f'{script}:missing/orphan JSON');templates=[]
  for name in names:
   require(Path(name).name==name and name.endswith('.json'),f'{script}:unsafe path');t=load_json(folder/name);validate_template(t,schema,force_fallback=force_fallback)
   require(t['script']==script,f'{name}:wrong script');require(name==t['glyphId']+'.json',f'{name}:filename/ID mismatch');require(t['glyphId'] not in seen,f'{name}:duplicate ID');seen.add(t['glyphId']);templates.append(t)
  require(dict(Counter(t['form'] for t in templates))==INVENTORY==m['inventory'],f'{script}:inventory mismatch')
  for form in ('isolated','initial','medial','final'):
   actual=[t['letter'] for t in templates if t['form']==form];expected=ALPHABET-NON_JOINING if form in ('initial','medial') else ALPHABET
   require(set(actual)==expected and len(actual)==len(expected),f'{script}:missing/duplicate {form} letter')
  all_templates.extend(templates)
 for letter in ALPHABET:
  variants=[t for t in all_templates if t['letter']==letter and t['form']=='isolated'];require([s['points'] for s in variants[0]['strokes']]!=[s['points'] for s in variants[1]['strokes']],f'{letter}:identical geometry across scripts')
 print(f'PASS:{len(all_templates)} templates;schema,exact inventories,finitegeometry,RTL joins,roles,anchors,unreviewed provenance');return all_templates
def self_test():
 schema=load_json(SCHEMA_PATH);fixtures=validate_packs(force_fallback=True);base=next(t for t in fixtures if t['glyphId']=='kufic.ba.isolated')
 mutations=[('missingkey',lambda t:t.pop('box')),('unknownproperty',lambda t:t.update(fake=True)),('badscript',lambda t:t.update(script='naskh')),('outofbounds',lambda t:t['strokes'][0]['points'].__setitem__(0,[99,2])),('emptystroke',lambda t:t['strokes'][0].update(points=[])),('badorder',lambda t:t['strokes'][0].update(order=4)),('zerotolerance',lambda t:t['strokes'][0].update(tolerance=0)),('falseexpert',lambda t:t['provenance'].update(reviewedBy='Invented reviewer')),('duplicatedot',lambda t:t.update(dots=[{'x':6,'y':10,'r':.5}])),('NaN',lambda t:t['strokes'][0]['points'].__setitem__(0,[float('nan'),2])),('wronglevel',lambda t:t.update(level=3)),('badconsttype',lambda t:t.update(schema=True)),('missingrole',lambda t:t['strokes'][0].pop('role')),('badrole',lambda t:t['strokes'][0].update(role='decoration')),('hidden dot',lambda t:t['strokes'][-1].update(role='body'))]
 word=next(t for t in fixtures if t['glyphId']=='kufic.word.salam');word_mutations=[('missinganchors',lambda t:t.pop('anchors')),('unknownanchor',lambda t:t['anchors'][0].update(strokeId='s99')),('anchoroutside',lambda t:t['anchors'][0].update(fraction=1.1)),('wrongjoin',lambda t:t['composition']['forms'].__setitem__(0,'isolated')),('wrongwordorder',lambda t:t['composition']['letters'].reverse())]
 for fixture,tests in [(base,mutations),(word,word_mutations)]:
  for label,mutate in tests:
   bad=copy.deepcopy(fixture);mutate(bad)
   try:validate_template(bad,schema,force_fallback=True)
   except (Invalid,KeyError):pass
   else:raise Invalid(f'Corruption selftest accepted:{label}')
 try:json.loads('{"a":1,"a":2}',object_pairs_hook=unique_object)
 except Invalid:pass
 else:raise Invalid('Duplicate JSON key accepted')
 print(f'PASS:{len(mutations)+len(word_mutations)+1} negative corruption tests rejected')
def main():
 p=argparse.ArgumentParser();p.add_argument('--self-test',action='store_true');p.add_argument('--fallback',action='store_true');p.add_argument('--packs',type=Path,default=PACKS_PATH);a=p.parse_args()
 try:
  validate_packs(a.packs,force_fallback=a.fallback)
  if a.self_test:self_test()
 except (Invalid,KeyError,ValueError,OSError) as e:print(f'FAIL:{e}',file=sys.stderr);return 1
 return 0
if __name__=='__main__':raise SystemExit(main())
