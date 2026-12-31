import io, math, os, threading
os.environ.setdefault("PYGAME_HIDE_SUPPORT_PROMPT", "1")
import pygame
import core
from scene import World, Player, draw_cat, mix, W, H

SW, SH = W * 2, H * 2
PURPLE, GREEN, RED, GREY = (124, 82, 214), (84, 160, 52), (170, 62, 62), (92, 90, 106)
PANEL, SLOT, WHITE, SOFT, YELLOW, BLACK = (48, 45, 60), (30, 28, 40), (255, 255, 255), (178, 172, 200), (255, 255, 110), (0, 0, 0)
GOOD, BAD = (140, 255, 140), (255, 130, 120)
LOGO = {"C": ("#####", "##...", "##...", "##...", "#####"), "A": ("#####", "##.##", "#####", "##.##", "##.##"),
        "T": ("######", "..##..", "..##..", "..##..", "..##.."), "L": ("##...", "##...", "##...", "##...", "#####"),
        "I": ("##",) * 5, "E": ("#####", "##...", "####.", "##...", "#####"),
        "N": ("##..##", "###.##", "######", "##.###", "##..##"), " ": ("...",) * 5}
POPULAR = [("sodium", "Sodium", "Dużo więcej FPS"), ("lithium", "Lithium", "Szybsze działanie gry"),
           ("iris", "Iris", "Obsługa shaderów"), ("modmenu", "Mod Menu", "Lista modów w grze"),
           ("ferrite-core", "FerriteCore", "Mniejsze zużycie RAM"), ("entityculling", "Entity Culling", "Nie rysuje ukrytych istot")]


def ease_back(t):
    t = max(0, min(1, t)) - 1
    return 1 + 2.4 * t ** 3 + 1.4 * t * t


def bounce(t):
    t = max(0, min(1, t))
    for limit, shift, add in ((0.3636, 0, 0), (0.7272, 0.5454, 0.75), (0.909, 0.8181, 0.9375), (2, 0.9545, 0.984375)):
        if t < limit: return 7.5625 * (t - shift) ** 2 + add


