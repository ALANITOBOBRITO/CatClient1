"""Pikselowy świat w tle, kot i model gracza 3D. Wszystko rysowane kodem."""
import math, random
import pygame

W, H, GROUND = 480, 280, 214


def rnd(*key): return random.Random(repr(key)).random()


def mix(a, b, t): return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def noise_tile(colors, seed, extra=None):
    s, r = pygame.Surface((16, 16)), random.Random(seed)
    for x in range(16):
        for y in range(16): s.set_at((x, y), r.choice(colors))
    if extra: extra(s, r)
    return s


def make_tiles():
    dirt, stone = [(121, 85, 58), (134, 96, 67), (108, 75, 51), (128, 90, 62)], [(120, 120, 126), (112, 112, 118), (128, 128, 134)]
    green = [(104, 168, 62), (93, 154, 54), (116, 182, 70)]

    def grass(s, r):
        for x in range(16):
            for y in range(3 + r.randrange(3)): s.set_at((x, y), r.choice(green))

    def ore(color):
        def paint(s, r):
            for _ in range(5):
                x, y = r.randrange(2, 12), r.randrange(2, 12)
                s.fill(color, (x, y, 3, 2)); s.fill(mix(color, (255, 255, 255), 0.5), (x, y, 1, 1))
        return paint
    return {"grass": [noise_tile(dirt, i, grass) for i in range(4)], "dirt": [noise_tile(dirt, i + 9) for i in range(4)],
            "stone": [noise_tile(stone, i + 20) for i in range(4)],
            "ore": [noise_tile(stone, 40 + i, ore(c)) for i, c in enumerate(((90, 220, 215), (240, 200, 70), (225, 60, 50), (40, 40, 46)))],
            "log": [noise_tile([(92, 70, 42), (104, 80, 48), (82, 62, 37)], 60)],
            "leaf": [noise_tile([(62, 120, 44), (72, 136, 50), (52, 104, 38)], 61 + i) for i in range(3)]}


