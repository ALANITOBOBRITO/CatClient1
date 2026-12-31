import base64, hashlib, json, os, shutil, sys, urllib.request, tkinter as tk
from datetime import datetime, timezone
from pathlib import Path
from tkinter import filedialog, messagebox

if sys.platform == "win32": MC = Path(os.environ["APPDATA"]) / ".minecraft"
elif sys.platform == "darwin": MC = Path.home() / "Library/Application Support/minecraft"
else: MC = Path.home() / ".minecraft"
GAME = MC / "catclient"
SETTINGS = MC / "catclient-launcher.json"
BG, CARD, ACC, HOVER, FG = "#14101f", "#241b3d", "#7c5cff", "#9a82ff", "#ffffff"

def error(text): messagebox.showerror("Cat Client", text)

def button(parent, text, cmd, color=CARD, size=11):
    b = tk.Button(parent, text=text, command=cmd, bg=color, fg=FG, activebackground=HOVER,
                  activeforeground=FG, relief="flat", bd=0, cursor="hand2", font=("Segoe UI", size, "bold"))
    b.bind("<Enter>", lambda e: b.config(bg=HOVER))
    b.bind("<Leave>", lambda e: b.config(bg=color))
    return b

def skin(event=None):
    name = nick.get().strip()
    if not name.replace("_", "").isalnum(): return
    try:
        req = urllib.request.Request(f"https://mc-heads.net/body/{name}/140", headers={"User-Agent": "CatClient"})
        img = tk.PhotoImage(data=base64.b64encode(urllib.request.urlopen(req, timeout=10).read()))
        view.config(image=img, text=""); view.image = img
    except Exception: view.config(image="", text="Nie udało się pobrać skina")

def mods_dir():
    (GAME / "mods").mkdir(parents=True, exist_ok=True)
    return GAME / "mods"

def refresh():
    box.delete(0, "end")
    for f in sorted(mods_dir().glob("*.jar*")):
        box.insert("end", ("✖ " if f.name.endswith(".disabled") else "✔ ") + f.name)

def chosen():
    sel = box.curselection()
    return mods_dir() / box.get(sel[0])[2:] if sel else None

def add_mods():
    files = filedialog.askopenfilenames(filetypes=[("Mody", "*.jar")])
    for f in files: shutil.copy(f, mods_dir())
    refresh()

def toggle():
    f = chosen()
    if f: f.rename(f.with_suffix("") if f.suffix == ".disabled" else f.with_name(f.name + ".disabled")); refresh()

def remove():
    f = chosen()
    if f and messagebox.askyesno("Cat Client", f"Usunąć {f.name}?"): f.unlink(); refresh()

def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "CatClient/0.4"}), timeout=30).read()

def install(slug):
    status.config(text=f"Pobieram {slug}…"); root.update()
    try:
        url = f"https://api.modrinth.com/v2/project/{slug}/version?game_versions=%5B%221.21.11%22%5D&loaders=%5B%22fabric%22%5D"
        versions = json.loads(get(url))
        if not versions: return error(f"Brak wersji {slug} dla 1.21.11.")
        files = versions[0]["files"]
        f = next((x for x in files if x["primary"]), files[0])
        data = get(f["url"])
        if hashlib.sha512(data).hexdigest() != f["hashes"]["sha512"]: return error("Plik jest uszkodzony.")
        name = Path(f["filename"]).name
        (mods_dir() / name).write_bytes(data)
        status.config(text=f"Zainstalowano {name}"); refresh()
    except Exception as e: error(f"Nie udało się pobrać: {e}")

def open_folder(name):
    path = GAME / name
    path.mkdir(parents=True, exist_ok=True)
    if sys.platform == "win32": os.startfile(path)

def play():
    found = sorted((MC / "versions").glob("fabric-loader-*-1.21.11"), key=os.path.getmtime)
    paths = [p for p in (MC / "launcher_profiles.json", MC / "launcher_profiles_microsoft_store.json") if p.exists()]
    if not paths or not found: return error("Najpierw zainstaluj Minecraft Launcher i Fabric 1.21.11.")
    mods = GAME / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    for pattern in ("CatClient*.jar", "fabric-api*.jar"):
        if not list(mods.glob(pattern)):
            for f in (MC / "mods").glob(pattern): shutil.copy(f, mods)
    if not list(mods.glob("CatClient*.jar")) or not list(mods.glob("fabric-api*.jar")):
        return error("W zakładce Mody dodaj Cat Client i Fabric API.")
    now = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.000Z")
    for path in paths:
        shutil.copy(path, str(path) + ".bak")
        data = json.loads(path.read_text(encoding="utf-8"))
        data.setdefault("profiles", {})["catclient"] = {
            "name": "Cat Client", "type": "custom", "lastVersionId": found[-1].name,
            "gameDir": str(GAME), "javaArgs": f"-Xmx{ram.get()}G", "resolution": {"width": wide.get(), "height": high.get()}, "lastUsed": now}
        path.write_text(json.dumps(data, indent=2), encoding="utf-8")
    SETTINGS.write_text(json.dumps({"nick": nick.get(), "ram": ram.get(), "wide": wide.get(), "high": high.get()}), encoding="utf-8")
    status.config(text="W Minecraft Launcher wybierz Cat Client i kliknij Graj.")
    if sys.platform == "win32":
        old = Path(os.environ.get("ProgramFiles(x86)", "")) / "Minecraft Launcher/MinecraftLauncher.exe"
        try: os.startfile(old if old.exists() else r"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft")
        except OSError: error("Otwórz Minecraft Launcher ręcznie.")

