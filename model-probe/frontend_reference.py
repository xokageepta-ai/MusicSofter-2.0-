import numpy as np
import essentia.standard as es
from pathlib import Path
# Compare the current Android spectral calculation against Essentia.
rate=16000
t=np.arange(512)/rate
signals={"silence":np.zeros(512),"sine440":0.5*np.sin(2*np.pi*440*t),"sine3000":0.5*np.sin(2*np.pi*3000*t),"noise":np.random.default_rng(42).normal(0,0.1,512)}
def mel(h):
    return h/(200/3) if h<1000 else 15+np.log(h/1000)/(np.log(6.4)/27)
def hz(m):
    return m*(200/3) if m<15 else 1000*np.exp((m-15)*np.log(6.4)/27)
edges=np.array([hz(mel(8000)*i/97) for i in range(98)])
f=np.arange(257)*16000/512
weights=np.array([np.maximum(0,np.minimum((f-edges[m])/(edges[m+1]-edges[m]),(edges[m+2]-f)/(edges[m+2]-edges[m+1])))*2/(edges[m+2]-edges[m]) for m in range(96)])
reference=es.TensorflowInputMusiCNN()
# Discogs-EffNet uses its own frontend; do not silently substitute MusiCNN.
print("Available frontend algorithms:",[x for x in es.algorithmNames() if "TensorflowInput" in x])
assert hasattr(es,"TensorflowInputMusiCNN")
if not hasattr(es,"TensorflowInputVGGish"):
    print("VGGish frontend unavailable")
if not hasattr(es,"TensorflowInputEffnetDiscogs"):
    print("EffNet-specific frontend unavailable; inspect installed algorithm list")
    raise SystemExit(2)
reference=es.TensorflowInputEffnetDiscogs()
for name,x in signals.items():
    current=np.log10(1+10000*(weights @ np.abs(np.fft.rfft(x*(0.5-0.5*np.cos(2*np.pi*np.arange(512)/512))))**2))
    expected=np.asarray(reference(x.astype(np.float32))).reshape(-1)
    print(name,"reference shape",expected.shape,"android shape",current.shape)
    if expected.shape==current.shape:
        print("max error",np.max(np.abs(expected-current)),"mean error",np.mean(np.abs(expected-current)))
        print("reference first 8",expected[:8],"android first 8",current[:8])
