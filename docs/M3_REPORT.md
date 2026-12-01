# M3 · Survival-прогрессия

## Критерии первого изменения

- R04. На Minecraft 1.21.1 и NeoForge 21.1.248 штатный RecipeManager должен собрать четыре части MekaSuit и Modification Station с существующей деталью SQ Nuclear. Для каждой раскладки проверить ID рецепта, ID результата и количество. Сырьё может быть выдано стендом в этой проверке.
- R02. Независимо пройти цепочки выбранного компонента SQ, HDPE, накопителя, цепей Mekanism и незеритовой основы. Для каждого обязательного входа отметить способ получения, станок, источник FE и необходимые измерения. Отдельно разобрать альтернативные рецепты и лут.
- R03. В новом survival seed зафиксировать последовательность от первых ресурсов до оплаченного прохода. Операторские выдачи допустимы только в отдельных контрольных опытах, описанных в отчётах M0–M2.

## Аудит закреплённых рецептов

Проверены файлы из Mekanism 10.7.19.85, Mekanism Weapons 4.3, Extra Modules 0.1.0-beta.3 и SQ Nuclear 0.99.6.2. Рецепты извлечены чтением ZIP через `zipfile.ZipFile` и разобраны как JSON.

| Рецепт | Закреплённое требование |
|---|---|
| Четыре части MekaSuit | Две гранулы из `c:pellets/polonium` на часть, незеритовая основа, HDPE, ultimate circuit и Basic Induction Cell |
| Modification Station | Одна гранула из `c:pellets/polonium`, HDPE, ultimate circuits, Steel Casing и деревянный сундук |
| Module Base | HDPE, олово и бронза |
| Energy Unit и Laser Dissipation Unit | Module Base, HDPE, advanced alloys и соответственно Basic Induction Cell или Laser Amplifier |
| Meka-Gun, Meka-Tana и Meka-Bow | По две `mekanism:pellet_plutonium` |
| Extra Modules | Phase Guard требует Laser Dissipation Unit. Chaos Anchor и Emergency Revival требуют Phase Guard |

Для первого прогона выбран `nuclearsq:control_board_3_sqc` для пяти точечных рецептов Mekanism. По штатным JSON Small Parts Assembler Kit собирается из ванильных деталей. Цепочка плат начинается с четырёх basic circuits, 30 redstone и четырёх reactor plates. Штатный рецепт reactor plate допускает обычное железо. Вторая плата добавляет четыре elite circuits, третья добавляет четыре ultimate circuits. Подтверждение этой цепочки в survival и полный аудит R02 остаются открытыми.

Superconducting Coil рассмотрена при выборе детали. По штатному рецепту только медные катушки и осмиевые пластины на одну Coil требуют 256 медных и 120 осмиевых слитков. Этот расход не подходит для нескольких одинаковых деталей в каждом предмете выбранного комплекта.

## 0.3.0 · Первые рецепты с платой SQ

**R04 · PASS для пяти загруженных рецептов.** Для каждой из четырёх частей MekaSuit и Modification Station изменён вход `A` с полония на `nuclearsq:control_board_3_sqc`. Штатные раскладки и результаты сохранены. Изменения загружены из datapack адаптера. На одноразовом dedicated server seed 211248 проверка `m3gearrecipes` собрала по одному предмету всех пяти типов через RecipeManager.

Сборка `python3 integration/m1/build.py /tmp/bcr-m2 /tmp/bcr-m2/m3.jar` на Java 21.0.13.1 и NeoForge 21.1.248, SHA256 `d08f79d77cd74e6ff58b03fa4f3ea731f0b1175223e9fd15c41446b178207af0`. Для повтора собрать серверные пробы `python3 tests/m0/server-probes/build.py /tmp/bcr-m2 /tmp/bcr-m2/probes-m3`, добавить `m0-capability-probe.jar` в mods одноразового сервера и выполнить `m3gearrecipes` из консоли.

R02 и R03 остаются NOT RUN по полной цепочке добычи и survival. Путь производства платы, оставшиеся рецепты оружия, модули и обходы через лут требуют отдельных проверок. [Лог пяти рецептов](m3/gear-recipes.log)

## Следующий набор R04

Проверяем три штатных оружейных рецепта с той же платой SQ, две детали Module Base из одного крафта, штатные Energy Unit и Laser Dissipation Unit, а также Phase Guard, Chaos Anchor и Emergency Revival. Для последних трёх оставляем исходные ингредиенты. Боевой расход Extra Modules остаётся отдельной проверкой E11.

Статический поиск по JSON лута всех 11 закреплённых JAR обнаружил выбранные предметы только в штатной таблице выпадения самой Modification Station при демонтаже. Проверка динамических таблиц, обмена и остальных источников R05 остаётся открытой.

## 0.3.1 · Оружие и модули

**R04 · PASS для девяти загруженных рецептов.** Три оружейных рецепта заменяют две гранулы плутония на две платы SQ. Штатные рецепты модуля Energy Unit, модуля Laser Dissipation и трёх Extra Modules собраны в том же прогоне. Module Base дал две детали. Сценарий проверяет крафт из подготовленного набора. Фактическая установка модулей, расход FE и пути получения всех ингредиентов остаются открытыми.

Сборка `python3 integration/m1/build.py /tmp/bcr-m2 /tmp/bcr-m2/m3-weapons.jar` на Java 21.0.13.1 и NeoForge 21.1.248, SHA256 `05f340e74337f483d31d8cc11dee62354d5c0e646f4f0d74443b3547b3d5cc5d`. Для повтора собрать серверные пробы, добавить `m0-capability-probe.jar` к одноразовому dedicated server и выполнить `m3weaponrecipes`. [Лог девяти рецептов](m3/weapon-module-recipes.log)
