import feed from './android-update.json.txt';
import filesJSON from './android-files.json.txt';
const files=JSON.parse(filesJSON);
export async function androidRelease(request,env){
 const path=new URL(request.url).pathname;
 if(!['GET','HEAD'].includes(request.method))return null;
 if(path==='/android-update.json')return new Response(request.method==='HEAD'?null:feed,{headers:{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store','X-Nexora-Build':'222'}});
 const item=files[path];if(!item)return null;
 const etag='"'+item.sha256+'"';const headers=new Headers({'Content-Type':item.type,'Content-Disposition':(item.type.startsWith('video/')||item.type.startsWith('image/')?'inline':'attachment; filename="'+item.name+'"'),'Content-Length':String(item.size),'Accept-Ranges':'bytes','Cache-Control':'public, max-age=3600','ETag':etag,'X-Nexora-Build':'222','X-Content-Type-Options':'nosniff'});
 const range=request.headers.get('Range');
 if(request.headers.get('If-None-Match')===etag&&!range)return new Response(null,{status:304,headers});
 let start=0,end=item.size-1,status=200;
 if(range&&(!request.headers.has('If-Range')||request.headers.get('If-Range')===etag)){
  const match=/^bytes=(\d*)-(\d*)$/.exec(range);
  if(!match||(!match[1]&&!match[2])){headers.set('Content-Range','bytes */'+item.size);headers.delete('Content-Length');return new Response(null,{status:416,headers});}
  if(!match[1])start=Math.max(0,item.size-Number(match[2]));else {start=Number(match[1]);if(match[2])end=Math.min(end,Number(match[2]));}
  if(!Number.isSafeInteger(start)||!Number.isSafeInteger(end)||start>end||start>=item.size){headers.set('Content-Range','bytes */'+item.size);headers.delete('Content-Length');return new Response(null,{status:416,headers});}
  status=206;headers.set('Content-Range',`bytes ${start}-${end}/${item.size}`);
 }
 headers.set('Content-Length',String(end-start+1));if(request.method==='HEAD')return new Response(null,{status,headers});
 let offset=0;const selected=[];
 for(const part of item.parts){const last=offset+part.size-1;if(end>=offset&&start<=last)selected.push({key:part.key,start:Math.max(0,start-offset),end:Math.min(part.size-1,end-offset)});offset+=part.size;}
 let index=0;
 const body=new ReadableStream({async pull(controller){try{if(index>=selected.length){controller.close();return;}const part=selected[index++];const data=await env.WINDOWS_MEDIA.get(part.key,{type:'arrayBuffer'});if(!data)throw new Error('Release part unavailable');controller.enqueue(new Uint8Array(data.slice(part.start,part.end+1)));}catch(error){controller.error(error);}}});
 return new Response(body,{status,headers});
}
