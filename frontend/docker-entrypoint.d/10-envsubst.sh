#!/bin/sh
set -eu

if [ -z "${NGINX_RESOLVER:-}" ]; then
  NS="$(awk '/^nameserver/{print $2; exit}' /etc/resolv.conf || true)"
  if [ -z "${NS}" ]; then
    NS="127.0.0.11"
  fi
  case "${NS}" in
    *:*) NGINX_RESOLVER="[${NS}]" ;;
    *) NGINX_RESOLVER="${NS}" ;;
  esac
fi

export PORT="${PORT:-80}"
export BACKEND_URL="${BACKEND_URL:-http://backend:8080}"
export NGINX_RESOLVER

envsubst '${PORT} ${BACKEND_URL} ${NGINX_RESOLVER}' \
  < /etc/nginx/default.conf.template \
  > /etc/nginx/conf.d/default.conf
