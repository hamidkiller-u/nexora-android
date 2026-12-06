import { readFile } from 'node:fs/promises';
import assert from 'node:assert/strict';
const script=await readFile(new URL('../web/downloads-worker.js',import.meta.url),'utf8');
const worker=(await import('data:text/javascript;base64,'+Buffer.from(script).toString('base64'))).default;
const bytes=new TextEncoder().encode('abcdefghij');
let ignoreRange=false,checks=0;
const assets={fetch:async request=>{
  const path=new URL(request.url).pathname;
  if(path.endsWith('manifest.json'))return Response.json({name:'fixture',size:10,sha256:'fixture-hash',build:Number(path.match(/-(206|207|208)-manifest/)?.[1]??208),parts:[{name:'one.bin',size:4},{name:'two.bin',size:6}]});
  const part=path.endsWith('one.bin')?bytes.slice(0,4):bytes.slice(4);
  const range=request.headers.get('Range');
  if(range&&!ignoreRange){const [a,b]=range.slice(6).split('-').map(Number);return new Response(part.slice(a,b+1),{status:206});}
  return new Response(part);
}};
for(const mode of [false,true]){ignoreRange=mode;
  for(const [path,build,mime] of [
    ['/downloads/Nexora-Android-2.4.2.apk',208,'application/vnd.android.package-archive'],
    ['/downloads/Nexora-2.4.2-build208-source.zip',208,'application/zip'],
    ['/downloads/Nexora-delta-207-208.nxd',208,'application/octet-stream'],
    ['/downloads/Nexora-delta-206-208.nxd',208,'application/octet-stream'],
    ['/downloads/Nexora-Android-2.4.1.apk',207,'application/vnd.android.package-archive'],
    ['/downloads/Nexora-2.4.1-build207-source.zip',207,'application/zip'],
    ['/downloads/Nexora-delta-206-207.nxd',207,'application/octet-stream'],
    ['/downloads/Nexora-Android-2.4.0.apk',206,'application/vnd.android.package-archive'],
    ['/downloads/Nexora-2.4.0-build206-source.zip',206,'application/zip'],
    ['/downloads/Nexora-delta-205-206.nxd',206,'application/octet-stream']
  ]){
    const fetch=init=>worker.fetch(new Request('https://nexora.test'+path,init),{ASSETS:assets});
    let r=await fetch();assert.equal(await r.text(),'abcdefghij');assert.equal(r.headers.get('X-Nexora-Build'),String(build));assert.equal(r.headers.get('Content-Type'),mime);checks++;
    r=await fetch({method:'HEAD'});assert.equal(r.headers.get('Content-Length'),'10');assert.equal(await r.text(),'');checks++;
    r=await fetch({headers:{Range:'bytes=2-7'}});assert.equal(r.status,206);assert.equal(await r.text(),'cdefgh');assert.equal(r.headers.get('Content-Range'),'bytes 2-7/10');checks++;
    r=await fetch({headers:{Range:'bytes=-3'}});assert.equal(await r.text(),'hij');checks++;
    r=await fetch({headers:{Range:'bytes=50-60'}});assert.equal(r.status,416);checks++;
    r=await fetch({headers:{'If-None-Match':'"fixture-hash"'}});assert.equal(r.status,304);checks++;
  }
}
// A failed asset must fail the response body rather than complete as a short APK.
for (const failure of ['unavailable', 'wrong-length', 'broken-stream']) {
  const failingAssets = {fetch: async request => {
    if (new URL(request.url).pathname.endsWith('manifest.json')) return assets.fetch(request);
    if (failure === 'unavailable') return new Response('Unavailable', {status: 503});
    if (failure === 'wrong-length') return new Response('abc', {headers: {'Content-Length': '3'}});
    return new Response(new ReadableStream({start(controller) {controller.error(new Error('Transfer interrupted'));}}));
  }};
  const response = await worker.fetch(new Request('https://nexora.test/downloads/Nexora-Android-2.4.2.apk'), {ASSETS: failingAssets});
  await assert.rejects(response.arrayBuffer());
  checks++;
}
console.log('PASS',checks,'versioned APK/source/delta download checks');
