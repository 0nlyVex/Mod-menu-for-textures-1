import sys, os, math, time
import numpy as np
from PIL import Image

OUT = "/home/claude/nrc-customizer/src/main/resources/assets/nrctweaks/textures/sky"
RES = 1024

# ---------- noise helpers ----------
def hsh(ix, iy, iz, seed):
    h = (ix.astype(np.int32).astype(np.uint32) * np.uint32(73856093)) ^ \
        (iy.astype(np.int32).astype(np.uint32) * np.uint32(19349663)) ^ \
        (iz.astype(np.int32).astype(np.uint32) * np.uint32(83492791)) ^ \
        np.uint32((seed * 2654435761) & 0xFFFFFFFF)
    h ^= h >> np.uint32(13)
    h = h * np.uint32(1274126177)
    h ^= h >> np.uint32(16)
    return (h & np.uint32(0xFFFF)).astype(np.float32) / 65535.0

def vnoise(x, y, z, seed=1):
    fx, fy, fz = np.floor(x), np.floor(y), np.floor(z)
    tx, ty, tz = x - fx, y - fy, z - fz
    tx = tx * tx * (3 - 2 * tx); ty = ty * ty * (3 - 2 * ty); tz = tz * tz * (3 - 2 * tz)
    def c(a, b, d): return hsh(fx + a, fy + b, fz + d, seed)
    x00 = c(0,0,0) * (1 - tx) + c(1,0,0) * tx
    x10 = c(0,1,0) * (1 - tx) + c(1,1,0) * tx
    x01 = c(0,0,1) * (1 - tx) + c(1,0,1) * tx
    x11 = c(0,1,1) * (1 - tx) + c(1,1,1) * tx
    y0 = x00 * (1 - ty) + x10 * ty
    y1 = x01 * (1 - ty) + x11 * ty
    return y0 * (1 - tz) + y1 * tz

def fbm(x, y, z, octaves=4, seed=1):
    s = np.zeros_like(x, dtype=np.float32); a = 0.5; tot = 0.0; f = 1.0
    for i in range(octaves):
        s += a * vnoise(x * f + i * 11.3, y * f + i * 5.7, z * f + i * 3.1, seed + i)
        tot += a; a *= 0.5; f *= 2.03
    return s / tot

def sstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)

def grad(y, stops):
    ys = [s[0] for s in stops]
    out = np.empty(y.shape + (3,), dtype=np.float32)
    for ch in range(3):
        out[..., ch] = np.interp(y, ys, [s[1][ch] for s in stops])
    return out

def mix(a, b, t):
    return a * (1 - t[..., None]) + b * t[..., None]

def dirv(az_deg, el_deg):
    az, el = math.radians(az_deg), math.radians(el_deg)
    return np.array([math.cos(el) * math.sin(az), math.sin(el), -math.cos(el) * math.cos(az)], dtype=np.float32)

def dot(x, y, z, v): return x * v[0] + y * v[1] + z * v[2]

def starfield(x, y, z, scale, thresh, seed, size=0.02):
    cx, cy, cz = x * scale, y * scale, z * scale
    ix, iy, iz = np.floor(cx), np.floor(cy), np.floor(cz)
    h = hsh(ix, iy, iz, seed)
    jx = hsh(ix, iy, iz, seed + 7); jy = hsh(ix, iy, iz, seed + 13); jz = hsh(ix, iy, iz, seed + 29)
    d2 = (cx - ix - jx) ** 2 + (cy - iy - jy) ** 2 + (cz - iz - jz) ** 2
    br = np.exp(-d2 / (size * size)) * sstep(thresh, 1.0, h)
    return br.astype(np.float32)

def mountains(x, y, z, base, amp, freq, seed):
    az = np.arctan2(x, -z)
    el = np.arcsin(np.clip(y, -1, 1))
    n = fbm(np.cos(az) * freq, np.sin(az) * freq, np.zeros_like(az) + seed, 4, seed)
    ridge = base + amp * n
    return sstep(0.004, -0.004, el - ridge)  # 1 inside the mountain

def finish(rgb, x, y, z):
    d = (hsh(np.floor(x * 4000), np.floor(y * 4000), np.floor(z * 4000), 99) - 0.5) / 255.0
    rgb = np.clip(rgb + d[..., None], 0, 1)
    return (rgb * 255 + 0.5).astype(np.uint8)

def clouds(x, y, z, scale, stretch, t0, t1, seed, off=(0, 0, 0), octaves=4):
    d = fbm(x * scale + off[0], y * scale * stretch + off[1], z * scale + off[2], octaves, seed)
    return sstep(t0, t1, d), d

