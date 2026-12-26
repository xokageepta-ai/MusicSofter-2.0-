import urllib.request
import onnxruntime as ort
import numpy as np
from pathlib import Path
url = "https://essentia.upf.edu/models/music-style-classification/discogs-effnet/discogs-effnet-bs1-1.onnx"
p = Path("model.onnx")
with urllib.request.urlopen(url, timeout=45) as response, p.open("wb") as out:
    while chunk := response.read(1024*1024):
        out.write(chunk)
        if out.tell() > 150*1024*1024:
            raise RuntimeError("Model exceeds size limit")
session = ort.InferenceSession(str(p), providers=["CPUExecutionProvider"])
for x in session.get_inputs():
    print("INPUT", x.name, x.shape, x.type)
for x in session.get_outputs():
    print("OUTPUT", x.name, x.shape, x.type)
inputs = {}
for x in session.get_inputs():
    if x.type != "tensor(float)":
        raise RuntimeError("Unexpected input type")
    shape = [d if isinstance(d,int) and d>0 else 1 for d in x.shape]
    inputs[x.name] = np.zeros(shape, dtype=np.float32)
for result in session.run(None, inputs):
    print("RESULT", result.shape, "finite", np.isfinite(result).all())
    assert np.isfinite(result).all()
print("ONNX synthetic input smoke test passed")
