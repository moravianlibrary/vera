FROM oven/bun:1.4.3 AS build
WORKDIR /workspace
COPY package.json bun.lock ./
COPY frontend/ frontend/
COPY contract/ contract/
COPY domain/ domain/
# The mock reads the plugin descriptors and the base seed, the one source of their texts (L97).
COPY backend/plugins/ backend/plugins/
COPY backend/testing/fakes/ backend/testing/fakes/
COPY seeds/ seeds/
RUN bun install --frozen-lockfile
ARG VITE_DEFAULT_LOCALE=cs
# The telemetry endpoint is read when the page loads, from /telemetry.json (docker/telemetry.sh).
ENV VITE_API_MODE=live \
    VITE_API_BASE_URL=/api \
    VITE_OTEL_CONFIG=/telemetry.json \
    VITE_DEFAULT_LOCALE=${VITE_DEFAULT_LOCALE}
WORKDIR /workspace/frontend
RUN bun run build

# The -otel variant carries nginx's OpenTelemetry module, for the Access stream (docker/telemetry.sh).
FROM nginxinc/nginx-unprivileged:1.28-alpine-otel
COPY --from=build /workspace/frontend/dist/ /usr/share/nginx/html/
COPY frontend/docker/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY frontend/docker/telemetry.sh /docker-entrypoint.d/15-vera-telemetry.sh
USER root
RUN chmod 0755 /docker-entrypoint.d/15-vera-telemetry.sh && install -d -o nginx -g nginx /etc/nginx/vera \
    && sed -i '1i load_module modules/ngx_otel_module.so;' /etc/nginx/nginx.conf
USER 101
ENV VERA_API_UPSTREAM=http://vera-api:8081 \
    VERA_OTEL_UPSTREAM= \
    VERA_OTEL_ACCESS=
EXPOSE 8080
