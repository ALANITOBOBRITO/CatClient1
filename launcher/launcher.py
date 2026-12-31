import base64, json, os, shutil, sys, urllib.request, tkinter as tk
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

def add_mods():
    files = filedialog.askopenfilenames(filetypes=[("Mody", "*.jar")])
    (GAME / "mods").mkdir(parents=True, exist_ok=True)
    for f in files: shutil.copy(f, GAME / "mods")
    if files: status.config(text=f"Dodano mody: {len(files)}")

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
        return error("Kliknij „Dodaj mody” i wybierz Cat Client oraz Fabric API.")
    now = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.000Z")
    for path in paths:
        shutil.copy(path, str(path) + ".bak")
        data = json.loads(path.read_text(encoding="utf-8"))
        data.setdefault("profiles", {})["catclient"] = {
            "name": "Cat Client", "type": "custom", "lastVersionId": found[-1].name,
            "gameDir": str(GAME), "javaArgs": f"-Xmx{ram.get()}G", "lastUsed": now}
        path.write_text(json.dumps(data, indent=2), encoding="utf-8")
    SETTINGS.write_text(json.dumps({"nick": nick.get(), "ram": ram.get()}), encoding="utf-8")
    status.config(text="W Minecraft Launcher wybierz Cat Client i kliknij Graj.")
    if sys.platform == "win32":
        old = Path(os.environ.get("ProgramFiles(x86)", "")) / "Minecraft Launcher/MinecraftLauncher.exe"
        try: os.startfile(old if old.exists() else r"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft")
        except OSError: error("Otwórz Minecraft Launcher ręcznie.")

root = tk.Tk(); root.title("Cat Client"); root.geometry("640x420"); root.resizable(False, False); root.config(bg=BG)
back = tk.Canvas(root, width=640, height=420, highlightthickness=0); back.place(x=0, y=0)
for y in range(420):
    t = y / 420
    back.create_line(0, y, 640, y, fill="#%02x%02x%02x" % (int(20 + 38 * t), int(16 + 20 * t), int(31 + 81 * t)))
back.create_text(440, 55, text="CAT CLIENT", fill=FG, font=("Segoe UI", 30, "bold"))
back.create_text(440, 100, text="Minecraft 1.21.11 • Fabric", fill=HOVER, font=("Segoe UI", 11))
left = tk.Frame(root, bg=CARD, highlightthickness=2, highlightbackground=ACC); left.place(x=20, y=20, width=220, height=380)
nick = tk.Entry(left, justify="center", bg=BG, fg=FG, insertbackground=FG, relief="flat", font=("Segoe UI", 13))
nick.pack(fill="x", padx=16, pady=16, ipady=5); nick.bind("<Return>", skin)
view = tk.Label(left, bg=CARD, fg=FG, text="Wpisz nick i naciśnij Enter", wraplength=180); view.pack(expand=True)
ram = tk.Scale(root, from_=2, to=12, orient="horizontal", label="RAM (GB)", bg=BG, fg=FG,
               troughcolor=CARD, activebackground=ACC, highlightthickness=0); ram.place(x=270, y=140, width=340)
button(root, "Dodaj mody", add_mods).place(x=270, y=230, width=340, height=40)
button(root, "▶  GRAJ", play, ACC, 20).place(x=270, y=290, width=340, height=70)
status = tk.Label(root, bg=BG, fg=HOVER, wraplength=340, font=("Segoe UI", 9)); status.place(x=270, y=370, width=340)
ram.set(4)
try:
    s = json.loads(SETTINGS.read_text(encoding="utf-8")); nick.insert(0, s["nick"]); ram.set(s["ram"]); root.after(200, skin)
except (OSError, ValueError, KeyError): pass
root.mainloop()