# ---------- sky definitions ----------
def sky_sunset(x, y, z):
    sun = dirv(40, 6)
    c = grad(y, [(-1, (.2, .08, .22)), (-0.02, (.9, .35, .3)), (0.0, (1.0, .62, .32)), (0.12, (.98, .42, .45)),
                 (0.35, (.5, .27, .62)), (1, (.1, .1, .32))])
    s = np.clip(dot(x, y, z, sun), -1, 1)
    c += np.array([1, .6, .25], dtype=np.float32) * (np.exp((s - 1) * 14)[..., None] * .9)
    c += np.array([1, .8, .5], dtype=np.float32) * (sstep(0.9992, 0.9996, s)[..., None] * 1.2)
    m, d = clouds(x, y, z, 2.6, 3.2, .48, .78, 3)
    m *= sstep(-.02, .12, y)
    lit = np.clip(.3 + np.exp((s - 1) * 4), 0, 1)
    ccol = mix(np.array([.28, .16, .4], dtype=np.float32), np.array([1, .6, .4], dtype=np.float32), lit)
    c = mix(c, ccol, m * .85)
    st = starfield(x, y, z, 70, .93, 5, .03) * sstep(.35, .8, y)
    c += st[..., None] * .6
    return c

def sky_sakura(x, y, z):
    sun = dirv(-30, 38)
    c = grad(y, [(-1, (.95, .75, .85)), (0, (1, .85, .9)), (.3, (.98, .78, .9)), (.7, (.72, .8, .98)), (1, (.55, .7, .95))])
    s = dot(x, y, z, sun)
    c += np.array([1, .95, .9], dtype=np.float32) * (np.exp((s - 1) * 60)[..., None] * .22)
    c = mix(c, np.array([1, .98, .95], dtype=np.float32), sstep(0.9988, 0.9992, s))
    m, _ = clouds(x, y, z, 2.2, 2.6, .5, .85, 11)
    m *= sstep(-.05, .2, y)
    c = mix(c, np.array([1, .93, .96], dtype=np.float32), m * .8)
    # drifting petals (soft pink blobs of two sizes)
    for scale, thr, sz, seed, a in ((22, .72, .09, 21, .85), (45, .8, .07, 31, .7), (9, .55, .1, 41, .55)):
        p = starfield(x, y, z, scale, thr, seed, sz)
        c = mix(c, np.array([1, .6, .75], dtype=np.float32), np.clip(p * a * 1.6, 0, 1))
    # blossom clusters hanging from the upper edge
    b = fbm(x * 5 + 3, y * 5, z * 5, 4, 51)
    blossom = sstep(.55, .7, b) * sstep(.55, .9, y)
    c = mix(c, np.array([1, .72, .82], dtype=np.float32), blossom * .55)
    return c

def sky_night(x, y, z):
    moon = dirv(-60, 30)
    c = grad(y, [(-1, (.02, .03, .07)), (0, (.08, .12, .28)), (.25, (.04, .07, .2)), (1, (.01, .02, .09))])
    s = dot(x, y, z, moon)
    c += np.array([.5, .6, 1], dtype=np.float32) * (np.exp((s - 1) * 30)[..., None] * .6)
    c = mix(c, np.array([1, .98, .9], dtype=np.float32), sstep(0.9975, 0.9981, s))
    st = starfield(x, y, z, 55, .86, 61, .035) + starfield(x, y, z, 120, .9, 62, .03) * .8 + starfield(x, y, z, 26, .9, 63, .05)
    c += np.clip(st, 0, 1)[..., None] * np.array([.9, .95, 1], dtype=np.float32)
    m, _ = clouds(x, y, z, 2.0, 3, .56, .85, 71)
    m *= sstep(0, .25, y) * .45
    c = mix(c, np.array([.12, .16, .35], dtype=np.float32), m)
    return c

def sky_galaxy(x, y, z):
    n = np.array([.35, .8, .5], dtype=np.float32); n /= np.linalg.norm(n)
    c = np.zeros(x.shape + (3,), dtype=np.float32) + np.array([.015, .01, .04], dtype=np.float32)
    band = np.exp(-(dot(x, y, z, n) ** 2) / .035)
    dust = fbm(x * 4, y * 4, z * 4, 5, 81)
    neb = fbm(x * 2.2 + 9, y * 2.2, z * 2.2, 4, 91)
    core = np.clip(band * (.35 + dust * 1.1), 0, 1.4)
    c += core[..., None] * mix(np.zeros(x.shape + (3,), dtype=np.float32) + np.array([.35, .3, .85], dtype=np.float32),
                              np.zeros(x.shape + (3,), dtype=np.float32) + np.array([1, .55, .8], dtype=np.float32), neb) * .9
    c += (sstep(.45, .8, neb) * .35)[..., None] * np.array([.2, .5, .9], dtype=np.float32)
    c *= (1 - sstep(.5, .8, dust) * band * .6)[..., None]
    st = starfield(x, y, z, 60, .84, 83, .03) + starfield(x, y, z, 130, .85, 84, .03) * (.6 + band * 2)
    c += np.clip(st, 0, 1.2)[..., None] * np.array([.95, .95, 1], dtype=np.float32)
    big = starfield(x, y, z, 14, .93, 85, .06)
    c += big[..., None] * np.array([1, .85, .6], dtype=np.float32) * 1.3
    return c

