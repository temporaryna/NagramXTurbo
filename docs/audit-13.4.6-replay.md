# Аудит качества upstream-мерджа 13.4.6 — тройной replay

Объект: `redo/tg-13.4.6-clean` = `4d0ccb15c5` «Sync the fork layer onto upstream 13.4.6».
Аудит локальный, без пуша. Дата: 2026-12-11.

## Якоря (сверено rev-parse)

| Роль | SHA |
|---|---|
| Апстрим 13.4.6 | `4a0740dc2a` |
| Наш слой до мерджа (backup, эталон 13.2.2) | `ab645519e3` (`backup/dev-before-13.4.6`) |
| Результат ручного мерджа | `4d0ccb15c5` (`redo/tg-13.4.6-clean`) |
| Fork-import 13.2.2 в истории backup | `24f0e579ca` («update to 13.2.2», squashed) |

## Метод и caveat базы

Буквальный `merge-base(backup, 13.4.6)` = `9b78d437de` («update to 11.2.3»):
история форка импортирует апстрим squashed-коммитами «update to X», поэтому
общий предок — 11.2.3. Буквальный `git merge-tree --write-tree 4a0740dc2a ab645519e3`
даёт expected-tree `b12dc4d0f1` с **2027 конфликтными файлами** — для Java-кода
он почти бесполезен (обе стороны «изменили» всё относительно 11.2.3).

Семантически корректная база replay (та, что фактически делал ручной мердж):
upstream 13.2.2 `21f7d109da` как base, upstream 13.4.6 и backup как стороны.
Дерево fork-import `24f0e579ca` ≡ `21f7d109da` + форк-слой (3671 файл),
поэтому дельта `21f7..backup` = полный форк-слой на 13.2.2 одним деревом.

Expected-tree: `git merge-tree --write-tree --merge-base=21f7d109da 4a0740dc2a ab645519e3`
= `5bc66777e5714379761766d18d16873dcede8a21`, **77 конфликтных файлов** (207 записей).
Дифф expected ↔ факт (tree `4d0ccb15c5`): **668 файлов**, из них 62 — конфликтные
(разрешение выбирал человек), 606 — «чистые» расхождения (авто-мердж был однозначен,
ручной мердж отклонился — главный сигнал аудита).

Caveat: предсуществующие потери внутри самого fork-import 13.2.2 (относительно
пристинного `21f7`) наследуются обеими сторонами сравнения и регрессиями
13.4.6-мерджа не являются.

## Объёмы

- Дельта форка (`21f7..backup`): 3685 файлов. Дельта апстрима (`21f7..13.4.6`): 7247.
- **Пересечение (зоны семантического риска): 916 файлов** (197 .java).
  По грубым зонам: input 81, стикеры/эмодзи/l10n 57, voice/audio 35,
  build/infra 21, камера 10, нотификации 9, прочее 703.
- Конфликтных по merge-tree: 77 файлов (ChatActivityEnterView — 34 ханка,
  MainTabsActivity — 13, ChatActivity — 10, DialogsActivity/ProfileActivity — 5–6).

## Классификация расхождений expected ↔ факт (606 чистых + 62 конфликтных)

### ONLY_IN_RESULT, result == upstream (366) — [OK] артефакт merge-tree

Файлы есть в апстриме и результате идентично, expected их потерял (delete/modify
и rename-детект merge-tree на старых путях: `TMessagesProj/config/*`,
`TMessagesProj_App*/*`, drawable-ресурсы, `values-ru/uk` и т.п.).
Результат==upstream побайтово — расхождения нет по сути.

### ONLY_IN_EXPECTED (95) — [OK] артефакт merge-tree

Все 95 — `jni/voip/webrtc/base/third_party/libevent/*`: backup хранит webrtc
развёрнутым деревом, апстрим 13.4.6 сделал его субмодулем. Результат: gitlink
`f52456fd65` == апстримному пину побайтно. Expected раздул дерево бэкапа.

### ONLY_IN_RESULT, result == backup (44) — [OK умышленно]

Форк-only бинари/скрипты, портированные вручную: prebuild-библиотеки
(`libiwasm.a`, `libtlottie.a`, `libwallet_engine.a`, ffmpeg-патчи,
`sqlite3.c/h`, `ReferenceCoreEmbedded.cpp`, twidget-патчи, glsl/raw).
Expected их потерял из-за конфликта структуры `jni/prebuild` в апстриме.

