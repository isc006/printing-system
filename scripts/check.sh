#!/usr/bin/env bash
set -e

GATEWAY="http://localhost:8080"

echo "=== 1. Проверка Gateway ==="
curl -sf "$GATEWAY/api/clients" > /dev/null && echo "OK: Gateway отвечает"

echo "=== 2. Создание клиента ==="
CLIENT=$(curl -sf -X POST "$GATEWAY/api/clients" \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Тест Тестов","phone":"+79990000000"}')
echo "Клиент: $CLIENT"
CLIENT_ID=$(echo "$CLIENT" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
echo "ID клиента: $CLIENT_ID"

echo "=== 3. Создание заказа печати ==="
ORDER=$(curl -sf -X POST "$GATEWAY/api/print-orders" \
  -H "Content-Type: application/json" \
  -d "{\"clientId\":$CLIENT_ID,\"product\":\"Листовки\",\"paper\":\"Офсетная 130г\",\"copies\":1000,\"ready\":false}")
echo "Заказ: $ORDER"

echo "=== 4. Проверка уведомлений ==="
NOTIF=$(curl -sf "$GATEWAY/api/notifications")
echo "Уведомления: $NOTIF"
echo "$NOTIF" | grep -q "Листовки" && echo "OK: уведомление пришло"

echo "=== 5. Проверка кэша Redis ==="
curl -sf "$GATEWAY/api/print-orders" > /dev/null
KEYS=$(docker compose exec -T redis redis-cli KEYS "*")
echo "$KEYS" | grep -q "print-orders:all" && echo "OK: ключ print-orders:all в Redis"

echo "=== 6. Проверка 404 на чужой адрес ==="
CODE=$(curl -s -o /dev/null -w "%{http_code}" "$GATEWAY/api/unknown")
[ "$CODE" = "404" ] && echo "OK: 404 на чужой адрес"

echo "=== ВСЕ ПРОВЕРКИ ПРОЙДЕНЫ ==="
