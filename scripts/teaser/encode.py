import pathlib,subprocess,shutil,os
ff=os.environ.get('FFMPEG') or shutil.which('ffmpeg')
if not ff: raise SystemExit('Install ffmpeg or set FFMPEG');out=pathlib.Path('outputs/Nexora-intro.mp4');cmd=[ff,'-y','-hide_banner','-loglevel','error']
for i in range(5):cmd+=['-loop','1','-framerate','24','-t','6','-i',f'work/teaser/scene-{i}.png']
cmd+=['-i','work/teaser/nexora-original-score.wav']
filters=[]
for i in range(5):filters.append(f'[{i}:v]scale=1080:1920,setsar=1,format=yuv420p,settb=AVTB[v{i}]')
last='v0'
for i in range(1,5):filters.append(f'[{last}][v{i}]xfade=transition=fade:duration=1:offset={i*5}[x{i}]');last=f'x{i}'
filters.append(f'[{last}]fade=t=in:st=0:d=0.5,fade=t=out:st=25:d=1[v]')
cmd+=['-filter_complex_threads','1','-filter_complex',';'.join(filters),'-map','[v]','-map','5:a','-t','26','-c:v','libx264','-pix_fmt','yuv420p','-profile:v','high','-preset','fast','-crf','22','-threads','2','-c:a','aac','-b:a','192k','-movflags','+faststart',str(out)]
subprocess.run(cmd,check=True);print('Encoded',out.resolve(),out.stat().st_size,'bytes')
