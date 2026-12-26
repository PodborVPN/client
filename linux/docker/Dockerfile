# Podbor для Linux: контекст собирает задача :linux:dockerContext, образ только раскладывает готовое.

# Xray — из того же модуля, что внутри libXray: движок и конвертер ссылок всегда одной версии.
FROM golang:1.27-alpine AS engine
WORKDIR /src
COPY libxray-cli/main.go .
COPY libxray.version .
COPY scripts/libxray-go-version.sh /usr/local/bin/libxray-go-version
RUN go mod init podbor/libxray-cli \
 && . libxray.version \
 && go get "github.com/xtls/libxray@$(sh /usr/local/bin/libxray-go-version "$LIBXRAY_VERSION")" \
 && go get "github.com/xtls/xray-core/main@$(go list -m -f '{{.Version}}' github.com/xtls/xray-core)" \
 && CGO_ENABLED=0 go build -trimpath -o /libxray-cli . \
 && CGO_ENABLED=0 go build -trimpath -o /xray github.com/xtls/xray-core/main

COPY xray-owner ./xray-owner
RUN go test ./xray-owner \
 && CGO_ENABLED=0 go build -trimpath -o /podbor-xray-owner ./xray-owner

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN adduser -D -u 10001 podbor && mkdir /data && chown podbor /data
COPY --from=engine /libxray-cli /usr/local/bin/libxray-cli
COPY --from=engine /xray /usr/local/bin/xray
COPY --from=engine /podbor-xray-owner /usr/local/bin/podbor-xray-owner
COPY podbor-linux /opt/podbor/app
COPY assets /opt/podbor/assets
COPY web /opt/podbor/web
USER podbor
VOLUME /data
# Вход-прокси слушает все адреса контейнера; на хост порт публикуется только на петле, поэтому в ответе на
# UDP ASSOCIATE вход называет 127.0.0.1 — адрес, на котором UDP-порт опубликован.
ENV PODBOR_PROXY_LISTEN=0.0.0.0 \
    PODBOR_PROXY_UDP_IP=127.0.0.1
EXPOSE 8898/tcp 8898/udp 8899
ENTRYPOINT ["/opt/podbor/app/bin/podbor-linux"]


FROM runtime AS transparent
USER root
RUN apk add --no-cache --virtual .file-capabilities libcap-utils \
 && setcap cap_net_raw=ep /usr/local/bin/xray \
 && apk del .file-capabilities
USER podbor

FROM runtime AS default
