# MCTest для клиентских проверок M0

Стенд запускает настоящий клиент Minecraft 1.21.1 / NeoForge 21.1.248 на отдельном виртуальном дисплее. Из профиля M0 загружаются 11 закреплённых модов и MCTest 1.21.1.1. Сквозной тест создаёт новый мир в изолированном каталоге. Игрок `M0TestClient` используется в локальном одиночном мире. Для сервера с `online-mode=true` нужен авторизованный клиент с тестовым профилем.

В основном профиле Packwiz и архиве импорта MCTest отсутствует. Мост слушает `127.0.0.1:25599` только пока тестовый клиент запущен. Для испытаний на другом порту передать `--port` при запуске клиента и `MCTEST_PORT` на запуске сквозного теста или MCP.

Для установки на Linux без рабочего стола и без Prism или CurseForge см. [порядок подготовки Xvfb и клиента](HEADLESS.md).

## Сборка инструментов

Использовать JDK 21, Node.js ≥22 и npm. Собирать исходники только в отдельном каталоге. Версия NeoForge при сборке мода задаётся upstream, а запуск сборки проверяет закреплённые версии самого модпака.

```sh
qa=/tmp/bcr-m0
src="$qa/mctest-src"
git clone --branch 1.21.1 --single-branch https://github.com/CoolerProYT/MC-Test.git "$src"
git -C "$src" checkout --detach 8f15a59bd236270778938bea3d918f48390f0f15
(cd "$src" && bash ./gradlew :neoforge:build --no-daemon)
(cd "$src/mcp" && npm ci --ignore-scripts && npm run build)
```

Для `launch.py` нужны каталог клиента, подготовленный официальным установщиком NeoForge 21.1.248, и его `mods` с закреплёнными JAR. Готовые библиотеки и индекс ресурсов можно прочитать из установки CurseForge. Скрипт проверяет SHA256 Packwiz и всех модов, SHA-1 библиотек с указанным хешем и индекс ресурсов Mojang. Файлы чужих профилей используются только для чтения.

## Запуск на текущем стенде

Из корня репозитория запустить клиент в первом терминале. Команда ниже сохраняет одноразовые миры и скриншоты в `/tmp/bcr-m0/mctest-qa`.

```sh
qa=/tmp/bcr-m0
src="$qa/mctest-src"
gamescope --backend headless -w 960 -h 540 -- python3 tests/m0/client-mctest/launch.py \
  "$qa/mctest-qa" "$qa/client" "$HOME/Documents/curseforge/minecraft/Install/assets" \
  "$src/neoforge/build/libs/mctest-neoforge-1.21.1-1.21.1.1.jar" "$qa/jdk-21.0.13.1+2/bin/java"
```

Во втором терминале, также из корня репозитория, выполнить сквозной тест. Он обнаруживает инструменты по настоящему MCP, создаёт одноразовый мир, открывает инвентарь и DHD, снимает кадры и останавливает клиент.

```sh
node tests/m0/client-mctest/smoke.mjs /tmp/bcr-m0/mctest-src/mcp/dist/index.js
```

Для других сценариев тот же `mcp/dist/index.js` предлагается как локальный stdio MCP. Можно запустить Codex из корня репозитория с настройкой на одну сессию.

```sh
codex -c 'mcp_servers.bcr_mctest.command="node"' \
  -c 'mcp_servers.bcr_mctest.args=["/tmp/bcr-m0/mctest-src/mcp/dist/index.js"]'
```

[Исходники закреплённой версии](https://github.com/CoolerProYT/MC-Test/tree/8f15a59bd236270778938bea3d918f48390f0f15) · [Инструменты MCTest](https://mctest.coolerpromc.com/)
