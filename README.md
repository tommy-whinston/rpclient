# RPClient

Приватный клиент для RP-сервера на **Minecraft 1.20.1 + Fabric**.

Клиент состоит из трёх частей:

| Часть | Где лежит | Назначение |
|---|---|---|
| **MiniLauncher** | отдельный репозиторий/папка `MiniLauncher` | Запуск игры, скачивание Minecraft/Fabric, синхронизация файлов по манифесту |
| **Java-агент** | `agent/` | Патчи ванильного клиента без Fabric-модов (пока только каркас) |
| **Файлы клиента** | `client-files/` | Моды, конфиги и ресурспаки, которые лаунчер раскладывает в папку игры |

## Структура репозитория

```
.
├── manifest.json              # Манифест файлов клиента для лаунчера
├── client-files/              # То, что уезжает в папку игры (%APPDATA%\RPClient)
│   ├── agent/                 # Собранный rpclient-agent.jar (кладётся лаунчером в agent/)
│   ├── mods/                  # Jar-моды Fabric (пока пусто)
│   ├── config/                # Конфиги клиента и модов
│   └── resourcepacks/         # Ресурспаки
├── agent/                     # Java-агент (Gradle-проект, Java 17)
│   ├── build.gradle.kts
│   └── src/main/java/ru/rpclient/agent/
└── docs/
    └── ARCHITECTURE.md        # Как всё связано
```

## Как лаунчер обновляет файлы

Лаунчер запрашивает `manifest.json` (по умолчанию — raw-ссылка на этот репозиторий):

```json
{
  "version": "0.1.0",
  "files": [
    {
      "path": "config/rpclient.json",
      "url": "https://raw.githubusercontent.com/tommy-whinston/rpclient/main/client-files/config/rpclient.json",
      "sha1": "...",
      "size": 123
    }
  ]
}
```

Каждый файл из `files` скачивается в папку игры по пути `path`, проверяется по `sha1`.
Список выданных файлов хранится в `<game>/.rpclient/managed.json`; файлы, пропавшие из
манифеста, удаляются. Файлы, добавленные вручную (например, моды, положенные игроком),
лаунчер не трогает.

### Добавить мод или конфиг

1. Положи файл в `client-files/mods/` или `client-files/config/`.
2. Запусти `python scripts/update_manifest.py` — скрипт пересоберёт `manifest.json`
   (пути, raw-ссылки, SHA-1 и размеры) по всем файлам в `client-files/`.
3. Убедись, что лицензия мода разрешает редистрибуцию. Если нет — позже лаунчер будет
   скачивать такие моды с Modrinth/CurseForge API, а в манифесте останется только описание.

## Java-агент

Агент подключается лаунчером как `-javaagent:<game>/agent/rpclient-agent.jar`.
Сейчас это каркас: `RPClientAgent` регистрирует `ClassPatcher`, но список патчей пуст.
Патчи будут добавляться в `ClassPatcher.PATCHES` (ASM уже подключён в зависимостях).

Сборка:

```powershell
cd agent
.\gradlew.bat build
# результат: agent/build/libs/rpclient-agent.jar
```

## Статус

- [x] Каркас репозитория и манифеста
- [x] Каркас Java-агента (без патчей)
- [ ] Первые патчи клиента (титульный экран, авто-коннект)
- [ ] Наполнение `client-files/` модами и конфигами