### ONLY_IN_RESULT, ни в backup, ни в upstream (9) — [SUSPECT] мёртвый груз nova

`jni/prebuild/build_nova.sh`, `include/nova/*`, `lib/*/libnova_embed_ffi.a`
(7 файлов + `.classpath/.project` в AppTests). Апстрим добавил nova в 13.4.0
(`378037ad3c`) и **удалил в 13.4.5** (`8c19460266`, D по всем этим путям,
twidget/nova → nova-safe). В backup (слой 13.2.2) nova нет вообще.
Ручной мердж восстановил upstream-удалённые файлы (видимо, из промежуточного
13.4.4-redo стейта). Ссылок на них нет: ни в одном CMakeLists (result/upstream/backup)
нет `nova`, в коде упоминания — только `twidget-bridge/seccomp` про nova-safe.
Функционально безвредно; кандидат на удаление отдельным решением владельца.
Не чинилось этим аудитом (не BROKEN).

### RESULT == BACKUP (3) — [OK]

`GcmPushListenerService.java`, `customtabs/CustomTabsService.java`,
`customtabs/CustomTabsSessionToken.java`: контент = backup-кастом, апстрим
между 13.2.2 и 13.4.6 эти файлы не менял (блоб `21f7` == `4a07`); разница
только в file mode (755 в результате против 644 в backup). Безвредно.

### RESULT == UPSTREAM (52) — смешанная категория, разбор по файлам

Реальные потери форк-кастома (→ BROKEN, исправлены, см. ниже):

| Файл | Что потеряно |
|---|---|
| `jni/tgnet/ConnectionSocket.cpp` | NekoX-поддержка IPv6 MTProto-прокси: `isProxyIpv6` + `socket(AF_INET6)` при IPv6-прокси, `socketAddress6` family/port до коннекта, ветка в `onHostNameResolved` (27+/4−) |
| `src/main/res/xml/provider_paths.xml` | 5 форк-путей: `cache-logs`, `cache-media`, `files-media`, `files-update`, `cache_root` |
| `src/main/res/xml/auth.xml` | `accountType=nu.gpu.nagramxturbo`, иконки `ic_launcher_turbo` (результат: `org.telegram.messenger`!) |
| `src/main/res/xml/contacts.xml` | mimeType `vnd.nu.gpu.nagramxturbo.*`, иконки (результат: `org.telegram.*`) |
| `src/main/res/xml/auth_menu.xml` | `targetPackage=nu.gpu.nagramxturbo`, `@string/SettingsNax/AccountSettingsNax` |
| `src/main/res/xml/sync_contacts.xml` | `accountType=nu.gpu.nagramxturbo` |
| `src/main/res/xml/automotive_app_desc.xml` | `<uses name="media"/>` |
| `res/values-ar|es|ko|pt-rBR/strings.xml` | `AppName=Nagram X Turbo` + 17 переводов `RoundVideo*` |
| `res/values-de|it|nl/strings.xml` | `AppName=Nagram X Turbo` (в результате «Telegram») |
| `.gitignore` | форк-записи: `*.so`, `*.aar`, `TMessagesProj/release/`, `temp/`, `.vscode`… (секретные `*.jks/*.keystore` сохранены) |

Достижимость (не только existence):

- **provider_paths → BROKEN runtime**: `ApkDownloader.getDestFile()` пишет APK в
  `files/update/<md5>.apk`; `BlockingUpdateView`/`UpdateAppAlertDialog.onSuccess` →
  `ApplicationLoader.openApkInstall` → `FileProvider.getUriForFile(...)` без
  `<files-path path="update/">` бросает `IllegalArgumentException`, ловится catch →
  `return false` — самообновление по URL молча не открывает установщик.
- **auth-кластер → BROKEN рассинхрон**: манифест результата декларирует
  `ContactsSyncAdapterService` с форк-mimeType (`AndroidManifest.xml:619,678`),
  а `auth.xml/sync_contacts.xml` вернулись к апстримному `org.telegram.messenger` —
  система зарегистрирует аутентификатор под accountType настоящего Telegram;
  контакты через адаптер не сматчатся с манифестом.
- **ConnectionSocket → BROKEN** для IPv6-прокси: в результате proxy-ветка создаёт
  `socket(AF_INET)` ДО определения IPv6 (флаг `ipv6=true` выставляется позже,
  сокет уже IPv4) → connect на `sockaddr_in6` через IPv4-сокет = EINVAL.

