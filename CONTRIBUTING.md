# Как ведётся разработка

Ветка `master` защищена: прямые коммиты и force-push запрещены. Любая доработка идёт через отдельную ветку и pull request.

## Ветки

| Префикс | Для чего |
|---|---|
| `feature/...` | новая функциональность |
| `fix/...` | исправление ошибки |
| `docs/...` | документация и скриншоты |
| `chore/...` | сборка, CI, зависимости |

Имя после префикса — короткое и по делу: `feature/week-plan`, `fix/list-checkpoints`, `docs/sprint-3`.

## Цикл работы

```bash
git switch master
git pull
git switch -c feature/short-name

# изменения, сборка и тесты
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
cd ..

git add -A
git commit -m "feat: short description"
git push -u origin feature/short-name
gh pr create --base master --fill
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
