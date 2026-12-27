<p align="center">
  <img src="assets/logo.png" width="110" height="110" alt="Skyeng Avatar Logo" style="border-radius: 26px;">
</p>

<h1 align="center">Skyeng Avatar</h1>

<p align="center">
  <b>Неофициальный нативный Android-клиент кабинета студента Skypro (<a href="https://avatar.skyeng.ru">avatar.skyeng.ru</a>).</b><br>
  Расписание, предметы, документы, БРС, тренажёр с формулами LaTeX и AI-помощник — в одном приложении на Jetpack Compose.
</p>

<p align="center">
  <a href="https://github.com/factorydeath/skyeng-avatar/releases/latest">
    <img src="https://img.shields.io/github/v/release/factorydeath/skyeng-avatar?style=for-the-badge&logo=android&logoColor=white&label=APK&color=6750A4" height="38" alt="Скачать APK">
  </a>
  &nbsp;
  <a href="https://avatar.skyeng.ru">
    <img src="https://img.shields.io/badge/Кабинет_Skypro-0066FF?style=for-the-badge&logo=google-chrome&logoColor=white" height="38" alt="Кабинет Skypro">
  </a>
</p>

<p align="center">
  <a href="#о-проекте">О проекте</a> &nbsp;·&nbsp;
  <a href="#возможности">Возможности</a> &nbsp;·&nbsp;
  <a href="#технологический-стек">Стек</a> &nbsp;·&nbsp;
  <a href="#скачать">Скачать</a> &nbsp;·&nbsp;
  <a href="#сборка-из-исходников">Сборка</a> &nbsp;·&nbsp;
  <a href="#обновления-ota">Обновления</a> &nbsp;·&nbsp;
  <a href="#архитектура">Архитектура</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0+_(API_26+)-3DDC84?style=flat-square&logo=android&logoColor=white&labelColor=16191C" alt="Android Version">
  <img src="https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white&labelColor=16191C" alt="Kotlin">
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white&labelColor=16191C" alt="Material 3">
  <img src="https://img.shields.io/badge/Версия-1.0.7-D0BCFF?style=flat-square&labelColor=16191C" alt="Версия">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/factorydeath/skyeng-avatar?style=flat-square&color=8EEDD8&labelColor=16191C" alt="License"></a>
</p>

> [!NOTE]
> **Дисклеймер:** проект независимый и неофициальный, написан в личных и образовательных целях. Приложение не связано с компаниями Skyeng и Skypro.

---

## О проекте

**Skyeng Avatar** — нативный Android-клиент личного кабинета студента Skypro. Он заменяет веб-версию кабинета: показывает день и неделю целиком, считает БРС, открывает материалы предметов и документы, даёт проходить задания в тренажёре и общаться со встроенным AI-помощником.

Интерфейс построен на **Material 3** с поддержкой светлой, тёмной и чёрной (AMOLED) тем, системного выбора темы и плавных переходов Compose.

---

## Возможности

### Мой день
- Приветствие по времени суток и «фраза дня».
- Расписание текущего дня: ближайшее занятие, статус слота, ссылка на трансляцию.
- Блок выходного дня, если занятий нет.
- Переход из занятия в тренажёр или по ссылке долга.

### Расписание
- Неделя по дням с переключателем дат.
- Детали слота: время в часовом поясе платформы, предмет, статус присутствия, тип занятия, ссылки на трансляцию и материалы.

### Предметы и документы
- Список предметов профессии с прогрессом по завершённым занятиям.
- Карточка предмета: темы, материалы, домашние задания, ссылки «Открыть».
- Документы: справки и другие файлы студента с просмотром по ссылке.

### БРС и профиль
- Балльно-рейтинговая система: набрано / доступно, прогресс и расшифровка по предметам.
- Сводка по обучению, персональный маршрут, полезные ссылки, академическая сводка и статус оплаты.
- Переключатель темы: системная, светлая, тёмная, чёрная (AMOLED).
- Проверка обновлений и выход из аккаунта.

### Тренажёр
- Прохождение задач с серверной проверкой ответа и показом вердикта (верно / неверно / недоступно).
- Нативный рендер формул LaTeX (JLatexMath) без WebView.
- Загрузка изображений к условиям с ограничением размера и защитой от слишком больших файлов.
- Пропуск задач с подтверждением и переход к следующей.

### AI-помощник
- Чат по WebSocket поверх `edu-avatar-speech-recognition-proxy.skyeng.ru`.
- История сообщений, сброс диалога, оценка ответов (лайк / дизлайк), статусы доставки.

