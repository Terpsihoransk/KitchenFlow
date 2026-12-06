# KitchenFlow — сборка и настройка

## 1. Что нужно

- Android Studio или JDK 25. Проект собирается на JDK 25, language level и Kotlin target — 25.
- Android SDK с платформой 37 и build-tools 37.
- Firebase-проект для входа и данных.
- Node.js 20 — для Cloud Functions и эмулятора.

## 2. Локальный SDK

`local.properties` уже указывает на SDK этой машины:

```properties
sdk.dir=C\:\\Users\\arsen\\AppData\\Local\\Android\\Sdk
```

На другой машине путь нужно заменить.

## 3. Firebase

1. Создайте проект в [Firebase Console](https://console.firebase.google.com/).
2. Добавьте Android-приложение с package name `ru.kitchenflow`.
3. Добавьте SHA-1 debug-подписи:
   `keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android`
4. Включите Authentication → Google.
5. Создайте Firestore в тестовом режиме, затем задеплойте правила из `firestore.rules`.
6. Скачайте `google-services.json` в `android/app/google-services.json`.
7. Web OAuth client ID пока можно не задавать: оставьте строку `KITCHENFLOW_WEB_CLIENT_ID` закомментированной в `android/gradle.properties`. Для реального входа добавьте позже:

```properties
KITCHENFLOW_WEB_CLIENT_ID=1234567890-xxxxxxxx.apps.googleusercontent.com
```

Без `google-services.json` и Web Client ID проект собирается, но вход отключён. В debug-сборке доступен демо-режим.

## 4. Сборка

```powershell
cd C:\Users\arsen\KitchenFlow\android
.\gradlew.bat :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## 5. Эмуляторы Firebase

```powershell
cd C:\Users\arsen\KitchenFlow\android
firebase emulators:start --only auth,firestore,functions
```

Консоль эмулятора: `http://localhost:4000`. Для функций сначала:

```powershell
cd functions
npm install
npm run build
```

## 6. Демо-режим

В debug-сборке на онбординге есть «Открыть демо-режим». Он показывает каркас с пятью вкладками без Firebase. Это не замена входу: данные и шеринг появятся после настройки Firebase.

## 7. Проверка

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

CI: `.github/workflows/android.yml` собирает debug APK и запускает unit-тесты без `google-services.json`.
