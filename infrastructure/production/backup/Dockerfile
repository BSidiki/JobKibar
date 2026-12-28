# pg_dump doit avoir la même version majeure que le serveur PostgreSQL.
FROM restic/restic:0.20.0 AS restic

FROM postgres:17.12-alpine
COPY --from=restic /usr/bin/restic /usr/local/bin/restic
COPY --chmod=755 backup.sh entrypoint.sh /usr/local/bin/
# Chaque nuit à 2 h UTC, heure de Ouagadougou.
RUN echo '0 2 * * * /usr/local/bin/backup.sh >/proc/1/fd/1 2>&1' > /etc/crontabs/root
ENTRYPOINT ["entrypoint.sh"]
