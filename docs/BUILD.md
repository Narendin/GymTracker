# Как собирать GymTracker

Порядок выпуска релиза и отправки в гит — `docs/RELEASE.md`.

## Что нужно

- Windows, PowerShell.
- Android SDK с API 35 (Android Studio поставит). Путь к SDK пишется в
  `local.properties` — файл создаёт Android Studio, он в `.gitignore`.
- JDK. Gradle 9.7.1, который использует проект, работает с Java 17–26
  (Java 25 поддерживается с Gradle 9.1.0). Стандарт проекта — JDK 21;
  рабочий JDK на этом компьютере — `C:\Users\Владимир\.jdks\jbr-21.0.11`.
- Обёртка Gradle лежит в репозитории (`gradlew.bat` и `gradle\wrapper\`),
  устанавливать Gradle не нужно: он скачается сам.

## secrets.properties

В корне проекта, в `.gitignore`. Без него сборка не идёт. Шаблон —
`secrets.properties.example`.

```
applicationId=<applicationId>
signing.keystore=<путь к ключу>
signing.storePassword=…
signing.keyAlias=<alias>
signing.keyPassword=…
```

- `applicationId` обязателен: без него сборка падает с текстом
  «Не найден applicationId…».
- Значение `applicationId` нигде не публикуется: не попадает в код,
  документацию, тексты issue, PR и релизов. В файлах репозитория пишется
  `<applicationId>`, значение известно только из `secrets.properties`.
- Четыре строки `signing.*` — для подписи релиза. Без них релизный APK
  собирается неподписанным и на телефон не ставится.
- Путь писать прямыми слэшами, файл читается как UTF-8 (иначе кириллица
  в пути превращается в недопустимые символы).

## Команды сборки

Все — из корня проекта `F:\Pets\GymTracker`. Для командной строки задай JDK:

```
$env:JAVA_HOME='C:\Users\Владимир\.jdks\jbr-21.0.11'
```

| Что собрать | Команда | Результат |
|---|---|---|
| Отладочный APK | `./gradlew.bat :app:assembleDebug` | `app\build\outputs\apk\debug\app-debug.apk` |
| Релизный APK | `./gradlew.bat :app:assembleRelease` | `app\build\outputs\apk\release\app-release.apk` |
| Юнит-тесты | `./gradlew.bat :app:test` | отчёт `app\build\reports\tests` |
| Отпечатки ключей | `./gradlew.bat :app:signingReport` | debug и release SHA1 |
| Очистка сборки | `./gradlew.bat :app:clean` | удаляет `app\build` |

Проверка, что релиз подписан:

```
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --print-certs `
  app\build\outputs\apk\release\app-release.apk
```

Должно быть: имя пакета `<applicationId>` (значение из `secrets.properties`),
SHA-1 релизного ключа. У неподписанного APK — `DOES NOT VERIFY`.

## Установка на эмулятор или телефон

```
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" -s emulator-5554 install -r `
  app\build\outputs\apk\debug\app-debug.apk
```

Запуск:

```
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" -s emulator-5554 shell `
  am start -n "<applicationId>/com.gymtracker.MainActivity"
```

Имя компонента состоит из `applicationId` и пакета кода: код лежит в
`com.gymtracker`, а приложение на телефоне — `<applicationId>`.

Правила:
- `-r` ставит поверх, сохраняя данные: тот же `applicationId` и та же подпись.
- Релизный APK поверх debug-приложения не встанет (подпись другая): нужно
  удалить приложение, данные потеряются. Это правило спецификации.
- Обновление принимается только при `versionCode` больше установленного.

## Перед релизом

1. Поднять `versionCode` и `versionName` в `app\build.gradle.kts`.
2. Собрать APK и AAB.
3. Закоммитить изменения, поставить тег:
   `git tag -a v1.0.0 -m "GymTracker 1.0.0"`, отправить:
   `git push origin Master --tags`.
4. Описания изменений — `docs/CHANGELOG.md`, оно идёт в текст GitHub Release.
5. APK и AAB прикладываются к GitHub Release; в репозиторий бинарники не
   коммитятся (`build/` в `.gitignore`).

## Автотесты интерфейса

Инструментальные тесты (`app/src/androidTest`) запускаются на устройстве и
находят элементы по тексту и `testTag` — координаты не нужны.

```
$env:JAVA_HOME='C:\Users\Владимир\.jdks\jbr-21.0.11'
.\gradlew.bat :app:connectedDebugAndroidTest
```

- Нужно запущенное устройство или эмулятор (`adb devices`).
- Один файл = функциональная область; каждый файл прогоняют отдельно с
  чистой базы. Нарастание имён методов (`a1…z9`) задаёт порядок внутри файла,
  первый метод стартует с пустой базы.
- **Очистка данных приложения перед прогоном**: задают параметром
  `-Pandroid.testInstrumentationRunnerArguments.clearPackageData=true`
  (прогонщик очищает перед стартом). `pm clear` из adb перед прогоном тоже
  допустим; очищать изнутри теста нельзя — инструментальный процесс живёт в
  приложении и очистка его убивает («Process crashed», 0 тестов).
- **Espresso 3.7+ обязателен**: 3.5 и 3.6 падают на API 36
  (`NoSuchMethodException: InputManager.getInstance`). Версия задана
  явно в `app/build.gradle.kts`.
- Состояние ViewModel приходит асинхронно (Room на фоновом потоке),
  поэтому шаги используют `compose.waitUntil`, а не мгновенные проверки.
- Элемент под сгибом экрана не считается видимым: перед кликом и проверкой
  список прокручивают к элементу (`performScrollTo`).
- Поле поиска в выборе упражнения хранит прошлый запрос между заходами —
  перед вводом его очищают (`performTextClearance`).
- **Состояние ViewModel живёт между методами теста**: открытая область
  аккордеона, выбранный фильтр, скрытые упражнения. Первый тап по заголовку
  области может свернуть уже открытую область, поэтому тест открывает область
  с проверкой и повторным тапом.
- Лист (`ModalBottomSheet`) не прокручивается через `performScrollTo`: элемент
  ниже сгиба листа существует в дереве, но не считается видимым. Тап берут по
  элементу из видимой части листа.
- Ожидания по 30 секунд: на нагруженном эмуляторе 10-секундные ожидания не
  успевают за чтением из Room, тесты падают на `ComposeTimeoutException`.

## Известные ловушки

- **Java 25**: Gradle 8.7 её не понимала; Gradle 9.7.1 понимает (поддержка
  с Gradle 9.1.0). Рабочий JDK на этом компьютере — по-прежнему 21.
- **Кириллица в `secrets.properties`**: свойства читаются ISO-8859-1, путь
  ломается; файл читается как UTF-8, путь проверен.
- **Кракозябры в выводе консоли**: Gradle печатает UTF-8, консоль показывает
  палочками. Путь при этом правильный. Перед командой:
  `[console]::OutputEncoding=[System.Text.Encoding]::UTF8`.
- **`ClassNotFoundException: GradleWorkerMain`**: баг кодировки файла
  classpath рабочего процесса Gradle — кириллица в пути профиля ломала
  запуск воркеров `:app:test`. Исправлен в Gradle 9.7.0; проект на 9.7.1,
  тесты запускаются. На старом Gradle — это среда, не код.
- **Gradle-демон завис**: `./gradlew.bat --stop`.
