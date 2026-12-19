# KitchenFlow — сборка и настройка

## 1. Что нужно

- Android Studio или JDK 25. Проект собирается на JDK 25, language level и Kotlin target — 25.
- Android SDK с платформой 37 и build-tools 37.
- Firebase-проект для входа и данных.
- Node.js 20 — для эмулятора и тестов правил Firestore.

## 2. Локальный SDK и секреты

Следующие файлы нужны только на конкретной машине, лежат в `.gitignore` и в репозиторий не попадают:

- `android/local.properties` — путь к Android SDK (`sdk.dir=/home/<user>/Android/Sdk`). Файл создаётся локально, например Android Studio или вручную; в репозитории его нет.
- `android/app/google-services.json` — Firebase-конфигурация проекта.
- `android/keystore.properties` и `android/keystore/` — релизный ключ и пароли к нему ([`RELEASE.md`](RELEASE.md)).

## 3. Firebase

Пошаговая настройка проекта, OAuth, Firestore, офлайн-кэша и двух устройств: [`FIREBASE-SETUP.md`](FIREBASE-SETUP.md).

Коротко: положите `google-services.json` в `android/app/`, задайте `KITCHENFLOW_WEB_CLIENT_ID` в `android/gradle.properties`, задеплойте `firestore.rules` и `firestore.indexes.json`. Проверка конфигурации на Windows:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\check-firebase.ps1
```

Без `google-services.json` и Web Client ID проект собирается, но вход отключён. В debug-сборке доступен демо-режим.

## 4. Сборка

Из корня репозитория (JDK 25 и Android SDK установлены в системе; путь к SDK подставьте свой):

```bash
cd android
ANDROID_HOME=$HOME/Android/Sdk ANDROID_SDK_ROOT=$HOME/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 \
  bash ./gradlew :app:assembleDebug
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`. Релизная подпись, отпечаток ключа и установка: [`RELEASE.md`](RELEASE.md).

## 5. Эмуляторы Firebase

Из каталога `android`:

```bash
npx firebase-tools emulators:start --only auth,firestore
```

Консоль эмулятора: `http://localhost:4000`.

Тесты правил Firestore (поднимают эмулятор на порту 8180 и гасят его):

```bash
cd android
npx firebase-tools emulators:exec --config firebase.rules-test.json --only firestore --project demo-kitchenflow "npm --prefix rules-tests test"
```

Первый запуск требует `npm install` в `android/rules-tests`.

## 6. Демо-режим

В debug-сборке на онбординге есть «Открыть демо-режим». Он показывает каркас с пятью вкладками без Firebase. Это не замена входу: данные и шеринг появятся после настройки Firebase.

## 7. Проверка

Полная локальная проверка перед push (сборка debug APK и unit-тесты) из корня репозитория:

```bash
cd android
ANDROID_HOME=/home/kate/Android/Sdk ANDROID_SDK_ROOT=/home/kate/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 \
  bash ./gradlew :app:assembleDebug :app:testDebugUnitTest --stacktrace
```

На другой машине замените путь к SDK и `JAVA_HOME` на свои. Бит исполнения у `gradlew` может отсутствовать, поэтому запуск через `bash ./gradlew`.

CI: `.github/workflows/android.yml` собирает debug APK и запускает unit-тесты без `google-services.json`.
