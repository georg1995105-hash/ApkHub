# Phantom Center for Android

Современный автономный Android-менеджер установки и обновления приложений напрямую из публичных **GitHub Releases**.

## Основные возможности

- Добавление любых публичных GitHub-репозиториев (`owner/repo`, URL репозитория или раздела Releases).
- Автоматическое определение релизов по каналам **Stable / Beta / Test**.
- Интеллектуальный подбор совместимого `.apk` под `Build.SUPPORTED_ABIS`, `minSdk` и форм-фактор (смартфон, планшет, Android TV).
- Строгий фильтр форматов v1: `.xapk`, `.apks`, `.aab`, `.apkm` не выдаются за совместимые APK и явно помечаются как неподдерживаемые.
- Проверка целостности и безопасности перед установкой:
  - проверка точного размера файла (`Content-Length` / GitHub Asset `size`);
  - расчёт и сверка **SHA-256** (по release notes или файлам `.sha256` / `SHA256SUMS.txt`);
  - валидация ZIP-архива, `AndroidManifest.xml`, нативных библиотек `lib/<abi>/*.so`;
  - проверка `packageName`, `versionCode` (блокировка downgrade), `minSdkVersion` и совпадения **подписи сертификата** с установленной версией.
- Штатная установка через официальный `PackageInstaller.Session` API Android с точным получением результата установки через `InstallResultReceiver`.
- Фоновая проверка обновлений через `WorkManager` + уведомления.
- Автономная работа (кеширование релизов в Room), поддержка `ETag` (`If-None-Match` / HTTP `304`), отслеживание лимитов GitHub API и опциональный Personal Access Token.
- Экспорт и импорт резервной копии списка приложений и настроек в JSON (через Storage Access Framework).
- Самообновление Phantom Center через настраиваемый GitHub-репозиторий.
- Material 3, Jetpack Compose, светлая, тёмная и графитовая темы, адаптивный интерфейс (NavigationBar / NavigationRail + сетка) и фокус-рамка для Android TV / пульта.

## Требования для сборки

- **JDK 17**
- **Android Studio Ladybug (2024.2)** или новее (с Android SDK Platform 35 и Build-Tools 35)
- **Gradle 8.9** (указан в `gradle/wrapper/gradle-wrapper.properties`)

## Инструкция по сборке

1. Клонируйте `https://github.com/georg1995105-hash/ApkHub.git` либо скачайте исходники через **Code → Download ZIP**.
2. Откройте корень проекта в **Android Studio**. Для CLI без бинарного `gradle-wrapper.jar` установите Gradle 8.9 или создайте wrapper командой `gradle wrapper --gradle-version 8.9`.
3. При необходимости укажите свой репозиторий для самообновления в `app/build.gradle.kts` (`SELF_UPDATE_REPO`).
4. Выполните синхронизацию Gradle (`Sync Project with Gradle Files`).
5. Запустите модульные тесты:
   ```bash
   gradle testDebugUnitTest
   ```
6. Соберите debug или release APK:
   ```bash
   gradle assembleDebug
   gradle assembleRelease
   ```
   Готовый APK появится в `app/build/outputs/apk/`.

## Стабильный канал

- [Скачать актуальный стабильный APK](https://github.com/georg1995105-hash/ApkHub/releases/latest/download/phantom-center.apk).
- [Последний стабильный релиз](https://github.com/georg1995105-hash/ApkHub/releases/latest) · [SHA-256](https://github.com/georg1995105-hash/ApkHub/releases/latest/download/SHA256SUMS.txt) · [идентификация сборки](https://github.com/georg1995105-hash/ApkHub/releases/latest/download/identity.json).
- Источник кода — `main`; источники опубликованного APK соответствуют тегу релиза, а не неподвижной версии ветки. Стабильный пакет — `com.apkhub.app`, debug — отдельный `com.apkhub.app.debug`; переход с debug выполняется через экспорт/импорт JSON, не удаляя исходное приложение до проверки данных.

На 10.12.2026 стабильный выпуск — [1.1.2](https://github.com/georg1995105-hash/ApkHub/releases/tag/v1.1.2), versionCode 10102.
В [приёмке #48259187385](https://github.com/georg1995105-hash/ApkHub/actions/runs/48259187385) успешно завершились проверки точного подписанного APK:
обновление с 1.1.1 на Android 17 (телефон/планшет), перенос данных и JSON, Android TV 36 и навигация пультом.
Задание автоматической публикации тогда завершилось HTTP 403; официальный release и метаданные доступны.
[Запуск #48434143299](https://github.com/georg1995105-hash/ApkHub/actions/runs/48434143299) уже проверил подготовку кандидата
и предшественника, но не запускал устройства или публикацию. Испытания на физических устройствах не подтверждены.

## Выпуск и восстановление

1. `android-ci.yml` проверяет исходники и debug APK; тестовая сборка не является пользовательским релизом.
2. `signed-apk.yml` запускается только для `main`: тесты, сборка, отдельное защищённое подписание, проверка пакета/версии/подписи и SHA-256.
3. `center-acceptance.yml` принимает ID успешного запуска подписи. Проверяет кандидата и фактический стабильный предшественник, затем запускает Android 17 (телефон/планшет) и TV 36. Только `publish=true` после всех успешных проверок публикует новый релиз; `prepare_only=true` не публикует и не запускает устройства.
4. При конфликте версии или подписи остановиться. Не удалять приложение и не менять постоянный ключ. Не заменять существующие байты опубликованного релиза. Для восстановления использовать сохранённую подписанную сборку и резервную копию JSON; обратная установка меньшего versionCode поверх более новой версии не поддерживается.
5. [Защищённая подпись и первоначальный перенос данных](docs/release-signing.md). Офлайн-копия ключа должна храниться отдельно от GitHub.

Сценарии фоновых обновлений в Doze, разрешение уведомлений, реальные физические устройства и подтверждение
системного PackageInstaller в разных версиях Android требуют дополнительной проверки. Разрешение
`QUERY_ALL_PACKAGES` требует отдельной оценки перед публикацией в магазине.
