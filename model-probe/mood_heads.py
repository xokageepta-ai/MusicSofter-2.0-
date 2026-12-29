import tensorflow as tf
import numpy as np
import urllib.request
import json
from pathlib import Path
out=Path("mood-models")
out.mkdir(exist_ok=True)
for task in ["mood_happy","mood_sad","mood_aggressive","mood_relaxed","danceability"]:
    try:
        stem=task+"-discogs-effnet-1"
        url="https://essentia.upf.edu/models/classification-heads/"+task+"/"+stem
        with urllib.request.urlopen(url+".json",timeout=30) as r:
            meta=json.load(r)
        print(task, json.dumps(meta),flush=True)
        with urllib.request.urlopen(url+".pb",timeout=45) as r:
            data=r.read(30*1024*1024)
        gd=tf.compat.v1.GraphDef()
        gd.ParseFromString(data)
        graph=tf.Graph()
        with graph.as_default():
            tf.import_graph_def(gd,name="")
        inputs=[op.outputs[0] for op in graph.get_operations() if op.type=="Placeholder" and op.outputs[0].dtype==tf.float32 and op.outputs[0].shape.rank==2 and op.outputs[0].shape[-1]==1280]
        assert len(inputs)==1, "Unexpected input"
        inp=inputs[0]
        outputs=[t for op in graph.get_operations() for t in op.outputs if t.dtype==tf.float32 and t.shape.rank==2 and t.shape[-1]==2 and not t.consumers()]
        assert len(outputs)==1, [(t.name,str(t.shape)) for t in outputs]
        shape=[d if d is not None else 1 for d in inp.shape.as_list()]
        x=np.random.default_rng(42).normal(size=shape).astype(np.float32)
        with tf.compat.v1.Session(graph=graph) as sess:
            expected=sess.run(outputs[0],{inp:x})
            model=tf.compat.v1.lite.TFLiteConverter.from_session(sess,[inp],outputs).convert()
        it=tf.lite.Interpreter(model_content=model,num_threads=2)
        it.allocate_tensors()
        it.set_tensor(it.get_input_details()[0]["index"],x)
        it.invoke()
        actual=it.get_tensor(it.get_output_details()[0]["index"])
        np.testing.assert_allclose(actual,expected,atol=1e-4,rtol=1e-4)
        (out/(task+".tflite")).write_bytes(model)
        (out/(task+".json")).write_text(json.dumps(meta))
        print("PASS",task,inp.name,outputs[0].name,shape,flush=True)
    except Exception as e:
        print("FAIL",task,repr(e),flush=True)
assert len(list(out.glob("*.tflite")))==5,"Not all heads verified"