### Авторизация и безопасность
- Вход через официальную форму `id.skyeng.ru` (почта и пароль), без хранения пароля.
- Куки сессии хранятся в `EncryptedSharedPreferences` (AES-256-GCM, мастер-ключ в Android Keystore).
- При повреждении хранилища ключей сессия безопасно пересоздаётся, устаревшие версии хранилища мигрируются.
- `INTERNET` и `REQUEST_INSTALL_PACKAGES` — единственные разрешения приложения.

---

## Технологический стек

| Категория | Технологии |
| :--- | :--- |
| **Язык** | Kotlin 2.0.20, Java 17 |
| **Интерфейс** | Jetpack Compose (BOM 2024.09.00), Material 3, Navigation Compose |
| **Сеть** | Ktor Client 3.0.0 (OkHttp), WebSockets, kotlinx.serialization JSON |
| **Асинхронность** | Kotlin Coroutines 1.9.0, StateFlow |
| **Хранение** | EncryptedSharedPreferences (Android Keystore), SharedPreferences |
| **Формулы** | JLatexMath Android 0.2.0 |
| **Сборка** | Android Gradle Plugin 8.5.2, compileSdk/targetSdk 34, minSdk 26 |
| **Тесты** | JUnit 4, ktor-client-mock, kotlinx-coroutines-test |

---

## Скачать

Готовые APK лежат в [**Releases**](https://github.com/factorydeath/skyeng-avatar/releases/latest) и в корне ветки `main` (`skyeng-avatar.apk`, ≈14 МБ).

1. Скачайте `skyeng-avatar.apk` из последнего релиза.
2. Разрешите установку из браузера или проводника при первом запуске.
3. Войдите с почтой и паролем от `id.skyeng.ru`.

---

## Сборка из исходников

Нужны **JDK 17** и **Android SDK 34** (`platforms;android-34`, `build-tools;34.0.0`).

```bash
git clone https://github.com/factorydeath/skyeng-avatar.git
cd skyeng-avatar

./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # JVM-тесты
```

Релизная сборка берёт подпись из файла `keystore.properties` в корне (в git не хранится):

```properties
storeFile=release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

```bash
./gradlew assembleRelease
```

---

## Обновления (OTA)

Приложение проверяет обновления само:

1. Версия сравнивается с `version.txt` из ветки `main` на GitHub.
2. APK скачивается из `skyeng-avatar.apk` в `main` во временный каталог.
3. Перед установкой проверяются имя пакета (`ru.skypro.avatar.student`), `versionCode` и SHA-256 сертификата подписи — он должен совпадать с установленной версией.
4. Установка запускается через системный установщик (`FileProvider` + `ACTION_VIEW`).

---

## Архитектура

```
app/src/main/java/ru/skypro/avatar/student/
├── MainActivity.kt          точка входа, тема, навигация
├── core/
│   ├── auth/                вход через id.skyeng.ru, валидация логина
│   ├── logging/             AppLog
│   ├── network/             Ktor-клиент, эндпоинты, DTO, ошибки, ретраи
│   ├── session/             шифрованное хранилище сессии (Keystore / EncryptedSharedPreferences)
│   ├── time/                учебные часы и часовые пояса
│   └── update/              OTA: проверка версии, загрузка, проверка подписи
├── data/
│   ├── aihelper/            WebSocket-протокол AI-помощника, парсинг ответов
│   ├── day/                 репозиторий данных дня
│   ├── docs/                документы
│   ├── profile/             профиль, БРС, ссылки
│   ├── schedule/            расписание и мапперы
│   ├── subjects/            предметы, детали, маршрутизация
│   └── trainer/             тренажёр, парсер условий, загрузка изображений
├── domain/                  модели day / docs / schedule / subjects / trainer
└── ui/
    ├── components/          общие компоненты, LaTeX-рендер, лимиты медиа
    ├── docs/                DocumentsViewModel
    ├── myday/               MyDayViewModel
    ├── navigation/          граф навигации и маршруты
    ├── preview/             PreviewData для @Preview
    ├── profile/             ProfileViewModel, блоки БРС
    ├── schedule/            ScheduleViewModel
    ├── screens/             экраны Compose (My Day, расписание, предметы, документы, профиль, вход)
    ├── state/               состояние UI
    ├── subjects/            SubjectsViewModel, SubjectDetailViewModel
    ├── theme/               Material 3 темы и цвета предметов
    └── trainer/             TrainerScreen, TrainerViewModel, AI-помощник
app/src/test/java/...        24 JUnit-теста: сеть, сессия, парсинг, тренажёр, OTA
```

---

## Лицензия

Распространяется под лицензией [MIT](LICENSE).
