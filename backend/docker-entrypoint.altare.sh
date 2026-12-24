#!/usr/bin/env bash
# Altare single-container entrypoint: co-located Redis 7 + Acciora backend.
# Redis listens only on loopback with an ephemeral generated password unless
# REDIS_PASSWORD is supplied. Data persists in the Altare data folder (/data).
set -euo pipefail

DATA_DIR="${REDIS_DATA_DIR:-/data}"
mkdir -p "$DATA_DIR"

if [[ -z "${REDIS_PASSWORD:-}" ]]; then
	REDIS_PASSWORD="$(head -c 48 /dev/urandom | od -An -tx1 | tr -d ' \n')"
fi
export REDISCLI_AUTH="$REDIS_PASSWORD"

redis-server \
	--bind 127.0.0.1 \
	--protected-mode yes \
	--port 6379 \
	--requirepass "$REDIS_PASSWORD" \
	--dir "$DATA_DIR" \
	--dbfilename dump.rdb \
	--appendonly yes \
	--appendfsync everysec \
	--save 3600 1 \
	--maxmemory "${REDIS_MAXMEMORY:-256mb}" \
	--maxmemory-policy noeviction \
	--logfile /tmp/redis.log &
REDIS_PID=$!

ready=0
for _ in $(seq 1 100); do
	if redis-cli -h 127.0.0.1 -p 6379 PING 2>/dev/null | grep -q PONG; then
		ready=1
		break
	fi
	sleep 0.2
done
if [[ "$ready" -ne 1 ]]; then
	echo "Redis failed to start; log follows" >&2
	cat /tmp/redis.log >&2 || true
	exit 1
fi

# The backend always uses the co-located Redis on loopback.
export REDIS_URL="redis://:${REDIS_PASSWORD}@127.0.0.1:6379"
unset REDIS_PASSWORD

JAVA_PID=""
stop_all() {
	if [[ -n "${JAVA_PID}" ]]; then
		kill "$JAVA_PID" 2>/dev/null || true
	fi
	kill "$REDIS_PID" 2>/dev/null || true
}
trap 'stop_all; exit 143' TERM INT

ARGS=(java -jar /app/app.jar)
if [[ -n "${PORT:-}" ]]; then
	ARGS+=(--server.port="$PORT")
fi
"${ARGS[@]}" &
JAVA_PID=$!

set +e
wait -n
STATUS=$?
set -e
stop_all
exit "$STATUS"
