# KitchenFlow — Sprint 0

**Статус:** каркас собран · 06.12.2026
**Среда:** JDK 25, Pixel 6, Android 16, 1080×2400, debug-сборка
**Сборка:** `.\gradlew.bat :app:assembleDebug` — успешно
**Тесты:** `.\gradlew.bat :app:testDebugUnitTest` — 3/3

## Что уже работает

- Gradle-проект `android/`, AGP 9.2, Kotlin 2.3, Compose, Hilt, KSP.
- Финальная тема v1.0: нейтральный фон, шалфейный акцент, Manrope 400–800.
- Кастомные иконки из нашего набора: корзина, книга, календарь, коробка, люди, лист, поделиться, назад, плюс.
- Онбординг: кнопки Google и анонимного входа, демо-режим, карточка настройки Firebase. Google/anonymous-вход реализованы в коде; проверка ждёт реальных Firebase credentials.
- Каркас с пятью вкладками: Список, Рецепты, План, База, Семья.
- Пустой список в финальном стиле: круг с корзиной, «Из плана» и «Добавить продукт».
- Экран «Семья»: аккаунт/демо, выход.
- Баннер офлайна: код и connectivity-монитор готовы.
- Firebase-конфигурация: `firebase.json`, `firestore.rules`, индексы, функции-заглушка, эмуляторы.
- CI: `.github/workflows/android.yml` собирает debug и запускает unit-тесты без `google-services.json`.
- Инструкция: [`BUILD.md`](BUILD.md).

## Скриншоты

| Онбординг | Список, демо | Семья |
|---|---|---|
| ![Онбординг](sprint0-onboarding.png) | ![Список](sprint0-shell.png) | ![Семья](sprint0-family.png) |

## Что осталось до конца Sprint 0

- Подключить настоящий Firebase-проект: `google-services.json` и `KITCHENFLOW_WEB_CLIENT_ID`.
- Проверить вход Google и анонимный вход на реальном аккаунте.
- Задеплоить `firestore.rules` и индексы в проект.
- Проверить офлайн-баннер на устройстве с реально отключённой сетью.
- Добавить seed-данные эмулятора для рецептов и списка.

## Что дальше

Sprint 1 — рецепты:

1. доменные модели `Recipe`, `Ingredient`, `RecipeStep`, `RecipeNote`, `DishGroup`;
2. Firestore DTO и mappers;
3. репозиторий рецептов и snapshot listeners;
4. экран «Рецепты» с поиском и фильтрами;
5. экран рецепта: ингредиенты, шаги, заметки;
6. редактор рецепта и группы блюд.

## Запуск

```powershell
cd C:\Users\arsen\KitchenFlow\android
.\gradlew.bat :app:assembleDebug
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk` — 27,2 МБ.

Демо-режим доступен на онбординге в debug-сборке. Для реального входа добавьте Firebase-конфигурацию по [`BUILD.md`](BUILD.md).
