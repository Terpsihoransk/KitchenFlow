# KitchenFlow — релиз

## Подпись

Релиз подписывается ключом из `android/keystore.properties`:

```properties
storeFile=keystore/kitchenflow-release.jks
storePassword=…
keyAlias=kitchenflow
keyPassword=…
```

Сам keystore лежит в `android/keystore/kitchenflow-release.jks`. Оба файла в `.gitignore` и в репозиторий не попадают. Скопируйте их в надёжное место: без этого ключа обновления приложения в Google Play невозможны.

20.12.2026 исходный ключ не найден на машине, поэтому релиз подписывается новым ключом (RSA 2048, PKCS12, срок 10 000 дней). Он несовместим по подписи с APK 0.10.0 и предыдущими релизами: обновить их установкой поверх нельзя.

SHA-1 релизного ключа:

```
03:04:70:BE:53:3E:80:98:87:29:49:A8:60:4B:48:CE:49:B5:EA:4C
```

SHA-256:

```
34:09:41:BC:52:88:EE:6E:90:F0:CB:CC:B2:DE:B8:22:B0:9D:83:34:CE:BD:CD:0B:C4:54:9B:F0:0E:59:50:9E
```

Отпечаток нужно добавить в Firebase: Project settings → Your apps → Android `ru.kitchenflow` → Add fingerprint. Без него Google-вход в релизной сборке падает с `ApiException: 10`.

## Сборка

```bash
cd android
ANDROID_HOME=$HOME/Android/Sdk ANDROID_SDK_ROOT=$HOME/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 \
  bash ./gradlew :app:assembleRelease
```

APK: `android/app/build/outputs/apk/release/app-release.apk`.

Проверка подписи:

```bash
$HOME/Android/Sdk/build-tools/37.0.0/apksigner verify --print-certs \
  android/app/build/outputs/apk/release/app-release.apk
```

R8 выключен (`isMinifyEnabled = false`): Firestore-модели маппятся вручную, но перед публикацией нужно проверить release-сборку на устройстве и только потом включать минификацию.

## Установка на телефон

Debug- и release-сборки подписаны разными ключами, поэтому поверх debug APK релиз не встанет:

```bash
adb uninstall ru.kitchenflow
adb install -r android/app/build/outputs/apk/release/app-release.apk
```

После переустановки нужно снова войти в Google-аккаунт. Данные остаются в Firestore.

## Версия

Текущая версия: `0.11.0` (`versionCode = 7`), состояние на 13.12.2026. Поднимайте `versionCode` при каждом релизе; `versionName` — по смыслу изменений.

## Чек-лист перед раздачей

- [x] Отпечаток нового релизного ключа добавлен в Firebase (20.12.2026).
- [ ] Google-вход работает в release-сборке.
- [x] Список, рецепты, база и план открываются, данные приходят из Firestore.
- [x] Приглашение в список принято вторым Google-аккаунтом на телефоне.
- [x] Приглашение в план принято вторым аккаунтом; владелец добавил блюдо, второй аккаунт увидел и убрал его.
- [ ] Приглашение в базу принято вторым аккаунтом.
- [ ] Удаление участника и выход проверены на двух устройствах.
- [ ] Бейдж приглашений и отмена отправленного проверены на двух устройствах.
- [x] Офлайн: отметка без сети сохраняется и уходит после включения сети.
- [x] `versionCode` и `versionName` обновлены.
- [ ] Release APK 0.11.0 собран и установлен на телефон; данные сохранились. Предыдущая релизная сборка 0.10.0 собиралась и устанавливалась обновлением.
