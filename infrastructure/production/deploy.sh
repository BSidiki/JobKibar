#!/bin/sh
# Installe ou met à jour JobKibar à partir du code présent sur le serveur. À lancer à la main, après « git pull ».
set -eu
cd "$(dirname "$0")"

docker compose build --pull
if [ -n "$(docker compose ps --quiet --status running backup)" ]; then
    echo "Sauvegarde avant mise à jour..."
    docker compose exec -T backup backup.sh
else
    echo "Pas de sauvegarde préalable : première installation, ou service backup arrêté."
fi
docker compose up -d --wait --remove-orphans
docker compose ps
