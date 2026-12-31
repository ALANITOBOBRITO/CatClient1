import base64, json, os, shutil, sys, urllib.request, tkinter as tk
from pathlib import Path
from tkinter import filedialog, messagebox

if sys.platform == "win32": MC = Path(os.environ["APPDATA"]) / ".minecraft"
elif sys.platform == "darwin": MC = Path.home() / "Library/Application Support/minecraft"
else: MC = Path.home() / ".minecraft"
GAME = MC / "catclient"
dark = True

def paint(w):
    bg, fg = ("#181820", "#ffffff") if dark else ("#f0f0f5", "#20202a")
    for o in (("bg", bg), ("fg", fg), ("highlightbackground", bg), ("troughcolor", "#777788")):
        if o[0] in w.keys(): w[o[0]] = o[1]
    if isinstance(w, (tk.Button, tk.Entry)): w.config(bg="#5040a0", fg="#ffffff")
    for c in w.winfo_children(): paint(c)

def theme():
    global dark
    dark = not dark
    paint(root)

def skin():
    name = nick.get().strip()
    if not name.replace("_", "").isalnum(): return messagebox.showerror("Cat Client", "Wpisz poprawny nick.")
    try:
        req = urllib.request.Request(f"https://mc-heads.net/body/{name}/120", headers={"User-Agent": "CatClient"})
        img = tk.PhotoImage(data=base64.b64encode(urllib.request.urlopen(req, timeout=10).read()))
        view.config(image=img); view.image = img
    except Exception as e: messagebox.showerror("Cat Client", f"Nie udało się pobrać skina: {e}")

def add_mods():
    files = filedialog.askopenfilenames(filetypes=[("Mody", "*.jar")])
    (GAME / "mods").mkdir(parents=True, exist_ok=True)
    for f in files: shutil.copy(f, GAME / "mods")
    if files: messagebox.showinfo("Cat Client", f"Dodano mody: {len(files)}")

def save():
    path = MC / "launcher_profiles.json"
    found = sorted((MC / "versions").glob("fabric-loader-*-1.21.11"), key=os.path.getmtime)
    if not path.exists() or not found:
        return messagebox.showerror("Cat Client", "Najpierw zainstaluj Minecraft Launcher i Fabric 1.21.11.")
    shutil.copy(path, str(path) + ".bak")
    data = json.loads(path.read_text(encoding="utf-8"))
    GAME.mkdir(exist_ok=True)
    data.setdefault("profiles", {})["catclient"] = {
        "name": "Cat Client", "type": "custom", "lastVersionId": found[-1].name,
        "gameDir": str(GAME), "javaArgs": f"-Xmx{ram.get()}G"}
    path.write_text(json.dumps(data, indent=2), encoding="utf-8")
    messagebox.showinfo("Cat Client", "Gotowe. Otwórz ponownie Minecraft Launcher i wybierz profil Cat Client.")

root = tk.Tk(); root.title("Cat Client"); root.geometry("340x520")
tk.Label(root, text="Cat Client", font=("Segoe UI", 22, "bold")).pack(pady=8)
tk.Label(root, text="Twój nick").pack()
nick = tk.Entry(root, justify="center"); nick.pack()
tk.Button(root, text="Pokaż skin", command=skin).pack(pady=4)
view = tk.Label(root); view.pack()
ram = tk.Scale(root, from_=2, to=12, orient="horizontal", label="RAM (GB)", length=220); ram.set(4); ram.pack()
for text, cmd in (("Dodaj mody", add_mods), ("Zapisz profil do grania", save), ("Jasny / ciemny", theme)):
    tk.Button(root, text=text, command=cmd, width=24).pack(pady=3)
paint(root); root.mainloop()
