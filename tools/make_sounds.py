import numpy as np, wave, sys, os
SR=44100; out=sys.argv[1]
def env(n, a=0.002, d=0.1):
    t=np.arange(n)/SR; e=np.minimum(1, t/max(a,1e-4)) * np.exp(-t/d); return e
def write(name, x, gain):
    x=x/ (np.max(np.abs(x))+1e-9) * gain
    fade=min(len(x), int(0.004*SR)); x[-fade:]*=np.linspace(1,0,fade)
    with wave.open(os.path.join(out,name+'.wav'),'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x*32767).astype('<i2').tobytes())
def sine(f, n): t=np.arange(n)/SR; return np.sin(2*np.pi*np.cumsum(np.broadcast_to(f,(n,)))/SR)
def lp(x,k): return np.convolve(x,np.ones(k)/k,'same')
rng=np.random.default_rng(3)
# soft wooden tap
n=int(.05*SR); f=np.linspace(900,520,n); x=sine(f,n)*env(n,.001,.012)+lp(rng.standard_normal(n),18)*env(n,.0005,.003)*.4; write('tap',x,.32)
# option pick: warm pluck
n=int(.22*SR); x=(sine(660,n)+.5*sine(990,n)+.2*sine(1320,n))*env(n,.003,.06); write('pick',x,.28)
# count tick (very quiet, short)
n=int(.025*SR); x=sine(np.linspace(2600,2200,n),n)*env(n,.0005,.006); write('tick',x,.14)
# typing blip
n=int(.018*SR); x=sine(1700,n)*env(n,.0008,.004); write('type',x,.07)
# whoosh (particle scatter)
n=int(.7*SR); t=np.arange(n)/n; noise=rng.standard_normal(n); x=lp(noise,40)-lp(noise,200); e=np.sin(np.pi*t)**2; write('whoosh',x*e,.18)
# chime (bell triad)
n=int(1.4*SR); x=sum(a*sine(fr,n)*env(n,.004,d) for fr,a,d in [(1046.5,1,.5),(1318.5,.6,.4),(1568,.45,.35),(2093,.15,.2)]); write('chime',x,.22)
# low thud (guilt reveal)
n=int(.45*SR); x=sine(np.linspace(110,48,n),n)*env(n,.004,.14)+.3*sine(np.linspace(220,96,n),n)*env(n,.002,.05); write('thud',x,.45)
# success arpeggio
seg=int(.11*SR); tail=int(.9*SR); x=np.zeros(seg*3+tail)
for i,fr in enumerate([523.25,659.25,783.99,1046.5]):
    m=len(x)-i*seg; s=(sine(fr,m)+.3*sine(fr*2,m))*env(m,.003,.25 if i==3 else .12); x[i*seg:]+=s
write('success',x,.26)
# heartbeat-ish soft pulse for hold
n=int(.18*SR); x=sine(np.linspace(140,90,n),n)*env(n,.003,.04); write('pulse',x,.3)
print(sorted(os.listdir(out)))
