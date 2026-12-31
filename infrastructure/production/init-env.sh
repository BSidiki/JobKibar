#!/bin/sh
# sh init-env.sh          sur un VPS
# sh init-env.sh tunnel   sur un PC derrière une box, avec un tunnel Cloudflare
# Crée .env à partir de .env.example, avec un secret aléatoire différent à la place de chaque A_GENERER.
set -eu
cd "$(dirname "$0")"
umask 077

case ${1:-} in
    "") tunnel= ;;
    tunnel) tunnel=1 ;;
    *) sed -n '2,3s/^# //p' "$0" >&2; exit 2 ;;
esac
if [ -e .env ]; then
    echo ".env existe déjà : rien n'est modifié." >&2
    exit 1
fi
while IFS= read -r line; do
    case $line in
        *=A_GENERER)
            secret=$(openssl rand -hex 24)
            printf '%s\n' "${line%A_GENERER}$secret" ;;
        "#COMPOSE_FILE="*)
            [ -z "$tunnel" ] || line=${line#?}
            printf '%s\n' "$line" ;;
        *) printf '%s\n' "$line" ;;
    esac
done < .env.example > .env.tmp
mv .env.tmp .env
echo ".env créé. Compléter maintenant les valeurs vides : nano .env"
