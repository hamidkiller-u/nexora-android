"""Prepare bounded Worker assets for an Android APK or source archive."""
import argparse,hashlib,json,pathlib
parser=argparse.ArgumentParser()
parser.add_argument('file',type=pathlib.Path);parser.add_argument('destination',type=pathlib.Path)
parser.add_argument('--version',default='2.3.0');parser.add_argument('--build',type=int,default=204)
parser.add_argument('--kind',choices=['apk','source'],default='apk')
args=parser.parse_args();dest=args.destination;dest.mkdir(parents=True,exist_ok=True)
data=args.file.read_bytes();sha=hashlib.sha256(data).hexdigest();parts=[]
for offset in range(0,len(data),20*1024*1024):
 block=data[offset:offset+20*1024*1024];name=f"{args.kind}-{sha[:16]}-{len(parts):02}.bin"
 (dest/name).write_bytes(block);parts.append({'name':name,'size':len(block)})
name=f'Nexora-Android-{args.version}.apk' if args.kind=='apk' else f'Nexora-{args.version}-build{args.build}-source.zip'
manifest={'name':name,'size':len(data),'sha256':sha,'build':args.build,'parts':parts}
(dest/(args.kind+'-manifest.json')).write_text(json.dumps(manifest,indent=2))
print('Prepared',args.kind,len(parts),'parts;',len(data),'bytes; SHA256',sha)
