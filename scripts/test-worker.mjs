import { readFile } from 'node:fs/promises';
import assert from 'node:assert/strict';
const script=await readFile(new URL('../web/worker.js',import.meta.url),'utf8');
const worker=(await import('data:text/javascript;base64,'+Buffer.from(script).toString('base64'))).default;
const body=new TextEncoder().encode('abcdefghij');
const manifests={
 '/downloads/apk-manifest.json':{name:'Nexora-Android-2.3.0.apk',size:10,sha256:'apk-test',build:204,parts:[{name:'one.bin',size:4},{name:'two.bin',size:6}]},
 '/downloads/source-manifest.json':{name:'Nexora-2.3.0-build204-source.zip',size:10,sha256:'source-test',build:204,parts:[{name:'one.bin',size:4},{name:'two.bin',size:6}]}
};
let ignoreRange=false;
const assets={fetch:async request=>{
 const path=new URL(request.url).pathname;
 if(manifests[path])return Response.json(manifests[path]);
 const part=path.endsWith('one.bin')?body.slice(0,4):body.slice(4);
 const range=request.headers.get('Range');
 if(range && !ignoreRange){const [start,end]=range.slice(6).split('-').map(Number);return new Response(part.slice(start,end+1),{status:206});}
 return new Response(part);
}};
const request=(path,init)=>worker.fetch(new Request('https://nexora.test'+path,init),{ASSETS:assets});
let checks=0;
for(const mode of [false,true]){ignoreRange=mode;
for(const path of ['/downloads/Nexora-Android-2.3.0.apk','/downloads/Nexora-Android-2.1.0-preview.apk','/downloads/Nexora-2.3.0-build204-source.zip']){
 let r=await request(path);assert.equal(r.status,200);assert.equal(await r.text(),'abcdefghij');checks++;
 r=await request(path,{method:'HEAD'});assert.equal(r.headers.get('content-length'),'10');assert.equal(await r.text(),'');checks++;
 r=await request(path,{headers:{Range:'bytes=2-7'}});assert.equal(r.status,206);assert.equal(await r.text(),'cdefgh');assert.equal(r.headers.get('content-range'),'bytes 2-7/10');checks++;
 r=await request(path,{headers:{Range:'bytes=-3'}});assert.equal(await r.text(),'hij');checks++;
 r=await request(path,{headers:{Range:'bytes=11-20'}});assert.equal(r.status,416);checks++;
 r=await request(path,{headers:{'If-None-Match':path.endsWith('.zip')?'"source-test"':'"apk-test"'}});assert.equal(r.status,304);checks++;
}
}
const source=await request('/downloads/Nexora-2.3.0-build204-source.zip',{method:'HEAD'});assert.equal(source.headers.get('content-type'),'application/zip');checks++;
console.log(`PASS ${checks} Worker download checks`);
