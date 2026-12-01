# Biocontainment: Reclamation — стартовый репозиторий

Minecraft Java 1.21.1 / NeoForge / Java 21. Спецификация от 30.11.2026. Тестовый профиль M0 закрепляет 11 JAR на NeoForge 21.1.248. Dedicated server проверен, изоляция убежища на заводских настройках провалена. Использовать только одноразовые миры. [Отчёт и ручные тесты](docs/M0_REPORT.md) · [Импорт профиля M0](tests/m0/Biocontainment-M0.zip).


Внутренний профиль M1 на ревизии `0c68f25` добавляет изоляцию убежища, штатные врата на родине и аварийный возврат. Текущая рабочая версия включает питание CDU, UV и турелей из M2 и первые рецепты M3. Для сборки нужны JDK 21, Packwiz и установленный выделенный сервер M0. Укажите путь к новому каталогу.

```sh
python3 tools/build_m1_pack.py "$server" "$new_pack_dir" --packwiz "$packwiz"
```

[Результаты приёмки M1](docs/M1_REPORT.md) · [Ход работ и проверки M2](docs/M2_REPORT.md) · [Рецепты и проверки M3](docs/M3_REPORT.md) · [Заражение родины M4](docs/M4_REPORT.md)

## Сборка 0.3.6

- [Архив импорта CurseForge](releases/Biocontainment-0.3.6-CurseForge.zip)
- [Профиль Packwiz](releases/Biocontainment-0.3.6-Packwiz.zip)
- [Проверки и контрольные суммы](releases/README.md)
- [Как добавлять моды, менять настройки и обновлять клиент](docs/PACK_MAINTENANCE.md)
- [Расширенный профиль и проверки](docs/EXPANDED_PROFILE.md)

Для самостоятельной сборки профиля этой версии добавьте `--release` к команде выше. Для первой игры создайте новый мир, чтобы Lost Cities сгенерировал очаги на родине.

## Начало
1. Распаковать в новый каталог, `git init`, открыть его в агенте.
2. Установить JDK 21, Git, Python 3.11+ и [Packwiz](https://packwiz.infra.link/). Для ручных клиентских испытаний использовать Prism Launcher или CurseForge.
3. Передать агенту `PROMPT.md`; он читает `AGENTS.md` и документы. Первое задание — M0, не весь проект.
4. `python3 tools/audit_jars.py /путь/к/instance/mods > jar-audit.json` после скачивания модов. Скрипт не запускает JAR, выводит хеши, метаданные, пути рецептов и worldgen. Не коммитить чужие JAR.
5. Использовать закреплённый Packwiz-проект в `modpack/`. Команды повторной установки и экспорта приведены в отчёте M0.

## Документы
- `docs/DESIGN.md` — игровые требования и принятые решения.
- `docs/RESEARCH.md` — источники, подтверждённые механики и открытые вопросы.
- `docs/INTEGRATION.md` — технические контракты, рецепты, изоляция, энергия.
- `docs/ROADMAP_TESTS.md` — этапы и матрица тестирования.
- `modpack/candidates.json` — предварительный список версий, не lock.
- `tools/audit_jars.py` — диагностическая утилита.

Packwiz использует `modpack/pack.toml`. Файл `candidates.json` исключён из экспорта через `.packwizignore`. Java-проект нужен только при доказанном пробеле в штатной интеграции.