Инструментальные/косметические (дельта backup = форматирование, режим, снимок):

- `jni.c` (пробелы), `customtabs/*` AIDL-стабы ×9 (только mode 755→644),
  `widget_*`/`shortcut_*` layout ×9 (пробелы/переносы), `list_selector_ex.xml`,
  `chats_widget_info.xml`, `auth` нет (см. выше),
- `raw/fire_on|fire_off|gigagroup_convert|linkbroken.json`: backup-дельта —
  pretty-print; канонический JSON backup == upstream == base побайтово по семантике
  (проверено `json.loads` равенством),
- `countries.txt`: backup-дельта = CRLF→LF нормализация (+1 строка;
  `git diff --ignore-cr-at-eol` = 1 строка),
- `strings.xml` локалей de/it/nl — только AppName (см. BROKEN выше),
- `gradlew`: backup = старый bash-враппер, результат = современный апстримный —
  [OK умышленно],
- `TMessagesProj_Modules/webrtc/{AndroidVideoDecoder,Predicate}.java`:
  отсутствуют в base и backup, результат == upstream (добавлены апстримом) — [OK],
- `LICENSE`: backup = GPLv3, результат = апстримный GPLv2 — [SUSPECT] юридический
  текст форка потерян; решение владельца, не чинилось.
- buildSrc `TelegramBuildPlugin.kt` (include `strings_*.xml`) и
  `GenerateLocalizationUtilsJavaTask.kt` (dedup по базовому языку): результат =
  upstream-версии. Проверка достижимости: ни одна локаль в результате не имеет
  `strings_*.xml` без `strings.xml` (21→19+2 ru/uk апстримных), теги генерируются
  из имён директорий — набор тегов не меняется. [OK/no-effect], отмечено.

Сплаш-кластер (косметика, [SUSPECT], не чинилось — семантика на новой
сплаш-системе апстрима неочевидна):

- `values/integers.xml`: `splash_screen_duration` 500 (форк) → 450 (результат)
- `values-night/colors.xml`: потерян `SplashBackground #202124`
- `values-night/styles.xml`: форк убирал `windowSplashScreenAnimatedIcon`
- `values-v31/styles.xml`: форк комментировал animated icon (`@mipmap/ic_launcher`)

### BOTH DIFFER (34) — частичные порты, ручной разбор

Всё проверено по missing-lines (bak/up против result). Итог: **BROKEN не найдено**,
все отклонения — адаптации под новые API апстрима или переписанные форк-механизмы:

- `AndroidManifest.xml` (custom 124/125): потеряна одна строка
  `android:label="@string/NagramX"`; в результате лейбл приложения литеральный
  «Nagram X Turbo» (AndroidManifest.xml:114) — согласовано с коммитом мерджа. [OK]
- `TLRPC.java`: кастомные поля сохранены (`translatedMessage //custom` :59972,
  `ayuDeleted //custom` :59975; пользователи в MessageObject/NekoDelegateFragment
  на месте). Потеряны только импорты OSM/Gson и два `if (BuildConfig.DEBUG)` гарда. [OK]
- `InstantCameraView2.java`: старая строка `session.setCameraFacing(...)` заменена
  новым upstream API (`requestedFacing` + `setInitialFacing`, маркер `[CAMERA-FACING]`
  на месте). [OK]
- `VoIPFloatingLayout.java`: строка рендерера адаптирована под новый
  `org.telegram.messenger.voip.render.TextureViewRenderer` + `setSnapFillSuppressed`
  (форк CallVideoFit портирован в апстримный рендерер). [OK]
- `ChatInputViewsContainer.java`: upstream `voiceRimDrawer != null && drawInputBackground`
  → результат без `&& drawInputBackground`, но с датированным комментарием
  «user 12-08: on the iOS bar… rim light must live on». Умышленная адаптация под iOS-бар. [OK]
- `TelegramStringsTask.kt`: результат — не апстрим и не backup, а переработанная
  форк-адаптация (`FORK_STRINGS_FILES = strings_na/nax/neko/turbo.xml` + per-file
  обработка; backup-вариант с `sortedTags/unionFiles/NagramX`-exclusions заменён).
  Ключа `NagramX` в res результата нет (лейбл литеральный) — exclusion не нужна. [OK]
