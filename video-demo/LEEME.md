# Video del recorrido de LogiCode (con voz y con la IA encendida)

Graba un recorrido narrado de LogiCode sobre una **copia de demostración aparte** (proyecto Docker `logicode-video`,
puerto 3100, datos ficticios de `datos-demo`). La instalación real (`logicode`, puerto 3000) no se modifica: solo se
comparte su Ollama, que ya tiene `qwen2.5vl:7b`.

**Regla:** `docker compose` se usa solo a través de `.\dc.ps1` (fija `-p logicode-video`). Nunca `down -v` sin él.

## Pasos (PowerShell, desde esta carpeta `video-demo`)

1. Revisar la instalación real: `docker ps --format "{{.Names}}  {{.Image}}  {{.Networks}}"`.
   Debe existir el contenedor de Ollama (por defecto `logicode-ollama-1` en la red `logicode_default`) y las imágenes
   `logicode-backend` y `logicode-frontend`. Si los nombres cambian, agregarlos en `env.video`
   (`OLLAMA_CONTAINER`, `OLLAMA_NETWORK`, `LOGICODE_BACKEND_IMAGE`, `LOGICODE_FRONTEND_IMAGE`).
   Comprobar el modelo: `docker exec logicode-ollama-1 ollama list`.
2. Herramientas: `npm install`, `npx playwright install chromium`, `python -m pip install edge-tts mutagen imageio-ffmpeg`.
3. Levantar la copia con la IA apagada: `.\dc.ps1 up -d --wait`.
4. Cuenta inicial ficticia: `node preparar.mjs admin`.
5. Datos de demostración:
   `$env:LOGICODE_URL='http://localhost:3100'; $env:LOGICODE_ADMIN_CEDULA='1000000001'; $env:LOGICODE_ADMIN_PASSWORD='Video#2026x'; node ..\datos-demo\cargar-datos-demo.mjs`
6. Encender la IA en la copia: `$env:LOGICODE_AI_ENABLED='true'; .\dc.ps1 up -d --wait backend`.
7. Fotos de ejemplo ya calificadas por la IA (Bruno y David, Taller 3): `node preparar.mjs ia` (unos minutos).
8. Voz: `python tts.py` (voz neuronal es-CO-SalomeNeural; otra voz con `$env:VOZ='es-CO-GonzaloNeural'`).
9. Grabar: `node grabar.mjs` (10 a 20 min; la espera de la IA se recorta después). Revisar "fallas" al final.
10. Montar: `python montar.py` → `..\video-demo\salida\LogiCode-recorrido-narrado.mp4`.
11. Al terminar y revisar el video: `.\dc.ps1 down -v` (borra solo la copia de demostración).

Para repetir la grabación desde cero: paso 11 y luego desde el paso 3 (la grabación hace entregas nuevas de Ana).
