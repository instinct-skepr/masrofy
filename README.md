# مصروفي — Masrofy

A native Android expense app (Kotlin + Jetpack Compose) built around a daily spending
allowance: you enter your salary and your recurring items once, and the app tells you how much
you may spend today and how much is actually left after the items still due this month.

Masrofy is Arabic-first (RTL) and light on resources: no web runtime, no bundled fonts, no
heavy assets. The release APK is under 2 MB.

## What it does

- **Daily allowance.** Two numbers on the home screen: what you may spend today, and what is
  really left after the flexible items still due. It recalculates as the month goes on.
- **Recurring items with a mode.** Every item is either محجوز (reserved — taken out of the
  month up front) or اختياري (flexible — counted only when you confirm it). Nothing is
  deducted silently.
- **Wallets.** Cash, e-wallet, bank account, card, savings, or a custom wallet. Transfers
  between wallets are first-class. A wallet can be excluded from the daily maths (savings).
- **Quick add.** A floating bubble over other apps opens the add sheet without leaving what
  you were doing: amount, category, wallet, note.
- **Reports.** Last 7 days, a calendar of what is due this month, and per-category totals.
- **Reminders and calendar.** Optional recurring reminders and Google Calendar sync of due
  dates.
- **Import / export.** The whole dataset as JSON.

## Build

Requirements:

- JDK 17
- Gradle **9.9.4** (the project has no wrapper checked in; install Gradle 9.9.4 or run it from
  a local install)
- Android SDK with **compileSdk 37** and build-tools 37.0.0 (`minSdk 26`, `targetSdk 34`)
- `local.properties` with your `sdk.dir`

```bash
gradle assembleRelease     # release APK (R8, resource shrinking)
gradle assembleDebug       # debug build
gradle testDebugUnitTest   # unit tests + the screenshot renderer
```

The release APK lands in `app/build/outputs/apk/release/`.

### Signing

The keystore is **not** in this repository. To produce a signed release, provide the signing
values through `gradle.properties` or environment variables:

```properties
MASROFY_STORE_FILE=/absolute/path/to/your.jks
MASROFY_STORE_PASSWORD=...
MASROFY_KEY_ALIAS=...
MASROFY_KEY_PASSWORD=...
```

Without them `assembleRelease` still builds, just unsigned.

## Tests

`gradle testDebugUnitTest` runs the engine, ledger and recurring-schedule tests, plus
`ScreenshotTest`, a Robolectric renderer that draws the four screens to PNG files under
`/downloads/` so the layout can be inspected without a device. The screenshot test writes to an
absolute path, so on another machine adjust that path first.

## Project layout

```
app/src/main/java/me/skepr/masrofy/
  data/      models, JSON store, ledger
  engine/    the allowance engine (pure Kotlin, unit tested)
  money/     money parsing and formatting
  notify/    reminders and due-date scheduling
  calendar/  Google Calendar sync
  overlay/   the floating bubble service (TYPE_APPLICATION_OVERLAY)
  ui/        Compose screens, theme, shared components
app/src/test/java/me/skepr/masrofy/   unit tests and the screenshot renderer
```

## Notes

- The floating bubble needs the "display over other apps" permission; the app asks for it on
  first run and the feature is optional.
- The bubble's window uses absolute `Gravity.TOP or Gravity.LEFT`, so its position math is the
  same on RTL and LTR devices.
- The app draws no custom fonts: it uses the system font.

## Version

**2.6.0** (versionCode 16)