- `TelegramBuildAppPlugin.kt`: апстримный гард `variant.buildType != "release"` в
  результате расширен (`flavors.isNotEmpty() && ...`), `single { minApi }` адаптирован. [OK]
- Fork-only файлы (нет в upstream/base; SIDE_MISSING в скане): `tw/nekomimi/**`
  (CloudSettingsHelper, EmojiHelper, BaseNekoSettingsActivity, TurboSettingsActivity,
  BlurAndGlassCell, BookmarkManagerActivity, NekoDelegateFragment, preview-cells,
  AlertUtil, DnsFactory), `CallVideoFitHelper.kt` — диффы bak→res точечные
  (2–50 строк), API-адаптации под 13.4.6. [OK]
- `NewsActivity.java` / `voip/render/TextureViewRenderer.java` (новые в апстриме):
  результат — третья версия = апстрим + форк-адаптации (`addTab(..., null, ...)` под
  форк NewsTabsView; `isSnapFillSuppressed` в рендерере). [OK]
- `OSMDroidMapsProvider.java`: `setRotation(int→float)` под новый API. [OK]
- `DocumentSelectActivity.java`, `QrActivity.java`: адаптации под GalleryStore. [OK]
- `tg_keep.xml`: дельты нет по сути (форматирование). [OK]
- Субмодули twidget/widget-sandbox: пины результата `21f54c13` / `8cc07581` не равны
  ни апстриму (`fc24c4eb`/`e4601ae1`), ни backup (`4769d72c`/`c498cefd`).
  `git submodule update --init` в этом ворктрее их успешно поднял:
  `twidget@21f54c13 (remotes/origin/bot-profile)`, `widget-sandbox@8cc07581 (v0.6.5-25-…)`
  — реальные форк-коммиты на форк-ветках/тегах. [OK умышленно], отклонение от пинов
  апстрима зафиксировано только здесь.

### Конфликтные 77 файлов (62 отличаются от expected) — разрешение по ханкам

Метод: для каждого конфликт-блока expected сверены строки UP/BACK стороны с
результатом (BOTH/UP/BAK/PARTIAL/NEITHER). NEITHER везде оказался ручной
адаптацией (новая строка = апстримный API + форк-условие), а не выбросом.

Ключевые проверки (зоны):

- **voice/audio**: `VoIPService` UP-блок (92 строки bak-лямбды) — это старый
  апстримный код (есть в base `21f7:3131`), апстрим отрефакторил в
  `OpusDred.forGroupCall` → UP корректен. `NativeInstance` + `Instance.cpp`:
  сигнатуры смерджены (`...dredReceiveEnabled, short customBitrate)`), вызов
  передаёт `(short) NekoConfig.customAudioBitrate.Int()`, комментарий
  `// NekoX: Custom Audio Bitrate` на месте. [OK]
- **input**: `ChatActivityEnterView` 34 ханка: `hideAiButtonInInputField` +
  `richDraftActive` + upstream dictation — комбинированная строка на месте;
  `blurBounds`+`drawBlurRect` (старый форк-blur) заменён upstream blur3
  (`BlurredBackgroundDrawableViewFactory`) — миграция на новый blur-слой. [OK]
- **камера**: `InstantCameraView`/`Camera2Session`/`BlurredLinearLayout` удалены
  апстримом между 13.2.2 и 13.4.6 (нет в `4a07`), результат следует апстриму;
  преемники — `InstantCameraView2/Base`, `CameraSessionWrapper`, blur3.
  Поля `bigCameraForRound/useCamera2Force/isUsingCamera2/roundCamera16to9` в
  backup потреблялись только удалёнными файлами и DebugSettings — в результате
  потребителей нет (grep пуст), `RoundVideoSettingsActivity` на месте. [OK]
- **нотификации**: `NotificationCenter` — `beforeAudioDidSent` на месте;
  `albumsDidLoad` удалён вместе со всем механизмом (апстримный GalleryStore-рефактор):
  в backup были пост/обзерверы, в результате 0 ссылок — согласованно. [OK]
