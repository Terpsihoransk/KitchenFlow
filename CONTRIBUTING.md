# Как ведётся разработка

Ветка `master` защищена: прямые коммиты и force-push запрещены. Любая доработка идёт через отдельную ветку и pull request.

## Ветки

| Префикс | Для чего |
|---|---|
| `feature/...` | новая функциональность |
| `fix/...` | исправление ошибки |
| `docs/...` | документация и скриншоты |
| `chore/...` | сборка, CI, зависимости |

После префикса указывается ID задачи из YouTrack (`idReadable`) и короткое имя по делу: `feature/KF-12-week-plan`, `fix/KF-34-list-checkpoints`, `docs/KF-40-sprint-7`, `chore/KF-42-update-ci`.

## Цикл работы

```bash
git switch master
git pull
git switch -c feature/KF-12-week-plan

# изменения, сборка и тесты
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
cd ..

git add -A
git commit -m "feat: short description"
git push -u origin feature/KF-12-week-plan
gh pr create --base master --title "KF-12 Название задачи из YouTrack" --body "Что сделано и ссылка на задачу YouTrack"
```

Заголовок PR — ID задачи и её название из YouTrack без двоеточия после ID. Пример:

```text
KF-2 Исправить падение экрана «Семья» из-за дублирующегося ключа в LazyColumn
```

После зелёного CI pull request сливается в `master`:

```bash
gh pr merge --merge --delete-branch
```

## Правила коммитов

Сообщение — в повелительном наклонении, до 72 символов в первой строке:

```
feat: add week plan slots
fix: keep checked items after recipe merge
docs: describe Firebase setup
chore: move CI workflow to repository root
```

Типы: `feat`, `fix`, `docs`, `test`, `refactor`, `chore`. Тело коммита нужно, когда изменение затрагивает схему данных, миграции или поведение синхронизации.

## Что проверяет CI

Workflow [`.github/workflows/android.yml`](.github/workflows/android.yml) собирает debug APK и запускает unit-тесты на JDK 25. Pull request не сливается, пока сборка красная.

Локальная проверка перед push:

```bash
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

## Документация

Изменение поведения экрана или модели данных сопровождается правкой `docs/SCREENS.md`, `docs/ARCHITECTURE.md` или отчёта спринта. Скриншоты кладутся в `docs/` и называются `sprintN-*.png`.
