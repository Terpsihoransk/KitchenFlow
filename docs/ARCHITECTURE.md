# KitchenFlow — архитектура v0.1

**Статус:** раздел 0 — актуальное состояние после KF-27 (02.01.2027); разделы 1–13 описывают исходный план на Firebase и оставлены как история решений.
**Связанные документы:** [`PRODUCT.md`](PRODUCT.md), [`SCREENS.md`](SCREENS.md), [`DESIGN.md`](DESIGN.md), [`BUILD.md`](BUILD.md), [`mockup.html`](mockup.html)

---

## 0. Текущая архитектура Android-клиента (KF-27)

Android-клиент переведён с Firebase Auth/Firestore/Google Sign-In на собственный backend `Terpsihoransk/kitchenflow-backend` (контракт — `openapi.yaml`, документация backend — `docs/AUTH.md`, `SYNC.md`, `PHOTOS.md`, `MIGRATION.md`). Firebase-зависимости, плагин `google-services` и `google-services.json` из сборки удалены; демо-режим на локальных `Demo*` репозиториях сохранён.

```
Compose UI / Hilt ViewModel
        │
RepositoryRouter (backend или Demo* по account != null && API_BASE_URL задан)
        │
Backend*Repository ── Room (KitchenDatabase, LocalDao) ── outbox
        │                        ▲
        │                        │ GET /api/v1/sync, SSE /api/v1/events
        └── BackendApi / HttpTransport (OkHttp, Bearer, single-flight refresh)
                     │
                KitchenFlow backend
```

- **Конфиг.** `KITCHENFLOW_API_BASE_URL` → `BuildConfig.API_BASE_URL`, `KITCHENFLOW_YANDEX_CLIENT_ID` → `BuildConfig.YANDEX_CLIENT_ID` и meta-data LoginSDK; значения задаются локально/секретами CI и в git не попадают. Пустой адрес — экран «Адрес сервера не настроен» вместо падения.
- **Вход и сессия.** Email+пароль: регистрация, 6-значный код, вход, сброс пароля, refresh, logout. Yandex ID — официальный Yandex LoginSDK (`com.yandex.android:authsdk`), полученный токен уходит в `POST /api/v1/auth/yandex` как `{access_token}`; без client ID кнопка неактивна с пояснением. Access/refresh-токены хранятся в Preferences DataStore в зашифрованном через Android Keystore (AES-GCM) виде. `SessionManager` объединяет одновременные refresh в один запрос; после `401` и неуспешного refresh сессия очищается и открывается онбординг.
- **Данные и синхронизация.** Room хранит сущности, строки, членство, приглашения и `outbox`; источник правды для экранов — Room. `SyncManager` на переднем плане (`repeatOnLifecycle STARTED`) подключает SSE `/api/v1/events`, по `changed` запрашивает `GET /api/v1/sync`, а outbox досылает изменения идемпотентными `PUT`/`PATCH`/`DELETE` с backoff и `Retry-After` (только пока приложение активно, без WorkManager). Снимок `/sync` не затирает сущности с `pending = 1` и их членство. Конфликт — last-write-wins. Статусы «Сохраняется…», «Офлайн», «Синхронизировано» строятся по числу записей в outbox и `NetworkMonitor`.
- **Миграция Firebase.** Android ничего не импортирует. Если в снимке у объекта `migration_status: "awaiting"`, показывается баннер «Ждёт переезда других участников — доступно только чтение», а изменения объекта, строк, фото, ролей, приглашений и выхода блокируются до следующего `/sync` после финализации.
- **Роли и приглашения.** Backend `owner`/`editor`/`reader` ↔ `ShareRole` `OWNER`/`EDITOR`/`VIEWER` («Владелец»/«Семья»/«Друзья»). `FamilyScreen`/`FamilyViewModel` работают с `GET /api/v1/invites`, accept/decline/cancel, сменой роли, удалением участника и `leave` через backend; экрана привязки способов входа в KF-27 нет.
- **Фото рецепта.** Одна миниатюра: системный Photo Picker → `PhotoProcessor` (поворот по EXIF, уменьшение до 1080 px по длинной стороне, JPEG качества ~80, ≤ 1 МиБ) → `PUT /api/v1/recipes/{id}/photo` (multipart, owner/editor, только онлайн). Показ — из `GET /api/v1/recipes/{id}/photo?v=photo_version` с Bearer через `PhotoCache` по версии; полный размер и публичные URL не используются. Читатель видит миниатюру, менять не может.
- **Старые пользователи Google.** В онбординге показывается сообщение, что вход через Google больше не используется, и предложение войти по email из Google-аккаунта или через Yandex ID. Демо-режим доступен в debug-сборке без аккаунта.

---

## 1. Что строим

Android-приложение для планирования покупок на одну-две недели. Пользователь ведёт рецепты и постоянную базовую корзину, выбирает рецепты на период, приложение собирает список покупок, объединяет одинаковые продукты и показывает, откуда каждый продукт взялся.

Что входит в продукт:

- рецепты: ингредиенты с количествами, текст приготовления, заметки со ссылками и видео;
- базовая корзина: повторяющиеся покупки вне рецептов;
- план на неделю или две;
- список покупок: количества, единицы, чекпоинты, удаление, ручное добавление;
- теги-источники у каждого продукта: рецепт, базовая корзина, ручное добавление;
- вход через Google, синхронизация между устройствами;
- доступ к спискам и рецептам для семьи и друзей по email.

Чего в v1 нет: доставки, цен и бюджета, привязки к магазинам, публичных рецептов, рекомендаций, импорта с сайтов, iOS и веба.

---

## 2. Главное ограничение: почему Google Drive из JavaTrener не подходит для шеринга

В JavaTrener синхронизация устроена как один JSON-файл в `appDataFolder` Google Drive. Для одного пользователя на двух-трёх устройствах этого достаточно. Для KitchenFlow — нет.

| Проблема | Что происходит |
|---|---|
| `appDataFolder` приватна | Файл видит только приложение и только в аккаунте владельца. Поделиться им по email нельзя. |
| Обычный файл Drive | Второй пользователь должен вручную открыть файл через Google Picker, чтобы приложение получило доступ. Это лишний шаг в каждом приглашении. |
| Нет realtime | Drive не присылает push-события об изменении файла. Список в магазине придётся опрашивать. |
| Слияние целого файла | Два человека одновременно отмечают разные продукты — при LWW на уровне файла один набор изменений теряется. |
| Владение | Файл лежит в квоте владельца. Удалил аккаунт — данные пропали у всей семьи. |

