# Архитектура «Типографии»

## C4 Context

Клиент передаёт параметры тиража оператору. Оператор работает с карточками, заказами и готовностью тиража через HTTP API. Служба курьеров представлена журналом уведомлений.

![C4 Context](c4-context.png)

```mermaid
flowchart LR
    client[Клиент] -->|Изделие, бумага, тираж| operator[Оператор типографии]
    operator -->|HTTP API| system[Система Типография]
    system -->|Журнал событий| couriers[Условная служба курьеров]
```

## C4 Container

Шлюз nginx публикует порт 8080 и направляет запросы в сеть `backend`. Сервисы `clients` и `print-orders` владеют своими таблицами в одной PostgreSQL. `notify` держит последние 100 событий в памяти процесса. Redis хранит список заказов 30 секунд. У `print-orders` может быть две реплики с общей базой и общим кэшем.

![C4 Container](c4-container.png)

```mermaid
flowchart LR
    http[Клиент HTTP] --> gw[nginx :8080]
    gw --> clients[clients-service]
    gw --> orders[print-orders-service x2]
    gw --> notify[notify-service]
    clients -->|clients| postgres[(PostgreSQL 16)]
    orders -->|print_orders| postgres
    orders -->|GET /clients/id| clients
    orders -->|POST /notify| notify
    orders -->|JSON, TTL 30 c| redis[(Redis 7)]
```

## C4 Component

`PrintOrdersController` принимает данные тиража и управляет CRUD. `JdbcClient` выполняет параметризованные запросы. Два HTTP-клиента проверяют карточку и отправляют уведомление. `OrderCache` управляет Redis. Скрипт Redis удаляет устаревший список и увеличивает его поколение за одну операцию. Заполнение кэша проверяет поколение, чтобы параллельный запрос чтения не восстановил удалённую запись.

![C4 Component](c4-component.png)

```mermaid
flowchart LR
    api[PrintOrdersController] --> db[JdbcClient]
    api --> clients[HTTP-клиент карточек]
    api --> notify[HTTP-клиент уведомлений]
    api --> cache[OrderCache]
    cache --> redis[(Redis)]
```

## Путь заказа

1. Оператор отправляет `POST /api/print-orders` с `clientId`, `product`, `paper`, `copies` и `ready`.
2. nginx проверяет маршрут и лимит, убирает префикс `/api` и передаёт запрос одной реплике.
3. Сервис запрашивает `GET /clients/{id}`. Если карточки нет, он возвращает `400`. Внешний ключ защищает связь при параллельном удалении клиента.
4. PostgreSQL создаёт заказ. Сервис очищает кэш списка, затем отправляет `POST /notify`. Если notify недоступен, заказ сохранён, а ошибка появляется в журнале.
5. Клиент получает `201 Created` и `Location`. При чтении списка первый запрос даёт `MISS`, следующий даёт `HIT` до изменения или окончания TTL.
