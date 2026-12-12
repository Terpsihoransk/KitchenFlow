# KitchenFlow — сборка и настройка

## 1. Что нужно

- Android Studio или JDK 25. Проект собирается на JDK 25, language level и Kotlin target — 25.
- Android SDK с платформой 37 и build-tools 37.
- Firebase-проект для входа и данных.
- Node.js 20 — для эмулятора и тестов правил Firestore.

## 2. Локальный SDK

`local.properties` уже указывает на SDK этой машины:

```properties
sdk.dir=C\:\\Users\\arsen\\AppData\\Local\\Android\\Sdk
```

На другой машине путь нужно заменить.

## 3. Firebase

Пошаговая настройка проекта, OAuth, Firestore, офлайн-кэша и двух устройств: [`FIREBASE-SETUP.md`](FIREBASE-SETUP.md).

Коротко: положите `google-services.json` в `android/app/`, задайте `KITCHENFLOW_WEB_CLIENT_ID` в `android/gradle.properties`, задеплойте `firestore.rules` и `firestore.indexes.json`. Проверка конфигурации:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\check-firebase.ps1
```

Без `google-services.json` и Web Client ID проект собирается, но вход отключён. В debug-сборке доступен демо-режим.

## 4. Сборка

```powershell
cd C:\Users\arsen\KitchenFlow\android
.\gradlew.bat :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Релизная подпись, отпечаток ключа и установка: [`RELEASE.md`](RELEASE.md).

## 5. Эмуляторы Firebase

```powershell
cd C:\Users\arsen\KitchenFlow\android
npx firebase-tools emulators:start --only auth,firestore
```

Консоль эмулятора: `http://localhost:4000`.

Тесты правил Firestore (поднимают эмулятор на порту 8180 и гасят его):

```powershell
cd android
npx firebase-tools emulators:exec --config firebase.rules-test.json --only firestore --project demo-kitchenflow "npm --prefix rules-tests test"
```

Первый запуск требует `npm install` в `android/rules-tests`.

## 6. Демо-режим

В debug-сборке на онбординге есть «Открыть демо-режим». Он показывает каркас с пятью вкладками без Firebase. Это не замена входу: данные и шеринг появятся после настройки Firebase.

## 7. Проверка

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

CI: `.github/workflows/android.yml` собирает debug APK и запускает unit-тесты без `google-services.json`.