Вывод: **данные, которыми делятся, должны жить в общем хранилище с правами на уровне документа, а не файла.** Google Drive остаётся вариантом для личного бэкапа, но не для совместного списка.

### Варианты хранилища

| Вариант | Шеринг по email | Realtime | Офлайн | Свой сервер | Оценка |
|---|---|---|---|---|---|
| **Firebase: Auth + Firestore** | Да, ACL на документе | Да, snapshot listeners | Да, persistent cache | Не нужен | **Рекомендую для v1** |
| Supabase: Postgres + RLS | Да | Да, Realtime | Нет готового кэша, нужен Room | Не нужен или self-hosted | Хорош, но больше кода синхронизации |
| Свой Spring Boot + Postgres | Да | Да, SSE/WebSocket | Нужен Room + sync engine | Нужен | Полный контроль, но 2–3× работы |
| Google Drive, обычные файлы | Через Picker и ссылки | Нет | Да | Не нужен | Годится для «отправить копию», не для совместного чек-листа |

Дальше описан вариант на Firebase. Слой репозиториев спрятан за интерфейсами: если позже понадобится свой бэкенд, меняется `RemoteDataSource`, экраны и доменные модели остаются.

Отдельно про владение данными: в JavaTrener файл лежит в Google Drive пользователя, в Firestore — в проекте KitchenFlow. Аккаунт всё ещё Google, но физически данные хранит приложение. Для семейного списка это нормально; если требование «данные только в моём Google-аккаунте», нужен другой вариант — обычный Drive с ограничениями из таблицы выше или свой сервер.

---

## 3. Архитектура

```
┌──────────────────────────────────────────────────────┐
│ Compose UI: экраны, компоненты, навигация            │
│ StateFlow<UiState> ← ViewModel                       │
└───────────────────────┬──────────────────────────────┘
                        │ use case / suspend / Flow
┌───────────────────────▼──────────────────────────────┐
│ Repository: Recipe, List, Plan, Basket, Sharing,     │
│ Auth, Profile                                        │
└───────────┬───────────────────────────┬──────────────┘
            │                           │
┌───────────▼──────────────┐  ┌─────────▼─────────────┐
│ Firestore                │  │ Firebase Auth         │
│ persistent cache         │  │ Google / anonymous    │
│ snapshot listeners       │  │                       │
└───────────┬──────────────┘  └───────────────────────┘
            │
┌───────────▼──────────────────────────────────────────┐
│ Правила Firestore: членство через приглашения.        │
│ Storage: фото рецептов.                               │
└──────────────────────────────────────────────────────┘
```

### Ключевые решения

| # | Решение | Почему |
|---|---|---|
| 1 | **Local-first через Firestore persistent cache, без Room в v1** | Firestore уже хранит кэш, очередь офлайн-записей и отдаёт данные слушателям. Room добавил бы второй источник истины и двусторонний sync — главный источник багов. |
| 2 | **Каждый пункт списка — отдельный документ** | Два человека отмечают разные продукты — конфликтов нет. Правка одного пункта не перезаписывает весь список. |
| 3 | **Источники продукта хранятся снапшотом в пункте** | Тег «Борщ» остаётся, даже если рецепт переименовали, удалили или закрыли доступ. Список не ломается. |
| 4 | **Членство меняется через правила приглашений** | Клиент не может дописать произвольного uid в `memberUids`: правила разрешают только самовступление по действующему приглашению на свой email и только с выданной ролью. Состав участников сокращается только удалением владельцем или самовыходом. |
| 5 | **Доменные модели отдельно от DTO Firestore** | Firestore-модели зависят от SDK и reflection; домен — чистый Kotlin, его тестируем без эмулятора. |
| 6 | **Один Gradle-модуль на старте, package-by-feature** | Для соло-разработки multi-module замедляет старт. Разделение на `:core:*` и `:feature:*` — когда сборка станет мешать. |
| 7 | **Русский язык первый, строки в `strings.xml`, plurals** | «1 продукт / 2 продукта / 5 продуктов», «шт / г / кг» — через ресурсы, не склейку. |
| 8 | **Даты плана — строки `yyyy-MM-dd`** | Не прыгают при смене часового пояса. Время событий — `Instant` в домене, `Timestamp` в Firestore. |

### UI-слой

Каждый экран — MVVM: `ViewModel` держит `StateFlow<UiState>`, Compose собирает его через `collectAsStateWithLifecycle`. Действия пользователя — методы ViewModel, одноразовые события (навигация, снекбар) — `Channel<UiEffect>`. ViewModel не знает про Android `Context` и Firestore: только доменные типы и репозитории. `UiState` — immutable data class или sealed interface с состояниями `Loading / Content / Empty / Error`.

---

## 4. Технологии и библиотеки

Версии ниже — проверенная база из JavaTrener. На старте проекта их нужно сверить с актуальными и зафиксировать в `libs.versions.toml`.

| Слой | Выбор | Артефакт / версия |
|---|---|---|
| Язык | Kotlin | 2.3.x |
| Сборка | AGP, KSP, version catalog | AGP 9.2.0, KSP 2.3.2 |
| UI | Jetpack Compose, Material 3 | `androidx.compose:compose-bom:2026.04.01`, `material3`, `material-icons-extended` |
| Навигация | Navigation Compose | `androidx.navigation:navigation-compose:2.9.8` |
| Lifecycle | ViewModel, collectAsStateWithLifecycle | `lifecycle-viewmodel-compose:2.10.0`, `lifecycle-runtime-compose:2.10.0` |
| DI | Hilt | `hilt-android`, `hilt-compiler` (KSP), `hilt-navigation-compose` |
| Асинхронность | Coroutines + Flow | `kotlinx-coroutines-android`, `kotlinx-coroutines-play-services` |
| Вход | Credential Manager + Google ID | `androidx.credentials:1.6.0`, `credentials-play-services-auth`, `googleid:1.1.0` |
| Аккаунт | Firebase Auth | `firebase-auth` (BoM) |
| Данные | Cloud Firestore, persistent cache | `firebase-firestore` (BoM) |
| Приглашения | Firestore rules + коллекция `invites` | без Cloud Functions, работает на Spark |
| Фото | Firebase Storage + Coil 3 | `firebase-storage`, `io.coil-kt.coil3:coil-compose` |
| Настройки | DataStore Preferences | `androidx.datastore:datastore-preferences:1.2.1` |
| Даты | kotlinx-datetime | `org.jetbrains.kotlinx:kotlinx-datetime` |
| JSON | kotlinx.serialization | `kotlinx-serialization-json` |
| Фон | WorkManager | `androidx.work:work-runtime-ktx` — только для загрузки фото и экспорта |
| Splash | Core SplashScreen | `androidx.core:core-splashscreen` |
| Тесты | JUnit4, Truth, Turbine, MockK, Robolectric, Compose UI Test, Firebase Emulator | — |
| Качество | detekt, ktlint, Android Lint | — |
| Сборка | R8, signing config, baseline profile | — |

