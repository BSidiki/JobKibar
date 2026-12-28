#!/bin/sh
# Exécuté une seule fois par l'image postgres, lorsque le volume de données est vide.
# Crée l'utilisateur applicatif (sans privilège d'administration) et la base qu'il possède.
set -eu

psql -v ON_ERROR_STOP=1 \
     -v app_user="$JOBKIBAR_DB_USER" \
     -v app_password="$JOBKIBAR_DB_PASSWORD" \
     -v app_db="$JOBKIBAR_DB_NAME" \
     --username "$POSTGRES_USER" --dbname postgres <<'SQL'
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
CREATE DATABASE :"app_db" OWNER :"app_user" ENCODING 'UTF8';
REVOKE ALL ON DATABASE :"app_db" FROM PUBLIC;
SQL
