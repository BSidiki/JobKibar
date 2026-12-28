#!/bin/sh
# sh restore.sh verify  [sauvegarde]   restaure dans une base temporaire, compte les données, puis l'efface
# sh restore.sh replace [sauvegarde]   remplace les données en ligne ; la base actuelle est renommée, pas effacée
# La sauvegarde est un identifiant donné par « docker compose exec backup restic snapshots » ; la dernière par défaut.
set -eu
cd "$(dirname "$0")"

mode=${1:-}
snapshot=${2:-latest}
case $mode in
    verify | replace) ;;
    *) sed -n '2,4s/^# //p' "$0" >&2; exit 2 ;;
esac

# Exécute un script dans le conteneur PostgreSQL ; $1 y vaut le nom de la base à restaurer.
in_postgres() {
    docker compose exec -T postgres sh -euc "$1" sh "$target"
}

database=$(docker compose exec -T postgres printenv JOBKIBAR_DB_NAME </dev/null)
target=${database}_restauration
umask 077
dump=$(mktemp)
trap 'rm -f "$dump"' EXIT

echo "Lecture de la sauvegarde ($snapshot)..."
docker compose exec -T backup restic dump --host jobkibar "$snapshot" /jobkibar.dump </dev/null >"$dump"

echo "Restauration dans $target..."
in_postgres '
    psql -q -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d postgres -v db="$1" -v owner="$JOBKIBAR_DB_USER" <<SQL
DROP DATABASE IF EXISTS :"db";
CREATE DATABASE :"db" OWNER :"owner" ENCODING '"'UTF8'"';
REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
SQL' </dev/null
in_postgres 'pg_restore -U "$POSTGRES_USER" -d "$1" --role="$JOBKIBAR_DB_USER" --no-owner --exit-on-error' <"$dump"
in_postgres 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$1" -c "
    select (select count(*) from recruitment_notice) as avis, (select count(*) from organization) as organismes,
           (select count(*) from app_user) as comptes, (select max(updated_at) from recruitment_notice) as dernier_avis"' </dev/null

if [ "$mode" = verify ]; then
    in_postgres 'dropdb -U "$POSTGRES_USER" "$1"' </dev/null
    echo "La sauvegarde est restaurable. Les données en ligne n'ont pas été touchées."
    exit 0
fi

printf 'Remplacer les données en ligne par celles-ci ? Taper REMPLACER pour confirmer : '
read -r answer
if [ "$answer" != REMPLACER ]; then
    in_postgres 'dropdb -U "$POSTGRES_USER" "$1"' </dev/null
    echo "Abandon : rien n'a changé."
    exit 1
fi
previous=${database}_avant_$(date -u +%Y%m%d_%H%M%S)
docker compose stop api backup
# Quoi qu'il arrive ensuite, les services sont relancés.
trap 'rm -f "$dump"; docker compose up -d --wait' EXIT
docker compose exec -T postgres sh -euc '
    psql -q -v ON_ERROR_STOP=1 --single-transaction -U "$POSTGRES_USER" -d postgres \
         -v db="$1" -v restored="$2" -v previous="$3" <<SQL
ALTER DATABASE :"db" RENAME TO :"previous";
ALTER DATABASE :"restored" RENAME TO :"db";
SQL' sh "$database" "$target" "$previous" </dev/null
echo "Données remplacées. L'ancienne base est conservée sous le nom $previous."
