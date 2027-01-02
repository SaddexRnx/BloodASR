"""One language out of a TinyASR model (.tzf) and the speech detector, as one flat file the engine reads.

usage: convert.py MODEL.tzf SILERO.onnx LANG OUT
"""
import struct, sys
import numpy as np


class Tzf:
    def __init__(self, path):
        self.b = open(path, "rb").read()
        self.at = 4
        self.numbers = {}
        self.texts = {}
        self.t = {}
        for _ in range(self.u32()):
            k = self.name()
            self.numbers[k] = struct.unpack_from("<i", self.b, self.at)[0]
            self.at += 4
        if self.b[:4] >= b"TZF3":
            for _ in range(self.u32()):
                k = self.name()
                self.texts[k] = self.name()
        for _ in range(self.u32()):
            self.tensor()
        self.pieces = [self.name() for _ in range(self.u32())]

    def u8(self):
        self.at += 1
        return self.b[self.at - 1]

    def u32(self):
        self.at += 4
        return struct.unpack_from("<I", self.b, self.at - 4)[0]

    def name(self):
        n = struct.unpack_from("<H", self.b, self.at)[0]
        self.at += 2 + n
        return self.b[self.at - n:self.at].decode()

    def raw(self, n, kind):
        self.at += -self.at % 4
        v = np.frombuffer(self.b, kind, n, self.at)
        self.at += v.nbytes
        return v

    def tensor(self):
        k, whole = self.name(), self.u8() == 1
        dims = [self.u32() for _ in range(self.u8())]
        n = int(np.prod(dims)) if dims else 1
        if not whole:
            self.t[k] = (dims, "f32", self.raw(n, "<f4"), None)
            return
        bits, group, half = self.u8(), self.u32(), self.u8() == 1
        rows = dims[0]
        row = -(-(n // rows) // group) * group
        if bits == 4:
            two = self.raw(rows * row // 2, np.uint8)
            codes = np.stack([two & 15, two >> 4], 1).reshape(rows, row).astype(np.int8) - 8
        else:
            codes = self.raw(rows * row, np.int8).reshape(rows, row)
        scale = self.raw(rows * row // group, "<f2" if half else "<f4").astype(np.float32).reshape(rows, -1)
        self.t[k] = (dims, "int%d" % bits, codes, scale)


def onnx_floats(path):
    """Every float tensor of an ONNX file, subgraphs included, by name."""
    out = {}

    def fields(b):
        p = 0
        def varint():
            nonlocal p
            v = s = 0
            while True:
                c = b[p]; p += 1; v |= (c & 127) << s; s += 7
                if c < 128: return v
        while p < len(b):
            key = varint()
            w = key & 7
            if w == 0: yield key >> 3, varint()
            elif w == 1: p += 8
            elif w == 2:
                n = varint(); p += n; yield key >> 3, b[p - n:p]
            elif w == 5: p += 4; yield key >> 3, b[p - 4:p]

    def tensor(b):
        name, kind, raw = "", 0, b""
        for k, v in fields(b):
            if k == 2: kind = v
            if k == 8: name = bytes(v).decode()
            if k == 9: raw = bytes(v)
        return name, kind, raw

    def graph(b):
        for k, v in fields(b):
            if k == 5:
                n, kind, raw = tensor(v)
                if kind == 1: out[n] = np.frombuffer(raw, "<f4")
            if k == 1:
                name, value = "", None
                for nk, nv in fields(v):
                    if nk == 2 and not name: name = bytes(nv).decode()
                    if nk == 5:
                        for ak, av in fields(nv):
                            if ak == 5: value = tensor(av)
                            if ak == 6: graph(av)
                if value and value[1] == 1: out[name] = np.frombuffer(value[2], "<f4")

    for k, v in fields(open(path, "rb").read()):
        if k == 7: graph(v)
    return out


F32, INT4, INT8, TEXT = 0, 1, 2, 3


class Writer:
    def __init__(self):
        self.items = []

    def floats(self, name, v, rows=1):
        v = np.asarray(v, np.float32).reshape(rows, -1)
        self.items.append((name, F32, v.shape[0], v.shape[1], v.tobytes()))

    def codes(self, name, kind, codes, scale, cols):
        """codes: rows x padded columns; scale: rows x groups."""
        if kind == "int4":
            c = (codes + 8).astype(np.uint8).reshape(-1, 2)
            body = (c[:, 0] | c[:, 1] << 4).tobytes()
        else:
            body = codes.astype(np.int8).tobytes()
        self.items.append((name, INT4 if kind == "int4" else INT8, codes.shape[0], cols, body + scale.astype("<f2").tobytes()))

    def text(self, name, s):
        self.items.append((name, TEXT, 1, len(s.encode()), s.encode()))

    def save(self, path):
        head = b"ASR0" + struct.pack("<I", len(self.items))
        at = len(head) + sum(1 + len(n.encode()) + 1 + 4 + 4 + 8 + 8 for n, *_ in self.items)
        body = b""
        parts = []
        for n, kind, rows, cols, data in self.items:
            pad = -at % 64
            parts.append(b"\0" * pad + data)
            head += bytes([len(n.encode())]) + n.encode() + struct.pack("<BIIQQ", kind, rows, cols, at + pad, len(data))
            at += pad + len(data)
        open(path, "wb").write(head + b"".join(parts))
        return at


def language_ids(m, k):
    """The tokens language k may write: the shared ones, the first block, its own block."""
    shared, size, n = (m.numbers[x] for x in ("shared", "lang_size", "n_langs"))
    first = shared + size if m.numbers.get("first_block_all", 1) or k == 0 else shared
    ids = list(range(first)) + (list(range(shared + k * size, shared + (k + 1) * size)) if k else [])
    own = lambda j: set(m.texts.get("lang.%d.own" % j, ""))
    theirs = set().union(*[own(j) for j in range(n)]) - own(k)
    ids = [i for i in ids if not theirs & set(m.pieces[i])]
    # a block a model never trained is all zeros: nothing in it can be written
    codes = m.t["joiner.output_linear.weight"][2]
    return [i for i in ids if i < shared or codes[i].any()]


def one_scale(v):
    """Real numbers as bytes with one scale a row, as the engine wants 8-bit matrices."""
    scale = np.maximum(np.abs(v).max(1, keepdims=True) / 127, 1e-9).astype(np.float32)
    return np.round(v / scale).astype(np.int8), scale


def main(model, vad, lang, out):
    m = Tzf(model)
    n = m.numbers["n_langs"]
    langs = [m.texts["lang.%d" % i] for i in range(n)]
    k = langs.index(lang)
    ids = language_ids(m, k)
    w = Writer()
    keep = dict(m.t)
    for name in ("decoder.embedding.weight", "joiner.output_linear.weight"):
        d, kind, codes, scale = keep.pop(name)
        w.codes(name, kind, codes[ids], scale[ids], d[1])
    w.floats("joiner.output_linear.bias", keep.pop("joiner.output_linear.bias")[2][ids])
    for name in ("lang_embed.weight", "lang_dec.weight"):
        if name in keep:
            d, kind, codes, scale = keep.pop(name)
            v = (codes * np.repeat(scale, codes.shape[1] // scale.shape[1], 1))[k, :d[1]] if kind != "f32" else codes.reshape(d)[k]
            w.floats(name, v)
    newer = m.texts.get("arch") == "zapformer"
    for name, (d, kind, v, scale) in keep.items():
        if name.startswith("eou_head"):
            continue
        if newer and name.startswith("encoder_embed.conv."):
            # the first layers in the order the engine walks the picture (time, frequency, channel)
            if name.endswith("weight"):
                v = v.reshape(d).transpose(0, 2, 3, 1)
            w.floats(name, v)
            continue
        if name == "joiner.duration_linear.weight" and kind == "f32":
            w.codes(name, "int8", *one_scale(v.reshape(d)), d[1])
            continue
        if kind == "int8" and scale.shape[1] > 1:
            whole = v * np.repeat(scale, v.shape[1] // scale.shape[1], 1)
            w.codes(name, kind, *one_scale(whole[:, :d[1]]), d[1])
            continue
        if kind == "f32":
            w.floats(name, v)
            continue
        cols = int(np.prod(d[1:]))
        # front end: columns in the order the engine walks the picture (time, frequency, channel)
        if name.startswith("encoder_embed.conv."):
            v = v[:, :cols].reshape(d).transpose(0, 2, 3, 1).reshape(d[0], -1)
        if name == "encoder_embed.out.weight":
            v = v.reshape(d[0], 128, 19).transpose(0, 2, 1).reshape(d[0], -1)
        w.codes(name, kind, v, scale, cols)
    o = onnx_floats(vad)
    pre = "16k/" if "16k/stft.forward_basis_buffer" in o else "If_0_then_branch__Inline_0__"
    for name in ["stft.forward_basis_buffer"] + ["encoder.%d.reparam_conv.%s" % (i, x) for i in range(4) for x in ("weight", "bias")] + [
            "decoder.rnn.weight_ih", "decoder.rnn.weight_hh", "decoder.rnn.bias_ih", "decoder.rnn.bias_hh", "decoder.decoder.2.weight", "decoder.decoder.2.bias"]:
        w.floats("vad." + name, o[pre + name])
    w.text("pieces", "\n".join(m.pieces[i] for i in ids))
    rules = {x[len("lang.%d." % k):]: y for x, y in m.texts.items() if x.startswith("lang.%d." % k)}
    config = {x: y for x, y in m.numbers.items()}
    config.update(vad_on=m.texts.get("vad_on", "0.5"), vad_off=m.texts.get("vad_off", "0.35"), language=lang)
    config.update({"rule." + x: y for x, y in rules.items() if x != "own"})
    w.text("config", "\n".join("%s=%s" % x for x in config.items()))
    size = w.save(out)
    print(out, "%.1f MB, %d tokens" % (size / 1e6, len(ids)))


main(*sys.argv[1:])
