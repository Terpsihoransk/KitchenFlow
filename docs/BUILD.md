# KitchenFlow — сборка и настройка

## 1. Что нужно

- Android Studio или JDK 25. Проект собирается на JDK 25, language level и Kotlin target — 25.
- Android SDK с платформой 37 и build-tools 37.
- Запущенный backend `Terpsihoransk/kitchenflow-backend` (для входа и синхронизации). Без него приложение собирается и открывает демо-режим в debug-сборке.

## 2. Локальный SDK и секреты

Следующие файлы нужны только на конкретной машине, лежат в `.gitignore` и в репозиторий не попадают:

- `android/local.properties` — путь к Android SDK (`sdk.dir=/home/<user>/Android/Sdk`). Файл создаётся локально, например Android Studio или вручную; в репозитории его нет.
- `android/keystore.properties` и `android/keystore/` — релизный ключ и пароли к нему ([`RELEASE.md`](RELEASE.md)).

## 3. Backend и вход

Адрес backend и Yandex OAuth client ID задаются свойствами Gradle и попадают в `BuildConfig`:

| Свойство Gradle | Куда попадает | Назначение |
|---|---|---|
| `KITCHENFLOW_API_BASE_URL` | `BuildConfig.API_BASE_URL` | Базовый адрес backend без завершающего `/`, например `http://10.0.2.2:8080` для эмулятора |
| `KITCHENFLOW_YANDEX_CLIENT_ID` | `BuildConfig.YANDEX_CLIENT_ID`, meta-data `com.yandex.auth.CLIENT_ID` | Client ID приложения Yandex OAuth с платформой Android; client secret в приложении не хранится |

Значения берите из `~/.gradle/gradle.properties` или `android/gradle.properties` (файл в git, поэтому секреты и адрес стенда туда не коммитьте), либо передайте параметром `-P`. Также поддерживаются переменные окружения с теми же именами. Для release-сборки в CI значения передаются секретами.

Поведение без настроек:

- `KITCHENFLOW_API_BASE_URL` пуст — приложение показывает экран «Адрес сервера не настроен» и не падает; в debug-сборке доступен демо-режим.
- `KITCHENFLOW_YANDEX_CLIENT_ID` пуст — кнопка «Войти через Yandex ID» неактивна с пояснением, вход остаётся по email и паролю.

Приложение Yandex OAuth (для ручной проверки Yandex ID): платформа Android, package `ru.kitchenflow`, отпечатки SHA-256 debug и release ключей, доступы `login:email` и `login:info`, Google Play URL не требуется. Токен LoginSDK отправляется в `POST /api/v1/auth/yandex` как `{access_token}`.

## 4. Сборка

Из корня репозитория (JDK 25 и Android SDK установлены в системе; путь к SDK подставьте свой):

```bash
cd android
ANDROID_HOME=$HOME/Android/Sdk ANDROID_SDK_ROOT=$HOME/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 \
  bash ./gradlew :app:assembleDebug
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`. Релизная подпись, отпечаток ключа и установка: [`RELEASE.md`](RELEASE.md). Для release-сборки адрес backend и Yandex client ID передайте секретами CI или свойствами Gradle.

## 5. Демо-режим

В debug-сборке на онбординге есть «Открыть демо-режим». Он показывает каркас с пятью вкладками на локальных `Demo*` репозиториях, без сервера и аккаунта. Это не замена входу: данные и шеринг с сервером работают после входа по email или через Yandex ID.

## 6. Проверка

Полная локальная проверка перед push (сборка debug APK и unit-тесты) из корня репозитория:

```bash
cd android
ANDROID_HOME=/home/kate/Android/Sdk ANDROID_SDK_ROOT=/home/kate/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 \
  bash ./gradlew :app:assembleDebug :app:testDebugUnitTest --stacktrace
```

На другой машине замените путь к SDK и `JAVA_HOME` на свои. Бит исполнения у `gradlew` может отсутствовать, поэтому запуск через `bash ./gradlew`.

CI: `.github/workflows/android.yml` собирает debug APK и запускает unit-тесты без `google-services.json`.

## 7. Legacy: Firebase

С KF-27 Android-клиент больше не использует Firebase Auth, Firestore, Google Sign-In и плагин `google-services`; `google-services.json` и Web Client ID не нужны. Старым пользователям входе показывается сообщение, что вход через Google больше не используется: нужно войти по email, указанному в Google-аккаунте, или через Yandex ID.

Файлы `android/firestore.rules`, `android/firestore.indexes.json`, `android/firebase*.json`, `android/rules-tests/` и [`FIREBASE-SETUP.md`](FIREBASE-SETUP.md) оставлены как история и для backend-миграции; сборку Android они не затрагивают. Эмулятор Firebase и тесты правил в текущей проверке Android не запускаются.
