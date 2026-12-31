#!/bin/sh
# Exporte la base, puis l'envoie chiffrée dans le dépôt restic. Garde les 10 dernières, puis 7 jours, 4 semaines et 12 mois.
set -eu
umask 077
dump=$(mktemp)
finish() {
    status=$?
    rm -f "$dump"
    [ "$status" -eq 0 ] || echo "ÉCHEC de la sauvegarde (code $status)" >&2
}
trap finish EXIT

# Sans compression : restic compresse lui-même, et n'envoie alors que ce qui a changé.
pg_dump --format=custom --compress=0 --file="$dump"
# Refuse un fichier illisible, ou une base où l'API n'a pas encore créé ses tables : elle passerait pour la plus récente.
if ! pg_restore --list "$dump" | grep -q ' TABLE DATA public recruitment_notice '; then
    echo "La base ne contient pas les tables de JobKibar : rien n'est envoyé." >&2
    exit 1
fi

# Premier lancement : crée le dépôt. S'il existe déjà mais reste illisible, « init » échoue sans rien écraser.
restic cat config >/dev/null 2>&1 || restic init
restic unlock
restic backup --host jobkibar --stdin --stdin-filename jobkibar.dump <"$dump"
restic forget --host jobkibar --keep-last 10 --keep-daily 7 --keep-weekly 4 --keep-monthly 12 --prune
restic check

touch /tmp/last-success
echo "Sauvegarde réussie."