- **прочее**: `MessagesController` — `HiddenChatsHelper.isInvisibleDialog` адаптирован
  в новый цикл с `kept`-логикой апстрима (3 сайта как в backup), `hiddenByLoadedDate`
  catch-up на месте (21200/21337), premium-гейт `updateEmojiStatus` переработан
  апстримом с сохранением форк `LocalPremiumStatusHelper`. `ChatEditActivity`:
  `config.starrefConnectAllowed.get()` + форк `hasAdminRights`. `CallLogActivity`:
  `hasVisibleBottomNavigationBar && !showCallsTab && !newsFeedAllowed()` — обе стороны;
  `showItemOptions()` форка сохранён. `PeerColorActivity`: premium-гейты → `isPremiumOrLocal()`.
  `Theme.java`: `PatternsLoader` — старый апстримный класс (есть в base), удалён
  апстримом, все форк-потребители в результате отсутствуют согласованно. [OK]
- **build**: `TMessagesProj/build.gradle` — результат: `compileSdk = 37` (форк),
  media3 1.11.1 из included build; апстримные `file('jni/twidget/*')`,
  `libsrtp/sframe` в `sourceSets` отсутствуют — проверяется сборкой.
  `CMakeLists.txt`: результат вместо апстримного `add_library(cpufeatures)`
  использует `#include(AndroidNdkModules)` + `android_ndk_import_module_cpufeatures()`
  (backup-стиль; в backup этот блок был закомментирован ровно наоборот) — [SUSPECT]
  до результата сборки. `settings.gradle`: апстримный included-build media3 +
  форк-исключения, `rootProject.name="NagramX"` форка не сохранён (косметика). [OK]
  Корневой `build.gradle`: гибрид апстримного buildscript + форк `subprojects`
  (compileSdk 37); форк-хак namespace для media3 отсутствует — при новом
  included-build логике апстрима не нужен (проверяется сборкой). [OK]
  `.gitmodules`: только URL media → форк `temporaryna/media`. [OK]
  `gradle-wrapper.*`, `voip`-cpp прочие: UP/BAK по смыслу, расхождений не выявлено.

## Скан (а): форк-маркеры backup → результат

- Файлы пакетов `tw/nekomimi` (180), `xyz/nextalone` (19), `com/radolyn` (27):
  **поштучно те же в backup и результате, потерь файлов 0**.
- `SharedConfig` bak-only поля: `bigCameraForRound`, `useCamera2Force`,
  `isUsingCamera2`, `roundCamera16to9`, `useNewBlur`, `fastWallpaperDisabled`.
  Первые четыре потреблялись только удалёнными апстримом камерой/Camera2 -
  потребителей в результате нет. `useNewBlur`: заменён upstream blur3-гейтингом
  (`LiteMode.FLAG_CHAT_BLUR`, `canBlurChat()`, `photoViewerBlur`);
  `BlurAndGlassCell` в TurboSettings адаптирован под новые API — миграция,
  а не потеря; `SizeNotifierFrameLayout` в результате без blur-интерфейса,
  `BaseCell` больше не реализует `IViewWithInvalidateCallback` (интерфейс
  вынесен апстримом в отдельный файл; потребители — ProfileGalleryBlurView и др.).
  `fastWallpaperDisabled` — потребители только DebugSettings/ProfileActivity
  debug-пункты в backup; debug-only потеря. [SUSPECT-minor, debug]
- Кастомные поля TLRPC (`translatedMessage`, `ayuDeleted`) на месте.

## Скан (б): мёртвые гейты — новых от мерджа НЕТ

Все найденные в результате `if (false &&` / `if (true ||` / `if (true) return`
атрибутированы по деревьям (base/upstream/backup/result) и `git log -S`:

- Pre-existing в backup (форк): `LoginActivity:3025,3106`, `TranslateController:432,2015`,
  `ChatActivityEnterView:17347 (hide gift button)`, `CaptchaController:39`,
  `DialogsSearchAdapter:1151`, `TranslateButton:123`, `DataSettingsActivity:187`,
  `ProfileActivity:9637`, `ReactionsLayoutInBubble:228`, `ExternalActionActivity:80`,
  `PhotoViewer:16989`.
- Upstream-оригиналы (все деревья): `MessageSeenView ×3`, `StickersActivity:392`,
  `ChatActivity:49658`.
- Внесены апстримом между 13.2.2 и 13.4.6: `CallLogActivity:1062`
  (`git log -S` → upstream `b96d8643b0` «update to 13.3.0»),
  `ChatActivityEnterView:2811`, `VoiceLive/VoiceFieldOverlay:2159` (файл новый в апстриме).
- **Гейтов, появившихся именно в результате мерджа: 0.**

## Скан (в): upstream-строки без причины в delta