def sky_purple(x, y, z):
    moon = dirv(150, 33)
    c = grad(y, [(-1, (.3, .12, .45)), (0, (1, .55, .8)), (.2, (.78, .4, .85)), (.55, (.4, .22, .72)), (1, (.16, .1, .45))])
    m, d = clouds(x, y, z, 2.4, 2.8, .45, .8, 101)
    m *= sstep(-.03, .15, y)
    c = mix(c, np.array([1, .72, .92], dtype=np.float32), m * .7)
    st = starfield(x, y, z, 60, .88, 103, .035) + starfield(x, y, z, 24, .93, 104, .06)
    c += np.clip(st, 0, 1)[..., None] * np.array([1, .9, 1], dtype=np.float32) * sstep(.1, .5, y)[..., None]
    s = dot(x, y, z, moon)
    c += np.array([1, .7, .95], dtype=np.float32) * (np.exp((s - 1) * 18)[..., None] * .55)
    disc = sstep(0.9955, 0.9958, s)
    cut = sstep(0.9962, 0.9959, dot(x, y, z, dirv(158, 36)))  # crescent bite
    c = mix(c, np.array([1, .96, .98], dtype=np.float32), disc * (1 - cut))
    return c

def sky_blue(x, y, z):
    sun = dirv(-20, 48)
    c = grad(y, [(-1, (.7, .85, 1)), (0, (.78, .9, 1)), (.25, (.45, .72, 1)), (.7, (.2, .5, .95)), (1, (.1, .38, .88))])
    s = dot(x, y, z, sun)
    c += np.array([1, .98, .85], dtype=np.float32) * (np.exp((s - 1) * 25)[..., None] * .8)
    c = mix(c, np.array([1, 1, .95], dtype=np.float32), sstep(0.9985, 0.9989, s))
    sc = 2.4
    m, d = clouds(x, y, z, sc, 2.2, .5, .78, 111, octaves=5)
    sh = sun * .06
    _, d2 = clouds(x + sh[0], y + sh[1], z + sh[2], sc, 2.2, .5, .78, 111, octaves=5)
    shade = np.clip((d - d2) * 9 + .55, 0, 1)
    ccol = mix(np.zeros(x.shape + (3,), dtype=np.float32) + np.array([.62, .72, .9], dtype=np.float32),
               np.zeros(x.shape + (3,), dtype=np.float32) + np.array([1, 1, 1], dtype=np.float32), shade)
    m *= sstep(-.08, .1, y)
    c = mix(c, ccol, m * .95)
    return c

def sky_demon(x, y, z):
    moon = dirv(20, 24)
    c = grad(y, [(-1, (.08, 0, 0)), (0, (.45, .05, .04)), (.12, (.3, .03, .05)), (.45, (.12, .01, .05)), (1, (.04, 0, .03))])
    s = dot(x, y, z, moon)
    c += np.array([1, .15, .1], dtype=np.float32) * (np.exp((s - 1) * 16)[..., None] * .3)
    disc = sstep(0.985, 0.9855, s)
    tex = fbm(x * 40, y * 40, z * 40, 3, 121)
    c = mix(c, np.array([1, .12, .08], dtype=np.float32) * (.65 + tex[..., None] * .5), disc)
    m, d = clouds(x, y, z, 2.8, 3.4, .46, .75, 123, octaves=5)
    m *= sstep(-.03, .12, y)
    lit = np.clip(np.exp((s - 1) * 6) * 1.4, 0, 1)
    ccol = mix(np.zeros(x.shape + (3,), dtype=np.float32) + np.array([.05, .0, .02], dtype=np.float32),
               np.zeros(x.shape + (3,), dtype=np.float32) + np.array([.9, .2, .1], dtype=np.float32), lit)
    c = mix(c, ccol, m * .9)
    em = starfield(x, y, z, 70, .9, 125, .02) + starfield(x, y, z, 35, .92, 126, .03)
    c += np.clip(em, 0, 1)[..., None] * np.array([1, .5, .1], dtype=np.float32) * sstep(-.1, .4, y)[..., None]
    return c

