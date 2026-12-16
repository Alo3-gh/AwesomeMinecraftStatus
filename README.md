# Awesome Minecraft Status (NeoForge)

Серверный NeoForge-мод для **Minecraft 1.21.1**. Поднимает HTTP API на порту **1313** и отдаёт текущий онлайн и суммарное время игры по UUID игрока.

Мод устанавливается только на dedicated server. Клиентам мод не нужен.

---

## Требования

| Компонент | Версия |
|-----------|--------|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.x |
| Java | 21+ |

---

## Установка

1. Установите [NeoForge 21.1.x](https://neoforged.net/) для Minecraft 1.21.1 на dedicated server.
2. Соберите мод (см. ниже) или возьмите готовый JAR из `build/libs/`.
3. Скопируйте `awesome_minecraft_status-1.2.1.jar` в `mods/`.
4. Запустите сервер. В логе должно появиться:

```text
Status HTTP API listening on port 1313
```

6. Откройте порт **1313/tcp** в firewall / security group, если API нужен снаружи.

---

## Сборка

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
./gradlew build
```

Готовый артефакт:

```text
build/libs/awesome_minecraft_status-1.2.1.jar
```

(файл `*-sources.jar` — исходники, на сервер не кладётся)

### Проверка сборки

Production-код проверяется компиляцией NeoForge userdev через `./gradlew build`.

### Проверка обновлений

При старте сервера мод запрашивает latest release репозитория
[`Alo3-gh/AwesomeMinecraftStatus`](https://github.com/Alo3-gh/AwesomeMinecraftStatus/releases).
Если на GitHub есть версия новее установленной, игрокам **со статусом оператора** один раз
за сессию (до рестарта) показывается сообщение в чате со ссылкой на релиз.

Тексты: `assets/awesome_minecraft_status/lang/{en_us,ru_ru,uk_ua}.json`
(Minecraft i18n; язык берётся из настроек клиента).

---

## HTTP API

Базовый URL: `http://<host>:1313`

Все ответы — JSON (`Content-Type: application/json; charset=utf-8`).  
Заголовок `Access-Control-Allow-Origin: *` включён для удобства веб-интеграций.

### `GET /`

Краткий индекс эндпоинтов.

```bash
curl -s http://127.0.0.1:1313/
```

```json
{
  "mod": "awesome_minecraft_status",
  "version": "1.2.0",
  "docs": "See README.md",
  "endpoints": {
    "health": "GET /health",
    "online": "GET /online",
    "playtime": "GET /playtime?uid=<uuid>"
  }
}
```

### `GET /health`

Проверка живости HTTP-сервиса (не проверяет мир/игроков).

```bash
curl -s http://127.0.0.1:1313/health
```

```json
{ "status": "ok" }
```

### `GET /online`

Онлайн-игроки с длительностью **текущей сессии** (с последнего JOIN) и отдельный блок **оффлайн**-игроков без session-полей.

```bash
curl -s http://127.0.0.1:1313/online
```

```json
{
  "online": 1,
  "max": 20,
  "offline": 1,
  "players": [
    {
      "uuid": "069a79f4-44e9-4726-a5be-fca90e38aaf5",
      "name": "Notch",
      "playtime_ticks": 72000,
      "playtime_seconds": 3600,
      "session_seconds": 125,
      "session_formatted": "0d 0h 2m 5s"
    }
  ],
  "offline_players": [
    {
      "uuid": "853c80ef-3c37-49fd-aa49-938b6391d71a",
      "name": "jeb_",
      "playtime_ticks": 1000,
      "playtime_seconds": 50
    }
  ]
}
```

| Поле | Тип | Описание |
|------|-----|----------|
| `online` / `max` / `offline` | number | Счётчики |
| `players[]` | array | Онлайн + `session_*` |
| `offline_players[]` | array | Оффлайн из `<world>/stats/*.json`, **без** session |
| `*.playtime_*` | | Суммарный ванильный playtime |
| `players[].session_seconds` | number \| null | Секунды с последнего захода |
| `players[].session_formatted` | string \| null | `"Dd Hh Mm Ss"` |

### `GET /playtime?uid=<uuid>`

Суммарное время игры по UUID + текущая сессия (если онлайн).

**Параметры:**

| Параметр | Обязательный | Описание |
|----------|--------------|----------|
| `uid` | да | UUID игрока (`xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx`) |

```bash
curl -s 'http://127.0.0.1:1313/playtime?uid=069a79f4-44e9-4726-a5be-fca90e38aaf5'
```

```json
{
  "uuid": "069a79f4-44e9-4726-a5be-fca90e38aaf5",
  "name": "Notch",
  "online": true,
  "playtime_ticks": 72000,
  "playtime_seconds": 3600,
  "playtime_formatted": "0d 1h 0m 0s",
  "session_seconds": 125,
  "session_formatted": "0d 0h 2m 5s"
}
```

| Поле | Тип | Описание |
|------|-----|----------|
| `uuid` | string | Запрошенный UUID |
| `name` | string \| null | Ник (сессия / profile cache) |
| `online` | boolean | Сейчас на сервере |
| `playtime_ticks` / `_seconds` / `_formatted` | | Суммарный `minecraft:play_time` |
| `session_seconds` / `session_formatted` | number\|null / string\|null | Текущая сессия; `null` если оффлайн |

**Источник данных playtime:**

1. Онлайн → live stats.
2. Оффлайн → `<world>/stats/<uuid>.json`.

Если stats нет — **404**.

---

## Коды ошибок

| HTTP | `error` | Когда |
|------|---------|--------|
| 400 | `missing_uid` | Нет query-параметра `uid` |
| 400 | `invalid_uid` | `uid` не является UUID |
| 404 | `player_not_found` | Нет данных playtime для UUID |
| 405 | `method_not_allowed` | Метод не GET |
| 500 | `internal_error` | Внутренняя ошибка |
| 503 | `server_unavailable` | Minecraft-сервер ещё не готов / уже останавливается |

Пример:

```json
{
  "error": "missing_uid",
  "message": "Query parameter 'uid' (player UUID) is required"
}
```

---

## Архитектура

```text
AwesomeMinecraftStatusMod          NeoForge @Mod entrypoint
        │
        ├─ ServerAccessor          доступ к MinecraftServer с HTTP-потоков
        ├─ SessionTracker          join/leave → длительность сессии
        ├─ PlaytimeService         playtime + offline list
        └─ StatusHttpServer        JDK HttpServer :1313
                ├─ GET /
                ├─ GET /health
                ├─ GET /online          (players + offline_players)
                └─ GET /playtime?uid=   (totals + session)
```

Обращения к игровому состоянию выполняются через главный поток сервера, чтобы не нарушать thread-safety Minecraft.

Порт зафиксирован константой `AwesomeMinecraftStatusMod.HTTP_PORT = 1313`.

---

## Разработка

Структура:

```text
src/main/java/com/awesomestatus/
  AwesomeMinecraftStatusMod.java
  http/
    StatusHttpServer.java
    HttpResponses.java
    RootHandler.java
    HealthHandler.java
    OnlineHandler.java
    PlaytimeHandler.java
  service/
    ServerAccessor.java
    SessionTracker.java
    PlaytimeService.java
    DurationFormat.java
```

Запуск dev-сервера:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
./gradlew runServer
```

Для запуска dedicated server в dev-среде используй `./gradlew runServer`.

---

## Безопасность

- Эндпоинты **публичные и без аутентификации**. Не открывайте порт 1313 в интернет без reverse-proxy / firewall / IP allowlist.
- API раскрывает UUID и ники онлайн-игроков.
- Рекомендуется слушать только localhost и проксировать через nginx/caddy с ACL, либо ограничить доступ на уровне сети.

---

## Лицензия

MIT — см. [`LICENSE`](LICENSE).
