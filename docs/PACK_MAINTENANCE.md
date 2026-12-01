# Как дополнять и обновлять Biocontainment

## Добавить моды и собрать архив

Запускай из корня репозитория. Нужны Python 3.11+, JDK 21, Packwiz и уже установленный базовый сервер Minecraft 1.21.1 / NeoForge 21.1.248 с каталогами `libraries/` и `mods/`. Первый аргумент — путь к этому серверу. Второй — новый каталог результата.

```sh
python3 tools/extend_pack.py /путь/к/серверу ./pack-local-01 \
  https://www.curseforge.com/minecraft/mc-mods/jade
```

Можно передать несколько модов через пробел. Поддерживаются ссылки на проекты CurseForge и Modrinth и короткие записи `curseforge:jade`, `modrinth:jade`. Выбери один источник для каждого мода. Packwiz подбирает файлы под версии Minecraft и загрузчика из профиля и добавляет зависимости, которые возвращает каталог. После сборки проверь изменения в `profile/mods/` и запусти клиент.

В результате появятся `profile/` и `Biocontainment-Packwiz.zip`. Если все моды в профиле доступны как записи CurseForge, появится также `Biocontainment-CurseForge.zip` для импорта в лаунчер. Смешанный профиль можно установить через Packwiz Installer. Сторонние JAR скачиваются при установке.

Для следующего дополнения передай предыдущий `profile/` через `--base`. Скрипт перенесёт метаданные добавленных модов и соберёт конфиги, рецепты и адаптер из текущего репозитория. При конфликте с закреплёнными модами сборка прерывается. Чтобы пересобрать профиль после изменения конфигов, достаточно запустить команду без списка новых модов.

```sh
python3 tools/extend_pack.py /путь/к/серверу ./pack-local-02 \
  --base ./pack-local-01/profile modrinth:appleskin
```

Если Packwiz находится вне `PATH`, добавь `--packwiz /путь/к/packwiz`. Каталог с предыдущей сборкой удобно сохранить, чтобы откатиться к нему.

## Где менять сборку

| Что нужно изменить | Где искать |
| --- | --- |
| Моды и их закреплённые версии | `modpack/mods/*.pw.toml`, версии Minecraft и NeoForge в `modpack/pack.toml` |
| Конфиги модов | `tests/m1/config/`. Эти файлы сборщик переносит в клиент и сервер |
| Крафты и переработку | `integration/m1/data/<namespace>/recipe/`. Например, рецепт лития находится в `data/biocontainment/recipe/lithium_dust_from_sq_ingot.json` внутри адаптера |
| Спавн, параметры Nexus и инфекцию | `tests/m1/config/infnexus-common.toml`, `tests/m1/config/spore-common.toml`, правила карантина в `integration/m1/Quarantine.java` и `integration/m1/data/biocontainment/tags/` |
| Частоту башен биомассы и отступ от врат | `integration/m1/data/spore/worldgen/structure_set/homeworld_biomass_outbreak.json`. `spacing` задаёт шаг размещения в чанках, `exclusion_zone.chunk_count` — отступ |
| Ландшафт и города родины | `tests/m1/config/lostcities/` и `tests/m1/config/lostcities-server.toml` |
| Первые врата и адрес родины | `integration/m1/data/biocontainment/worldgen/` и `integration/m1/data/biocontainment/sgjourney/address_region/homeworld.json`. При смене адреса обнови и подсказки в переводах |
| Задания и переводы | `integration/m1/data/biocontainment/advancement/` и `integration/m1/assets/biocontainment/lang/` |
| Питание CDU, UV и турелей | `integration/m1/DevicePower.java` и соответствующие файлы в `integration/m1/mixin/` |

Для незнакомого аспекта сначала найди соответствующий конфиг или ресурс в закреплённом моде, затем проверь конкретный ключ или ID в запущенной сборке. Правки исходников адаптера требуют пересборки. При ручном изменении метаданных модов выполни `packwiz refresh` в `modpack/`. Для смены версии базового мода сначала обнови тестовый сервер и сверь зависимости в `integration/m1/neoforge.mods.toml`. После обновления Spore, Infnexus, Stargate Journey или Mekanism проверь затронутые врата, карантин или питание на одноразовом мире.

## Как обновить клиент

1. Закрой игру и сделай копию каталога старого инстанса или хотя бы `saves/`.
2. Импортируй новый `Biocontainment-CurseForge.zip` как отдельный профиль. Запусти его и проверь загрузку на новом временном мире.
3. Перенеси копию нужного мира в `saves/` нового профиля. При необходимости отдельно перенеси личные настройки, ресурспаки и карты. Свои правки конфигов переноси точечно поверх новых файлов.
4. Для сетевой игры обнови сервер до той же сборки. Там тоже сначала останови игру и сделай резервную копию мира.

Новые настройки генерации появятся в ещё не сгенерированных чанках. Для проверки новой стартовой зоны Lost Cities создай новый мир. Если в обновлении удалён мод, проверь копию сохранения перед переносом основного мира, поскольку его блоки и предметы могут исчезнуть.

### Профиль со смешанными источниками в Prism

Распакуй Packwiz-архив и запусти `packwiz serve` из каталога с `pack.toml` на компьютере, где работает лаунчер. Создай отдельный инстанс Minecraft 1.21.1 / NeoForge 21.1.248. Положи `packwiz-installer-bootstrap.jar` в игровую папку инстанса и добавь в Prism команду перед запуском. [Инструкция Packwiz Installer](https://packwiz.infra.link/tutorials/installing/packwiz-installer/)

```sh
"$INST_JAVA" -jar packwiz-installer-bootstrap.jar http://localhost:8080/pack.toml
```

Для следующего обновления запускай `packwiz serve` из новой сборки по тому же адресу. Если сборка находится на сервере разработки, сначала скачай и распакуй архив на компьютер с Prism. При первом запуске лаунчера потребуется обычная авторизация Minecraft.
