"""Convert bundled Xray geodata into sing-box source rule sets (no third-party parser)."""
import ipaddress,json,pathlib,subprocess,sys
root=pathlib.Path(__file__).resolve().parents[1]
assets=root/'app/src/main/assets'
def varint(data,pos):
 value=shift=0
 while True:
  b=data[pos];pos+=1;value|=(b&127)<<shift
  if b<128:return value,pos
  shift+=7
  if shift>64:raise ValueError('Invalid protobuf')
def fields(data):
 pos=0
 while pos<len(data):
  tag,pos=varint(data,pos); wire=tag&7
  if wire==2:
   length,pos=varint(data,pos);value=data[pos:pos+length];pos+=length
  elif wire==0:value,pos=varint(data,pos)
  elif wire==1:value=data[pos:pos+8];pos+=8
  elif wire==5:value=data[pos:pos+4];pos+=4
  else:raise ValueError('Unsupported wire type')
  yield tag>>3,value
sources={}
for _,entry in fields((assets/'geosite.dat').read_bytes()):
 fs=list(fields(entry)); code=next(v.decode() for n,v in fs if n==1)
 if code.lower() not in ['ir','category-ads-all','category-porn']:continue
 rule={}
 for n,v in fs:
  if n!=2:continue
  d=dict(fields(v));kind=d.get(1,0);value=d[2].decode()
  key=['domain_keyword','domain_regex','domain_suffix','domain'][kind]
  rule.setdefault(key,[]).append(value)
 sources[{'ir':'ir','category-ads-all':'ads','category-porn':'adult'}[code.lower()]]=[rule]
for _,entry in fields((assets/'geoip.dat').read_bytes()):
 fs=list(fields(entry));code=next(v.decode() for n,v in fs if n==1)
 if code.lower()!='ir':continue
 cidrs=[]
 for n,v in fs:
  if n==2:
   d=dict(fields(v));cidrs.append(str(ipaddress.ip_network((ipaddress.ip_address(d[1]),d[2]),strict=False)))
 sources.setdefault('ir',[]).append({'ip_cidr':cidrs})
for tag,rules in sources.items():
 dest=root/'native/rules'/f'{tag}.json';dest.parent.mkdir(parents=True,exist_ok=True)
 dest.write_text(json.dumps({'version':3,'rules':rules},ensure_ascii=False),encoding='utf-8')
 subprocess.run([sys.argv[1],'rule-set','compile',str(dest),'-o',str(assets/f'{tag}.srs')],check=True)
 print(tag, sum(len(v) for r in rules for v in r.values()), 'entries')
assert len(sources)==3
