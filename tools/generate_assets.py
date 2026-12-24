"""Computes every picture, model, sound, track and font of Antimatter Frontier. Nothing here is drawn or recorded by hand.

    python tools/generate_assets.py          needs numpy, Pillow (to write PNGs) and ffmpeg (to write Ogg Vorbis)

Shapes are formulas: a superellipse hull, a torus, logarithmic spirals. The same numbers always give the same files.
"""
import json
import math
import struct
import subprocess
import wave
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
COMMON, FULL = ROOT / "common", ROOT / "full/src/main/resources"  # for both flavors, and what only the lab uses
LAB = ("fonts/", "effects/", "sfx/drive", "sfx/contained", "sfx/annihilation")
WORK = ROOT / "build/generated-wav"
TAU = 2 * math.pi

NIGHT, VIOLET, MAGENTA, CYAN, WHITE = (13, 16, 41), (117, 98, 198), (216, 90, 244), (70, 217, 255), (255, 245, 255)


def asset(name):
    path = (FULL if name.startswith(LAB) else COMMON) / "assets" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    return path


def hexa(rgb, a=255):
    return "#%02X%02X%02X%02X" % (a, *rgb)


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


# ---------------------------------------------------------------- the cruiser, in ship units, nose along +X

def flat(points):
    return [round(float(v), 2) for p in points for v in p]


def outline(half_width, x0, x1, n=28):
    """a shape mirrored about the X axis, from its half width at each x"""
    xs = [x0 + (x1 - x0) * (1 - math.cos(math.pi * i / n)) / 2 for i in range(n + 1)]
    top = [(x, half_width(x)) for x in xs]
    return top + [(x, -y) for x, y in reversed(top) if abs(y) > 1e-6]


def superellipse(cx, a, b, p):
    return lambda x: b * max(0.0, 1 - abs((x - cx) / a) ** p) ** (1 / p)


def plume(length, width):
    # sqrt(u) opens the bell, (1 - u) closes the tail
    return lambda x: width * 2.6 * math.sqrt(max(0, (-x) / length)) * max(0, 1 - (-x) / length)


def circle(r, n=28):
    return [(r * math.cos(TAU * i / n), r * math.sin(TAU * i / n)) for i in range(n)]


def fin(side):
    # swept back along a quarter sine
    lead = [(-1.5 - 5.5 * math.sin(t * math.pi / 2), side * (1.4 + 5.2 * t)) for t in np.linspace(0, 1, 9)]
    trail = [(-4.6 - 4.2 * t, side * (1.4 + 5.2 * t)) for t in np.linspace(1, 0, 5)]
    return lead + trail


def cruiser_layers():
    steel, dark = (176, 190, 224), (84, 94, 146)

    def poly(points, fill, stroke=None, **more):
        out = {"polygon": flat(points), "fill": fill}
        if stroke:
            out.update(stroke=stroke, strokeWidth=0.3)
        out.update(more)
        return out

    return [
        poly(outline(plume(11, 1.5), -11, 0), hexa(MAGENTA, 0x90), x=-9.6, pulse=0.35, movingOnly=True),
        poly(outline(plume(6.5, 0.8), -6.5, 0), hexa(WHITE, 0xE8), x=-9.6, pulse=0.2, movingOnly=True),
        poly(fin(1), hexa(dark), hexa(MAGENTA)),
        poly(fin(-1), hexa(dark), hexa(MAGENTA)),
        poly([(-10, 1.7), (-7, 0.9), (-7, -0.9), (-10, -1.7)], hexa((90, 96, 120))),
        poly(outline(superellipse(1, 11, 1.9, 2.4), -10 + 1.5, 12), hexa(steel), hexa(dark)),
        poly(outline(superellipse(1, 10, 0.7, 2.4), -7.5, 11), hexa(mix(steel, WHITE, 0.6))),
        {"model": "ships/containment_ring.obj", "materials": {"ring": hexa(VIOLET), "coil": hexa(MAGENTA)},
         "x": -1.5, "width": 9.5, "spin": 60, "tilt": 0},
        {"sprite": "ships/plasma.png", "columns": 4, "rows": 4, "fps": 16, "x": -1.5, "width": 5.2},
        poly(outline(superellipse(0, 1.5, 0.75, 2), -1.5, 1.5, 12), hexa(CYAN), hexa(dark), x=8),
    ]


