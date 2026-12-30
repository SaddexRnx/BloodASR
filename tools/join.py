"""Joins the two builds of the program with a model, once for each language.

usage: join.py PLAIN FASTER OUT MODEL...
"""
import os, struct, sys, zlib

plain, faster = (open(p, "rb").read() for p in sys.argv[1:3])
z = zlib.compressobj(9, zlib.DEFLATED, -15)
faster = z.compress(faster) + z.flush()
for path in sys.argv[4:]:
    model = open(path, "rb").read()
    out = os.path.join(sys.argv[3], "bloodasr-%s-linux-x64" % os.path.basename(path).split(".")[0])
    with open(out, "wb") as f:
        f.write(plain + faster + model + struct.pack("<QQ", len(model), len(faster)) + b"ASRFILE1")
    os.chmod(out, 0o755)
    print(out, "%.1f MB" % (os.path.getsize(out) / 1e6))