def sky_japanese(x, y, z):
    sun = dirv(0, 9)
    c = grad(y, [(-1, (.15, .06, .12)), (0, (1, .72, .42)), (.1, (.98, .55, .4)), (.3, (.55, .42, .62)), (.7, (.2, .28, .55)), (1, (.08, .12, .38))])
    s = dot(x, y, z, sun)
    c += np.array([1, .75, .4], dtype=np.float32) * (np.exp((s - 1) * 28)[..., None] * 1.0)
    c = mix(c, np.array([1, .35, .25], dtype=np.float32), sstep(0.9987, 0.9990, s))
    # flat, streaky ukiyo-e style clouds
    m, _ = clouds(x * 1.0, y, z, 1.8, 7.5, .5, .72, 131)
    m *= sstep(0, .22, y) * sstep(.55, .2, y)
    c = mix(c, np.array([1, .78, .7], dtype=np.float32), m * .65)
    # layered mountains + Fuji-like cone
    az = np.arctan2(x, -z)
    el = np.arcsin(np.clip(y, -1, 1))
    fuji_h = .02 + .2 * np.clip(1 - np.abs(az - math.radians(-35)) / .42, 0, 1) ** 1.25
    fuji = sstep(.003, -.003, el - fuji_h)
    snow = fuji * sstep(.16, .18, el) * 1.0
    far = mountains(x, y, z, .01, .1, 3, 141)
    mid = mountains(x, y, z, .0, .075, 5, 151)
    near = mountains(x, y, z, -.02, .06, 7, 161)
    c = mix(c, np.array([.62, .4, .55], dtype=np.float32), far * .9)
    c = mix(c, np.array([.45, .3, .5], dtype=np.float32), fuji)
    c = mix(c, np.array([1, .85, .85], dtype=np.float32), snow * .85)
    c = mix(c, np.array([.3, .2, .4], dtype=np.float32), mid)
    c = mix(c, np.array([.14, .09, .2], dtype=np.float32), near)
    return c

SKIES = {
    "anime_sunset": sky_sunset, "sakura": sky_sakura, "anime_night": sky_night, "galaxy": sky_galaxy,
    "purple_dream": sky_purple, "blue_anime": sky_blue, "demon": sky_demon, "japanese": sky_japanese,
}
PREVIEW_AZ = {"anime_sunset": 40, "sakura": -30, "anime_night": -60, "galaxy": 0, "purple_dream": 150,
              "blue_anime": -20, "demon": 20, "japanese": 0}

FACES = {  # forward, right, up
    "north": ((0, 0, -1), (1, 0, 0), (0, 1, 0)),
    "south": ((0, 0, 1), (-1, 0, 0), (0, 1, 0)),
    "east": ((1, 0, 0), (0, 0, 1), (0, 1, 0)),
    "west": ((-1, 0, 0), (0, 0, -1), (0, 1, 0)),
    "up": ((0, 1, 0), (1, 0, 0), (0, 0, -1)),
    "down": ((0, -1, 0), (1, 0, 0), (0, 0, 1)),
}

def face_dirs(f, r, u, n):
    g = (np.arange(n, dtype=np.float32) + .5) / n * 2 - 1
    a, b = np.meshgrid(g, -g)  # b: +1 at top row
    f, r, u = [np.array(v, dtype=np.float32) for v in (f, r, u)]
    vx = f[0] + a * r[0] + b * u[0]; vy = f[1] + a * r[1] + b * u[1]; vz = f[2] + a * r[2] + b * u[2]
    l = np.sqrt(vx * vx + vy * vy + vz * vz)
    return vx / l, vy / l, vz / l

def build(name, res=RES):
    fn = SKIES[name]
    os.makedirs(f"{OUT}/{name}", exist_ok=True)
    t = time.time()
    for face, (f, r, u) in FACES.items():
        x, y, z = face_dirs(f, r, u, res)
        img = finish(fn(x, y, z), x, y, z)
        Image.fromarray(img, "RGB").save(f"{OUT}/{name}/{face}.png", optimize=True)
    # preview (panorama crop, 16:9)
    W, H = 640, 360
    az0 = PREVIEW_AZ[name]
    gx = (np.arange(W, dtype=np.float32) / W - .5) * math.radians(120) + math.radians(az0)
    gy = (1 - np.arange(H, dtype=np.float32) / H) * math.radians(75) - math.radians(12)
    az, el = np.meshgrid(gx, gy)
    x = np.cos(el) * np.sin(az); y = np.sin(el); z = -np.cos(el) * np.cos(az)
    os.makedirs(f"{OUT}/preview", exist_ok=True)
    Image.fromarray(finish(fn(x, y, z), x, y, z), "RGB").save(f"{OUT}/preview/{name}.png", optimize=True)
    print(name, "done in", round(time.time() - t, 1), "s", flush=True)

if __name__ == "__main__":
    res = int(os.environ.get("RES", RES))
    for n in sys.argv[1:]:
        build(n, res)
