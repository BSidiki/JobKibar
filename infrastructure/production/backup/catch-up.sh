#!/bin/sh
# Sauvegarde si la dernière date de plus de 25 heures, par exemple parce que le serveur était éteint à 2 h.
set -eu
if find /tmp/last-success -mmin -1500 2>/dev/null | grep -q .; then
    exit 0
fi
# Serveur réinstallé : une base encore vide deviendrait la sauvegarde la plus récente. On attend la restauration.
if [ -e /tmp/last-success ]; then
    notices=$(psql -XAtc 'select count(*) from recruitment_notice' 2>/dev/null || echo 0)
    if [ "$notices" = 0 ]; then
        echo "Base vide alors que des sauvegardes existent : restaurer avec « sh restore.sh replace »."
        touch /tmp/last-success
        exit 0
    fi
fi
exec backup.sh
