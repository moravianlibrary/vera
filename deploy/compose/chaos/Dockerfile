FROM ghcr.io/shopify/toxiproxy:2.12.0 AS toxiproxy

FROM alpine:3.22
RUN apk add --no-cache curl netcat-openbsd
COPY --from=toxiproxy /toxiproxy /toxiproxy
ENTRYPOINT ["/toxiproxy"]
