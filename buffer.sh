#!/usr/bin/bash
SRC="$HOME/.claude/projects/-home-rikich-repos-buffer-das-sistema"
DST="$HOME/.claude-jaks/projects/-home-rikich-repos-buffer-das-sistema"

SESSION="b8c3b140-7b45-49dc-82d2-cef19f7f7c0d"

mkdir -p "$DST"

# Copiar historial principal
cp -a "$SRC/$SESSION.jsonl" "$DST/"

# Copiar archivos auxiliares de subagentes
if [ -d "$SRC/$SESSION" ]; then
    cp -a "$SRC/$SESSION" "$DST/"
fi
