"""Pliki, pobieranie i profil gry. Bez rysowania."""
import base64, hashlib, json, os, re, shutil, subprocess, sys, urllib.error, urllib.parse, urllib.request
from datetime import datetime, timezone
from pathlib import Path

GAME_VERSION = "1.21.11"
if sys.platform == "win32": MC = Path(os.environ["APPDATA"]) / ".minecraft"
elif sys.platform == "darwin": MC = Path.home() / "Library/Application Support/minecraft"
else: MC = Path.home() / ".minecraft"
GAME = MC / "catclient"
MODS = GAME / "mods"
SETTINGS = MC / "catclient-launcher.json"
RES = Path(getattr(sys, "_MEIPASS", Path(__file__).parent))
MODRINTH = "https://api.modrinth.com/v2"
FABRIC_API = "P7dR8mSH"


class Problem(Exception):
    """Błąd, który pokazujemy graczowi zwykłym zdaniem."""


def get(url, progress=None):
    req = urllib.request.Request(url, headers={"User-Agent": "CatClient-Launcher/1.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        total, data = int(r.headers.get("Content-Length") or 0), bytearray()
        while chunk := r.read(65536):
            data += chunk
            if progress and total: progress(len(data) / total)
    return bytes(data)


def load_settings():
    out = {"nick": "", "ram": 4, "wide": 1280, "high": 720}
    try:
        saved = json.loads(SETTINGS.read_text(encoding="utf-8"))
        out.update({k: saved[k] for k in out if type(saved.get(k)) is type(out[k])})
    except (OSError, ValueError, AttributeError): pass
    return out


def save_settings(s):
    if MC.is_dir(): SETTINGS.write_text(json.dumps(s), encoding="utf-8")


# ---- mody ----
def list_mods():
    if not MODS.is_dir(): return []
    files = [f for f in MODS.iterdir() if f.name.endswith((".jar", ".jar.disabled"))]
    return sorted(files, key=lambda f: f.name.lower())


def enabled(f): return f.suffix == ".jar"


def toggle_mod(f):
    f.replace(f.with_name(f.name + ".disabled") if enabled(f) else f.with_name(f.name.removesuffix(".disabled")))


def add_files(paths):
    MODS.mkdir(parents=True, exist_ok=True)
    jars = [Path(p) for p in paths if str(p).lower().endswith(".jar")]
    for p in jars: shutil.copy(p, MODS)
    return len(jars)


def search_mods(text):
    facets = json.dumps([["project_type:mod"], ["categories:fabric"], [f"versions:{GAME_VERSION}"]])
    url = f"{MODRINTH}/search?" + urllib.parse.urlencode({"query": text, "facets": facets, "limit": 20})
    return [(h["slug"], h["title"], h["description"]) for h in json.loads(get(url))["hits"]]


def installed_ids():
    try: return json.loads((GAME / "modrinth.json").read_text(encoding="utf-8"))
    except (OSError, ValueError): return {}


def install_mod(slug, progress=None, version_id=None, seen=None):
    """Pobiera mod z Modrinth razem z modami, których wymaga."""
    seen = set() if seen is None else seen
    if version_id: version = json.loads(get(f"{MODRINTH}/version/{version_id}"))
    else:
        query = urllib.parse.urlencode({"game_versions": json.dumps([GAME_VERSION]), "loaders": '["fabric"]'})
        versions = json.loads(get(f"{MODRINTH}/project/{urllib.parse.quote(slug)}/version?{query}"))
        if not versions: raise Problem(f"Ten mod nie ma wersji dla {GAME_VERSION}.")
        version = next((v for v in versions if v["version_type"] == "release"), versions[0])
    project = version["project_id"]
    if project in seen: return None
    seen.add(project)
    file = next((f for f in version["files"] if f["primary"]), version["files"][0])
    name = Path(file["filename"]).name
    if not name.endswith(".jar"): raise Problem("To nie jest plik moda.")
    ids = installed_ids()
    if ids.get(project) != name or not (MODS / name).exists():
        data = get(file["url"], progress)
        if hashlib.sha512(data).hexdigest() != file["hashes"]["sha512"]: raise Problem("Pobrany plik jest uszkodzony. Spróbuj ponownie.")
        MODS.mkdir(parents=True, exist_ok=True)
        if ids.get(project):
            old = Path(ids[project]).name
            for f in (old, old + ".disabled"): (MODS / f).unlink(missing_ok=True)
        (MODS / name).write_bytes(data)
        ids[project] = name
        (GAME / "modrinth.json").write_text(json.dumps(ids), encoding="utf-8")
    for d in version["dependencies"]:
        if d["dependency_type"] != "required" or not d.get("project_id"): continue
        if d["project_id"] == FABRIC_API and has_fabric_api(): continue
        install_mod(d["project_id"], progress, d.get("version_id"), seen)
    return name


def has_fabric_api(): return any(enabled(f) and f.name.lower().startswith("fabric-api") for f in list_mods())


# ---- przygotowanie gry ----
def find_fabric():
    found = []
    for d in (MC / "versions").glob(f"fabric-loader-*-{GAME_VERSION}"):
        m = re.match(r"fabric-loader-(\d+)\.(\d+)\.(\d+)-", d.name)
        if m and (d / f"{d.name}.json").exists(): found.append((tuple(map(int, m.groups())), d.name))
    return max(found)[1] if found and max(found)[0] >= (0, 18, 1) else None


def ensure_fabric():
    name = find_fabric()
    if name: return name
    loaders = json.loads(get(f"https://meta.fabricmc.net/v2/versions/loader/{GAME_VERSION}"))
    if not loaders: raise Problem("Fabric nie jest teraz dostępny. Spróbuj później.")
    loader = next((x["loader"]["version"] for x in loaders if x["loader"]["stable"]), loaders[0]["loader"]["version"])
    data = get(f"https://meta.fabricmc.net/v2/versions/loader/{GAME_VERSION}/{loader}/profile/json")
    name = json.loads(data)["id"]
    if not re.fullmatch(r"fabric-loader-[\w.+-]+", name): raise Problem("Fabric zwrócił dziwną odpowiedź.")
    folder = MC / "versions" / name
    folder.mkdir(parents=True, exist_ok=True)
    (folder / f"{name}.json").write_bytes(data)
    return name


def ensure_client():
    """Wgrywa Cat Client dołączony do launchera i usuwa jego starsze wersje."""
    MODS.mkdir(parents=True, exist_ok=True)
    bundled = sorted((RES / "mod").glob("CatClient*.jar"))
    if bundled:
        new = bundled[-1]
        shutil.copy(new, MODS)
        for old in MODS.glob("CatClient*.jar"):
            if old.name != new.name: old.unlink()
    elif not list(MODS.glob("CatClient*.jar")):
        raise Problem("Brakuje pliku Cat Client. Dodaj go w zakładce Mody.")


def disable_conflicts():
    """Feather i inne klienty wrzucone jako mod wywracają grę."""
    out = []
    for f in list_mods():
        if enabled(f) and re.match(r"(feather|lunar|badlion)", f.name, re.I):
            toggle_mod(f)
            out.append(f.name)
    return out


def write_profile(version, s):
    paths = [p for p in (MC / "launcher_profiles.json", MC / "launcher_profiles_microsoft_store.json") if p.exists()]
    if not paths: raise Problem("Najpierw zainstaluj Minecraft Launcher i uruchom go raz.")
    now = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.000Z")
    for path in paths:
        try: data = json.loads(path.read_text(encoding="utf-8"))
        except ValueError: raise Problem("Plik profili Minecrafta jest uszkodzony. Otwórz raz Minecraft Launcher.")
        shutil.copy(path, str(path) + ".bak")
        data.setdefault("profiles", {})["catclient"] = {
            "name": "Cat Client", "type": "custom", "icon": "Grass", "created": now, "lastUsed": now,
            "lastVersionId": version, "gameDir": str(GAME), "javaArgs": f"-Xmx{s['ram']}G",
            "resolution": {"width": s["wide"], "height": s["high"]}}
        path.write_text(json.dumps(data, indent=2), encoding="utf-8")


def launcher_running():
    if sys.platform != "win32": return False
    out = subprocess.run(["tasklist", "/fo", "csv", "/nh"], capture_output=True, text=True, errors="ignore",
                         creationflags=subprocess.CREATE_NO_WINDOW).stdout.lower()
    return '"minecraftlauncher.exe"' in out or '"minecraft.exe"' in out


def open_minecraft():
    if sys.platform != "win32": return
    old = Path(os.environ.get("ProgramFiles(x86)", "")) / "Minecraft Launcher/MinecraftLauncher.exe"
    try: os.startfile(old if old.exists() else r"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft")
    except OSError: raise Problem("Wszystko gotowe, ale otwórz Minecraft Launcher ręcznie.")


def prepare(s, step):
    """Całe przygotowanie do gry. step(tekst, 0..1) pokazuje postęp."""
    if not MC.is_dir(): raise Problem("Najpierw zainstaluj Minecraft Launcher i uruchom go raz.")
    if launcher_running(): raise Problem("Zamknij Minecraft Launcher i kliknij GRAJ jeszcze raz.")
    step("Sprawdzam Fabric...", 0.05)
    version = ensure_fabric()
    step("Wgrywam Cat Client...", 0.3)
    ensure_client()
    off = disable_conflicts()
    if not has_fabric_api():
        step("Pobieram Fabric API...", 0.4)
        install_mod("fabric-api", lambda p: step("Pobieram Fabric API...", 0.4 + p * 0.4))
    step("Zapisuję profil...", 0.9)
    write_profile(version, s)
    save_settings(s)
    step("Otwieram Minecraft...", 1.0)
    open_minecraft()
    return ("Wyłączyłem " + ", ".join(off) + ", bo psuje grę. " if off else "") + "Wybierz profil Cat Client i kliknij Graj."


def open_folder(name):
    path = GAME / name
    path.mkdir(parents=True, exist_ok=True)
    if sys.platform == "win32": os.startfile(path)


# ---- skin ----
def fetch_skin(nick):
    """Zwraca (dane PNG, czy cienkie ręce) z oficjalnych serwerów Mojang."""
    if not re.fullmatch(r"[A-Za-z0-9_]{1,16}", nick): raise Problem("Nick może mieć tylko litery, cyfry i _.")
    try: raw = get(f"https://api.mojang.com/users/profiles/minecraft/{nick}")
    except urllib.error.HTTPError as e:
        if e.code == 404: raise Problem("Nie ma gracza o takim nicku.")
        raise
    uuid = json.loads(raw)["id"]
    profile = json.loads(get(f"https://sessionserver.mojang.com/session/minecraft/profile/{uuid}"))
    textures = json.loads(base64.b64decode(profile["properties"][0]["value"]))["textures"]
    if "SKIN" not in textures: raise Problem("Ten gracz ma domyślny skin.")
    skin = textures["SKIN"]
    return get(skin["url"].replace("http://", "https://")), skin.get("metadata", {}).get("model") == "slim"
