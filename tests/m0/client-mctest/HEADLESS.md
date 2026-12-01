# Клиентский стенд на Linux без рабочего стола

Стенд использует Minecraft 1.21.1, NeoForge 21.1.248, Java 21, Xvfb и Mesa llvmpipe. Игровые экраны и рендеринг запускаются в виртуальном X11-дисплее. Prism и CurseForge для этого стенда не нужны. Для прогона на выделенном сервере назначить `server-ip=127.0.0.1` и `online-mode=false` только в одноразовом экземпляре. Игрок `M0TestClient` подключается локально без учётной записи Microsoft. Авторизованное подключение остаётся отдельной проверкой.

## Подготовка

Выполнить из корня репозитория. `qa` должен указывать на выделенный тестовый каталог, `server` на одноразовый сервер с установленными модами из lock, `installer` на установщик из процедуры M0 с проверенным SHA256. MCTest и Node нужны для сценариев с проверками состояния и кадров. [Сборка MCTest](README.md#сборка-инструментов) · [Процедура M0](../../../docs/M0_REPORT.md)

```sh
mkdir -p "$qa/client"
python3 tests/m0/client-mctest/prepare.py "$qa/client"
printf '%s\n' '{"profiles":{}}' > "$qa/client/launcher_profiles.json"
"$java21" -jar "$installer" --installClient "$qa/client"
ln -s "$server/mods" "$qa/client/mods"
```

На Debian с нужными библиотеками и `xkbcomp` Xvfb можно распаковать в каталог пользователя. На этом хосте проверен Xvfb 21.1.16 с Mesa 25.0.7. При системной установке Xvfb использовать имеющийся `xvfb-run`.

```sh
mkdir -p "$qa/display"
(cd "$qa/display" && apt-get download xvfb xauth &&
  for package in ./*.deb; do dpkg-deb -x "$package" .; done)
ln -s "$(command -v xkbcomp)" "$qa/display/usr/bin/xkbcomp"
export PATH="$qa/display/usr/bin:$PATH"
```

Если сборку MCTest задерживает подготовка сторонних Gradle-проектов, локальный вариант собирает закреплённые исходники против уже установленного NeoForge-клиента. Запустить `javac` из JDK 21. MCP-мост собирается отдельно через `npm ci --ignore-scripts && npm run build` в upstream-каталоге `mcp`.

```sh
curl -fsSLo "$qa/jspecify.jar" https://repo.maven.apache.org/maven2/org/jspecify/jspecify/1.0.0/jspecify-1.0.0.jar
(cd "$qa" && printf '%s\n' '1fad6e6be7557781e4d33729d49ae1cdc8fdda6fe477bb0cc68ce351eafdfbab  jspecify.jar' | sha256sum -c -)
python3 tests/m0/client-mctest/build_local.py "$src" "$qa/client" "$qa/jspecify.jar" "$qa/mctest-neoforge.jar"
```

## Прогон

В первом терминале запустить клиент. Для M2 собрать адаптер по отчёту и передать его путь. Использовать новый игровой каталог для каждого независимого прогона.

```sh
LIBGL_ALWAYS_SOFTWARE=1 LP_NUM_THREADS=3 ALSOFT_DRIVERS=null xvfb-run -a -s '-screen 0 960x540x24 -nolisten tcp' \
  python3 tests/m0/client-mctest/launch.py "$qa/client-run" "$qa/client" \
  "$qa/client/assets" "$mctest" "$java21" --m1-adapter "$adapter"
```

Во втором терминале запустить сценарий после завершения серверной инициализации (`Compat loaded` в этом профиле). Он проверяет вход нового игрока в Overworld, здоровье и получение PNG, затем закрывает клиент. Для одиночного теста инвентаря и DHD запустить ту же команду без `join` и адреса. Сценарий `dedicated` из M1 дополнительно проверяет переподключение и эвакуацию при подготовленной сервером исходной позиции.

```sh
node tests/m0/client-mctest/smoke.mjs "$mcp_bridge" join 127.0.0.1:25585
```

Резервный запуск использует тот же клиент и стандартный Minecraft Quick Play. Вместо пути к MCTest передать `-`, добавить `--local-server-port 25585`. Для интерактивного управления использовать `xdotool` на том же дисплее и `import -window root` для снимка. Снимки проверяют отрисовку конкретных экранов. Для аппаратного FPS и проверки звука нужен отдельный стенд.
