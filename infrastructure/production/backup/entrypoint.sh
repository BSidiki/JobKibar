#!/bin/sh
# Vérifie l'accès au dépôt dès le démarrage, pour révéler tout de suite une mauvaise configuration, puis sauvegarde
# chaque nuit. La première sauvegarde est immédiate ; ensuite un démarrage n'en crée pas : sur un serveur réinstallé,
# une base encore vide deviendrait la sauvegarde la plus récente.
if restic snapshots --latest 1 2>/dev/null | grep -q jobkibar.dump; then
    echo "Dépôt de sauvegarde accessible."
    touch /tmp/last-success
else
    backup.sh || true
fi
exec crond -f -l 8
