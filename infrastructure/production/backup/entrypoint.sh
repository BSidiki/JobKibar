#!/bin/sh
# Relève la date de la dernière sauvegarde du dépôt, rattrape celle qui manquerait, puis attend les suivantes.
last=$(restic snapshots --host jobkibar --latest 1 --json 2>/dev/null \
    | sed -n 's/.*"time":"\([0-9-]*\)T\([0-9:]*\).*/\1 \2/p')
if [ -n "$last" ]; then
    echo "Dernière sauvegarde : $last UTC"
    touch -d "$last" /tmp/last-success
fi
catch-up.sh || true
exec crond -f -l 8
