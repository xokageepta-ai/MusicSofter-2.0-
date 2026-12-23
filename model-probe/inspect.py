import tensorflow as tf
import urllib.request
from pathlib import Path
url = "https://essentia.upf.edu/models/music-style-classification/discogs-effnet/discogs-effnet-bs64-1.pb"
p = Path("model.pb")
urllib.request.urlretrieve(url, p)
graph = tf.compat.v1.GraphDef()
graph.ParseFromString(p.read_bytes())
for n in graph.node:
    if n.op == "Placeholder":
        print("INPUT", n.name, n.attr["shape"])
print("OUTPUT CANDIDATES")
for n in graph.node:
    if n.op in ("Softmax", "Sigmoid") or "embedding" in n.name.lower():
        print(n.name, n.op)
print("Graph loaded successfully; conversion requires verified input/output signatures.")
