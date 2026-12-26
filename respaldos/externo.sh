#!/bin/sh
# Copia de los respaldos de LogiCode fuera del equipo: sube a Google Drive, cifradas con rclone, las copias que pasaron
# la prueba de restauración. La clave (secrets/clave_respaldos.txt) nunca sale del equipo, así que Google solo guarda
# datos ilegibles. Corre en el servicio `respaldo-externo` de docker-compose.respaldo-externo.yml.
#
#   servicio         cada hora sube las copias nuevas y deja en Drive solo las RESPALDO_EXTERNO_CONSERVAR más recientes
#   subir            lo mismo, una vez
#   listar           copias que hay en Drive
#   traer <nombre>   baja una copia de Drive al volumen de respaldos; después se restaura como cualquier otra
set -u

DIR=/respaldos
KEEP=${RESPALDO_EXTERNO_CONSERVAR:-14}
KEY=/run/secrets/clave_respaldos

log() { echo "[respaldo-externo] $(date -u -d "@$(( $(date +%s) - 18000 ))" '+%Y-%m-%d %H:%M:%S') $*"; }

# El remoto cifrado se arma aquí, con la clave del secreto, para que no quede escrita en rclone.conf.
cifrado() {
  [ -s /config/rclone/rclone.conf ] || { log "Falta secrets/rclone/rclone.conf: autoriza Google Drive (ver docker-compose.respaldo-externo.yml)"; exit 1; }
  key=$(tr -d '\r\n' < "$KEY" 2>/dev/null) || key=
  if [ ${#key} -lt 12 ] || printf '%s' "$key" | LC_ALL=C grep -q '[^ -~]'; then
    # Otra codificación (UTF-16, BOM, tildes) daría otra clave en otro equipo y las copias no se podrían leer.
    log "secrets/clave_respaldos.txt debe tener 12 caracteres o más, sin tildes ni ñ, guardado con el Bloc de notas"
    exit 1
  fi
  export RCLONE_CONFIG_CIFRADO_TYPE=crypt
  export RCLONE_CONFIG_CIFRADO_REMOTE="drive:${RESPALDO_EXTERNO_CARPETA:-LogiCode-respaldos}"
  export RCLONE_CONFIG_CIFRADO_PASSWORD="$(printf '%s' "$key" | rclone obscure -)"
}

subir() {
  remote=$(rclone mkdir cifrado: 2>&1 && rclone lsf --dirs-only cifrado: 2>&1) || { log "No se pudo leer Google Drive: $remote"; return 1; }
  # Solo las KEEP copias locales más nuevas; las más viejas ya salieron de Drive y no se vuelven a subir.
  for path in $(ls -1d "$DIR"/logicode-*/ 2>/dev/null | sort -r | head -n "$KEEP"); do
    name=$(basename "$path")
    printf '%s\n' "$remote" | grep -qx "$name/" && continue
    if [ "$(head -n 1 "$path/prueba-restauracion.txt" 2>/dev/null)" != OK ]; then
      log "No se sube $name: su prueba de restauración no salió bien"
      continue
    fi
    log "Subiendo $name"
    # Se sube con otro nombre y se renombra al final: una copia a medias nunca parece completa en Drive.
    if rclone copy "$path" "cifrado:.$name.parcial" && rclone cryptcheck "$path" "cifrado:.$name.parcial" \
        && rclone moveto "cifrado:.$name.parcial" "cifrado:$name"; then
      log "Subida y verificada: $name"
    else
      log "Falló la subida de $name; se reintenta en la próxima vuelta"
      return 1
    fi
  done
  # Retención por cantidad, no por fecha: aunque el equipo deje de hacer copias, en Drive quedan las últimas KEEP.
  for name in $(rclone lsf --dirs-only cifrado: | grep '^logicode-' | sort -r | awk -v keep="$KEEP" 'NR > keep'); do
    rclone purge "cifrado:$name" && log "Borrada de Drive (retención): ${name%/}"
  done
}

traer() {
  name=${1:?Indica el nombre de la copia (ver: listar)}
  [ -e "$DIR/$name" ] && { echo "La copia $name ya está en este equipo"; exit 1; }
  rclone copy "cifrado:$name" "$DIR/.$name.parcial" && mv "$DIR/.$name.parcial" "$DIR/$name" \
    || { rm -rf "$DIR/.$name.parcial"; echo "No se pudo traer $name"; exit 1; }
  echo "Traída $name. Para restaurarla: docker compose stop backend minio y docker compose run --rm --no-deps backup restaurar $name"
}

cifrado
case "${1:-servicio}" in
  servicio)
    log "Servicio activo: sube cada hora las copias nuevas a Google Drive (cifradas); conserva $KEEP"
    while true; do subir; sleep 3600; done ;;
  subir) subir ;;
  listar) rclone lsf --dirs-only cifrado: | grep '^logicode-' | sed 's#/$##' ;;
  traer) traer "${2:-}" ;;
  *) echo "Uso: externo.sh servicio|subir|listar|traer <nombre>"; exit 1 ;;
esac