**minSdk 26**, **compileSdk/targetSdk 36–37** — как в JavaTrener; на старте проверить, что Firebase и AGP поддерживают выбранный target.

### Что не тянем в v1

- Room и собственный sync engine — только если уходим с Firebase.
- Markdown-рендерер — текст рецепта хранится шагами, без разметки.
- Paging 3 — рецептов и пунктов списка мало, обычные Flow-списки.
- Полнотекстовый поиск на сервере — поиск по загруженным рецептам в памяти.
- FCM и push — не планируются: приглашение появляется при открытии приложения и на экране «Семья».
- Аналитика и Crashlytics — по желанию, не в MVP.

---

## 5. Модель данных

### Общие поля для всего, чем можно поделиться

```kotlin
data class Shareable(
    val ownerUid: String,
    val memberUids: List<String>,          // владелец + принявшие приглашение
    val roles: Map<String, Role>,          // uid -> owner / editor / viewer
    val memberProfiles: Map<String, MemberSummary>, // имя и аватар без чтения users
    val createdAt: Instant,
    val updatedAt: Instant,
    val deleted: Boolean = false,
)
```

В доменных моделях время — `java.time.Instant`, в Firestore DTO — `com.google.firebase.Timestamp` с `@ServerTimestamp` для `updatedAt`. Маппинг живёт в `core/data/mappers`, домен про Firebase не знает.

`memberUids` нужен для запроса «всё, где я участник»:

```kotlin
collection("recipes")
    .whereArrayContains("memberUids", uid)
    .whereEqualTo("deleted", false)
    .orderBy("updatedAt", Query.Direction.DESCENDING)
```

`roles` и `memberProfiles` — для прав и аватарок в шапке списка. В Firestore роли лежат строками `owner / editor / viewer`, не именами Kotlin-enum. Клиент их не меняет произвольно: состав участников растёт только самовступлением по приглашению, правила проверяют email, роль и срок.

В каждом документе, который можно расшарить, лежат общие поля из `Shareable`, включая `memberProfiles`. В сниппетах ниже часть служебных полей опущена, чтобы не повторять их шесть раз.

### Коллекции Firestore

| Коллекция | Документ | Назначение |
|---|---|---|
| `users/{uid}` | профиль | `emailLower`, `displayName`, `photoUrl`, `createdAt` |
| `users/{uid}/contacts/{contactUid}` | контакт | имя, email, аватар; доступ к сущностям не даёт |
| `invites/{inviteId}` | приглашение | сущность, email, роль, код, статус |
| `recipes/{recipeId}` | рецепт | ингредиенты, шаги, заметки, теги, группа блюда |
| `lists/{listId}` | список покупок | период, статус, участники |
| `lists/{listId}/items/{itemId}` | пункт списка | количество, чекпоинт, источники |
| `baseBaskets/{basketId}` | базовая корзина | участники, название |
| `baseBaskets/{basketId}/items/{itemId}` | продукт базы | количество по умолчанию, категория, частота |
| `plans/{planId}` | план | даты, участники |
| `plans/{planId}/entries/{entryId}` | приём пищи | дата, слот, рецепт, порции |

Композитные индексы: `memberUids` (array-contains) + `deleted` + `updatedAt` для рецептов, списков, базовой корзины и планов; `category` + `sortOrder` для пунктов; `toEmailLower` + `status` для приглашений. Записи плана сортируются на клиенте по `date` и порядку слота, отдельный индекс для них не нужен. Их удобно держать в `firestore.indexes.json` и деплоить вместе с правилами.

### Рецепт

```kotlin
data class Recipe(
    val id: String,
    val ownerUid: String,
    val memberUids: List<String>,
    val roles: Map<String, Role>,
    val title: String,
    val description: String,
    val dishGroup: DishGroup,          // SOUP / SALAD / STARTER / MAIN / BAKERY / DESSERT / DRINK / OTHER
    val servings: Int,                 // на сколько порций рассчитан рецепт
    val prepMinutes: Int?,
    val cookMinutes: Int?,
    val ingredients: List<Ingredient>,
    val steps: List<RecipeStep>,
    val notes: List<RecipeNote>,
    val tags: List<String>,
    val photoUrl: String?,
    val sourceUrl: String?,            // откуда пришёл рецепт, если импортировали
    val createdAt: Instant,
    val updatedAt: Instant,
    val deleted: Boolean,
)

data class Ingredient(
    val id: String,
    val name: String,
    val normalizedName: String,
    val qty: Double?,
    val qtyMax: Double? = null,        // «2–3 шт»
    val unit: Unit,
    val note: String? = null,          // «мелко нарезать», «по желанию»
    val group: String? = null,         // «Соус», «Тесто»
    val optional: Boolean = false,
)

data class RecipeStep(val id: String, val order: Int, val text: String)

data class RecipeNote(
    val id: String,
    val type: NoteType,                // LINK / VIDEO / TEXT
    val title: String,
    val url: String? = null,
    val text: String? = null,
    val order: Int,
)

enum class DishGroup { SOUP, SALAD, STARTER, MAIN, BAKERY, DESSERT, DRINK, OTHER }
```

### Группа блюда и иконка

`dishGroup` хранится строкой, как и `Role`. При чтении неизвестный код или отсутствующее поле превращаются в `OTHER`; отдельной миграции для старых документов нет. Новый рецепт без группы не сохраняется, поэтому `OTHER` — это осознанный выбор «Другое», а не пустое значение.

Группа не участвует в агрегации списка и не влияет на количества. Она нужна для отображения и фильтра:

