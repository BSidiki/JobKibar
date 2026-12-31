# pg_dump doit avoir la même version majeure que le serveur PostgreSQL.
FROM restic/restic:0.20.0 AS restic

FROM postgres:17.12-alpine
COPY --from=restic /usr/bin/restic /usr/local/bin/restic
COPY --chmod=755 backup.sh catch-up.sh entrypoint.sh /usr/local/bin/
# Chaque nuit à 2 h UTC, heure de Ouagadougou ; rattrapage chaque heure si le serveur était éteint ou hors ligne.
RUN printf '%s\n' '0 2 * * * /usr/local/bin/backup.sh >/proc/1/fd/1 2>&1' \
        '30 * * * * /usr/local/bin/catch-up.sh >/proc/1/fd/1 2>&1' > /etc/crontabs/root
ENTRYPOINT ["entrypoint.sh"]
