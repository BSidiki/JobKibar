#!/bin/sh
# Crée .env à partir de .env.example, avec un secret aléatoire différent à la place de chaque A_GENERER.
set -eu
cd "$(dirname "$0")"
umask 077

if [ -e .env ]; then
    echo ".env existe déjà : rien n'est modifié." >&2
    exit 1
fi
while IFS= read -r line; do
    case $line in
        *=A_GENERER)
            secret=$(openssl rand -hex 24)
            printf '%s\n' "${line%A_GENERER}$secret" ;;
        *) printf '%s\n' "$line" ;;
    esac
done < .env.example > .env.tmp
mv .env.tmp .env
echo ".env créé. Compléter maintenant les valeurs vides : nano .env"
