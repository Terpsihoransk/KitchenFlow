# Firebase: подключение и проверка

> **Legacy.** С KF-27 Android-приложение работает с backend KitchenFlow и не использует Firebase Auth, Firestore и Google Sign-In; `google-services.json` и Web Client ID больше не нужны. Документ оставлен как история и справочник по файлам правил, которые ещё лежат в репозитории. Актуальная сборка и настройка — [`BUILD.md`](BUILD.md).

Чек-лист рассчитан на один Firebase-проект и один Android package `ru.kitchenflow`. Шаги идут по порядку. После каждого шага проверяем результат и только потом переходим к следующему.

## 1. Проект и Android-приложение

Создайте проект в [Firebase Console](https://console.firebase.google.com/). Analytics можно не включать.

Добавьте Android-приложение:

| Поле | Значение |
|---|---|
| Package name | `ru.kitchenflow` |
| App nickname | `KitchenFlow debug` |
| Debug signing certificate SHA-1 | `C9:DC:51:6F:9A:2C:57:C7:42:09:E0:E8:2A:C7:A1:59:F0:E5:52:6D` |

Скачайте `google-services.json` и положите в `android/app/google-services.json`.

Передайте project ID из Firebase Console или из `google-services.json` (`project_info.project_id`). Он нужен для `android/.firebaserc` и деплоя.

Проверка:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\check-firebase.ps1
```

После этого шага скрипт должен найти `google-services.json`, package `ru.kitchenflow` и API key. Предупреждение про Web Client ID допустимо.

## 2. Google Sign-In и Web Client ID

В Firebase Console откройте Authentication → Sign-in method и включите Google.

В Google Cloud Console для этого же проекта:

1. APIs & Services → OAuth consent screen. Тип External, статус Testing, добавьте свой Google-аккаунт в Test users.
2. APIs & Services → Credentials → Create credentials → OAuth client ID → Web application.
3. Скопируйте Client ID вида `1234567890-xxxx.apps.googleusercontent.com`.

В `android/gradle.properties` раскомментируйте строку:

```properties
KITCHENFLOW_WEB_CLIENT_ID=1234567890-xxxx.apps.googleusercontent.com
```

Проверка:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\check-firebase.ps1
```

Скрипт должен показать Web Client ID. Android OAuth client ID для `setServerClientId` не подходит: нужен именно Web client.

## 3. Firestore, правила и индексы

В Firebase Console создайте Firestore Database в production mode. Регион выберите ближайший, например `europe-west3`.

Обновите `android/.firebaserc`:

```json
{
  "projects": {
    "default": "<project-id>"
  }
}
```

Войдите в Firebase CLI один раз:

```powershell
npx firebase-tools login
```

Задеплойте правила и индексы:

```powershell
cd android
npx firebase-tools deploy --only firestore:rules,firestore:indexes --project <project-id>
```

Проверка: в Firebase Console → Firestore → Rules видны правила из `firestore.rules`, вкладка Indexes содержит композитные индексы.

## 4. Вход и первый документ в Firestore

Соберите и установите APK:

```powershell
cd android
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Сначала проверьте анонимный вход: он не требует Web Client ID и подтверждает, что Firebase и правила работают. На онбординге нажмите «Продолжить без аккаунта». Затем выйдите и войдите через Google.

Создайте рецепт или добавьте продукт в список. В Firebase Console → Firestore должны появиться документы `recipes/...` или `lists/list_<uid>/items/...` с `ownerUid`, `memberUids`, `roles`.

Если Google-вход падает с `ApiException: 10` или `DEVELOPER_ERROR`, проверьте SHA-1 в Firebase, Web Client ID и Test users в OAuth consent screen.

## 5. Офлайн-кэш

1. Откройте список и отметьте продукт.
2. Включите авиарежим.
3. Отметьте ещё один продукт и закройте приложение.
4. Выключите авиарежим и откройте приложение.
5. Обе отметки должны остаться, а изменения уйти в Firestore.

Firestore Android включает persistent cache по умолчанию. Если понадобится явный лимит кэша, добавим настройку в `KitchenFlowApp` перед этим шагом.

## 6. Синхронизация двух устройств

Возьмите два эмулятора или эмулятор и телефон. Войдите одним Google-аккаунтом на обоих.

1. На устройстве A создайте рецепт.
2. На устройстве B откройте «Рецепты»: рецепт должен появиться без ручного обновления.
3. На устройстве B отметьте продукт в списке.
4. На устройстве A вернитесь в «Покупки»: галочка и автор отметки должны обновиться.

Если изменения не приходят, проверьте интернет, один и тот же `uid`, правила Firestore и `memberUids` в документе.

## 7. Что дальше

Шеринг списка, базы, плана и рецепта работает без Cloud Functions: владелец пишет приглашение в коллекцию `invites`, приглашение появляется на экране «Семья», человек нажимает «Принять», доступ проверяют правила Firestore. Письма и push-уведомления не планируются, поэтому тариф Blaze не нужен.

## 8. Приглашения и роли

Шарятся четыре сущности: список покупок, базовая корзина, план на неделю и рецепт. Кнопка «Поделиться» стоит в шапке экрана каждой из них и открывает «Семью» уже с нужной сущностью; нижняя вкладка «Семья» открывает участников активного списка.

Как это устроено:

1. Владелец или редактор открывает «Семью» из кнопки «Поделиться» или вкладки и нажимает «Пригласить», указывает email и роль: «Семья» (`editor`) или «Друзья» (`viewer`).
2. Клиент пишет документ `invites/<ENTITY>_<entityId>_<email>` со статусом `PENDING` и сроком 14 дней. `ENTITY` — `LIST`, `BASE`, `PLAN` или `RECIPE`. Для рецепта это `invites/RECIPE_<recipeId>_<email>`.
3. Приглашённый входит в приложение тем же Google-аккаунтом. Приглашение появляется на экране «Семья»; по кнопке «Принять» приложение атомарно добавляет `uid` в `memberUids`, пишет роль и профиль и переводит приглашение в `ACCEPTED`. Кнопка «Отклонить» ставит `DECLINED` и не выдаёт доступ.
4. Правила не дают приглашённому выбрать роль выше выданной, подменить участников, принять чужое или уже отклонённое приглашение. Редактор («Семья») может менять содержимое, но не состав участников.
5. Приглашённый читает сущность до принятия: правило чтения разрешает доступ по ожидающему приглашению — `hasPendingInvite('LIST'|'BASE'|'PLAN'|'RECIPE', entityId)`. Для рецепта это `allow read: if resource == null || isMember(resource.data) || hasPendingInvite('RECIPE', recipeId)`.
6. Владелец удаляет участника кнопкой в строке участника на экране «Семья». Приложение одним batch убирает uid из `memberUids`, удаляет `roles.<uid>` и `memberProfiles.<uid>` и обновляет `updatedAt`. Удалённый теряет доступ сразу: правила читают `memberUids`, а приглашение уже в статусе `ACCEPTED`.
7. Отправитель видит свои ожидающие приглашения на «Семье» в секции «ОТПРАВЛЕННЫЕ». Чтение разрешено правилом `resource.data.fromUid == request.auth.uid`; запрос идёт по `fromUid == uid`, `status == "PENDING"` с сортировкой по `createdAt` DESC, для него в `firestore.indexes.json` лежит композитный индекс `fromUid + status + createdAt DESC`.
8. Кнопка «Отменить» удаляет документ приглашения. Правило `allow delete: if resource.data.fromUid == request.auth.uid` разрешает удаление только отправителю; после удаления адресат не видит приглашение и не может вступить по нему.
9. Не-владелец может выйти сам кнопкой «Покинуть список», «Покинуть базу», «Покинуть план» или «Покинуть рецепт». Владельцу выход запрещён — ему доступно только удаление сущности. После выхода из списка `ActiveListStore` сбрасывает выбор, и приложение открывает собственный список.

Проверка правил без деплоя:

```powershell
cd android
npx firebase-tools emulators:exec --config firebase.rules-test.json --only firestore --project demo-kitchenflow "npm --prefix rules-tests test"
```

Тестовый набор `rules-tests/test.mjs` покрывает приглашение, приём, отказ, чтение отправленных приглашений отправителем и запрет чужому, отмену приглашения отправителем, просроченное приглашение, роли, чужой список, повторную отправку, удаление участника владельцем и добровольный выход. Для рецептов проверяются создание приглашения `RECIPE`, чтение рецепта до и после принятия и запрет чтения чужому.

## Статус на 13.12.2026

- Проект `kitchenflow-1dca3`, package `ru.kitchenflow`, SHA-1 debug и release добавлены.
- Google provider включён, Web Client ID задан в `android/gradle.properties`.
- Firestore Standard edition, регион `eur3`, правила и индексы задеплоены. Индексы: списки, базы, планы, приглашения адресата и отправителя.
- Анонимный вход и Google-вход проверены. Анонимный режим используется только для просмотра.
- Офлайн-кэш проверен: продукт, добавленный в авиарежиме, сохранился и синхронизировался.
- Два устройства под одним Google-аккаунтом видят изменения: продукт с телефона появился на эмуляторе, отметка с эмулятора обновила телефон.
- В списке есть кнопка ручной синхронизации и индикатор загрузки. Живой статус очереди записи — следующая задача, см. [`NEXT.md`](NEXT.md).
- Экран «Семья» читает участников из документа списка; приглашение по email создаётся и принимается на реальном Firestore. Приглашения не требуют Cloud Functions, поэтому работают на бесплатном тарифе.
- Владелец удаляет участника, участник выходит сам. Выход из списка переключает приложение на собственный список.
- Бейдж ожидающих приглашений и отмена отправленного приглашения работают через коллекцию `invites`.
- Шеринг открывается из кнопки «Поделиться» в шапке списка, базы, плана и рецепта. Для рецептов правило чтения разрешает доступ по ожидающему приглашению, а принятие обновляет документ `recipes/<recipeId>` тем же батчем, что и у списков; `firestore.indexes.json` уже содержит индекс `memberUids + deleted + updatedAt` для `recipes`.
- Release 0.10.0 (`versionCode 6`) собран, подписан и установлен на телефон обновлением поверх 0.9.3; данные сохранились.
