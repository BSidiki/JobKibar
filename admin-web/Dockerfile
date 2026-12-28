# Image de production : l'administration compilée, servie par Caddy, qui relaie aussi /api vers le backend.
# Le Caddyfile est monté par infrastructure/production/docker-compose.yml.
FROM node:24.24.0-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM caddy:2.11.9-alpine
COPY --from=build /build/dist/jobkibar-admin/browser /srv
