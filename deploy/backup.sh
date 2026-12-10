#!/bin/sh
# Respaldo diario con pg_dump (formato custom, comprimido). Conserva BACKUP_KEEP_DAYS días.
set -eu
KEEP="${BACKUP_KEEP_DAYS:-14}"
HOUR="${BACKUP_HOUR:-03}"
mkdir -p /backups
echo "[backup] programado a las ${HOUR}:00 (America/Lima), retención ${KEEP} días"
while true; do
  if [ "$(date +%H)" = "$HOUR" ]; then
    f="/backups/oms-$(date +%Y%m%d-%H%M).dump"
    if pg_dump -h db -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f "$f"; then
      echo "[backup] ok $f"
    else
      echo "[backup] ERROR al generar $f" >&2
      rm -f "$f"
    fi
    find /backups -name 'oms-*.dump' -mtime +"$KEEP" -delete
    sleep 3700
  fi
  sleep 300
done
