# Архитектура системы «Типография» (C4)

## Уровень 1 — System Context

```mermaid
C4Context
    title Система «Типография» — контекст

    Person(client, "Клиент", "Заказывает печать")
    System(printing, "Типография", "Принимает заказы на печать")

    Rel(client, printing, "HTTP :8080")
