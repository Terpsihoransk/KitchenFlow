# Бренд KitchenFlow

Логотип повторяет иконку приложения: белый лист на шалфейном фоне. Лист — тот же контур, что в adaptive icon и в `KfBrandMark`. Красной капли, градиентов и обводок вокруг знака нет.

## Файлы

| Файл | Назначение |
|---|---|
| [`logo.svg`](logo.svg) | исходник знака, 512 × 512 |
| [`logo.png`](logo.png) | растровая версия для README и соцсетей, 512 × 512 |
| [`social-preview.png`](social-preview.png) | превью репозитория GitHub, 1280 × 640; загружено в настройки репозитория |
| [`social-preview.html`](social-preview.html) | исходник превью |

## Палитра

| Цвет | Код | Где используется |
|---|---|---|
| Шалфей | `#5E7D5A` | фон знака, акцентные кнопки |
| Кремовый | `#F7F5F1` | фон приложения и превью |
| Чернила | `#1C1D1A` | заголовки и основной текст |
| Тёплый серый | `#6E6A61` | вторичный текст |

## Правила

- Лист остаётся белым, фон — шалфейным. Другие цвета не используются.
- Свободное поле вокруг листа — не меньше четверти ширины знака.
- Минимальный размер знака — 32 px. Ниже читается только силуэт, поэтому нужен лист без подписи.
- На тёмном фоне используется белый лист без плашки; на светлом — шалфейный квадрат со скруглением 23 %.
- Текст рядом с логотипом набирается Manrope ExtraBold. Внутри знака текста нет.

## Пересборка PNG

Превью и растровый знак собираются из HTML и SVG через headless Chrome:

```bash
chrome --headless=new --disable-gpu --hide-scrollbars \
  --force-device-scale-factor=1 --allow-file-access-from-files \
  --window-size=512,512 --screenshot=docs/brand/logo.png \
  file:///path/to/docs/brand/logo.svg

chrome --headless=new --disable-gpu --hide-scrollbars \
  --force-device-scale-factor=1 --allow-file-access-from-files \
  --window-size=1280,640 --screenshot=docs/brand/social-preview.png \
  file:///path/to/docs/brand/social-preview.html
```

## Где используется

- `README.md` — знак в шапке.
- `android/app/src/main/res/drawable/ic_launcher_foreground.xml` — adaptive icon.
- `KfBrandMark` — знак на экране входа.