- `DishIcons.kt` в `core/designsystem`: `DishGroup -> drawable`, один маппинг на всё приложение. Ветвлений по названию рецепта и загрузки картинок из сети нет.
- Ассеты — `res/drawable/dish_group_soup.xml` и остальные семь, векторные, лежат в APK. Офлайн-режим на них не влияет.
- Карточка рецепта, шапка рецепта и строка плана берут иконку из группы. В `PlanEntry` группа не дублируется: строка плана читает её из рецепта, а если рецепт недоступен — показывает `OTHER`.
- Фильтр по группе в v1 работает по загруженным рецептам, как и поиск. Отдельный индекс не нужен. Если фильтр станет серверным, понадобится композитный `dishGroup` + `deleted` + `updatedAt`.
- Тест маппинга проверяет, что каждому значению `DishGroup` соответствует свой drawable, а неизвестный код даёт `OTHER`.

### Список и пункт

```kotlin
data class ShoppingList(
    val id: String,
    val ownerUid: String,
    val memberUids: List<String>,
    val roles: Map<String, Role>,
    val title: String,
    val periodStart: String,           // "2026-12-08"
    val periodEnd: String,             // "2026-12-14"
    val status: ListStatus,            // ACTIVE / ARCHIVED
    val planId: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deleted: Boolean,
)

data class ShoppingItem(
    val id: String,
    val name: String,
    val normalizedName: String,
    val qty: Double?,
    val qtyMax: Double? = null,
    val unit: Unit,
    val checked: Boolean = false,
    val checkedBy: String? = null,
    val checkedAt: Instant? = null,
    val note: String? = null,
    val category: Category,
    val sources: List<ItemSource>,
    val removedByUser: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Instant,
    val updatedBy: String,
    val deleted: Boolean = false,
)

data class ItemSource(
    val type: SourceType,              // RECIPE / BASE / MANUAL
    val id: String,                    // recipeId или basketItemId
    val title: String,                 // снапшот названия
    val qty: Double?,                  // вклад источника
    val unit: Unit,
    val colorIndex: Int,               // 0..5, фиксируется при создании
)
```

Какой список активен, решает клиент, а не порядок `updatedAt`. Firestore хранит документы, а выбор пользователя лежит локально: `ActiveListStore` в DataStore Preferences держит id под ключом `active_list_<uid>` (файл `active_list`), поэтому у двух аккаунтов на одном устройстве разные активные списки. `resolveListId` сначала берёт сохранённый id, читает документ и проверяет три условия: документ существует, `deleted = false`, uid есть в `memberUids`. Если проверка прошла — используется он, и запрос по `updatedAt` не выполняется. Если нет — старый запрос `memberUids` + `deleted = false` + `updatedAt DESC`, после него или после создания списка выбранный id сразу пишется в store. `activateList(listId)` проверяет участие тем же чтением, сохраняет id и через `MembershipSignal` переподписывает слушатели. Из-за этого вступление в общий список не переключает приложение: у общего списка обновляется `updatedAt`, но сохранённый выбор важнее. Проверка сохранённого id идёт обычным чтением Firestore, офлайн — из кэша; сетевых проверок перед записью нет.

### Базовая корзина и план

```kotlin
data class BaseBasket(
    val id: String,
    val ownerUid: String,
    val memberUids: List<String>,
    val roles: Map<String, Role>,
    val title: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deleted: Boolean,
)

data class BaseItem(
    val id: String,
    val name: String,
    val normalizedName: String,
    val qty: Double?,
    val unit: Unit,
    val category: Category,
    val includeByDefault: Boolean = true,
    val frequency: Frequency = Frequency.WEEKLY, // WEEKLY / BIWEEKLY / MONTHLY
    val note: String? = null,
    val sortOrder: Int = 0,
    val updatedAt: Instant,
    val deleted: Boolean = false,
)

data class Plan(
    val id: String,
    val ownerUid: String,
    val title: String,
    val startDate: String,             // "2026-12-08"
    val endDate: String,               // "2026-12-21"
    val createdAt: Instant,
    val updatedAt: Instant,
    val deleted: Boolean,
)

data class PlanEntry(
    val id: String,
    val date: String,                  // "2026-12-08"
    val slot: MealSlot,                // BREAKFAST / LUNCH / DINNER / SNACK
    val recipeId: String,
    val recipeTitle: String,           // снапшот для удалённых/закрытых рецептов
    val servings: Int,
    val note: String? = null,
    val sortOrder: Int = 0,
    val updatedAt: Instant,
)
```

В v1 генерация списка смотрит только на `includeByDefault`. Поле `frequency` — задел: логика «месячное уже куплено, не добавляем» появится, если подтвердить частоты.

План хранится в Firestore так же, как список и база. Документ `plans/{planId}` содержит `ownerUid`, `memberUids`, `roles`, `title`, `startDate`, `endDate`, `createdAt`, `updatedAt`, `deleted`. `startDate` — понедельник текущей недели, `endDate` — плюс шесть дней; новый план получает id `plan_<uid>`. Клиент ищет активный план запросом `memberUids array-contains uid` + `deleted == false` + `orderBy updatedAt DESC` + `limit 1` и создаёт документ, только если запрос ничего не вернул. Отдельного локального выбора активного плана нет: план один на аккаунт и семью, поэтому `updatedAt` здесь и есть порядок выбора.

Записи плана — подколлекция `plans/{planId}/entries/{entryId}` с полями `date`, `slot`, `recipeId`, `recipeTitle`, `dishGroup`, `servings`, `minutes`, `ingredientCount`, `createdAt`, `updatedAt`. `recipeTitle`, `dishGroup` и `minutes` — снапшот на момент добавления, поэтому строка плана читается без загрузки рецепта. Один слот дня — одна запись: `addRecipe` ищет документ с той же датой и слотом и обновляет его, иначе создаёт запись с UUID. Запись, удаление и смена порций идут batch вместе с `updatedAt` родительского плана, сортировка записей — на клиенте: по `date`, внутри дня по порядку слота.

План шарится как остальные сущности: на экране «Семья» третий чип «План», приглашение `PLAN_<planId>_<email>`, после принятия `MembershipSignal` переподписывает слушатель плана, и приглашённый видит общий план по `memberUids`. Правила Firestore не дают клиенту менять `memberUids` и `roles` при обычной правке: `membershipUntouched()` проверяет, что состав участников трогает только самовступление по приглашению.

### Приглашение

