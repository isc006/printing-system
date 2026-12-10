#!/usr/bin/env bash
set -euo pipefail

base=${BASE_URL:-http://127.0.0.1:8080}
compose=(docker compose)
tmp=$(mktemp -d)
client_id=
order_id=

request() {
  local expected=$1 method=$2 path=$3 body=${4:-}
  local options=(-sS --max-time 12 -o "$tmp/body" -D "$tmp/headers" -w '%{http_code}' -X "$method")
  if [[ -n $body ]]; then options+=(-H 'Content-Type: application/json' --data "$body"); fi
  local code
  code=$(curl "${options[@]}" "$base$path")
  printf '%s %s -> %s\n' "$method" "$path" "$code"
  if [[ $code != "$expected" ]]; then cat "$tmp/body" >&2; return 1; fi
  sleep 0.22
}
cleanup() {
  if [[ -n $order_id ]]; then curl -sS --max-time 5 -X DELETE "$base/api/print-orders/$order_id" >/dev/null || true; fi
  if [[ -n $client_id ]]; then curl -sS --max-time 5 -X DELETE "$base/api/clients/$client_id" >/dev/null || true; fi
  rm -f "$tmp/body" "$tmp/headers" "$tmp/limited"
  rmdir "$tmp"
}
trap cleanup EXIT
id_from_body() { python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["id"])' "$tmp/body"; }
header() { awk -v key="$1:" 'tolower($1)==tolower(key) {gsub(/\r/, "", $2); print $2}' "$tmp/headers"; }

request 200 GET /health
request 200 GET /health/clients
request 200 GET /health/print-orders
request 200 GET /health/notify
request 404 GET /unlisted
request 404 GET /actuator/health
request 400 POST /api/clients '{"fullName":"","phone":"invalid"}'
request 201 POST /api/clients '{"fullName":"Учебный клиент","phone":"+70000000000"}'
client_id=$(id_from_body)
request 200 GET /api/clients
request 200 GET "/api/clients/$client_id"
request 200 PUT "/api/clients/$client_id" '{"fullName":"Клиент для проверки","phone":"+70000000001"}'
request 400 POST /api/print-orders '{"clientId":9223372036854775807,"product":"Визитки","paper":"Матовая 300 г","copies":2,"ready":false}'
payload=$(printf '{"clientId":%s,"product":"Визитки","paper":"Матовая 300 г","copies":2,"ready":false}' "$client_id")
request 201 POST /api/print-orders "$payload"
order_id=$(id_from_body)
request 200 GET "/api/print-orders/$order_id"
request 200 GET /api/print-orders
test "$(header X-Cache)" = MISS
echo 'X-Cache: MISS'
request 200 GET /api/print-orders
test "$(header X-Cache)" = HIT
echo 'X-Cache: HIT'
request 200 GET /api/notifications
grep -Fq "заказ печати #$order_id:" "$tmp/body"
"${compose[@]}" exec -T redis redis-cli TTL print-orders:all | grep -Eq '^([1-9]|[12][0-9]|30)$'
request 409 DELETE "/api/clients/$client_id"
updated=${payload/false/true}
request 200 PUT "/api/print-orders/$order_id" "$updated"
request 200 GET /api/print-orders
test "$(header X-Cache)" = MISS
echo 'X-Cache after update: MISS'
"${compose[@]}" logs --no-color notify | grep -F "заказ печати #$order_id:"
if [[ ${CHECK_REPLICAS:-0} == 1 ]]; then
  upstreams=$(
    for _ in {1..8}; do
      curl -fsS -D - -o /dev/null "$base/health/print-orders" |
        awk 'tolower($1)=="x-upstream:" {gsub(/\r/, "", $2); print $2}'
      sleep 0.25
    done | sort -u
  )
  printf 'X-Upstream replicas:\n%s\n' "$upstreams"
  test "$(grep -c . <<<"$upstreams")" -ge 2
fi
if [[ ${CHECK_PERSISTENCE:-0} == 1 ]]; then
  "${compose[@]}" down
  "${compose[@]}" up -d --wait --scale "print-orders=${REPLICAS:-1}"
  request 200 GET "/api/print-orders/$order_id"
  echo 'Order persisted after down/up'
fi
request 204 DELETE "/api/print-orders/$order_id"
request 404 GET "/api/print-orders/$order_id"
order_id=
request 204 DELETE "/api/clients/$client_id"
request 404 GET "/api/clients/$client_id"
client_id=
for _ in {1..25}; do
  curl -sS --max-time 6 -o /dev/null -w '%{http_code}\n' "$base/api/print-orders"
done > "$tmp/limited"
grep -q '^429$' "$tmp/limited"
printf 'Rate limit: %s responses with status 429\n' "$(grep -c '^429$' "$tmp/limited")"
echo 'ALL CHECKS PASSED'
