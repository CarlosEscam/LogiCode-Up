# docker compose SIEMPRE sobre la copia de demostración (proyecto logicode-video), nunca sobre la instalación real.
$raiz = Split-Path $PSScriptRoot -Parent
docker compose -p logicode-video --project-directory $raiz --env-file "$PSScriptRoot\env.video" -f "$raiz\docker-compose.yml" -f "$PSScriptRoot\compose.video.yml" @args
