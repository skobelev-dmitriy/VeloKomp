<div align="center">

# 🚲 VeloKomp

**Велокомпьютер для Android, который каждый день просит всего +1%.**

Без аккаунта, без рекламы, без облака. APK 2,4 МБ.

[**Скачать APK 1.3**](https://github.com/skobelev-dmitriy/VeloKomp/releases/latest) · [Что нового](CHANGELOG.md) · [Кейс на kadra-ai.ru](https://kadra-ai.ru/keysy/velokomp) · [Telegram](https://t.me/skobelev_muine)

![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![License: MIT](https://img.shields.io/badge/license-MIT-e3cfa0)

<img src="docs/velokomp-1.jpg" alt="VeloKomp: главный экран, итог заезда и запись" width="100%">

</div>

## Идея: +1% в день

Большие цели пугают, маленькие работают. VeloKomp не требует «проехать 50 км». Он берёт вашу прошлую поездку и ставит цель на сегодня — на 1% больше. Проехали — серия растёт, приложение хвалит голосом, завтра цель снова чуть выше.

13,0 км сегодня → 13,1 км завтра → … Через месяц это уже заметно, а через полгода — другой уровень.

## Возможности

- 🎯 **Цель на день +1%** к прошлой поездке и прогресс-бар на главном экране
- 🔥 **Серия дней** подряд и неделя в виде столбиков
- ⏸️ **Автопауза** на светофорах: чистое время отдельно от общего
- 🗺️ **Живая карта во время заезда** и маршрут в итоге: OpenStreetMap (osmdroid), без ключей и аккаунтов Google. Тайлы кешируются, твоя дорога работает и без интернета
- 🌙 **Тёмная карта** для тёмных тем: море синее, суша тёмная, трек ярче всего
- 🗣️ **Похвала голосом** через встроенный синтез речи Android
- 📊 Скорость, дистанция, средняя и максимальная, темп на км, график скорости
- 📤 **Поделиться** карточкой заезда: маршрут на карте и цифры
- 📅 **История по дням**: итог дня и каждый заезд отдельно
- 💾 **Автосохранение** во время заезда: ничего не потеряется, даже если Android закроет приложение
- 🟢 **Виджет «Старт/Стоп»** на рабочем столе — запуск записи одной кнопкой
- 🎨 **5 тем**: Песок, Латте, Лайм, Океан, Закат
- 🔒 Данные только на телефоне. Нет аккаунта, рекламы и трекеров

## Скриншоты

<p align="center">
  <img src="docs/velokomp-2.jpg" alt="Итог заезда: +1% взят, маршрут на карте" width="32%">
  &nbsp;
  <img src="docs/velokomp-3.jpg" alt="Запись заезда: скорость и график" width="32%">
</p>

## Установка

1. Скачайте APK последней версии из [Releases](https://github.com/skobelev-dmitriy/VeloKomp/releases/latest). Новая версия ставится поверх старой, заезды сохраняются.
2. Разрешите установку из этого источника.
3. Дайте доступ к геопозиции (нужен для скорости и маршрута) и к уведомлениям (запись идёт в фоне).

Нужен Android 10 (API 29) или новее.

## Сборка

Требуется JDK 17 и Android SDK 36 (проще всего — Android Studio).

```bash
git clone https://github.com/skobelev-dmitriy/VeloKomp.git
cd VeloKomp
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Release-сборка подписывается ключом из `keystore/keystore.properties` (в репозиторий не входит). Без него соберите debug-версию или положите свой ключ:

```properties
# keystore/keystore.properties
storeFile=../keystore/your-key.jks
storePassword=...
keyAlias=...
keyPassword=...
```

## Стек

Kotlin · Jetpack Compose · Material 3 · Foreground Service (location) · osmdroid · TextToSpeech · App Widget. Без Firebase и Google Play Services.

## Как это сделано

VeloKomp собран за один день вместе с Claude: от идеи до подписанного APK. Подробности — в [кейсе на kadra-ai.ru](https://kadra-ai.ru/keysy/velokomp).

## Автор

**Дмитрий Скобелев** — мобильная разработка с 2012 года, сейчас — студия [Kadra AI](https://kadra-ai.ru): сайты, GEO, AI-агенты, боты, CRM и мобильные приложения.

Telegram: [@skobelev_muine](https://t.me/skobelev_muine) · [LinkedIn](https://www.linkedin.com/in/skobelevdmitriy)

## Лицензия

[MIT](LICENSE)

---

### English

**VeloKomp** is a tiny (2.3 MB) Android bike computer built around one idea: ride **+1% more** than last time. Daily goal, streaks, auto-pause, route on an OpenStreetMap map, voice praise, a Start/Stop home-screen widget and 5 themes. No account, no ads, no cloud — your data stays on the phone. Android 10+. Kotlin + Jetpack Compose. [Download APK](https://github.com/skobelev-dmitriy/VeloKomp/releases/latest) · MIT license.