```kotlin
data class Invite(
    val id: String,                    // <ENTITY>_<entityId>_<email>
    val entityType: EntityType,        // LIST / RECIPE / BASE / PLAN
    val entityId: String,
    val fromUid: String,
    val fromName: String,
    val fromEmail: String,
    val toEmailLower: String,
    val toUid: String?,                // null до принятия
    val role: Role,                    // editor / viewer
    val status: InviteStatus,          // PENDING / ACCEPTED
    val createdAt: Instant,
    val updatedAt: Instant,
    val expiresAt: Instant,            // 14 дней
)
```

---

## 6. Сборка списка покупок

### Правила единиц

```kotlin
enum class UnitGroup { MASS, VOLUME, COUNT, SPOON, TO_TASTE }

enum class Unit(val group: UnitGroup, val toBase: Double = 1.0) {
    GRAM(MASS, 1.0),
    KILOGRAM(MASS, 1000.0),
    MILLILITER(VOLUME, 1.0),
    LITER(VOLUME, 1000.0),
    PIECE(COUNT),
    PACK(COUNT),
    CAN(COUNT),
    BUNCH(COUNT),
    CLOVE(COUNT),
    SLICE(COUNT),
    TABLESPOON(SPOON),
    TEASPOON(SPOON),
    PINCH(SPOON),
    TO_TASTE(TO_TASTE),
}
```

| Группа | Единицы | Как объединяем |
|---|---|---|
| Масса | г, кг | Всё в граммы, на выводе кг при ≥ 1000 г |
| Объём | мл, л | Всё в миллилитры, на выводе л при ≥ 1000 мл |
| Штучное | шт, упак, банка, пучок, зубчик, ломтик | Только при одинаковой единице |
| Ложки | ст. л., ч. л. | Не переводим в мл: плотность продукта разная |
| Без количества | по вкусу, щепотка | Одна строка «по вкусу», без суммы |

Масса и объём не смешиваются: 300 г лука и 2 шт лука — две строки. Приложение показывает подсказку «Разные единицы» и даёт объединить вручную. Придумывать плотность и пересчитывать «стакан муки в граммы» не будем.

При сборке количества приводятся к канонической единице группы: масса — граммы, объём — миллилитры (`UnitConverter`). Ключ группы — `normalizedName + canonical(unit)`, поэтому «500 г» и «1 кг» дают одну строку с 1500 г. Штуки, ложки и «по вкусу» сравниваются по точной единице и не конвертируются.

На выводе `QuantityFormatter` переключает единицу при значениях от 1000: 1500 г показываются как «1,5 кг», 1250 мл — как «1,25 л». В домене количества остаются в граммах и миллилитрах.

### Нормализация названий

1. Нижний регистр, `ё → е`, обрезка пробелов.
2. Удаление пунктуации и скобок.
3. Приведение простых форм: «помидоры» / «помидор» → «помидор».
4. Словарь синонимов на старте: «пармезан» / «сыр пармезан», «гуанчале» / «панчетта» не склеиваем автоматически — это разные продукты.

Автоматическая нормализация ошибается. В интерфейсе есть «Объединить с…» и «Это другой продукт»: решение остаётся за пользователем.

### Алгоритм

```kotlin
fun buildDraft(
    plan: Plan,
    entries: List<PlanEntry>,
    recipes: Map<String, Recipe>,
    baseItems: List<BaseItem>,
    existing: List<ShoppingItem>,
): ListDraft {
    val groups = linkedMapOf<DraftKey, MutableContribution>()

    entries.forEach { entry ->
        val recipe = recipes[entry.recipeId] ?: return@forEach
        val factor = entry.servings.toDouble() / recipe.servings
        recipe.ingredients.forEach { ingredient ->
            groups.add(ingredient, factor, SourceType.RECIPE, recipe)
        }
    }

    baseItems.filter { it.includeByDefault }.forEach { item ->
        groups.add(item, 1.0, SourceType.BASE, item)
    }

    existing.filter { it.sources.any { s -> s.type == SourceType.MANUAL } }
        .forEach { groups.addManual(it) }

    return groups.map { it.toDraftItem() }
}
```

Что происходит дальше:

1. **Ключ группы** — `normalizedName + canonical(unit)`. Для штучных — точная единица, для массы и объёма — граммы и миллилитры.
2. **Количество** — сумма `qty * factor`. Для «2–3 шт» храним диапазон, на выводе «2–3 шт».
3. **Источники** — объединяем в `sources`; у каждого свой вклад и цвет.
4. **Слияние с текущим списком**:
   - продукт уже есть → обновляем количество и источники, галочку `checked` сохраняем;
   - продукт добавили вручную → оставляем, даже если его нет в плане;
   - продукт удалили вручную (`removedByUser = true`) → не возвращаем: «Вернуть удалённые» не делаем, удалили и удалили;
   - продукт был в списке, но пропал из плана → не удаляем молча, показываем в предпросмотре «Убрать 2».
5. **Запись** — batch/chunk по 500 операций. Для существующих пунктов — частичный `update()` только полей `qty`, `sources`, `updatedAt`, чтобы не затереть `checked` и заметки.

### Предпросмотр

Перед записью показываем bottom sheet:

- «5 рецептов, 9 продуктов из базовой корзины»;
- «3 продукта уже в списке — обновим количество»;
- чекбоксы «Учесть базовую корзину», «Сохранить отметки „куплено“»;
- итог «Получится 28 продуктов»;
- кнопка «Собрать 28 продуктов».

Молчаливая перезапись списка в магазине — худшее, что может сделать приложение. Поэтому предпросмотр обязателен.

### Теги-источники

- `RECIPE` — название рецепта, пастельный цвет по `colorIndex`.
- `BASE` — «База», фиксированный шалфейный цвет.
- `MANUAL` — «Вручную», нейтральный серый.
- Если продукт в трёх рецептах, показываем три тега, лишние — «+2» с раскрытием.
- Тап по тегу открывает рецепт. Если доступа уже нет — снапшот названия остаётся, переход показывает «Рецепт больше не доступен».

---

## 7. Совместный доступ

### Роли

| Действие | Владелец | Редактор | Читатель |
|---|---:|---:|---:|
| Смотреть список/рецепт | Да | Да | Да |
| Отмечать купленное, менять количества | Да | Да | Нет |
| Добавлять/удалять пункты | Да | Да | Нет |
| Редактировать рецепт | Да | Да | Нет |
| Приглашать и удалять участников | Да | Нет | Нет |
| Удалить сущность | Да | Нет | Нет |
| Передать владение | Да | Нет | Нет |

