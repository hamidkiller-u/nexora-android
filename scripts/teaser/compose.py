import numpy as np,wave,pathlib
sr=44100;duration=26;n=int(sr*duration);song=np.zeros(n,dtype=np.float64);rng=np.random.default_rng(202)
beat=60/110
chords=[[57,60,64],[53,57,60],[48,52,55],[55,59,62]]
def add(start,values):
 a=int(start*sr);b=min(n,a+len(values))
 if a<n:song[a:b]+=values[:b-a]
def note(midi,length,amp=.1,kind='pluck'):
 t=np.arange(int(sr*length))/sr;f=440*2**((midi-69)/12)
 signal=np.sin(2*np.pi*f*t)+.22*np.sin(2*np.pi*2*f*t)+.09*np.sin(2*np.pi*3*f*t)
 env=np.minimum(t/.012,1)*np.exp(-t*(3.5 if kind=='pluck' else .6));env*=np.minimum((length-t)/.15,1)
 return amp*signal*env
for b in range(int(duration/beat)):
 start=b*beat;chord=chords[(b//8)%4]
 t=np.arange(int(sr*.32))/sr;kick=np.sin(2*np.pi*(45*t+55*(1-np.exp(-t*24))/24))*np.exp(-t*18)
 add(start,.27*kick)
 if b%2==1:
  t=np.arange(int(sr*.16))/sr;noise=rng.normal(0,1,len(t));noise=np.diff(np.r_[0,noise]);add(start,.055*noise*np.exp(-t*30))
 for sub in range(2):
  t=np.arange(int(sr*.06))/sr;noise=rng.normal(0,1,len(t));add(start+sub*beat/2,.018*np.diff(np.r_[0,noise])*np.exp(-t*80))
 add(start,note(chord[0]-24,beat*.9,.13))
 for j in range(2):add(start+j*beat/2,note(chord[(b*2+j)%3]+12,beat*.8,.065))
 if b%4==0:
  for midi in chord:add(start,note(midi,beat*4,.025,'pad'))
t=np.arange(n)/sr;song*=np.minimum(t/1.2,1)*np.minimum((duration-t)/1.8,1);song=np.tanh(song*1.3);song*=.86/max(.01,np.max(np.abs(song)))
stereo=np.column_stack([song,np.roll(song,int(sr*.008))*.96]);data=(np.clip(stereo,-1,1)*32767).astype('<i2')
with wave.open('work/teaser/nexora-original-score.wav','wb') as out:out.setnchannels(2);out.setsampwidth(2);out.setframerate(sr);out.writeframes(data.tobytes())
print('Created original 26-second instrumental score')