def torus_obj(R=4.0, r=0.62, n=32, m=6, coils=8):
    """a torus, with every coils-th part of it wound thicker"""
    v, f = [], {"ring": [], "coil": []}
    wound = [int(i * coils / n) != int((i - 1) * coils / n) for i in range(n)]
    for i in range(n):
        a, k = TAU * i / n, r * (1.7 if wound[i] else 1)
        for j in range(m):
            b = TAU * j / m
            v.append(((R + k * math.cos(b)) * math.cos(a), (R + k * math.cos(b)) * math.sin(a), k * math.sin(b)))
    for i in range(n):
        for j in range(m):
            q = [i * m + j, (i + 1) % n * m + j, (i + 1) % n * m + (j + 1) % m, i * m + (j + 1) % m]
            f["coil" if wound[i] else "ring"].append(" ".join(str(k + 1) for k in q))
    lines = ["# torus R=%g r=%g, made by tools/generate_assets.py" % (R, r)] + ["v %.4f %.4f %.4f" % p for p in v]
    for name, faces in f.items():
        lines += ["usemtl " + name] + ["f " + q for q in faces]
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------- pictures: distance fields, sampled 4 x 4 per pixel

class Field:
    """a square of colour and coverage over x, y in -1..1 (y down)"""

    def __init__(self, size, ss=4):
        self.size, self.ss, n = size, ss, size * ss
        g = (np.arange(n) + 0.5) / n * 2 - 1
        self.x, self.y = np.meshgrid(g, g)
        self.r, self.a = np.hypot(self.x, self.y), np.arctan2(self.y, self.x)
        self.rgb, self.alpha = np.zeros((n, n, 3)), np.zeros((n, n))

    def add(self, cover, color):
        cover = np.clip(cover, 0, 1)
        out = cover + self.alpha * (1 - cover)
        c = np.asarray(color, float)
        self.rgb = np.where(out[..., None] > 0, (c * cover[..., None] + self.rgb * (self.alpha * (1 - cover))[..., None]) / np.maximum(out, 1e-9)[..., None], 0)
        self.alpha = out
        return self

    def disc(self, cx, cy, r, color):
        return self.add(np.hypot(self.x - cx, self.y - cy) < r, color)

    def glow(self, cx, cy, r, color, power=2.0, peak=1.0):
        return self.add(peak * np.clip(1 - np.hypot(self.x - cx, self.y - cy) / r, 0, 1) ** power, color)

    def ring(self, r, w, color, a0=None, a1=None):
        on = np.abs(self.r - r) < w / 2
        if a0 is not None:
            on = on & ((self.a - a0) % TAU < (a1 - a0) % TAU)
        return self.add(on, color)

    def polygon(self, pts, color):
        on, n = np.zeros(self.x.shape, bool), len(pts)
        for i in range(n):  # even-odd crossing test
            (x0, y0), (x1, y1) = pts[i], pts[(i + 1) % n]
            if y0 != y1:
                on ^= ((y0 > self.y) != (y1 > self.y)) & (self.x < (x1 - x0) * (self.y - y0) / (y1 - y0) + x0)
        return self.add(on, color)

    def curve(self, pts, w, color):
        d = np.full(self.x.shape, 9.0)
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            dx, dy = x1 - x0, y1 - y0
            t = np.clip(((self.x - x0) * dx + (self.y - y0) * dy) / max(dx * dx + dy * dy, 1e-12), 0, 1)
            d = np.minimum(d, np.hypot(self.x - x0 - t * dx, self.y - y0 - t * dy))
        return self.add(d < w / 2, color)

    def pixels(self):
        s, n = self.ss, self.size
        a = self.alpha.reshape(n, s, n, s).mean((1, 3))
        c = (self.rgb * self.alpha[..., None]).reshape(n, s, n, s, 3).mean((1, 3)) / np.maximum(a, 1e-9)[..., None]
        return np.dstack([c, a * 255]).round().clip(0, 255).astype(np.uint8)


def badge(edge):
    return Field(96).add(np.zeros((384, 384)), NIGHT).disc(0, 0, 0.98, NIGHT).ring(0.93, 0.07, edge)


