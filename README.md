# ElectionVote

Плагин для Paper/Purpur с GUI-голосованием за главу сервера.

## Что умеет
- `/vote` открывает GUI голосования.
- Голосование за 4 кандидатов: `deadfier`, `S_D_S`, `Nolked`, `Cursed_Fink`.
- Переголосовать нельзя.
- Выдача специального блока голосования командой `/vote giveblock [ник_для_текстуры]`.
- Над блоком создаётся наметаг `Выбери главу`.
- Блок ломается только в креативе.
- Статистика для админов: `/vote stats`.
- Второй тур: `/vote runoff`.
- SQLite-база `plugins/ElectionVote/votes.db` хранит UUID и ник игрока.
- PlaceholderAPI:
  - `%electionvote_status%` -> `✔` или `✘`
  - `%electionvote_candidate%` -> имя кандидата или `none`
  - `%electionvote_round%` -> номер текущего раунда

## Команды
- `/vote` — открыть меню голосования
- `/vote stats` — статистика голосов
- `/vote giveblock [ник]` — выдать блок голосования
- `/vote runoff` — запустить второй тур
- `/vote reload` — перезагрузить конфиг

## Права
- `electionvote.use`
- `electionvote.stats`
- `electionvote.giveblock`
- `electionvote.runoff`
- `electionvote.reload`

## Сборка
```bash
mvn clean package
```

Готовый JAR появится в папке `target/`.