class World:
    DAY = 80  # sekund na dobę

    def __init__(self):
        self.tiles = make_tiles()
        self.surf = pygame.Surface((W, H))
        self.stars = [(random.randrange(W), random.randrange(150), random.random() * 6) for _ in range(90)]
        self.x = 0.0
        self.t = self.DAY * 0.08
        self.cache = {}

    def r(self, *key):
        """Stała losowość: ten sam klucz daje zawsze tę samą liczbę."""
        if key not in self.cache:
            if len(self.cache) > 6000: self.cache.clear()
            self.cache[key] = rnd(*key)
        return self.cache[key]

    def hills(self, offset, base, height, step, color):
        pts = [(0, H)]
        first = int(offset // step)
        for i in range(first, first + W // step + 3):
            y = base - round(self.r("hill", step, i) * height / 8) * 8
            pts += [(i * step - offset, y), ((i + 1) * step - offset, y)]
        pygame.draw.polygon(self.surf, color, pts + [(W, H)])

    def draw(self, dt):
        self.t += dt
        self.x += dt * 22
        s, phase = self.surf, self.t / self.DAY % 1
        sun = math.sin(phase * math.tau)                      # 1 = południe, -1 = północ
        day = max(0, min(1, sun * 2.2 + 0.5))
        dusk = max(0, 1 - abs(sun) * 3.2)
        top = mix(mix((10, 10, 34), (92, 150, 235), day), (92, 60, 140), dusk * 0.6)
        low = mix(mix((34, 30, 74), (190, 220, 250), day), (250, 150, 100), dusk * 0.85)
        for y in range(28): s.fill(mix(top, low, y / 27), (0, y * 8, W, 8))
        if day < 0.8:
            for x, y, p in self.stars:
                b = (1 - day) * (0.6 + 0.4 * math.sin(self.t * 2 + p))
                s.set_at((x, y), mix(s.get_at((x, y))[:3], (255, 255, 255), b))
        for shift, inner, outer in ((0, (255, 246, 190), (255, 220, 100)), (0.5, (235, 238, 250), (180, 186, 210))):
            a = (phase + shift) % 1
            if a < 0.5:
                x, y = round(a * 2 * (W + 60)) - 30, round(170 - math.sin(a * math.tau) * 140)
                s.fill(outer, (x - 13, y - 13, 26, 26)); s.fill(inner, (x - 10, y - 10, 20, 20))
        for i in range(7):
            x = (i * 97 - self.t * 5 - self.r("c", i) * 60) % (W + 120) - 90
            y, w = 38 + int(self.r("cy", i) * 60), 40 + int(self.r("cw", i) * 40)
            color = mix(low, (255, 255, 255), 0.35 + 0.45 * day)
            s.fill(color, (x, y, w, 8)); s.fill(color, (x + 10, y - 6, w - 24, 6))
        self.hills(self.x * 0.15, 186, 70, 24, mix(low, (70, 90, 130), 0.55))
        self.hills(self.x * 0.4, 208, 48, 16, mix(low, mix((14, 28, 30), (74, 124, 70), day), 0.8))
        first, off = int(self.x // 16), int(self.x)
        for c in range(first - 3, first + W // 16 + 4):
            if c % 7 == 3 and self.r("tree", c) > 0.35: self.tree(c * 16 - off, 3 + int(self.r("top", c) * 3), c)
        for c in range(first, first + W // 16 + 2):
            x, r = c * 16 - off, self.r("top", c)
            if r > 0.72:
                s.fill((70, 130, 48), (x + 7, GROUND - 6, 2, 6))
                s.fill([(240, 80, 80), (250, 210, 70), (190, 140, 250)][int(r * 100) % 3], (x + 6, GROUND - 9, 4, 4))
            elif r > 0.4:
                for k in range(3): s.fill((84, 146, 50), (x + 3 + k * 4, GROUND - 3 - int(self.r(c, k) * 4), 1, 7))
            for row in range(5):
                kind = "grass" if row == 0 else "dirt" if row < 2 + (r > 0.5) else "ore" if self.r("ore", c, row) > 0.86 else "stone"
                s.blit(self.tiles[kind][int(self.r(c, row, 9) * 4)], (x, GROUND + row * 16))
        if day < 1:
            shade = pygame.Surface((W, H - 100), pygame.SRCALPHA)
            shade.fill((8, 8, 40, round((1 - day) * 110)))
            s.blit(shade, (0, 100))
        if day < 0.35:
            for i in range(14):
                x = (self.r("f", i) * W * 2 - self.x * 0.9 + math.sin(self.t + i) * 12) % W
                y = 150 + self.r("fy", i) * 58 + math.sin(self.t * 1.7 + i * 2) * 6
                if math.sin(self.t * 3 + i * 1.7) > -0.2: s.fill((230, 255, 130), (x, y, 2, 2))
        self.light = 0.6 + 0.4 * day
        return s

    def tree(self, x, h, c):
        for i in range(h): self.surf.blit(self.tiles["log"][0], (x, GROUND - 16 * (i + 1)))
        for dx, dy in ((-2, 0), (-1, 0), (0, 0), (1, 0), (2, 0), (-1, 1), (0, 1), (1, 1), (0, 2), (2, 1) if c % 2 else (-2, 1)):
            self.surf.blit(self.tiles["leaf"][(dx + dy + c) % 3], (x + dx * 16, GROUND - 16 * (h + dy)))


def draw_cat(s, x, y, t, happy=0.0):
    """Kot idący w prawo; (x, y) to miejsce, gdzie stoją łapy."""
    dark, fur, stripe, white, pink = (42, 22, 12), (232, 146, 58), (192, 106, 32), (255, 243, 224), (245, 154, 168)
    eye = (111, 224, 122)
    hop = round(abs(math.sin(happy * math.pi)) * 16)
    y -= 20 + hop

    def r(c, a, b, w, h): s.fill(c, (x + a, y + b, w, h))
    for i, a in enumerate((3, 8, 17, 22)):
        k = math.sin(t * 7 + (0 if i in (0, 3) else math.pi))
        up = 2 if k > 0.3 and not hop else 0
        a += round(k * 2)
        r(dark, a - 1, 14, 5, 7 - up); r(fur if i % 2 else stripe, a, 14, 3, 5 - up); r(white, a, 18 - up, 3, 2)
    y -= 1 if math.sin(t * 14) > 0 else 0
    tail = [(-1 - i // 2 + round(math.sin(t * 3 - i * 0.4) * i * 0.35), 6 - i) for i in range(9)]
    for a, b in tail: r(dark, a - 1, b - 1, 4, 4)
    for i, (a, b) in enumerate(tail): r(white if i > 6 else fur, a, b, 2, 2)
    r(dark, 0, 4, 26, 12); r(fur, 1, 5, 24, 10); r(white, 4, 13, 18, 2)
    for a in (5, 10, 15): r(stripe, a, 5, 2, 5)
    r(dark, 19, -5, 17, 14); r(dark, 20, -9, 5, 5); r(dark, 30, -9, 5, 5)
    r(fur, 20, -4, 15, 12); r(fur, 21, -7, 3, 4); r(fur, 31, -7, 3, 4); r(pink, 22, -5, 1, 2); r(pink, 32, -5, 1, 2)
    r(stripe, 26, -4, 1, 3); r(stripe, 28, -4, 1, 3)
    for a in (24, 31):
        if t % 3.4 < 0.15 or hop: r(dark, a, 2, 3, 1)
        else: r(eye, a, 0, 3, 3); r(dark, a + 2, 0, 1, 3)
    r(white, 26, 4, 8, 3); r(pink, 29, 4, 2, 1)


# ---- gracz 3D ----
def default_skin():
    """Własny skin startowy: postać w fioletowej bluzie."""
    s = pygame.Surface((64, 64), pygame.SRCALPHA)
    skin, hair, hood, dark, white = (226, 176, 140), (84, 52, 34), (124, 82, 214), (98, 62, 176), (250, 245, 255)
    s.fill(hood, (0, 0, 32, 16)); s.fill(skin, (8, 8, 8, 8)); s.fill(hair, (8, 8, 8, 2)); s.fill(hair, (8, 10, 1, 2)); s.fill(hair, (15, 10, 1, 2))
    for x in (9, 13): s.fill(white, (x, 12, 2, 1))
    for x in (10, 13): s.fill((60, 40, 110), (x, 12, 1, 1))
    s.fill((190, 120, 100), (11, 14, 2, 1))
    s.fill(hood, (16, 16, 24, 16)); s.fill(dark, (20, 28, 8, 1)); s.fill(white, (23, 20, 2, 5)); s.fill(dark, (21, 25, 6, 3))
    for x, y in ((40, 16), (32, 48)):
        s.fill(hood, (x, y, 16, 16)); s.fill(skin, (x, y + 14, 16, 2)); s.fill(dark, (x, y + 13, 16, 1)); s.fill(skin, (x + 8, y, 4, 4))
    for x, y in ((0, 16), (16, 48)): s.fill((52, 56, 84), (x, y, 16, 16)); s.fill(white, (x, y + 14, 16, 2))
    return s


class Player:
    def __init__(self):
        self.set_skin(default_skin(), False)
        self.wave = 9.0

    def set_skin(self, img, slim):
        full = pygame.Surface((64, 64), pygame.SRCALPHA)
        old = img.get_height() * 2 == img.get_width()
        img = pygame.transform.scale(img, (64, 32 if old else 64))
        full.blit(img, (0, 0))
        if old:  # stary format: lewa ręka i noga są takie same jak prawe
            full.blit(img, (16, 48), (0, 16, 16, 16)); full.blit(img, (32, 48), (40, 16, 16, 16))
        aw = 3 if slim and not old else 4
        # nazwa, rozmiar, środek obrotu, przesunięcie od środka obrotu, tekstura, tekstura wierzchnia
        parts = [("head", (8, 8, 8), (0, 24, 0), (-4, 0, -4), (0, 0), (32, 0)),
                 ("body", (8, 12, 4), (0, 12, 0), (-4, 0, -2), (16, 16), (16, 32)),
                 ("armR", (aw, 12, 4), (-4, 22, 0), (-aw, -10, -2), (40, 16), (40, 32)),
                 ("armL", (aw, 12, 4), (4, 22, 0), (0, -10, -2), (32, 48), (48, 48)),
                 ("legR", (4, 12, 4), (-2, 12, 0), (-2, -12, -2), (0, 16), (0, 32)),
                 ("legL", (4, 12, 4), (2, 12, 0), (-2, -12, -2), (16, 48), (0, 48))]
        self.parts = []
        for name, size, pivot, off, uv, uv2 in parts:
            faces = self.faces(full, size, off, uv, 0, True)
            if name == "head" or not old: faces += self.faces(full, size, off, uv2, 0.45, False)
            self.parts.append((name, pivot, faces))

    @staticmethod
    def faces(img, size, off, uv, grow, solid):
        """Ściany pudełka: (narożnik, wektor u, wektor v, normalna, środek, piksele). Przód patrzy w +z."""
        (w, h, d), (u, v) = size, uv
        x0, y0, z0 = (o - grow for o in off)
        x1, y1, z1 = (o + n + grow for o, n in zip(off, size))
        ku, kh, kd = (x1 - x0) / w, (y1 - y0) / h, (z1 - z0) / d
        spec = [((x0, y1, z1), (ku, 0, 0), (0, -kh, 0), (0, 0, 1), (u + d, v + d, w, h)),
                ((x1, y1, z0), (-ku, 0, 0), (0, -kh, 0), (0, 0, -1), (u + 2 * d + w, v + d, w, h)),
                ((x0, y1, z0), (0, 0, kd), (0, -kh, 0), (-1, 0, 0), (u, v + d, d, h)),
                ((x1, y1, z1), (0, 0, -kd), (0, -kh, 0), (1, 0, 0), (u + d + w, v + d, d, h)),
                ((x0, y1, z0), (ku, 0, 0), (0, 0, kd), (0, 1, 0), (u + d, v, w, d)),
                ((x0, y0, z1), (ku, 0, 0), (0, 0, -kd), (0, -1, 0), (u + d + w, v, w, d))]
        out = []
        for o, a, b, n, (tx, ty, tw, th) in spec:
            texels = [(i, j, img.get_at((tx + i, ty + j))) for i in range(tw) for j in range(th)]
            texels = [(i, j, tuple(c)[:3]) for i, j, c in texels if solid or c.a > 100]
            if texels: out.append((o, a, b, n, tuple(p + q * tw / 2 + r * th / 2 for p, q, r in zip(o, a, b)), texels))
        return out

    def draw(self, s, cx, foot, scale, t, dt, yaw, pitch, light=1.0):
        self.wave += dt
        swing = math.sin(t * 7) * 0.62
        arm = {"armR": (-swing, 0), "armL": (swing, 0), "legR": (swing, 0), "legL": (-swing, 0)}
        if self.wave < 2.2:
            lift = min(1, self.wave * 5, (2.2 - self.wave) * 5)
            arm["armR"] = (-swing * (1 - lift), -lift * (2.6 + 0.35 * math.sin(self.wave * 14)))
        body_yaw = 0.55 + yaw * 0.35
        bob = abs(math.cos(t * 7)) * 0.8
        bc, bs = math.cos(body_yaw), math.sin(body_yaw)
        quads = []
        for name, pivot, faces in self.parts:
            ry = body_yaw + yaw * 0.7 if name == "head" else body_yaw
            rx, rz = (pitch, 0) if name == "head" else arm.get(name, (0, 0))
            cX, sX, cZ, sZ, cY, sY = math.cos(rx), math.sin(rx), math.cos(rz), math.sin(rz), math.cos(ry), math.sin(ry)

            def turn(p):
                x, y, z = p
                x, y = x * cZ - y * sZ, x * sZ + y * cZ
                y, z = y * cX - z * sX, y * sX + z * cX
                return x * cY + z * sY, y, z * cY - x * sY
            ox, oy, oz = pivot[0] * bc + pivot[2] * bs, pivot[1] + bob, pivot[2] * bc - pivot[0] * bs
            for o, a, b, n, mid, texels in faces:
                nx, ny, nz = turn(n)
                if nz + ny * 0.12 <= 0.01: continue
                (x, y, z), a, b = turn(o), turn(a), turn(b)
                k = min(1, 0.62 + 0.26 * max(0, nz) + 0.2 * max(0, ny) + 0.12 * nx) * light
                quads.append((oz + turn(mid)[2], cx + (ox + x) * scale, foot - (oy + y - (oz + z) * 0.12) * scale,
                              a[0] * scale, -(a[1] - a[2] * 0.12) * scale, b[0] * scale, -(b[1] - b[2] * 0.12) * scale, k, texels))
        quads.sort(key=lambda q: q[0])
        poly = pygame.draw.polygon
        for _, px, py, ax, ay, bx, by, k, texels in quads:
            for i, j, c in texels:
                x, y = px + ax * i + bx * j, py + ay * i + by * j
                poly(s, (int(c[0] * k), int(c[1] * k), int(c[2] * k)),
                     ((x, y), (x + ax, y + ay), (x + ax + bx, y + ay + by), (x + bx, y + by)))