def spiral(cx, cy, sign, turn, n=60):
    # a charged particle losing speed in a magnetic field: r = e^(-kt)
    return [(cx + sign * 0.4 * math.exp(-0.16 * t) * math.cos(t + turn) - sign * 0.4 * math.cos(turn),
             cy + 0.4 * math.exp(-0.16 * t) * math.sin(t + turn) - 0.4 * math.sin(turn)) for t in np.linspace(0, 11, n)]


def icon_antimatter():
    f = badge(VIOLET).ring(0.62, 0.05, VIOLET).ring(0.44, 0.045, MAGENTA, math.pi, 1.5 * math.pi).ring(0.44, 0.045, MAGENTA, 0, 0.5 * math.pi)
    f.glow(0, 0, 0.46, MAGENTA, 1.2).disc(0, 0, 0.26, mix(MAGENTA, WHITE, 0.35)).curve([(-0.13, 0), (0.13, 0)], 0.07, NIGHT).curve([(0, -0.13), (0, 0.13)], 0.07, NIGHT)
    d = 0.62 / math.sqrt(2)
    return f.glow(d, -d, 0.3, CYAN, 1.5, 0.7).disc(d, -d, 0.13, CYAN)


def icon_drives():
    f = badge(CYAN)
    f.polygon([(-y * 0.42, 0.12 - x * 0.075) for x, y in outline(plume(11, 0.75), -11, 0)], MAGENTA)
    f.polygon([(-y * 0.36, 0.12 - x * 0.075) for x, y in outline(plume(7, 0.45), -7, 0)], WHITE)
    bell = [(0.12 + 0.3 * math.sqrt(t), -0.32 + 0.5 * t) for t in np.linspace(0, 1, 16)]
    f.polygon(bell + [(-x, y) for x, y in reversed(bell)], (176, 190, 224))
    return f.disc(0, -0.45, 0.24, VIOLET).glow(0, -0.45, 0.22, WHITE, 1.0)


def icon_synthesis():
    f = badge(MAGENTA).curve([(0, 0.78), (0, 0.18)], 0.05, WHITE)
    f.curve(spiral(0, 0.18, 1, math.pi), 0.06, CYAN).curve(spiral(0, 0.18, -1, math.pi), 0.06, MAGENTA)
    return f.glow(0, 0.18, 0.2, WHITE, 1.0)


def icon_catapult():
    f = badge(MAGENTA)
    for i in range(4):  # an accelerator: each coil wider apart than the last
        x = -0.62 + 0.13 * i + 0.055 * i * i
        f.curve([(x + 0.1 * math.sin(t), 0.42 * math.cos(t)) for t in np.linspace(0, TAU, 40)], 0.07, mix(VIOLET, CYAN, i / 3))
    return f.curve([(-0.7, 0), (0.5, 0)], 0.04, WHITE).glow(0.6, 0, 0.32, MAGENTA, 1.2).disc(0.6, 0, 0.12, WHITE)


def icon_crystalline():
    f, light = badge(CYAN), np.array([-0.5, -0.85])
    hexagon = [(0.62 * math.sin(TAU * i / 6), -0.72 * math.cos(TAU * i / 6)) for i in range(6)]
    table = [(0.55 * x, 0.55 * y) for x, y in hexagon]
    for i in range(6):  # each facet lit by how it faces the light
        j = (i + 1) % 6
        n = np.array(hexagon[i]) + np.array(hexagon[j])
        lit = 0.5 + 0.5 * float(n @ light) / (np.linalg.norm(n) * np.linalg.norm(light))
        f.polygon([hexagon[i], hexagon[j], table[j], table[i]], mix((18, 74, 128), (190, 245, 255), lit))
    return f.polygon(table, CYAN).polygon([table[5], table[0], (0, 0)], mix(CYAN, WHITE, 0.6))


def icon_cruiser():
    f, k, s = badge(VIOLET), 0.062, math.sqrt(0.5)
    place = lambda x, y: ((x + y) * s * k, (y - x) * s * k)
    for l in cruiser_layers():
        if "polygon" in l:
            p, dx = l["polygon"], l.get("x", 0)
            c = l["fill"]
            f.polygon([place(p[i] + dx, p[i + 1]) for i in range(0, len(p), 2)], tuple(int(c[i:i + 2], 16) for i in (3, 5, 7)))
        elif "model" in l:
            f.curve([place(l["x"] + 4 * math.cos(t), 4 * math.sin(t)) for t in np.linspace(0, TAU, 48)], 0.09, MAGENTA)
    return f.glow(*place(-1.5, 0), 0.2, WHITE, 1.0)