### Флоу приглашения

1. Владелец или редактор открывает «Семья», выбирает сущность — «Список», «База» или «План» — нажимает «Пригласить», вводит email и роль.
2. Клиент пишет `invites/<ENTITY>_<entityId>_<email>` со статусом `PENDING`, профилем отправителя и сроком 14 дней. Правила разрешают запись только участнику с ролью `owner` или `editor` этой сущности.
3. Приглашённый входит тем же Google-аккаунтом. Приложение слушает `invites`, где `toEmailLower` совпадает с его email и `status = PENDING`, и показывает приглашения на экране «Семья».
4. По кнопке «Принять» клиент проверяет email и делает batch: `memberUids` получает uid, `roles.<uid>` — выданную роль, `memberProfiles` — профили приглашённого и отправителя, приглашение переходит в `ACCEPTED`. По кнопке «Отклонить» меняются только `status = DECLINED` и `updatedAt`, доступ не выдаётся. Правила проверяют, что uid совпадает с `request.auth.uid`, роль не выше выданной, остальные участники не тронуты, а отклонить можно только своё приглашение в статусе `PENDING`.
5. `MembershipSignal` перезапускает слушатели списка, базы, плана и участников — новая сущность появляется без перезапуска приложения. Принятый список покупок сразу становится активным (`ActiveListStore`), поэтому приглашённый видит именно общий список.
6. Владелец видит нового участника через snapshot listener.

### Выбор сущности на экране «Семья»

Тип сущности выбирается на месте: переключатель «Список | База | План» над участниками. От него зависят список участников, заголовок «УЧАСТНИКИ · СПИСОК», «УЧАСТНИКИ · БАЗА» или «УЧАСТНИКИ · ПЛАН» и заголовок диалога приглашения. Для базы работает тот же флоу: приглашение пишется в `baseBaskets`, а после принятия `resolveBasketId` находит общую корзину по `memberUids` и свежему `updatedAt`, поэтому приглашённый видит её без отдельных действий. План устроен так же: `FirestorePlanRepository` создаёт `plans/plan_<uid>` при первом открытии вкладки, приглашение пишется в `invites/PLAN_<planId>_<email>`, а после принятия план находится по `memberUids`. Если плана ещё нет, приглашение отклоняется сообщением «Сначала откройте „План“».

### Почему членство меняют правила, а не функция

Cloud Functions требуют тариф Blaze. Правила Firestore могут сами проверить приглашение по детерминированному id и разрешить ровно одну операцию: добавить себя с выданной ролью. Всё остальное — смена состава, роли другого участника, чужое приглашение — запрещено. Тесты на эмуляторе покрывают каждую роль и негативные сценарии.

### Ссылка-приглашение

В MVP ссылки нет и не планируется: приглашение привязано к email. Человек устанавливает приложение, входит тем же Google-аккаунтом и принимает приглашение в «Семье». Deep link и веб-страница отложены до публикации (P2).

### Если приглашённого нет в Firebase Auth

Приглашение всё равно создаётся: `toUid = null`, адресат определяется по email. Когда человек впервые войдёт с этим email, приглашение появится на экране «Семья» и он сможет его принять. Ни письма, ни фоновой функции для этого не нужно.

### Удаление участника и выход

Владелец удаляет участника из строки на экране «Семья». Клиент читает документ сущности, проверяет, что `ownerUid` совпадает с текущим uid, и одним batch убирает uid из `memberUids` (`FieldValue.arrayRemove`), удаляет `roles.<uid>` и `memberProfiles.<uid>`, обновляет `updatedAt`. Владельца удалить нельзя: правило требует, чтобы `ownerUid` остался в `memberUids`, а `roles[ownerUid]` остался `owner`.

Не-владелец может выйти сам. `leave()` находит текущую сущность тем же запросом, что и `observeMembers` (`memberUids array-contains uid`, `deleted == false`, свежий `updatedAt`), и делает batch с удалением себя из `memberUids`, `roles` и `memberProfiles`. Владелец выйти не может — клиент возвращает ошибку «Владелец не может выйти», правило тоже запрещает: `request.auth.uid != ownerUid`. Для списка выход дополнительно сбрасывает `ActiveListStore.set(uid, null)`, поэтому `resolveListId` находит или создаёт собственный список.

Правила разрешают две новые формы `update`:

- `ownerRemovedMembers()`: `isOwner(resource.data)`, `ownerUid` и `deleted` не меняются, новый `memberUids` — подмножество старого (`resource.data.memberUids.toSet().hasAll(request.resource.data.memberUids.toSet())`), владелец остаётся участником с ролью `owner`, в `roles` и `memberProfiles` не появляется новых ключей и не меняются значения (`diff().addedKeys()` и `diff().changedKeys()` пусты).
- `selfLeave()`: `request.auth.uid` есть в старом `memberUids` и не равен `ownerUid`, новый `memberUids` равен `resource.data.memberUids.removeAll([uid])`, из `roles` исчезает ровно ключ uid, из `memberProfiles` — только ключ uid, меняются лишь `memberUids`, `roles`, `memberProfiles` и `updatedAt`.

`memberProfiles` может отсутствовать в документе, поэтому обе ветки проверяют `'memberProfiles' in ...` перед обращением к полю. Удаление и выход не трогают содержимое: пункты списка, базу и записи плана они не меняют.

### Повторяющиеся uid в участниках

Документ может прийти с повтором uid в `memberUids`. `mapMemberList` берёт уникальные uid, а `deduplicateByUid()` схлопывает совпадающие записи участников, сохраняя имя, email и старшую роль. Экран «Семья» дополнительно дедуплицирует список из ViewModel и использует стабильный ключ `member:<uid>` в `LazyColumn`, поэтому расхождение данных не роняет экран с `IllegalArgumentException: Key ... was already used`.

---

## 8. Правила безопасности Firestore

Принципы:

- deny by default;
- читать может только участник (`uid in memberUids`);
- писать — владелец или редактор;
- `memberUids`, `roles`, `memberProfiles` меняются только самовступлением, удалением участника владельцем и самовыходом;
- пункты списка проверяют родительский документ через `get()`;
- приглашения читает только адресат;
- поля валидируются по типу и длине.

