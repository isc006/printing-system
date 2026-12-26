# 4 КТ — Docker Compose. Проект Типография

CRUD API для клиентов и заказов печати. PostgreSQL 16 + volume db_data + Docker Compose.

## Сервисы

db — postgres:16-alpine (5432, внутренний)
clients-service — ghotka/printing-clients:1.0 (8081, внутренний)
print-orders-service — ghotka/printing-print-orders:1.0 (8082, внутренний, 2 реплики)
notify-service — ghotka/printing-notify:1.0 (8083, внутренний)
gateway — ghotka/printing-gateway:1.0 (8080, наружу)

## База данных

Образ: postgres:16-alpine
Сервис: db
БД: app
Пользователь: postgres
Volume: db_data -> /var/lib/postgresql/data

## Запуск

cp .env.example .env
docker compose up -d --build

## Проверка

docker compose ps

## CRUD

curl -X POST http://localhost:8080/api/clients -H "Content-Type: application/json" -d '{"fullName":"Иванов Иван","phone":"+79990001122"}'

curl http://localhost:8080/api/clients

curl -X PUT http://localhost:8080/api/clients/1 -H "Content-Type: application/json" -d '{"fullName":"Иванов Иван Петрович","phone":"+79990001133"}'

curl -i -X DELETE http://localhost:8080/api/clients/1

curl -X POST http://localhost:8080/api/print-orders -H "Content-Type: application/json" -d '{"clientId":1,"product":"Визитки","paper":"Мелованная 300г","copies":100,"ready":false}'

curl http://localhost:8080/api/print-orders

## Сохранность данных

docker compose down
docker compose up -d
sleep 10
curl http://localhost:8080/api/clients
curl http://localhost:8080/api/print-orders

## Автор

Мамин Марат Сулейманович, ЗПЗ.24, Введение в DevSecOps
