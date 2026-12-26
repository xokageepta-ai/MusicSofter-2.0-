import tensorflow as tf
import numpy as np
import urllib.request
from pathlib import Path
base="https://essentia.upf.edu/models/music-style-classification/discogs-effnet/"
p=Path("model.pb")
with urllib.request.urlopen(base+"discogs-effnet-bs64-1.pb",timeout=60) as r:
    p.write_bytes(r.read(150*1024*1024))
gd=tf.compat.v1.GraphDef()
gd.ParseFromString(p.read_bytes())
g=tf.Graph()
with g.as_default():
    tf.import_graph_def(gd,name="")
inp=g.get_tensor_by_name("serving_default_melspectrogram:0")
# Discover exported identity outputs, including multi-output function calls.
outputs=[]
for op in g.get_operations():
    if op.type=="Identity" and (op.name.startswith("Identity") or op.name.startswith("StatefulPartitionedCall")):
        for t in op.outputs:
            if t.dtype==tf.float32 and t.shape.rank==2:
                outputs.append(t)
                print("Candidate",t.name,t.shape)
if not outputs:
    for op in g.get_operations():
        if op.type in ("PartitionedCall","StatefulPartitionedCall"):
            for t in op.outputs:
                print("Function output",t.name,t.shape,t.dtype)
                if t.dtype==tf.float32 and t.shape.rank==2:
                    outputs.append(t)
assert outputs,"No verified rank-two float outputs"
x=np.zeros(inp.shape.as_list(),np.float32)
with tf.compat.v1.Session(graph=g) as sess:
    expected=sess.run(outputs,{inp:x})
    for t,y in zip(outputs,expected):
        print("TF",t.name,y.shape)
        assert np.isfinite(y).all()
    converter=tf.compat.v1.lite.TFLiteConverter.from_session(sess,[inp],outputs)
    model=converter.convert()
Path("music.tflite").write_bytes(model)
interpreter=tf.lite.Interpreter(model_content=model,num_threads=2)
interpreter.allocate_tensors()
interpreter.set_tensor(interpreter.get_input_details()[0]["index"],x)
interpreter.invoke()
for detail in interpreter.get_output_details():
    y=interpreter.get_tensor(detail["index"])
    print("TFLITE",detail["name"],y.shape)
    assert np.isfinite(y).all()
    assert any(z.shape==y.shape and np.allclose(z,y,atol=1e-3,rtol=1e-3) for z in expected)
print("Conversion and synthetic parity passed")