Скелет правил:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function signedIn() { return request.auth != null; }
    function isMember(data) {
      return signedIn() && request.auth.uid in data.memberUids;
    }
    function canEdit(data) {
      return isMember(data) &&
        data.roles[request.auth.uid] in ['owner', 'editor'];
    }
    function isOwner(data) {
      return signedIn() && data.ownerUid == request.auth.uid;
    }
    function membershipUntouched() {
      return request.resource.data.ownerUid == resource.data.ownerUid &&
             request.resource.data.deleted == resource.data.deleted &&
             request.resource.data.memberUids == resource.data.memberUids &&
             request.resource.data.roles == resource.data.roles &&
             request.resource.data.memberProfiles == resource.data.memberProfiles;
    }

    match /users/{uid} {
      allow read: if signedIn() && request.auth.uid == uid;
      allow write: if signedIn() && request.auth.uid == uid;
      match /contacts/{contactId} {
        allow read, write: if signedIn() && request.auth.uid == uid;
      }
    }

    match /recipes/{recipeId} {
      allow read: if isMember(resource.data);
      allow create: if signedIn()
        && request.resource.data.ownerUid == request.auth.uid
        && request.resource.data.memberUids == [request.auth.uid];
      allow update: if canEdit(resource.data) && membershipUntouched();
      allow delete: if isOwner(resource.data);
    }

    match /lists/{listId} {
      allow read: if isMember(resource.data);
      allow create: if signedIn()
        && request.resource.data.ownerUid == request.auth.uid
        && request.resource.data.memberUids == [request.auth.uid];
      allow update: if (canEdit(resource.data) && membershipUntouched())
        || selfJoin('LIST', listId);
      allow delete: if isOwner(resource.data);

      match /items/{itemId} {
        allow read: if isMember(
          get(/databases/$(database)/documents/lists/$(listId)).data
        );
        allow write: if canEdit(
          get(/databases/$(database)/documents/lists/$(listId)).data
        );
      }
    }

    match /invites/{inviteId} {
      allow read: if hasEmail() && resource.data.toEmailLower == emailLower();
      allow create: if signedIn()
        && request.resource.data.fromUid == request.auth.uid
        && request.resource.data.status == 'PENDING'
        && inviteId == request.resource.data.entityType + '_'
          + request.resource.data.entityId + '_' + request.resource.data.toEmailLower
        && canInvite(request.resource.data.entityType, request.resource.data.entityId);
      allow update: if hasEmail()
        && resource.data.toEmailLower == emailLower()
        && resource.data.status == 'PENDING'
        && request.resource.data.status == 'ACCEPTED'
        && request.resource.data.diff(resource.data).affectedKeys()
             .hasOnly(['status', 'toUid', 'updatedAt']);
      allow delete: if signedIn() && resource.data.fromUid == request.auth.uid;
    }
  }
}
```

`selfJoin()` проверяет приглашение по id `<ENTITY>_<entityId>_<email>`: статус `PENDING`, срок, тип и id сущности, а затем — что меняются только `memberUids` (+1), `roles` (+1 ключ с выданной ролью) и `memberProfiles` (+uid и профиль отправителя). Всё остальное правило запрещает.

Удаление владельцем и самовыход добавляют ещё две ветки `update` (`ownerRemovedMembers()` и `selfLeave()`); их проверки описаны выше, в разделе «Удаление участника и выход».

`baseBaskets` и `plans` получают такие же правила; вложенные `items` и `entries` проверяют родителя через `get()`. `get()` в правилах стоит дополнительное чтение. Для пунктов списка это приемлемо: список открыт, пунктов десятки. Если начнёт бить по квоте — денормализовать `memberUids` в пункт и проверять без `get()`.

---

## 9. Офлайн и синхронизация

### Как работает

- Firestore Android по умолчанию включает persistent cache. Включаем явно, ставим лимит 50 МБ.
- Все чтения идут через snapshot listener. Первый кадр приходит из кэша, затем обновляется с сервера.
- Запись сначала попадает в локальный кэш, UI обновляется сразу. Очередь уходит в сеть, когда она появится, и переживает перезапуск процесса.
- `SnapshotMetadata.isFromCache` → тонкая полоса «Нет связи · изменения сохранятся».
- `SnapshotMetadata.hasPendingWrites` → у пункта или в шапке «Сохраняется…».
- Конфликты: последняя запись на сервере побеждает. Для чекпоинта показываем, кто и когда отметил. Для текста рецепта — тоже LWW, истории версий в v1 нет.
- Частичные обновления: `update(mapOf("checked" to ..., "checkedBy" to ..., "checkedAt" to ..., "updatedAt" to ...))`. Не пишем весь документ, чтобы не затереть чужие поля.
- Batch для сборки списка, chunk по 500.
- Firestore sync не требует WorkManager. WorkManager — для загрузки фото в Storage и экспорта JSON.

### Что кэшируется

Firestore кэширует документы, которые уже читали. Сценарий «открыл план офлайн впервые» может не найти рецепты, если их никогда не открывали. Решения:

- при открытии плана заранее читаем все рецепты плана (5–10 документов) и прогреваем кэш;
- если рецепт недоступен офлайн — показываем «Рецепт не загружен, откройте план онлайн один раз»;
- в v1.1 можно хранить снапшот ингредиентов в `PlanEntry`, но тогда изменения рецепта не подтягиваются автоматически.

---

## 10. Экраны и навигация

Подробное поведение каждого экрана, состояния, права и переходы — в [`SCREENS.md`](SCREENS.md). Ниже — карта маршрутов.

| Экран | Маршрут | Содержание |
|---|---|---|
| Онбординг | `onboarding` | вход Google, анонимный режим, объяснение шеринга |
| Список покупок | `main/list` | прогресс, фильтры, группы, теги, чекпоинты, FAB |
| Пункт списка | bottom sheet | количество, единица, заметка, источники, удалить |
| Сборка списка | bottom sheet | предпросмотр, опции, итог |
| Рецепты | `main/recipes` | поиск, фильтр по группам, карточки с иконкой, режим выбора |
| Рецепт | `recipe/{id}` | группа, ингредиенты, приготовление, заметки, шеринг |
| Редактор рецепта | `recipe/{id}/edit` | форма, ингредиенты, шаги, заметки |
| План | `main/plan` | неделя/две, дни, слоты, сборка |
| Базовая корзина | `main/base` | категории, включение, частота, добавление |
| Семья | `main/family` | участники, приглашения, контакты, общие сущности |
| Принятие приглашения | `invite/{code}` | превью сущности, принять/отклонить |
| Настройки | `settings` | аккаунт, тема, единицы, экспорт, выход |

Основной каркас — `Scaffold` с нижней навигацией на пять вкладок: **Список · Рецепты · План · База · Семья**. Вложенные экраны прячут нижнюю навигацию, кроме шторок.

### Основные сценарии

1. **Первый запуск.** Онбординг → Google или анонимно → пустой список → «Добавить рецепт» или «Создать список».
2. **Недельная рутина.** Рецепты → выбрать 5 → «В план» → План → «Собрать список» → предпросмотр → купить и отметить.
3. **Совместная покупка.** Список → «Поделиться» → email → получатель принимает → оба видят галочки и количества в реальном времени.
4. **Базовая корзина.** Добавить хлеб, молоко, бумагу → включить в новые списки → они попадают в каждый список.
5. **Повтор покупки.** Архив списков → «Повторить» → новый список с теми же продуктами (v1.1).

---

## 11. Структура проекта

На старте — один модуль `:app`, пакеты по фичам. Разделение на Gradle-модули — когда сборка станет медленной.

```
app/src/main/java/ru/kitchenflow/
├── KitchenFlowApp.kt
├── MainActivity.kt
├── navigation/
│   ├── RootNav.kt
│   └── Destinations.kt
├── core/
│   ├── auth/            AuthRepository, GoogleSignIn, AccountLinker
│   ├── data/            FirestoreDataSource, DTO, mappers
│   ├── domain/          Recipe, ShoppingList, Plan, Unit, Role
│   ├── designsystem/    Theme, Palette, Type, Dimens, DishIcons, components
│   ├── sync/            listeners, connectivity, pending writes
│   └── util/            QuantityFormatter, ProductNormalizer, DateFormats
└── feature/
    ├── onboarding/
    ├── shoppinglist/
    ├── recipes/
    ├── recipeeditor/
    ├── plan/
    ├── basebasket/
    ├── sharing/
    └── settings/
