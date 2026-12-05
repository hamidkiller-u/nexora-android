"""Prepare bounded static assets for the Worker APK download endpoint."""
import hashlib,json,pathlib,sys
apk=pathlib.Path(sys.argv[1]).resolve()
dest=pathlib.Path(sys.argv[2]).resolve();dest.mkdir(parents=True,exist_ok=True)
data=apk.read_bytes();sha=hashlib.sha256(data).hexdigest();parts=[]
for offset in range(0,len(data),20*1024*1024):
 block=data[offset:offset+20*1024*1024];name=f"apk-{sha[:16]}-{len(parts):02}.bin"
 (dest/name).write_bytes(block);parts.append({"name":name,"size":len(block)})
manifest={"name":"Nexora-Android-2.1.0-preview.apk","size":len(data),"sha256":sha,"build":202,"parts":parts}
(dest/'apk-manifest.json').write_text(json.dumps(manifest,indent=2))
print('Prepared',len(parts),'parts;',len(data),'bytes; SHA256',sha)
