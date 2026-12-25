# 3 КТ — Контейнер. Проект Типография

Spring Boot API для заказов печати.

## Сборка образа

docker build -t my-api .

## Запуск

docker run -d --name my-api-container -p 8080:8080 my-api

## Проверка

curl http://localhost:8080/api/health

curl -X POST http://localhost:8080/api/print-orders -H "Content-Type: application/json" -d '{"product":"Визитки","copies":100}'

curl http://localhost:8080/api/print-orders

## Логи

docker ps
docker logs my-api-container