root = tk.Tk(); root.title("Cat Client"); root.geometry("760x500"); root.resizable(False, False); root.config(bg=BG)
left = tk.Frame(root, bg=CARD, highlightthickness=2, highlightbackground=ACC); left.place(x=16, y=16, width=200, height=468)
tk.Label(left, text="CAT CLIENT", bg=CARD, fg=FG, font=("Segoe UI", 18, "bold")).pack(pady=(14, 8))
nick = tk.Entry(left, justify="center", bg=BG, fg=FG, insertbackground=FG, relief="flat", font=("Segoe UI", 13))
nick.pack(fill="x", padx=14, ipady=5); nick.bind("<Return>", skin)
view = tk.Label(left, bg=CARD, fg=FG, text="Wpisz nick i naciśnij Enter", wraplength=170); view.pack(expand=True)
pages = {n: tk.Frame(root, bg=BG) for n in ("Graj", "Mody", "Ustawienia")}
def show(name):
    for p in pages.values(): p.place_forget()
    pages[name].place(x=232, y=66, width=512, height=390)
    if name == "Mody": refresh()
for i, n in enumerate(pages): button(root, n, lambda n=n: show(n)).place(x=232 + i * 172, y=16, width=166, height=38)
status = tk.Label(root, bg=BG, fg=HOVER, wraplength=500, font=("Segoe UI", 9)); status.place(x=232, y=462, width=512)

g = pages["Graj"]
banner = tk.Canvas(g, width=512, height=240, highlightthickness=0); banner.pack()
for y in range(240):
    t = y / 240
    banner.create_line(0, y, 512, y, fill="#%02x%02x%02x" % (int(60 - 36 * t), int(36 - 14 * t), int(112 - 62 * t)))
banner.create_text(256, 90, text="CAT CLIENT", fill=FG, font=("Segoe UI", 36, "bold"))
banner.create_text(256, 140, text="Minecraft 1.21.11 • Fabric", fill=HOVER, font=("Segoe UI", 12))
button(g, "▶  GRAJ", play, ACC, 22).pack(fill="x", pady=16, ipady=12)

m = pages["Mody"]
box = tk.Listbox(m, bg=CARD, fg=FG, selectbackground=ACC, relief="flat", highlightthickness=0, height=11, font=("Segoe UI", 10))
box.pack(fill="x")
for row, items in (("own", (("Dodaj plik", add_mods), ("Włącz / wyłącz", toggle), ("Usuń", remove))),
                   ("get", tuple((f"+ {t}", lambda s=s: install(s)) for t, s in (("Fabric API", "fabric-api"), ("Sodium", "sodium"), ("Lithium", "lithium"), ("Iris", "iris"))))):
    bar = tk.Frame(m, bg=BG); bar.pack(fill="x", pady=8)
    for text, cmd in items: button(bar, text, cmd).pack(side="left", expand=True, fill="x", padx=2, ipady=5)

u = pages["Ustawienia"]
def scale(label, low, high, step, value):
    w = tk.Scale(u, from_=low, to=high, resolution=step, orient="horizontal", label=label, bg=BG, fg=FG,
                 troughcolor=CARD, activebackground=ACC, highlightthickness=0)
    w.set(value); w.pack(fill="x", pady=4)
    return w
ram = scale("RAM (GB)", 2, 12, 1, 4)
wide = scale("Szerokość okna", 854, 2560, 1, 1280)
high = scale("Wysokość okna", 480, 1440, 1, 720)
for text, name in (("Folder gry", "."), ("Zrzuty ekranu", "screenshots"), ("Paczki zasobów", "resourcepacks"), ("Shadery", "shaderpacks")):
    button(u, text, lambda n=name: open_folder(n)).pack(fill="x", pady=3)

try:
    s = json.loads(SETTINGS.read_text(encoding="utf-8")); nick.insert(0, s["nick"]); ram.set(s["ram"])
    wide.set(s["wide"]); high.set(s["high"])
except (OSError, ValueError, KeyError): pass
if nick.get(): root.after(200, skin)
show("Graj")
root.mainloop()

