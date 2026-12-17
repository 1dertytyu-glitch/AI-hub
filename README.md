# AI Hub (Android)

Android-оболочка для доступа к 60+ бесплатным нейросетям в одном приложении.

## Возможности
- **Многовкладочный WebView** (до 8 живых вкладок одновременно — генерация не сбрасывается при переключении).
- **Каталог из 60 ИИ** по категориям + поиск, избранное, недавние, добавление/редактирование/удаление своих сервисов и экспорт/импорт JSON.
- **Загрузка и скачивание файлов**: `onShowFileChooser` (в т.ч. множественный выбор), `DownloadManager` с пробросом cookies, и сохранение `blob:` / `data:` файлов напрямую в `Downloads` через токен-авторизованный мост.
- **Обход блокировки Google OAuth**: кнопка `↗` на каждой карточке, пункт в меню и авто-перехват `accounts.google.com` через Chrome Custom Tabs.
- **Режим ПК (Desktop UA)**, доступ к микрофону/камере (WebRTC), edge-to-edge + клавиатура (Android 15), экран сетевых ошибок и запрет обхода SSL-ошибок.

## Способ 1: Сборка в Android Studio (на ПК)
1. Распакуй архив и открой папку `ai-hub-android` в **Android Studio** (Ladybug или новее, JDK 17).
2. Дождись Gradle Sync (если Gradle Wrapper не подтянется сам — в терминале выполни `gradle wrapper --gradle-version 8.9` или укажи локальный Gradle 8.9 в Settings → Build Tools → Gradle).
3. В меню: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Готовый файл: `app/build/outputs/apk/debug/app-debug.apk`.

## Способ 2: Облачная сборка через GitHub Actions (без Android Studio)
1. Создай репозиторий на GitHub и залей содержимое папки `ai-hub-android` в ветку `main`.
2. Открой вкладку **Actions** → **Build AI Hub APK**.
3. Скачай готовый `app-debug.apk` из артефакта `AIHub-debug-apk`.