class App:
    def __init__(self):
        pygame.init()
        icon = pygame.Surface((40, 40), pygame.SRCALPHA)
        draw_cat(icon, 3, 34, 1.0)
        pygame.display.set_icon(icon)
        self.screen = pygame.display.set_mode((SW, SH))
        pygame.display.set_caption("Cat Client")
        pygame.key.set_repeat(400, 35)
        self.fonts, self.texts, self.anim = {}, {}, {}
        self.world, self.player = World(), Player()
        self.set = core.load_settings()
        self.tab, self.tab_age, self.sub = "Graj", 0.0, "Moje mody"
        self.age = self.dt = 0.0
        self.mouse, self.down, self.clicked, self.wheel, self.modal_ok = (0, 0), False, False, 0, True
        self.focus, self.query, self.results, self.drag = None, "", None, None
        self.scroll = self.scroll_to = 0.0
        self.job, self.progress, self.shown = None, 0.0, 0.0
        self.message, self.msg_color, self.msg_age, self.ask = "", WHITE, 99.0, None
        self.cat_happy, self.particles = 9.0, []
        self.mods, self.mods_age, self.running = [], 9.0, True
        self.inbox = []
        if self.set["nick"]: self.load_skin()

    # ---- praca w tle ----
    def run(self, name, work, done=None):
        if self.job: return
        self.job, self.progress, self.shown = name, 0.0, 0.0

        def body():
            text = None
            try: result = work()
            except core.Problem as e: text = str(e)
            except PermissionError: text = "Plik jest zajęty. Zamknij Minecrafta i spróbuj ponownie."
            except OSError as e: text = f"Brak połączenia lub dostępu: {e}"
            except Exception as e: text = f"Błąd: {type(e).__name__}: {e}"
            if text: self.inbox.append(lambda: self.say(text, BAD))
            elif done: self.inbox.append(lambda: done(result))
            self.inbox.append(self.finish)
        threading.Thread(target=body, daemon=True).start()

    def finish(self): self.job, self.mods_age = None, 9.0

    def step(self, text, p): self.job, self.progress = text, p

    def say(self, text, color=GOOD): self.message, self.msg_color, self.msg_age = text, color, 0.0

    def load_skin(self):
        nick = self.set["nick"]

        def done(result):
            try: img = pygame.image.load(io.BytesIO(result[0])).convert_alpha()
            except pygame.error: return self.say("Nie udało się odczytać skina.", BAD)
            self.player.set_skin(img, result[1])
            self.player.wave = 0.0
            self.burst(250, 330, 40)
            self.say(f"Cześć, {nick}!")
            self.safe(core.save_settings, self.set)
        self.run("Pobieram skin...", lambda: core.fetch_skin(nick), done)

    def play(self):
        def done(text):
            self.say(text)
            self.cat_happy = 0.0
        self.run("Przygotowuję grę...", lambda: core.prepare(dict(self.set), self.step), done)

    def install(self, slug, title):
        self.run(f"Pobieram {title}...", lambda: core.install_mod(slug, lambda p: setattr(self, "progress", p)),
                 lambda _: self.say(f"Zainstalowano: {title}"))

    def search(self):
        text = self.query.strip()

        def done(found): self.results, self.scroll_to = found, 0
        self.run("Szukam modów...", lambda: core.search_mods(text), done)

    def safe(self, fn, *args):
        try: return fn(*args)
        except OSError: self.say("Plik jest zajęty. Zamknij Minecrafta i spróbuj ponownie.", BAD)

    def pick_files(self):
        import tkinter as tk
        from tkinter import filedialog
        root = tk.Tk(); root.withdraw(); root.attributes("-topmost", True)
        files = filedialog.askopenfilenames(parent=root, title="Wybierz mody", filetypes=[("Mody", "*.jar")])
        root.destroy()
        self.add(files)

    def add(self, files):
        n = self.safe(core.add_files, files)
        if n: self.say(f"Dodano mody: {n}")
        self.mods_age = 9.0

    # ---- rysowanie ----
    def font(self, size):
        if size not in self.fonts: self.fonts[size] = pygame.font.Font(str(core.RES / "font.ttf"), size + 6)
        return self.fonts[size]

    def text(self, s, x, y, size=20, color=WHITE, align="left", limit=None):
        font = self.font(size)
        if limit and font.size(s)[0] > limit:
            while s and font.size(s + "...")[0] > limit: s = s[:-1]
            s = s.rstrip() + "..."
        key = (s, size, color)
        if key not in self.texts:
            if len(self.texts) > 500: self.texts.clear()
            self.texts[key] = font.render(s, True, color), font.render(s, True, mix(color, BLACK, 0.75))
        img, dark = self.texts[key]
        x -= {"left": 0, "center": img.get_width() // 2, "right": img.get_width()}[align]
        self.screen.blit(dark, (x + 2, y + 2))
        self.screen.blit(img, (x, y))
        return img.get_width()

    def block(self, r, color):
        x, y, w, h = r
        s = self.screen
        s.fill(BLACK, r)
        s.fill(mix(color, WHITE, 0.32), (x + 2, y + 2, w - 4, h - 4))
        s.fill(mix(color, BLACK, 0.4), (x + 4, y + 4, w - 6, h - 6))
        s.fill(color, (x + 4, y + 4, w - 8, h - 10))

    def slot(self, r, color=SLOT):
        x, y, w, h = r
        self.screen.fill(mix(color, BLACK, 0.5), r)
        self.screen.fill(mix(color, WHITE, 0.2), (x + 2, y + 2, w - 2, h - 2))
        self.screen.fill(color, (x + 2, y + 2, w - 4, h - 4))

    def panel(self, r):
        x, y, w, h = r
        s = self.screen
        s.fill(BLACK, (x + 4, y, w - 8, h)); s.fill(BLACK, (x, y + 4, w, h - 8)); s.fill(BLACK, (x + 2, y + 2, w - 4, h - 4))
        s.fill(mix(PANEL, WHITE, 0.3), (x + 4, y + 4, w - 8, h - 8))
        s.fill(mix(PANEL, BLACK, 0.4), (x + 8, y + 8, w - 12, h - 12))
        s.fill(PANEL, (x + 8, y + 8, w - 16, h - 16))

    def over(self, r, clip=None):
        return self.modal_ok and pygame.Rect(r).collidepoint(self.mouse) and (clip is None or pygame.Rect(clip).collidepoint(self.mouse))

    def ease(self, key, target, speed=16.0, start=None):
        v = self.anim.get(key, target if start is None else start)
        self.anim[key] = v = v + (target - v) * (1 - math.exp(-speed * self.dt))
        return v

    def button(self, key, r, label, color=GREY, size=20, active=True, clip=None):
        hover = active and self.over(r, clip)
        h = self.ease(("b", key), 1.0 if hover else 0.0, start=0.0)
        x, y, w, hh = r
        y += 2 if hover and self.down else -round(h * 2)
        self.block((x, y, w, hh), mix(color, WHITE, 0.25 * h) if active else (60, 58, 68))
        if h > 0.05: pygame.draw.rect(self.screen, mix(color, WHITE, h), (x, y, w, hh), 2)
        self.text(label, x + w // 2, y + (hh - self.font(size).get_height()) // 2 - 1, size, mix(WHITE, YELLOW, h) if active else (130, 128, 140), "center")
        if hover and self.clicked:
            self.clicked = False
            self.burst(*self.mouse, 10)
            return True
        return False

    def field(self, key, r, value, hint):
        focused = self.focus == key
        self.slot(r, (16, 15, 22))
        if focused: pygame.draw.rect(self.screen, mix(PURPLE, WHITE, 0.4), r, 2)
        x, y, w, h = r
        n = self.text(value or hint, x + 10, y + (h - self.font(20).get_height()) // 2, 20, WHITE if value else (120, 116, 140), limit=w - 24)
        if focused and self.age % 1 < 0.55: self.screen.fill(WHITE, (x + 12 + (n if value else 0), y + 8, 2, h - 16))
        if self.clicked:
            if self.over(r): self.focus = key
            elif focused: self.focus = None

    def switch(self, key, x, y, on):
        t = self.ease(("s", key), float(on), 14)
        self.slot((x, y, 48, 24), mix((107, 52, 52), GREEN, t))
        self.block((x + round(24 * t), y - 2, 24, 28), (190, 190, 190))

    def burst(self, x, y, n):
        for i in range(n):
            a, speed = i * math.tau / n + self.age, 60 + i * 37 % 100
            self.particles.append([x, y, math.cos(a) * speed, math.sin(a) * speed - 60, 0.7, (YELLOW, (190, 150, 255), GOOD)[i % 3]])

    def logo(self, cx, y, px, t):
        x = cx - (sum(len(LOGO[c][0]) + 1 for c in "CAT CLIENT") - 1) * px // 2
        for i, c in enumerate("CAT CLIENT"):
            g, gone = LOGO[c], (t - i * 0.07) / 0.8
            if gone > 0:
                gy = y - round((1 - bounce(gone)) * (y + 7 * px)) + round(math.sin(t * 2 - i * 0.6) * 3 * max(0, min(1, t - 1.6)))
                cells = [(q, r) for r in range(5) for q in range(len(g[0])) if g[r][q] == "#"]
                for q, r in cells: self.screen.fill((18, 10, 36), (x + q * px - 2, gy + r * px - 2, px + 4, px + px // 2 + 6))
                for q, r in cells:
                    bx, by = x + q * px, gy + r * px
                    col = mix(mix((236, 226, 255), (139, 92, 246), r / 4), BLACK, ((q * 31 + r * 17 + i * 13) * 7919 >> 3 & 3) * 0.045)
                    self.screen.fill(col, (bx, by, px, px))
                    if (q, r + 1) not in cells: self.screen.fill((74, 42, 147), (bx, by + px, px, px // 2 + 2))
                    if (q, r - 1) not in cells: self.screen.fill(WHITE, (bx, by, px, 2))
            x += (len(g[0]) + 1) * px

    # ---- zakładki ----
    def page_play(self):
        self.logo(SW // 2, 92, 11, self.age)
        x = 540 + round((1 - ease_back((self.tab_age - 0.1) / 0.45)) * 420)
        self.panel((x, 200, 384, 226))
        self.text("Twój nick", x + 24, 212, 18, SOFT)
        self.field("nick", (x + 24, 238, 226, 42), self.set["nick"], "np. Kotek123")
        if self.button("skin", (x + 258, 238, 102, 42), "Skin", PURPLE, active=not self.job and bool(self.set["nick"])): self.load_skin()
        if not self.job: pygame.draw.rect(self.screen, mix(PANEL, (150, 255, 110), 0.4 + 0.4 * math.sin(self.age * 3)), (x + 20, 292, 344, 82), 2)
        if self.button("play", (x + 24, 296, 336, 74), "GRAJ", GREEN, 44, active=not self.job): self.play()
        self.text("Minecraft 1.21.11 + Fabric", x + 192, 386, 18, SOFT, "center")

    def page_mods(self):
        self.mods_age += self.dt
        if self.mods_age > 2: self.mods, self.mods_age = core.list_mods(), 0.0
        rise = round((1 - ease_back(self.tab_age / 0.35)) * 300)
        self.panel((30, 82 + rise, 900, 352))
        y = 98 + rise
        for i, name in enumerate(("Moje mody", "Popularne", "Szukaj")):
            if self.button(("sub", name), (46 + i * 146, y, 138, 36), name, PURPLE if self.sub == name else GREY, 18):
                self.sub, self.scroll_to, self.scroll = name, 0, 0
        box = (46, 142 + rise, 868, 276)
        if self.sub == "Szukaj":
            self.field("query", (492, y, 306, 36), self.query, "Nazwa moda...")
            if self.button("find", (806, y, 108, 36), "Szukaj!", GREEN, 18, active=not self.job): self.search()
        elif self.sub == "Moje mody":
            if self.button("add", (694, y, 220, 36), "+ Dodaj plik .jar", GREEN, 18): self.pick_files()
        self.slot(box)
        rows = {"Moje mody": self.mods, "Popularne": POPULAR, "Szukaj": self.results or []}[self.sub]
        most = max(0, len(rows) * 54 + 8 - box[3])
        self.scroll_to = max(0, min(most, self.scroll_to - self.wheel * 54))
        self.scroll += (self.scroll_to - self.scroll) * (1 - math.exp(-16 * self.dt))
        self.screen.set_clip((box[0] + 2, box[1] + 2, box[2] - 4, box[3] - 4))
        for i, row in enumerate(rows):
            late = max(0, 1 - max(0, self.tab_age - i * 0.04) * 5)
            yy = box[1] + 6 + i * 54 - round(self.scroll) + round(late * 60)
            if -60 < yy - box[1] < box[3] + 60: self.row(row, i, yy, box)
        if not rows:
            hint = {"Moje mody": "Pusto! Dodaj mod albo upuść tu plik .jar",
                    "Szukaj": "Wpisz nazwę i naciśnij Enter" if self.results is None else "Kot nic nie znalazł"}[self.sub]
            self.text(hint, box[0] + box[2] // 2, box[1] + 120, 22, SOFT, "center")
        if most:
            h = max(30, box[3] ** 2 // (box[3] + most))
            self.screen.fill(PURPLE, (box[0] + box[2] - 10, box[1] + 4 + round((box[3] - 8 - h) * self.scroll / most), 6, h))
        self.screen.set_clip(None)

    def row(self, row, i, y, box):
        x, w = box[0] + 8, box[2] - 26
        self.block((x, y, w, 48), mix(PANEL, WHITE, 0.12 * self.ease(("row", self.sub, i), float(self.over((x, y, w, 48), box)), start=0.0)))
        if self.sub == "Moje mody":
            on, name = core.enabled(row), row.name.removesuffix(".disabled")
            self.cube(x + 12, y + 10, name, on)
            self.text(name, x + 52, y + 11, 20, WHITE if on else (130, 126, 146), limit=w - 260)
            self.switch(name, x + w - 172, y + 12, on)
            if self.clicked and self.over((x + w - 176, y + 6, 56, 36), box):
                self.clicked = False
                self.safe(core.toggle_mod, row)
                self.mods_age = 9.0
            if self.button(("del", i), (x + w - 106, y + 8, 94, 32), "Usuń", RED, 18, clip=box): self.ask = (f"Usunąć {name}?", row)
            return
        slug, title, desc = row
        self.cube(x + 12, y + 10, slug, True)
        n = self.text(title, x + 52, y + 11, 20, limit=260)
        self.text(desc, x + 68 + n, y + 14, 16, SOFT, limit=w - n - 230)
        if self.button(("get", self.sub, i), (x + w - 134, y + 8, 122, 32), "Zainstaluj", GREEN, 18, active=not self.job, clip=box): self.install(slug, title)

    def cube(self, x, y, seed, on):
        """Mały klocek w kolorze zależnym od nazwy moda."""
        c, s = pygame.Color(0), self.screen
        c.hsva = (sum(map(ord, seed)) * 47 % 360, 55 if on else 8, 85 if on else 50, 100)
        c = tuple(c)[:3]
        pygame.draw.polygon(s, mix(c, WHITE, 0.35), ((x + 14, y), (x + 28, y + 7), (x + 14, y + 14), (x, y + 7)))
        pygame.draw.polygon(s, c, ((x, y + 7), (x + 14, y + 14), (x + 14, y + 28), (x, y + 21)))
        pygame.draw.polygon(s, mix(c, BLACK, 0.35), ((x + 28, y + 7), (x + 14, y + 14), (x + 14, y + 28), (x + 28, y + 21)))

    def slider(self, key, x, y, w, label, low, high, step):
        self.text(label, x, y, 20)
        self.text(str(self.set[key]) + (" GB" if key == "ram" else " px"), x + w, y, 20, YELLOW, "right")
        self.slot((x, y + 34, w, 18))
        if self.clicked and self.over((x - 6, y + 26, w + 12, 34)): self.drag = key
        if self.drag == key:
            p = max(0, min(1, (self.mouse[0] - x - 8) / (w - 16)))
            self.set[key] = low + round(p * (high - low) / step) * step
        p = self.ease(("sl", key), (min(high, max(low, self.set[key])) - low) / (high - low), 22)
        self.screen.fill(PURPLE, (x + 2, y + 36, round((w - 4) * p), 14))
        self.block((x + round((w - 16) * p), y + 28, 16, 30), (200, 200, 200))

    def page_settings(self):
        rise = round((1 - ease_back(self.tab_age / 0.35)) * 300)
        self.panel((90, 82 + rise, 780, 352))
        self.slider("ram", 118, 108 + rise, 340, "Pamięć RAM", 2, 12, 1)
        self.slider("wide", 118, 194 + rise, 340, "Szerokość okna gry", 854, 2560, 2)
        self.slider("high", 118, 280 + rise, 340, "Wysokość okna gry", 480, 1440, 2)
        self.text("Najlepiej 4-6 GB RAM", 118, 376 + rise, 18, SOFT)
        self.text("Foldery", 500, 104 + rise, 20)
        folders = (("Folder gry", "."), ("Zrzuty ekranu", "screenshots"), ("Paczki zasobów", "resourcepacks"), ("Shadery", "shaderpacks"), ("Logi (błędy)", "logs"))
        for i, (label, name) in enumerate(folders):
            if self.button(("dir", i), (500, 138 + rise + i * 54, 340, 44), label): self.safe(core.open_folder, name)

    # ---- klatka ----
    def scene(self):
        low = self.world.draw(self.dt)
        self.cat_happy += self.dt * 1.8
        if self.tab == "Graj": draw_cat(low, 178, 216, self.age, self.cat_happy if self.cat_happy < 1 else 0)
        pygame.transform.scale(low, (SW, SH), self.screen)
        if self.tab == "Graj":
            mx, my = self.mouse
            yaw = self.ease("yaw", max(-0.9, min(0.15, (mx - 450) / 500)), 8)
            pitch = self.ease("pitch", max(-0.5, min(0.5, (my - 230) / 500)), 8)
            self.player.draw(self.screen, 250, 434, 6.4, self.age, self.dt, yaw, pitch, self.world.light)

    def topbar(self):
        s = self.screen
        s.fill(BLACK, (0, 0, SW, 62)); s.fill(PANEL, (0, 0, SW, 58)); s.fill(mix(PANEL, WHITE, 0.25), (0, 0, SW, 3))
        draw_cat(s, 20, 45, self.age)
        self.text("Cat Client", 74, 14, 24)
        for i, name in enumerate(("Graj", "Mody", "Ustawienia")):
            if self.button(("tab", name), (516 + i * 146, 10, 138, 40), name, PURPLE if self.tab == name else GREY):
                self.safe(core.save_settings, self.set)
                self.tab, self.tab_age, self.scroll, self.scroll_to, self.focus, self.mods_age = name, 0.0, 0, 0, None, 9.0
                self.player.wave = 0.0

    def bottom(self):
        s = self.screen
        if self.job:
            self.shown += (self.progress - self.shown) * (1 - math.exp(-8 * self.dt))
            self.panel((160, 456, 640, 80))
            self.text(self.job, SW // 2, 466, 20, WHITE, "center")
            self.slot((180, 500, 600, 20))
            if self.progress > 0: s.fill((128, 220, 60), (182, 502, round(596 * min(1, self.shown)), 16))
            else: s.fill((128, 220, 60), (182 + round((math.sin(self.age * 3) * 0.5 + 0.5) * 476), 502, 120, 16))
            for i in range(1, 20): s.fill((20, 30, 10), (180 + i * 30, 502, 2, 16))
            return
        self.msg_age += self.dt
        if self.msg_age < 9:
            lines = [""]
            for word in self.message[:220].split():
                if self.font(20).size(lines[-1] + " " + word)[0] > SW - 270: lines.append("")
                lines[-1] = (lines[-1] + " " + word).strip()
            h = 24 + len(lines) * 26
            y = SH - 8 - h + round((1 - ease_back(self.msg_age / 0.35)) * 120) + round(max(0, self.msg_age - 8.6) * 300)
            self.panel((110, y, SW - 220, h))
            for i, l in enumerate(lines): self.text(l, SW // 2, y + 10 + i * 26, 20, self.msg_color, "center")

    def dialog(self):
        veil = pygame.Surface((SW, SH), pygame.SRCALPHA)
        veil.fill((0, 0, 0, 150))
        self.screen.blit(veil, (0, 0))
        self.modal_ok = True
        text, file = self.ask
        self.panel((240, 190, 480, 170))
        self.text(text, SW // 2, 220, 22, align="center", limit=430)
        if self.button("yes", (270, 286, 200, 46), "Usuń", RED):
            self.ask, self.mods_age = None, 9.0
            self.safe(file.unlink, True)
        elif self.button("no", (490, 286, 200, 46), "Anuluj"): self.ask = None

    def key(self, e):
        if e.key == pygame.K_ESCAPE: self.ask = self.focus = None
        if not self.focus: return
        value = self.set["nick"] if self.focus == "nick" else self.query
        if e.key == pygame.K_BACKSPACE: value = value[:-1]
        elif e.key in (pygame.K_RETURN, pygame.K_KP_ENTER):
            if self.focus == "query": self.search()
            elif value: self.load_skin()
            return
        elif e.unicode and e.unicode.isprintable():
            if self.focus == "query": value = (value + e.unicode)[:40]
            elif e.unicode.isascii() and (e.unicode.isalnum() or e.unicode == "_"): value = (value + e.unicode)[:16]
        if self.focus == "nick": self.set["nick"] = value
        else: self.query = value

    def frame(self, dt):
        self.dt = min(0.1, dt)
        self.age += self.dt
        self.tab_age += self.dt
        self.clicked, self.wheel = False, 0
        self.mouse = pygame.mouse.get_pos()
        while self.inbox: self.inbox.pop(0)()
        for e in pygame.event.get():
            if e.type == pygame.QUIT: self.running = False
            elif e.type == pygame.MOUSEBUTTONDOWN and e.button == 1: self.clicked = self.down = True; self.mouse = e.pos
            elif e.type == pygame.MOUSEBUTTONUP and e.button == 1: self.down, self.drag = False, None
            elif e.type == pygame.MOUSEWHEEL: self.wheel += e.y
            elif e.type == pygame.KEYDOWN: self.key(e)
            elif e.type == pygame.DROPFILE: self.add([e.file])
        self.modal_ok = self.ask is None
        self.scene()
        if self.tab == "Graj" and self.clicked:
            if self.over((350, 370, 84, 64)): self.cat_happy = 0.0; self.burst(400, 380, 16); self.say("Miau!")
            elif self.over((190, 220, 120, 214)): self.player.wave = 0.0
        {"Graj": self.page_play, "Mody": self.page_mods, "Ustawienia": self.page_settings}[self.tab]()
        self.topbar()
        self.bottom()
        if self.ask: self.dialog()
        for p in self.particles:
            p[0] += p[2] * self.dt; p[1] += p[3] * self.dt; p[3] += 420 * self.dt; p[4] -= self.dt
            size = 2 + round(max(0, p[4]) * 6)
            self.screen.fill(p[5], (p[0], p[1], size, size))
        self.particles = [p for p in self.particles if p[4] > 0]

    def loop(self):
        clock = pygame.time.Clock()
        while self.running:
            self.frame(clock.tick(60) / 1000)
            pygame.display.flip()
        self.safe(core.save_settings, self.set)
        pygame.quit()


if __name__ == "__main__": App().loop()
