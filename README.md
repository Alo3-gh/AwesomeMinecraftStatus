# Awesome Minecraft Status (Fabric)

Серверный Fabric-мод для **Minecraft 1.20.1**. Поднимает HTTP API на порту **1313** и отдаёт текущий онлайн и суммарное время игры по UUID игрока.

Мод **не ставится на клиент** (`environment: server`). Клиентам Fabric Loader / Fabric API для этого мода не нужны.

---

## Требования

| Компонент | Версия |
|-----------|--------|
| Minecraft | 1.20.1 |
| Fabric Loader | ≥ 0.19.3 |
| Fabric API | 0.92.x+1.20.1 (рекомендуется `0.92.11+1.20.1`) |
| Java (сервер) | 17+ |
| Java (сборка / Gradle) | 21+ (Loom 1.17; байткод мода остаётся 17) |

---

## Установка

1. Установите [Fabric Loader](https://fabricmc.net/use/installer/) для 1.20.1 на dedicated server.
2. Положите [Fabric API](https://modrinth.com/mod/fabric-api) в папку `mods/`.
3. Соберите мод (см. ниже) или возьмите готовый JAR из `build/libs/`.
4. Скопируйте `awesome-minecraft-status-1.2.0.jar` в `mods/`.
5. Запустите сервер. В логе должно появиться:

```text
Status HTTP API listening on port 1313
```

6. Откройте порт **1313/tcp** в firewall / security group, если API нужен снаружи.

---

## Сборка

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk   # нужен JVM 21+
./gradlew build
```

Готовый артефакт:

```text
build/libs/awesome-minecraft-status-1.2.0.jar
```

(файл `*-sources.jar` — исходники, на сервер не кладётся)

### Тесты и покрытие

Unit-тесты: JUnit 5 + Mockito. Порог покрытия JaCoCo — **не ниже 60%** (проверка в `check` / `build`).

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
./gradlew test jacocoTestReport jacocoTestCoverageVerification
```

HTML-отчёт: `build/reports/jacoco/test/html/index.html`.

### CI / релиз

При пуше в **`main`** GitHub Actions (`.github/workflows/release.yml`):

1. Читает `mod_version` из `gradle.properties`.
2. Если Release `v<mod_version>` уже есть — ничего не публикует.
3. Если нет — собирает мод и создаёт GitHub Release с JAR.

Чтобы выпустить обновление: увеличь `mod_version` и запушь в `main`.

### Проверка обновлений

При старте сервера мод запрашивает latest release репозитория
[`XXanderWP/AwesomeMinecraftStatusFabric`](https://github.com/XXanderWP/AwesomeMinecraftStatusFabric/releases).
Если на GitHub есть версия новее установленной, игрокам **со статусом оператора** один раз
за сессию (до рестарта) показывается сообщение в чате со ссылкой на релиз.

Тексты: `assets/awesome_minecraft_status/lang/{en_us,ru_ru,uk_ua}.json`
(Minecraft i18n; язык берётся из настроек клиента).

---

## HTTP API

Базовый URL: `http://<host>:1313`

Для агентов, которые **только вызывают** API (боты, панели, скрипты): см. отдельный контракт [`skills/API.md`](skills/API.md).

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
  "docs": "See README.md / skills/API.md",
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
AwesomeMinecraftStatusMod          DedicatedServerModInitializer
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

Обращения к игровому состоянию выполняются через `MinecraftServer.submit(...)` (главный поток сервера), чтобы не ломать thread-safety Minecraft.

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
skills/
  AGENT.md      # карта функций для AI-агента
  API.md        # контракт HTTP для интеграторов
  tech.md       # стек и конвенции проекта
```

Запуск dev-сервера:

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
./gradlew runServer
```

Документация для агентов: см. [`skills/AGENT.md`](skills/AGENT.md) (код мода), [`skills/API.md`](skills/API.md) (контракт HTTP для интеграторов) и [`skills/tech.md`](skills/tech.md).

---

## Безопасность

- Эндпоинты **публичные и без аутентификации**. Не открывайте порт 1313 в интернет без reverse-proxy / firewall / IP allowlist.
- API раскрывает UUID и ники онлайн-игроков.
- Рекомендуется слушать только localhost и проксировать через nginx/caddy с ACL, либо ограничить доступ на уровне сети.

---

## Лицензия

MIT — см. [`LICENSE`](LICENSE).
