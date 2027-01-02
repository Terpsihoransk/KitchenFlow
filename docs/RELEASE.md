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

С KF-27 приложение не использует Firebase и Google-вход. Для Yandex ID этот SHA-256 (и отпечаток debug-ключа) зарегистрирован в приложении Yandex OAuth `KitchenFlow` с платформой Android, package `ru.kitchenflow`.

## Сборка

Адрес backend и Yandex client ID в release-сборке задаются свойствами Gradle или секретами CI (см. [`BUILD.md`](BUILD.md)), адрес стенда в git не коммитится:

```bash
cd android
ANDROID_HOME=$HOME/Android/Sdk ANDROID_SDK_ROOT=$HOME/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 \
  bash ./gradlew :app:assembleRelease -PKITCHENFLOW_API_BASE_URL=https://<backend>
```

APK: `android/app/build/outputs/apk/release/app-release.apk`.

Проверка подписи:

```bash
$HOME/Android/Sdk/build-tools/37.0.0/apksigner verify --print-certs \
  android/app/build/outputs/apk/release/app-release.apk
```

R8 выключен (`isMinifyEnabled = false`): перед публикацией нужно проверить release-сборку на устройстве (в том числе kotlinx.serialization и Room) и только потом включать минификацию.

## Установка на телефон

Debug- и release-сборки подписаны разными ключами, поэтому поверх debug APK релиз не встанет:

```bash
adb uninstall ru.kitchenflow
adb install -r android/app/build/outputs/apk/release/app-release.apk
```

После переустановки нужно снова войти в аккаунт KitchenFlow (email или Yandex ID). Данные хранятся на backend и приходят через `/sync`.

## Версия

Текущая версия: `0.11.0` (`versionCode = 7`), состояние на 13.12.2026. Поднимайте `versionCode` при каждом релизе; `versionName` — по смыслу изменений.

## Чек-лист перед раздачей

Чек-лист 0.11.0 (Firebase) сохранён как история. Ручной прогон KF-27 на временном стенде (`MAIL_MODE=log`, эмулятор «Гигабита») описан в [`KF-27-MANUAL-CHECK.md`](KF-27-MANUAL-CHECK.md); остались вход через Yandex ID с реальным аккаунтом и проверка читателя на втором устройстве — см. [`BACKLOG.md`](BACKLOG.md), KF-27-R1.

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
