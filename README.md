<p align="center">
  <img src="docs/brand/logo.png" width="104" height="104" alt="KitchenFlow">
</p>

<h1 align="center">KitchenFlow</h1>

<p align="center"><b>Меню на неделю и один список покупок для всей семьи.</b></p>

<p align="center">
  <a href="https://github.com/Terpsihoransk/KitchenFlow/actions/workflows/android.yml"><img src="https://github.com/Terpsihoransk/KitchenFlow/actions/workflows/android.yml/badge.svg" alt="Android CI"></a>
</p>

Android-приложение для планирования покупок на одну-две недели. Пользователь ведёт рецепты и постоянную базовую корзину, выбирает рецепты на период, приложение собирает список покупок и показывает, из какого рецепта или раздела взялся каждый продукт.

Списками, рецептами и базовой корзиной можно делиться с семьёй и друзьями по email.

Полное описание идеи, аудитории, сценариев и границ MVP: [`docs/PRODUCT.md`](docs/PRODUCT.md). Поведение экранов, переходы и состояния: [`docs/SCREENS.md`](docs/SCREENS.md).

## Разработка

Репозиторий: [github.com/Terpsihoransk/KitchenFlow](https://github.com/Terpsihoransk/KitchenFlow).

Ветка `master` защищена. Каждая доработка идёт через ветку с ID задачи YouTrack (`feature/KF-12-...`, `fix/KF-34-...`, `docs/KF-40-...`) и pull request с заголовком `<ID> <название задачи из YouTrack>` (например, `KF-2 Исправить падение экрана «Семья» из-за дублирующегося ключа в LazyColumn`). CI собирает debug APK и запускает unit-тесты на JDK 25. Процесс, правила коммитов и команды: [`CONTRIBUTING.md`](CONTRIBUTING.md).

## Документы

| Документ | Что внутри |
|---|---|
| [`docs/PRODUCT.md`](docs/PRODUCT.md) | Идея, проблема, аудитория, сценарии, словарь, правила, MVP и критерии успеха |
| [`docs/SCREENS.md`](docs/SCREENS.md) | Поведение экранов: входы, действия, состояния, переходы, права и крайние случаи |
| [`docs/PLAN.md`](docs/PLAN.md) | План работы: решения, вехи, спринты, оценка, риски, чек-лист релиза |
| [`docs/BACKLOG.md`](docs/BACKLOG.md) | Бэклог: 10 эпиков, задачи, приоритеты, оценки, зависимости и критерии приёмки |
| [`docs/SPRINT-0.md`](docs/SPRINT-0.md) | Sprint 0: каркас Android, онбординг, пять вкладок, демо-режим, скриншоты |
| [`docs/SPRINT-1.md`](docs/SPRINT-1.md) | Sprint 1: рецепты, Firestore-слой, список, детали, редактор |
| [`docs/SPRINT-2.md`](docs/SPRINT-2.md) | Sprint 2: покупки, базовая корзина, добавление рецепта в список |
| [`docs/SPRINT-3.md`](docs/SPRINT-3.md) | Sprint 3: Firestore-слой для базы и списка, роутеры, слияние рецептов |
| [`docs/SPRINT-4.md`](docs/SPRINT-4.md) | Sprint 4: план на неделю, слоты, выбор рецепта, сборка списка |
| [`docs/SPRINT-5.md`](docs/SPRINT-5.md) | Sprint 5: агрегация, предпросмотр сборки, запись после подтверждения |
| [`docs/SPRINT-6.md`](docs/SPRINT-6.md) | Sprint 6: семья, приглашения по email, роли, база и правила Firestore |
| [`docs/NEXT.md`](docs/NEXT.md) | Дальнейшие шаги: живой статус синхронизации, проверки, публикация, P2 |
| [`docs/BUILD.md`](docs/BUILD.md) | Сборка, Firebase, эмуляторы, демо-режим |
| [`docs/RELEASE.md`](docs/RELEASE.md) | Релизная подпись, отпечаток ключа, сборка и установка APK |
| [`docs/PRIVACY.md`](docs/PRIVACY.md) | Политика конфиденциальности: данные, хранение, удаление |
| [`docs/FIREBASE-SETUP.md`](docs/FIREBASE-SETUP.md) | Пошаговое подключение Firebase: проект, OAuth, Firestore, офлайн и два устройства |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Архитектура, Firestore, модель данных, агрегация единиц, шеринг, безопасность, этапы |
| [`docs/DESIGN.md`](docs/DESIGN.md) | Финальная дизайн-система v1.0: палитра, типографика, компоненты, группы блюд |
| [`docs/DESIGN-BRIEF.md`](docs/DESIGN-BRIEF.md) | ТЗ на три варианта: экраны, данные, направления, приёмка |
| [`docs/brand/README.md`](docs/brand/README.md) | Логотип, палитра, правила использования и social preview |
| [`CHANGELOG.md`](CHANGELOG.md) | История версий и изменений |
| [`docs/mockup.html`](docs/mockup.html) | Интерактивный мокап из 9 экранов |
| [`docs/mockup-cover.png`](docs/mockup-cover.png) | Превью мокапа |
| [`docs/mockup-full.png`](docs/mockup-full.png) | Все 9 экранов одной картинкой |
| [`docs/design-base.html`](docs/design-base.html) | Финальный дизайн v1.0: 6 экранов + состояния, 8 групп блюд |
| [`docs/design-base.png`](docs/design-base.png) | Скриншот финального дизайна |
| [`docs/design-base-cover.png`](docs/design-base-cover.png) | Превью финального дизайна |
| [`docs/design-variants.html`](docs/design-variants.html) | Архив исследований: Ясно, Тёплый рынок, Журнал |
| [`docs/variant-a-yasno.png`](docs/variant-a-yasno.png) | Архив: A — Ясно |
| [`docs/variant-b-teplyy-rynok.png`](docs/variant-b-teplyy-rynok.png) | Архив: B — Тёплый рынок |
| [`docs/variant-c-zhurnal.png`](docs/variant-c-zhurnal.png) | Архив: C — Журнал |

Ориентир: P0 (MVP для семьи) — около 53 рабочих дней, релиз с полировкой и бетой — около 82 рабочих дней full-time. Детали и задачи: [`PLAN.md`](docs/PLAN.md), [`BACKLOG.md`](docs/BACKLOG.md).

**Статус:** состояние на 13.12.2026. Sprint 0 — каркас, Sprint 1 — рецепты, Sprint 2 — покупки и база, Sprint 3 — Firestore-слой, Sprint 4 — план на неделю, Sprint 5 — агрегация и предпросмотр сборки, Sprint 6 — семья, приглашения, шеринг списка, базы и плана, удаление участника и выход. Версия 0.11.0 (`versionCode = 7`): несколько списков, шеринг рецептов, роли «Семья/Друзья», план по неделям с календарём; unit-тесты 107/107, правила Firestore 32/32. Firebase подключён: Google-вход, Firestore, план, офлайн-кэш, два устройства и приглашения проверены на реальном проекте `kitchenflow-1dca3`. История версий: [`CHANGELOG.md`](CHANGELOG.md). Отчёты: [`SPRINT-0.md`](docs/SPRINT-0.md), [`SPRINT-1.md`](docs/SPRINT-1.md), [`SPRINT-2.md`](docs/SPRINT-2.md), [`SPRINT-3.md`](docs/SPRINT-3.md), [`SPRINT-4.md`](docs/SPRINT-4.md), [`SPRINT-5.md`](docs/SPRINT-5.md), [`SPRINT-6.md`](docs/SPRINT-6.md).

## Мокап

![KitchenFlow — мокап](docs/mockup-cover.png)

Мокап открывается в браузере: [`docs/mockup.html`](docs/mockup.html). Чекбоксы, переключатели и фильтры в нём кликаются.

## Финальный дизайн v1.0

Зафиксирован дизайн v1.0 по референсу `docs/Страница 1.webp`: нейтральный тёплый фон, шалфейный акцент, sans-заголовки, белые карточки, мягкие пастельные теги и ингредиенты-чипы. Иконки остаются из нашей системы; восемь групп блюд получили собственные линейные иконки.

![Финальный дизайн KitchenFlow v1.0](docs/design-base-cover.png)

Открыть: [`docs/design-base.html`](docs/design-base.html).

## Архив исследований

Эти направления больше не участвуют в выборе: финальный дизайн зафиксирован выше. Страницы оставлены как история.

Три направления: **A — Ясно** (спокойный минимализм), **B — Тёплый рынок** (мягкая бумага и рукописные детали) и **C — Журнал** (контрастная типографика и крупные акценты).

| Направление | Характер | Открыть |
|---|---|---|
| **A — Ясно** | крупные цифры, воздух, спокойный зелёный | [`variant-a-yasno.png`](docs/variant-a-yasno.png) |
| **B — Тёплый рынок** | мягкая бумага, тёплые оттенки, рукописные детали | [`variant-b-teplyy-rynok.png`](docs/variant-b-teplyy-rynok.png) |
| **C — Журнал** | контрастная типографика, крупные акценты, плотная сетка | [`variant-c-zhurnal.png`](docs/variant-c-zhurnal.png) |

![Три направления KitchenFlow](docs/design-variants.png)

Все три варианта собраны на одной странице: [`docs/design-variants.html`](docs/design-variants.html). В каждом — шесть экранов и состояния. Теги-источники остаются пастельными и мельче названия продукта.

## Ключевые решения

1. **Kotlin + Jetpack Compose + Material 3.** Один модуль на старте, пакеты по фичам.
2. **Firebase Auth + Cloud Firestore.** Google-аккаунт, офлайн-кэш, realtime-слушатели. Свой сервер для v1 не нужен.
3. **Local-first без Room.** Firestore persistent cache уже хранит данные и очередь офлайн-записей. Room появится только при переходе на свой бэкенд.
4. **Пункт списка — отдельный документ.** Два человека могут отмечать разные продукты без конфликтов.
5. **Источники продукта — снапшот в пункте.** Тег «Борщ» остаётся, даже если рецепт переименовали или закрыли доступ.
6. **Google Drive `appDataFolder` не подходит для шеринга.** Папка приватна для аккаунта, файл нельзя расшарить по email, realtime нет. Поэтому общие данные живут в Firestore.
7. **Теги-источники — пастельные метки 9.5–10 sp**, меньше названия продукта. База — шалфейная, ручное — серое, рецепты — шесть пастельных цветов.
8. **Группа блюда задаёт иконку.** Восемь фиксированных групп: суп, салат, закуска, основное, выпечка, десерт, напиток, другое. Иконки векторные, лежат в APK и работают без сети.

## Стек

- Kotlin 2.3.x, JDK 25, AGP 9.2, KSP
- Compose BOM 2026.04.01, Material 3, Navigation Compose
- Hilt, Coroutines, Flow
- Credential Manager + Firebase Auth
- Cloud Firestore
- DataStore, kotlinx-datetime, kotlinx.serialization
- JUnit4, Compose UI Test, Firebase Emulator (rules-tests)

## Решения по v1

1. **Шеринг** — совместный чек-лист в реальном времени, общие списки, база и план.
2. **Бэкенд** — Firebase Auth + Firestore + правила Firestore, без Cloud Functions.
3. **Публикация** — пока личная установка; Google Play потребует публичную политику конфиденциальности и Data Safety.
4. **Импорт рецептов по ссылке, цены, бюджет, фото, тёмная тема** — после v1.
5. **Анонимный режим** — только посмотреть приложение; данные и шеринг требуют Google-входа.
6. **Приглашения** — по email; deep links отложены.

Дальнейшие шаги: [`docs/NEXT.md`](docs/NEXT.md).
