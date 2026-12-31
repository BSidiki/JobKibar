#!/bin/sh
# Relève la date de la dernière sauvegarde du dépôt, rattrape celle qui manquerait, puis attend les suivantes.
last=$(restic snapshots --host jobkibar --latest 1 --json 2>/dev/null \
    | sed -n 's/.*"time":"\([0-9-]*\)T\([0-9:]*\).*/\1 \2/p')
if [ -n "$last" ]; then
    echo "Dernière sauvegarde : $last UTC"
    touch -d "$last" /tmp/last-success
fi
# Premier démarrage : l'API crée les tables en même temps. API en panne : on continue après 4 minutes, sans cesser de sauvegarder.
tries=48
until wget -q -T 5 -O /dev/null http://api:8080/api/v1/health 2>/dev/null || [ "$tries" -eq 0 ]; do
    tries=$((tries - 1))
    sleep 5
done
catch-up.sh || true
exec crond -f -l 8