def plasma_frame(phase):
    """one of 16 moments of a rotating three-armed swirl; the last leads back into the first"""
    f = Field(48, 3)
    arms = 0.5 + 0.5 * np.cos(3 * f.a + 7 * f.r - TAU * phase)
    fade = np.clip(1 - f.r, 0, 1)
    f.add(fade ** 0.8 * (0.25 + 0.75 * arms), MAGENTA).add(fade ** 2.2 * (0.55 + 0.45 * arms), CYAN)
    return f.glow(0, 0, 0.45, WHITE, 0.9).pixels()


def spark():
    f = Field(32)
    # |x|^0.5 + |y|^0.5 = 1, a four-pointed star
    return f.add(np.clip(1.15 - np.sqrt(np.abs(f.x)) - np.sqrt(np.abs(f.y)), 0, 1) * 2.2, WHITE).glow(0, 0, 0.6, WHITE, 1.5, 0.8)


def png(name, pixels):
    Image.fromarray(pixels, "RGBA").save(asset(name), optimize=True)


# ---------------------------------------------------------------- sound: sums of sines and filtered noise

RATE = 44100


def ogg(name, left, right, quality):
    path, wav = asset(name), WORK / (Path(name).stem + ".wav")
    WORK.mkdir(parents=True, exist_ok=True)
    data = (np.clip(np.column_stack([left, right]), -1, 1) * 32767).astype("<i2")
    with wave.open(str(wav), "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(data.tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", str(quality),
                    "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(path)], check=True)


def seconds(s):
    return np.arange(int(RATE * s)) / RATE


def swept(freq):
    return np.sin(TAU * np.cumsum(freq) / RATE)


def noise(n, cutoff, seed):
    spec = np.fft.rfft(np.random.default_rng(seed).standard_normal(n))
    spec *= 1 / (1 + (np.fft.rfftfreq(n, 1 / RATE) / cutoff) ** 4)
    out = np.fft.irfft(spec, n)
    return out / np.abs(out).max()


def space(dry, peak):
    """a faint stereo echo, like the game's own effects"""
    left, right = dry.copy(), dry.copy()
    for i, (delay, gain) in enumerate([(0.11, 0.3), (0.19, 0.22), (0.31, 0.14), (0.47, 0.08)]):
        d = int(delay * RATE)
        side = left if i % 2 else right
        side[d:] += gain * dry[:-d]
    end = np.minimum(1, (len(dry) - np.arange(len(dry))) / (0.08 * RATE))
    top = max(np.abs(left).max(), np.abs(right).max())
    return left * end * peak / top, right * end * peak / top


def sounds():
    t = seconds(1.8)
    whoosh = noise(len(t), 900, 1) * np.sin(np.pi * np.minimum(1, t / 1.5)) ** 2
    ogg("sfx/drive.ogg", *space(0.7 * swept(70 + 260 * t ** 2) * np.minimum(1, t / 0.3) * np.exp(-0.8 * t) + 0.6 * whoosh, 0.7), 3)
    t = seconds(1.6)
    blast = noise(len(t), 2600, 2) * np.exp(-7 * t) + 0.9 * swept(38 + 110 * np.exp(-9 * t)) * np.exp(-3 * t)
    ogg("sfx/annihilation.ogg", *space(blast + 0.25 * swept(2400 * np.exp(-3 * t) + 200) * np.exp(-6 * t), 0.8), 3)
    t = seconds(1.2)
    # partials of a struck bar, which are not whole multiples of each other
    bell = sum(g * np.sin(TAU * 523.25 * k * t) * np.exp(-(3 + 2 * k) * t) for k, g in ((1, 1), (2.756, 0.5), (5.404, 0.25)))
    ogg("sfx/contained.ogg", *space(bell * np.minimum(1, t / 0.004), 0.5), 3)
    t = seconds(2.0)
    fold = swept(110 * 2 ** (3 * np.sin(np.pi * t / 2) ** 4)) * np.sin(np.pi * t / 2) ** 2
    ogg("sfx/jump.ogg", *space(0.7 * fold + 0.5 * noise(len(t), 1500, 3) * np.exp(-((t - 1.0) / 0.22) ** 2), 0.7), 3)


def music():
    length, ramp = 32, 4
    t = seconds(length)
    left, right = np.zeros(len(t)), np.zeros(len(t))
    whole = lambda f: round(f * length) / length  # a whole number of waves in the loop, so its end meets its start
    chords = [(110.0, 164.81, 220.0, 261.63), (87.31, 130.81, 220.0, 261.63), (98.0, 146.83, 196.0, 246.94), (82.41, 123.47, 196.0, 246.94)]
    for i, chord in enumerate(chords):
        centre = (i + 0.5) * length / 4
        d = (t - centre + length / 2) % length - length / 2
        swell = np.cos(np.clip(np.abs(d) / 8, 0, 1) * np.pi / 2) ** 2  # neighbours add up to one
        for j, f in enumerate(chord):
            for k, g in ((1, 1.0), (2, 0.35), (3, 0.12)):
                drift = 1 / length * (j + 1)
                left += swell * g * np.sin(TAU * whole(f * k) * t + j)
                right += swell * g * np.sin(TAU * (whole(f * k) + drift) * t + j + 1)
    for n in range(32):  # sparse high notes, by the golden ratio so they never fall into a pattern
        chord = chords[n * len(chords) // 32]
        f, at, pan = whole(chord[int(n * 0.618034 * 4) % 4] * 4), n + 0.35 * ((n * 0.618034) % 1), (n * 0.618034) % 1
        d = (t - at) % length
        note = 0.55 * np.sin(TAU * f * d) * np.exp(-2.2 * d) * np.minimum(1, d / 0.02)
        left += note * math.cos(pan * math.pi / 2)
        right += note * math.sin(pan * math.pi / 2)
    top = max(np.abs(left).max(), np.abs(right).max()) / 0.5
    left, right = left / top, right / top
    n = ramp * RATE
    up = np.sin(np.linspace(0, np.pi / 2, n)) ** 2
    ogg("music/frontier_loop.ogg", left, right, 1)
    ogg("music/frontier_in.ogg", left[-n:] * up, right[-n:] * up, 1)
    ogg("music/frontier_out.ogg", left[:n] * up[::-1], right[:n] * up[::-1], 1)


# ---------------------------------------------------------------- a font: every letter is a few straight strokes on a 4 x 6 grid

GLYPHS = {
    "A": "00 04 26 44 40|02 42", "B": "00 06 36 45 44 33 03|33 42 41 30 00", "C": "46 16 05 01 10 40", "D": "00 06 26 44 42 20 00",
    "E": "46 06 00 40|03 33", "F": "46 06 00|03 33", "G": "46 16 05 01 10 40 43 23", "H": "00 06|40 46|03 43", "I": "20 26|10 30|16 36",
    "J": "46 41 30 10 01", "K": "00 06|46 03 40", "L": "06 00 40", "M": "00 06 23 46 40", "N": "00 06 40 46", "O": "10 01 05 16 36 45 41 30 10",
    "P": "00 06 36 45 44 33 03", "Q": "10 01 05 16 36 45 41 30 10|22 40", "R": "00 06 36 45 44 33 03|23 40", "S": "46 16 05 04 13 33 42 41 30 00",
    "T": "06 46|26 20", "U": "06 01 10 30 41 46", "V": "06 20 46", "W": "06 10 23 30 46", "X": "00 46|06 40", "Y": "06 23 46|23 20",
    "Z": "06 46 00 40", "0": "10 01 05 16 36 45 41 30 10|11 35", "1": "05 26 20|00 40", "2": "05 16 36 45 44 00 40", "3": "06 46 23 42 41 30 10 01",
    "4": "30 36 02 42", "5": "46 06 04 34 43 41 30 00", "6": "46 16 05 01 10 30 41 42 33 03", "7": "06 46 10", "8": "13 04 05 16 36 45 44 33 13 02 01 10 30 41 42 33",
    "9": "00 30 41 45 36 16 05 04 13 43", ".": "20 20", ",": "21 10", "-": "13 33", "+": "03 43|21 25", "=": "02 42|04 44", ":": "21 21|24 24",
    "/": "00 46", "%": "00 46|05 05|41 41", "\u00b7": "23 23", "\u00b2": "16 26 25 14 24", " ": "",
}


def ttf(name, unit=130, weight=78):
    glyphs, widths, cmap = [b""], [600], {}
    for ch, strokes in GLYPHS.items():
        contours = []
        for line in filter(None, strokes.split("|")):
            pts = [(int(p[0]) * unit + 70, int(p[1]) * unit) for p in line.split()]
            for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
                d, h = math.hypot(x1 - x0, y1 - y0), weight / 2
                ux, uy = ((x1 - x0) / d * h, (y1 - y0) / d * h) if d else (h, 0)
                contours.append([(round(x), round(y)) for x, y in ((x0 - ux + uy, y0 - uy - ux), (x0 - ux - uy, y0 - uy + ux),
                                                                    (x1 + ux - uy, y1 + uy + ux), (x1 + ux + uy, y1 + uy - ux))])
        cmap[ord(ch)] = len(glyphs)
        if ch.isalpha():
            cmap[ord(ch.lower())] = len(glyphs)
        pts = [p for c in contours for p in c]
        if not pts:
            glyphs.append(b"")
        else:
            xs, ys = [p[0] for p in pts], [p[1] for p in pts]
            g = struct.pack(">5h", len(contours), min(xs), min(ys), max(xs), max(ys))
            g += b"".join(struct.pack(">H", 4 * i + 3) for i in range(len(contours))) + struct.pack(">H", 0) + b"\x01" * len(pts)
            for v in (xs, ys):
                g += b"".join(struct.pack(">h", b - a) for a, b in zip([0] + v, v))
            glyphs.append(g + b"\0" * (-len(g) % 4))
        widths.append(4 * unit + 140 + weight // 2 if ch != " " else 380)
    loca = [0]
    for g in glyphs:
        loca.append(loca[-1] + len(g))
    count, codes = len(glyphs), sorted(cmap)
    seg = len(codes) + 1
    span = 2 ** int(math.log2(seg))
    sub = struct.pack(">7H", 4, 16 + 8 * seg, 0, seg * 2, span * 2, int(math.log2(span)), (seg - span) * 2)
    sub += b"".join(struct.pack(">H", c) for c in codes + [0xFFFF]) + b"\0\0" + b"".join(struct.pack(">H", c) for c in codes + [0xFFFF])
    sub += b"".join(struct.pack(">H", (cmap[c] - c) & 0xFFFF) for c in codes) + struct.pack(">H", 1) + b"\0\0" * seg
    names = {1: "Frontier", 2: "Regular", 3: "AntimatterFrontier", 4: "Frontier", 5: "Version 1.0", 6: "Frontier-Regular"}
    recs, text = b"", b""
    for i, s in names.items():
        e = s.encode("utf-16-be")
        recs += struct.pack(">6H", 3, 1, 0x409, i, len(e), len(text))
        text += e
    top, low, wide = 6 * unit + weight, -weight, max(widths)
    tables = {
        b"OS/2": struct.pack(">HhHHH", 4, 600, 400, 5, 0) + struct.pack(">10h", 650, 700, 0, 140, 650, 700, 0, 480, 50, 260) + struct.pack(">h", 0)
                 + b"\0" * 10 + struct.pack(">4L", 1, 0, 0, 0) + b"NAGS" + struct.pack(">3H", 0x40, 32, 0xB7) + struct.pack(">3h", top, low, 90)
                 + struct.pack(">2H", top, -low) + struct.pack(">2L", 1, 0) + struct.pack(">2h", 6 * unit, 6 * unit) + struct.pack(">3H", 0, 32, 1),
        b"cmap": struct.pack(">HHHHL", 0, 1, 3, 1, 12) + sub,
        b"glyf": b"".join(glyphs),
        b"head": struct.pack(">LLLLHHqqhhhhHHhhh", 0x10000, 0x10000, 0, 0x5F0F3CF5, 3, 1000, 0, 0, 0, low, wide, top, 0, 8, 2, 1, 0),
        b"hhea": struct.pack(">L3hH11hH", 0x10000, top, low, 90, wide, 0, 0, wide, 1, 0, 0, 0, 0, 0, 0, 0, count),
        b"hmtx": b"".join(struct.pack(">Hh", w, 0 if not g else struct.unpack(">h", g[2:4])[0]) for w, g in zip(widths, glyphs)),
        b"loca": b"".join(struct.pack(">L", o) for o in loca),
        b"maxp": struct.pack(">L14H", 0x10000, count, 64, 16, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0),
        b"name": struct.pack(">3H", 0, len(names), 6 + 12 * len(names)) + recs + text,
        b"post": struct.pack(">LLhhLLLLL", 0x30000, 0, -100, 50, 0, 0, 0, 0, 0),
    }
    check = lambda b: sum(struct.unpack(">%dL" % (len(b) // 4), b)) & 0xFFFFFFFF
    pad = lambda b: b + b"\0" * (-len(b) % 4)
    p = 2 ** int(math.log2(len(tables)))
    head = struct.pack(">LHHHH", 0x10000, len(tables), p * 16, int(math.log2(p)), (len(tables) - p) * 16)
    at, body = 12 + 16 * len(tables), b""
    for tag, b in tables.items():
        head += tag + struct.pack(">LLL", check(pad(b)), at + len(body), len(b))
        body += pad(b)
    font = bytearray(head + body)
    where = at + body.index(tables[b"head"]) + 8
    font[where:where + 4] = struct.pack(">L", (0xB1B0AFBA - check(bytes(font))) & 0xFFFFFFFF)
    path = asset(name)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(font)


# ---------------------------------------------------------------- what the game uses each file for

def visuals():
    own = "antimatter_frontier:"
    icon = lambda target, image: {"type": "icon", "target": target, "image": "icons/%s.png" % image}
    files = {
        "ships": [{"type": "ship", "target": own + "antimatter_cruiser", "layers": cruiser_layers()}],
        "icons": [icon(own + "antimatter", "antimatter"), icon(own + "antimatter_drives", "antimatter_drives"),
                  icon(own + "positron_synthesis", "positron_synthesis"), icon(own + "crystalline", "crystalline"),
                  icon(own + "antimatter_cruiser", "antimatter_cruiser"), icon("solarsim:antimatter_catapult", "antimatter_catapult")],
        "audio": [{"type": "sound", "target": "solarsim:sfx/jump", "file": "sfx/jump.ogg", "volume": 0.9},
                  {"type": "music", "target": "solarsim:music/galaxy", "intro": "music/frontier_in.ogg", "loop": "music/frontier_loop.ogg",
                   "outro": "music/frontier_out.ogg", "volume": 0.8}],
        "effects": [{"type": "effect", "id": own + "annihilation", "count": 90, "seconds": 1.1, "speed": 190, "size": 9, "endSize": 1,
                     "color": hexa(WHITE), "endColor": hexa(MAGENTA, 0), "sprite": "effects/spark.png"},
                    {"type": "effect", "id": own + "contained", "count": 28, "seconds": 0.9, "speed": 60, "size": 5, "endSize": 0,
                     "color": hexa(CYAN), "endColor": hexa(VIOLET, 0), "gravity": -40, "sprite": "effects/spark.png"}],
    }
    for name, entries in files.items():
        lines = ",\n".join("  " + json.dumps(e) for e in entries)
        folder = (FULL if name == "effects" else COMMON) / "data/visuals"
        folder.mkdir(parents=True, exist_ok=True)
        (folder / (name + ".json")).write_text('{"visuals": [\n' + lines + "\n]}\n", encoding="utf-8", newline="\n")


def main():
    for name, make in (("antimatter", icon_antimatter), ("antimatter_drives", icon_drives), ("positron_synthesis", icon_synthesis),
                       ("antimatter_catapult", icon_catapult), ("crystalline", icon_crystalline), ("antimatter_cruiser", icon_cruiser)):
        png("icons/%s.png" % name, make().pixels())
    png("ships/plasma.png", np.vstack([np.hstack([plasma_frame((4 * r + c) / 16) for c in range(4)]) for r in range(4)]))
    png("effects/spark.png", spark().pixels())
    asset("ships/containment_ring.obj").write_text(torus_obj(), encoding="utf-8", newline="\n")
    ttf("fonts/frontier.ttf")
    sounds()
    music()
    visuals()
    for assets in (COMMON / "assets", FULL / "assets"):
        for p in sorted(assets.rglob("*")):
            if p.is_file():
                print("%8d  %s" % (p.stat().st_size, p.relative_to(ROOT).as_posix()))


if __name__ == "__main__":
    main()
