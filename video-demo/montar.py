"""Une el video grabado con la narración: quita los tramos de espera de la IA y pone cada audio donde empieza su escena.
Uso: python montar.py   (requiere ffmpeg en el PATH o: pip install imageio-ffmpeg). Salida: salida/LogiCode-recorrido-narrado.mp4"""
import json, pathlib, shutil, subprocess

DIR = pathlib.Path(__file__).parent
try:
    import imageio_ffmpeg
    FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()
except ImportError:
    FFMPEG = shutil.which("ffmpeg") or "ffmpeg"

marcas = json.loads((DIR / "salida" / "marcadores.json").read_text(encoding="utf-8"))
recortes = sorted(marcas["recortes"])
fin = marcas["fin"]

# Tramos de video que se conservan.
tramos, inicio = [], 0.4  # el primer instante de la grabación sale en blanco
for a, b in recortes:
    tramos.append((inicio, a))
    inicio = b
tramos.append((inicio, fin))

def nuevo_tiempo(t):
    """Tiempo de la escena en el video ya recortado."""
    return t - 0.4 - sum(b - a for a, b in recortes if b <= t)

audios = [(e["id"], nuevo_tiempo(e["t"])) for e in marcas["escenas"] if (DIR / "audio" / f"{e['id']}.mp3").exists()]
assert audios, "No hay audios en audio/: corre primero tts.py"

entradas = ["-i", str(DIR / "salida" / "recorrido.webm")]
filtro = []
for i, (a, b) in enumerate(tramos):
    filtro.append(f"[0:v]trim=start={a:.3f}:end={b:.3f},setpts=PTS-STARTPTS[v{i}]")
filtro.append("".join(f"[v{i}]" for i in range(len(tramos))) + f"concat=n={len(tramos)}:v=1:a=0,format=yuv420p[vcat]")
duracion = sum(b - a for a, b in tramos)
filtro.append(f"[vcat]fade=t=in:st=0:d=0.6,fade=t=out:st={duracion - 1.2:.3f}:d=1.2[v]")
for k, (escena, t) in enumerate(audios, start=1):
    entradas += ["-i", str(DIR / "audio" / f"{escena}.mp3")]
    ms = max(0, int(t * 1000))
    filtro.append(f"[{k}:a]aresample=48000,adelay={ms}|{ms}[a{k}]")
filtro.append("".join(f"[a{k}]" for k in range(1, len(audios) + 1)) + f"amix=inputs={len(audios)}:normalize=0:dropout_transition=0,apad,atrim=end={duracion:.3f}[a]")

destino = DIR / "salida" / "LogiCode-recorrido-narrado.mp4"
subprocess.run([FFMPEG, "-v", "error", "-y", *entradas, "-filter_complex", ";".join(filtro), "-map", "[v]", "-map", "[a]",
                "-c:v", "libx264", "-preset", "slow", "-crf", "20", "-r", "30", "-c:a", "aac", "-b:a", "160k",
                "-movflags", "+faststart", "-metadata", "title=LogiCode - Recorrido", str(destino)], check=True)
print(f"Listo: {destino} ({duracion / 60:.1f} min, {len(recortes)} espera(s) recortada(s))")