Чистые расхождения expected↔факт с result==upstream разобраны выше полностью:
функционально значимые потери апстрима не выявлены (потери — только форк-кастомы
из таблицы BROKEN). В конфликтных файлах upstream-стороны при разрешении
проверены по ханкам — NEITHER-блоки суть адаптации, не выбросы.
Отдельно: `SettingsActivity` GramEarnings — в результате адаптирован
(`StarsController`-вызов с переменной `c`), не потерян.

## BROKEN — исправлено на ветке `fix/13.4.6-replay-losses`

Коммит от `redo/tg-13.4.6-clean` restoring expected-блобов (15 файлов,
каждый diff expected→факт сверен как ровно форк-дельта):

1. `TMessagesProj/jni/tgnet/ConnectionSocket.cpp` — IPv6-прокси NekoX
2. `TMessagesProj/src/main/res/xml/provider_paths.xml` — 5 форк-путей (files-update и др.)
3. `TMessagesProj/src/main/res/xml/auth.xml` — accountType/иконки форка
4. `TMessagesProj/src/main/res/xml/contacts.xml` — mimeType/иконки форка
5. `TMessagesProj/src/main/res/xml/auth_menu.xml` — targetPackage/строки форка
6. `TMessagesProj/src/main/res/xml/sync_contacts.xml` — accountType форка
7. `TMessagesProj/src/main/res/xml/automotive_app_desc.xml` — `<uses name="media"/>`
8. `res/values-ar/strings.xml`, `values-es`, `values-ko`, `values-pt-rBR` — AppName + RoundVideo*-переводы (17 строк)
9. `res/values-de|it|nl/strings.xml` — AppName «Nagram X Turbo»
10. `.gitignore` — форк-записи артефактов/секретов

Сборка: `./gradlew TMessagesProj:assembleDebug` — **BUILD SUCCESSFUL in 20m 47s**
(APK `NagramXTurbo-v13.4.6-…-debug.apk` собран; нативная часть с восстановленным
`ConnectionSocket.cpp` и результатным CMake-стилем cpufeatures скомпилировалась).
`google-services.json`, `local.properties`, keystore восстановлены локально из
основного чекаута/`backup-secrets-20261209/`, в коммит не входят (gitignored).

## Open Questions (не чинилось)

1. **nova prebuild** в результате (7 файлов, апстрим удалил в 13.4.5, в backup нет,
   ссылок нет) — удалить из результата? Решение владельца.
2. **LICENSE**: результат GPLv2 (апстрим), backup — GPLv3. Какая лицензия у форка?
3. **CMakeLists cpufeatures**: результат на `android_ndk_import_module_cpufeatures()`,
   апстрим и backup-13.2.2 — на `add_library(cpufeatures …)`. Если сборка красная —
   это корень; если зелёная — оставить как есть.
4. **Сплаш-кластер** (4 файла, см. выше) — возвращать ли форк-твики на новой
   сплаш-системе апстрима 13.4.6?
5. **Debug-only потери**: `fastWallpaperDisabled` (+ debug-пункты), camera2-force
   тумблеры — нужны ли на новом CameraX/Wrapper-стеке?
6. **twidget-пины** результата расходятся с апстримом — зафиксированы как
   осознанные форк-пины (`bot-profile` ветка); нужен ли апдейт до апстримных?

## Урок (сырой пакет судье уроков)

- tid: nagram-97 merge replay audit; стадия: code-review/verify апстрим-мерджа 13.4.6.
- Что случилось: ручной мердж `4d0ccb15c5` в целом качественный (конфликты разрешены
  адаптациями, форк-файлы сохранены 1:1, мёртвых гейтов мердж не внёс), но слой
  апстрим-идентичности в res/xml и локалях местами взят апстримным целиком
  (auth/provider_paths/AppName в локалях), а один нативный форк-патч
  (ConnectionSocket IPv6-прокси) потерян выбором upstream-версии файла.
- Evidence: тройной replay (merge-tree --merge-base=21f7d109da, expected 5bc66777),
  классификации выше; буквальный merge-base 11.2.3 непригоден из-за squashed-импортов.
- Предложение (на формулировку судье): при ручном апстрим-мердже res/xml идентичности
  (auth/contacts/provider_paths) и локали AppName сверять отдельным чеклистом —
  авто-мердж их берёт чисто, и потому провал виден только при replay-сравнении,
  а глазами в диффе тонет.
