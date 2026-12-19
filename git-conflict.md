# Решение конфликта Git

## Что произошло

Две ветки (`feature/conflict-a` и `feature/conflict-b`) изменили одну и ту же строку в `README.md`:

- ветка A: `# Типография — версия A`
- ветка B: `# Типография — версия B`

Ветка A была смержена в `develop` через Pull Request. При локальном слиянии ветки B (`git merge feature/conflict-b`) Git обнаружил конфликт:
