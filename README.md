# Типография

Мамин Марат Сулейманович, группа 3П3.24. Индивидуальная итоговая работа по дисциплине «Введение в DevSecOps».

API принимает заказы на печать и хранит карточки клиентов. Оператор указывает изделие, бумагу, количество экземпляров и готовность тиража. Сервис уведомлений добавляет запись в журнал для условной курьерской службы после оформления заказа.

## Запуск

Потребуются Docker с Compose v2, Git, Bash, curl и Python 3 для сценария проверки. В Windows команды Bash выполняются в WSL 2. Java и Maven для контейнерной сборки находятся в сборочном образе.

```bash
git clone https://github.com/isc006/printing-system.git
cd printing-system
./scripts/init-env.sh
docker compose up --build -d --wait --scale print-orders=2
docker compose ps
curl -fsS http://127.0.0.1:8080/health
```

`init-env.sh` создаёт `.env` один раз, с новым паролем PostgreSQL и правами `600`. Для остановки используйте `docker compose down`. Удаление тома `db_data` приводит к потере данных.

## HTTP API

| Маршрут через nginx | Методы | Назначение |
|---|---|---|
| `/health` | GET | Готовность шлюза |
| `/health/clients`, `/health/print-orders`, `/health/notify` | GET | Готовность сервисов |
| `/api/clients`, `/api/clients/{id}` | GET, POST, PUT, DELETE | Карточки клиентов |
| `/api/print-orders`, `/api/print-orders/{id}` | GET, POST, PUT, DELETE | Заказы на печать |
| `/api/notifications` | GET | Последние 100 уведомлений с момента запуска notify |

```bash
client=$(curl -fsS -X POST http://127.0.0.1:8080/api/clients \
  -H 'Content-Type: application/json' -d '{"fullName":"Учебный клиент","phone":"+7 000 000-00-00"}')
client_id=$(printf '%s' "$client" | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])')
curl -fsS -X POST http://127.0.0.1:8080/api/print-orders -H 'Content-Type: application/json' \
  -d "{\"clientId\":$client_id,\"product\":\"Открытки\",\"paper\":\"Матовая 300 г\",\"copies\":250,\"ready\":false}"
curl -fsS http://127.0.0.1:8080/api/notifications
```

Для полного сценария запустите `CHECK_REPLICAS=1 CHECK_PERSISTENCE=1 REPLICAS=2 ./scripts/check.sh`. Он проверяет CRUD, отклонение заказа для неизвестного клиента, уведомление, `X-Cache: MISS → HIT`, `429`, две реплики и сохранение заказа после `down` и `up`. Сценарий перезапускает учебный стек и удаляет созданные им записи.

## Образы из Docker Hub

Процесс [Publish Docker Hub images](https://github.com/isc006/printing-system/actions/workflows/publish-images.yml) принимает Docker ID и использует секрет `DOCKERHUB_TOKEN`. После публикации укажите Docker ID в переменной `DOCKERHUB_USER` и выполните команды ниже.

```bash
export DOCKERHUB_USER=your_docker_id
docker compose -f docker-compose.yml -f docker-compose.registry.yml pull
docker compose -f docker-compose.yml -f docker-compose.registry.yml up --no-build -d --wait --scale print-orders=2
```

Образы проекта называются `printing-clients:1.0`, `printing-print-orders:1.0` и `printing-notify:1.0`.

## Архитектура и портфолио

- [Модель C4 и сценарий запроса](docs/architecture.md)
- [Проверка безопасности](docs/security.md)
- [Разрешение конфликта Git](git-conflict.md)
- [Паспорт, презентация и отчёт](portfolio/)
- [GitHub Actions](https://github.com/isc006/printing-system/actions)
