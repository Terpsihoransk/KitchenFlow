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

SHA-1 релизного ключа:

```
C9:79:01:6A:4D:D5:CD:B5:95:DC:A6:E2:CF:A4:AE:BC:FD:0F:6B:23
```

SHA-256:

```
2F:31:52:89:0F:CF:3F:0C:68:D1:CB:FF:9D:18:D5:CC:24:AC:0E:6B:D4:F7:A0:D8:D9:43:7D:DE:BB:3D:E3:BF
```

Отпечаток нужно добавить в Firebase: Project settings → Your apps → Android `ru.kitchenflow` → Add fingerprint. Без него Google-вход в релизной сборке падает с `ApiException: 10`.

## Сборка

```powershell
cd android
.\gradlew.bat :app:assembleRelease
```

APK: `android/app/build/outputs/apk/release/app-release.apk`.

Проверка подписи:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0\apksigner.bat" verify --print-certs android\app\build\outputs\apk\release\app-release.apk
```

R8 выключен (`isMinifyEnabled = false`): Firestore-модели маппятся вручную, но перед публикацией нужно проверить release-сборку на устройстве и только потом включать минификацию.

## Установка на телефон

Debug- и release-сборки подписаны разными ключами, поэтому поверх debug APK релиз не встанет:

```powershell
adb uninstall ru.kitchenflow
adb install -r android\app\build\outputs\apk\release\app-release.apk
```

После переустановки нужно снова войти в Google-аккаунт. Данные остаются в Firestore.

## Версия

Текущая версия: `0.10.0` (`versionCode = 6`). Поднимайте `versionCode` при каждом релизе; `versionName` — по смыслу изменений.

## Чек-лист перед раздачей

- [x] Отпечаток релизного ключа добавлен в Firebase.
- [x] Google-вход работает в release-сборке.
- [x] Список, рецепты, база и план открываются, данные приходят из Firestore.
- [x] Приглашение в список принято вторым Google-аккаунтом на телефоне.
- [x] Приглашение в план принято вторым аккаунтом; владелец добавил блюдо, второй аккаунт увидел и убрал его.
- [ ] Приглашение в базу принято вторым аккаунтом.
- [ ] Удаление участника и выход проверены на двух устройствах.
- [ ] Бейдж приглашений и отмена отправленного проверены на двух устройствах.
- [x] Офлайн: отметка без сети сохраняется и уходит после включения сети.
- [x] `versionCode` и `versionName` обновлены.
- [x] Release APK 0.10.0 собран, установлен на телефон обновлением, данные сохранились.
