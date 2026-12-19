# Паспорт проекта «Типография»

## Общие сведения
- **Название:** Типография — система заказов печати
- **Автор:** Мамин Марат Сулейманович
- **Группа:** ЗПЗ.24
- **Дисциплина:** 3203.ВДО.F.260 Введение в DevSecOps
- **Репозиторий:** https://github.com/isc006/printing-system
- **Релиз:** v1.0.0

## Предметная область
Типография принимает заказы на печать. Клиенты оформляют заказы: изделие, бумага, тираж.

## Архитектура
- **API Gateway:** nginx :8080 (маршрутизация, лимит 5 r/s, 404 на чужие адреса)
- **clients-service:** Java/Spring :8081 (таблица `clients`)
- **print-orders-service:** Java/Spring :8082, 2 реплики (таблица `print_orders`, кэш Redis)
- **notify-service:** Java/Spring :8083 (уведомления в лог)
- **PostgreSQL 16**, **Redis 7**

## Технологии
Java 21, Spring Boot 3.3.5, PostgreSQL, Redis, nginx, Docker, Docker Compose, GitHub Actions, Mermaid (C4).

## Что реализовано
- [x] Три микросервиса за API Gateway
- [x] Проверка клиента при создании заказа
- [x] Кэширование списка заказов в Redis и сброс кэша
- [x] Уведомления от print-orders в notify-service
- [x] Балансировка (2 реплики print-orders)
- [x] Лимит запросов 5/с, 404 на неизвестные адреса
- [x] Сохранность данных в volume PostgreSQL
- [x] Скрипт самопроверки `scripts/check.sh`
- [x] Публикация образов в Docker Hub
- [x] CI в GitHub Actions
- [x] Схемы C4, чек-лист безопасности, решение конфликта Git, релиз v1.0.0

## Образы Docker Hub
- `ghotka/printing-clients:1.0`
- `ghotka/printing-print-orders:1.0`
- `ghotka/printing-notify:1.0`
- `ghotka/printing-gateway:1.0`