```

Для каждой фичи: `Screen.kt`, `ViewModel.kt`, `UiState.kt`, `Components.kt`. Репозитории — в `core/data`, не в фичах.

---

## 12. Этапы

Оценка для одного разработчика, без дизайнера и без публикации в Google Play.

| Этап | Результат | Дни |
|---|---|---:|
| 0. Каркас | Gradle, Compose, Hilt, Firebase project, эмулятор, тема, навигация | 3 |
| 1. Вход | Google через Credential Manager, Firebase Auth, анонимный режим, экран аккаунта | 2 |
| 2. Рецепты | CRUD, список, детали, редактор, ингредиенты, шаги, заметки, группа блюда и иконки, поиск в памяти | 8 |
| 3. Базовая корзина | CRUD, категории, включение в списки | 2 |
| 4. Список | создание, ручное добавление, чекпоинты, удаление, группировка, теги | 5 |
| 5. Сборка | единицы, нормализация, агрегация, предпросмотр, batch | 6 |
| 6. План | неделя/две, слоты, выбор рецептов, порции, связь со сборкой | 4 |
| 7. Шеринг | приглашения по email, роли, подтверждение приглашения, правила и тесты | 7 |
| 8. Офлайн и полировка | баннер, пустые состояния, ошибки, доступность, фото | 4 |
| 9. Тесты и релиз | unit, эмулятор Firestore, два устройства, APK | 4 |

Итого: **~45 рабочих дней** до личного релиза. Если делать только личный список без шеринга — минус 7–9 дней. Если добавлять импорт рецептов с сайтов — плюс 5–7 дней.

### Definition of done для v1

- Рецепт создаётся, редактируется, добавляется в план и в список.
- У каждого рецепта есть группа блюда, иконка группы совпадает с ней на карточке, в рецепте и плане.
- Список собирается из 3–5 рецептов и базы, одинаковые продукты склеиваются, количества складываются.
- В самолётном режиме можно открыть список, отметить продукты; после сети изменения уходят.
- Два человека видят один список; галочка, поставленная одним, появляется у другого.
- Приглашение по email принимается, роли работают, чужой список не виден.
- Тесты агрегации и правил доступа зелёные.

---

## 13. Риски

| Риск | Что делаем |
|---|---|
| Firestore vendor lock-in | Репозитории за интерфейсами, экспорт JSON, домен без Firebase |
| Firebase недоступен в регионе | Вариант своего Spring Boot + Postgres; домен и UI не меняются |
| Ошибки в правилах доступа | Emulator Suite, тесты на каждую роль, deny by default |
| Стоимость Firestore | Семейный масштаб — десятки тысяч чтений в месяц, бесплатного тарифа хватает; слушатели только на открытых экранах |
| Конфликты офлайн | Документ на пункт, частичные обновления, LWW, показываем автора изменения |
| Единицы и названия продуктов | Строгие правила, ручное объединение, подсказки, никакой магии с плотностью |
| Ввод рецептов скучен | Дублирование, автодополнение ингредиентов, импорт по ссылке в v1.1 |
| Приглашения не доходят | In-app список на экране «Семья»; человек проверяет почту отправителя и входит тем же аккаунтом |
| Удаление владельца | Передача владения или удаление общих данных с предупреждением |
| Google Play и OAuth | Firebase Auth + Google — стандартный сценарий; политика конфиденциальности и Data Safety при публикации |

---

## 14. Открытые вопросы

1. **Шеринг — совместное редактирование или отправка копии?** Если нужен live-чек-лист в магазине, Firebase/Firestore. Если «отправить список маме, пусть посмотрит» — можно дешевле, но Drive всё равно неудобен.
2. **Бэкенд:** Firebase или свой Spring Boot + Postgres? От этого зависит оценка и хостинг.
3. **Публикация в Google Play** или личная установка? Влияет на OAuth, политику, подпись и Data Safety.
4. **Импорт рецептов по ссылке** — в v1 или позже? Это сильно меняет объём редактора.
5. **Базовая корзина:** простой переключатель «добавлять всегда» или частота (неделя/две/месяц)? Частота добавляет логику «месячное уже куплено».
6. **Цены и бюджет** — нужны? Если да, появляется ещё одна сущность и ручной ввод в магазине.
7. **Тёмная тема** — нужна сразу или светлой достаточно?
8. **Язык** — только русский или сразу английский?
