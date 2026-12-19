# Типография — система заказов печати

Микросервисная система для приёма заказов на печать.
Три Java-сервиса за API Gateway (nginx), PostgreSQL и Redis.

## Архитектура

Клиент → API Gateway (nginx :8080) →
- `/api/clients` → clients-service (:8081) → PostgreSQL
- `/api/print-orders` → print-orders-service ×2 (:8082) → PostgreSQL + Redis + clients-service + notify-service
- `/api/notifications` → notify-service (:8083) → лог

## Стек

- Java 21 / Spring Boot 3.3.5
- PostgreSQL 16, Redis 7
- nginx (API Gateway, лимит 5 запросов/с, 404 на чужие адреса)
- Docker, Docker Compose
- GitHub Actions (CI)

## Запуск

