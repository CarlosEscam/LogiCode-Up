"""Genera la narración con una voz neuronal natural (Microsoft Edge, es-CO) y anota la duración de cada audio.
Uso: python tts.py   (requiere: pip install edge-tts mutagen). Voz: variable VOZ (por defecto es-CO-SalomeNeural).
Salida: audio/<id>.mp3 y audio/duraciones.json."""
import asyncio, json, os, pathlib
import edge_tts
from mutagen.mp3 import MP3

DIR = pathlib.Path(__file__).parent
VOZ = os.environ.get("VOZ", "es-CO-SalomeNeural")
VELOCIDAD = os.environ.get("VELOCIDAD", "-3%")

async def main():
    salida = DIR / "audio"
    salida.mkdir(exist_ok=True)
    duraciones = {}
    for escena in json.loads((DIR / "narracion.json").read_text(encoding="utf-8")):
        archivo = salida / f"{escena['id']}.mp3"
        await edge_tts.Communicate(escena["texto"], VOZ, rate=VELOCIDAD).save(str(archivo))
        duraciones[escena["id"]] = round(MP3(str(archivo)).info.length, 2)
        print(f"{escena['id']}: {duraciones[escena['id']]} s")
    (salida / "duraciones.json").write_text(json.dumps(duraciones, indent=2), encoding="utf-8")
    print(f"Total de voz: {sum(duraciones.values()) / 60:.1f} min con {VOZ}")

asyncio.run(main())
