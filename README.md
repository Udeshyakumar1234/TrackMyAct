# TrackMyAct Standard 1.1.0

TrackMyAct is an Android app for tracking productive app usage, daily habits and
health metrics, with a Wear OS companion. Build the phone and watch apps from
this source, or install the 1.1.0 APK directly over Standard 1.0.0. The package
is `com.example.habit` and the Room schema stays at version 1. Keep the ignored
`.local-debug.keystore` private for future Standard updates. Prebuilt APKs are
not committed to this repository.

## Screenshots

<table>
  <tr>
    <td align="center"><img src="screenshots/today.png" width="220" alt="Today tab" /><br /><sub><b>Today</b></sub></td>
    <td align="center"><img src="screenshots/health.png" width="220" alt="Health tab" /><br /><sub><b>Health</b></sub></td>
    <td align="center"><img src="screenshots/apps.png" width="220" alt="Apps tab" /><br /><sub><b>Apps</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/monthly-overview.png" width="220" alt="Daily activity monthly overview" /><br /><sub><b>Daily activity — monthly overview</b></sub></td>
    <td align="center"><img src="screenshots/modes-nfc.png" width="220" alt="Modes tab with NFC tag writing" /><br /><sub><b>Modes &amp; NFC</b></sub></td>
    <td align="center"><img src="screenshots/settings.png" width="220" alt="Settings tab" /><br /><sub><b>Settings</b></sub></td>
  </tr>
</table>

## Build and run

### Prerequisites

- JDK 17
- Android SDK with **platform 37**, **build-tools 36.0.0** and **platform-tools**
- A phone on Android 9 (API 28) or newer, and a Wear OS watch on API 30 or newer

The repository ships the Gradle wrapper (9.3.1, Android Gradle Plugin 9.1.1), so
you do not need a separate Gradle install. The first build downloads
dependencies from Google Maven and Maven Central.

### Build from the command line

```sh
git clone https://github.com/Udeshyakumar1234/TrackMyAct.git
cd TrackMyAct

# Point Gradle at your Android SDK. Either export ANDROID_HOME...
export ANDROID_HOME="$HOME/Android/Sdk"
# ...or create an untracked local.properties with: sdk.dir=/path/to/Android/Sdk
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/36.0.0:$PATH"

# Optional: verify the bundled help text
python3 tools/sync_help.py --check

# Build the phone and watch debug apps and run the JVM unit tests
./gradlew --max-workers=2 :app:testDebugUnitTest :app:assembleDebug :wear:assembleDebug
```

Build outputs:

| Artifact | Path |
|---|---|
| Phone APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Watch APK | `wear/build/outputs/apk/debug/wear-debug.apk` |
| Test report | `app/build/reports/tests/testDebugUnitTest/index.html` |

You can also open the project folder in Android Studio and run the `app` and
`wear` configurations on connected devices.

### Install on devices

Enable USB debugging on the phone. For the watch, enable Wireless debugging in
Developer options. Then:

```sh
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb -s WATCH_SERIAL install -r wear/build/outputs/apk/debug/wear-debug.apk
```

Never install the watch APK on the phone or the phone APK on the watch — both
use the application ID `com.example.habit`.

### Signing

Both debug builds use the default Android debug keystore unless a
`.local-debug.keystore` file exists in the project root (it is ignored by git).
The phone and watch apps must be signed with the same certificate to talk to
each other. Self-built APKs will not install as an update over the release APKs,
which are signed with the maintainer's private key — uninstall the release
build first, or build with the same keystore. The full owner guide, data model
and verification matrix are in [Complete_Details.md](Complete_Details.md).

## Standard 1.1.0 · Phone

- Apps → Paused now offers History, Resume and Delete. Confirming Delete removes local time, linked goals and progress. Journal entries become personal. Android can supply recent usage again if you re-add the app.
- Settings → Appearance includes four display modes, dynamic color plus twelve accents, three text sizes, ring motion, three heatmap sizes, cell shape and reset. Roomy is the new default.
- The Wear companion stays at 1.0.0. No watch reinstall is required.

## Standard 1.0.0

- Phone and Wear OS are separate installs on paired devices. Both use the same signing key and application ID. Never install the watch build on the phone.
- Open the phone first and create a daily habit. On the Galaxy Watch, open TrackMyAct and tap Sync. Manual goals support check-off and amount changes. Other sources show progress. Add the progress tile and a ranged-value complication from the watch's pickers.
- The phone is authoritative. Wear sends live messages plus persistent DataItems. The current implementation uses absolute amounts and event timestamps. Real paired delivery, offline catch-up, the tile and complication still require device verification.
- Settings → Help & Q&A includes 38 searchable guides with examples. Both launchers use the provided Assets PNG.
- [Complete_Details.md](Complete_Details.md) contains the full owner guide, build environment, source map, sync contract, data model, release instructions, limitations and verification matrix. Run `python3 tools/sync_help.py` after editing help.md.
- Build both with `./gradlew --max-workers=2 :app:testDebugUnitTest :app:assembleDebug :wear:assembleDebug`. The current release passed 54 JVM tests. The historical notes below describe earlier releases.

## Standard 0.9.0

- Open **Today → Journal**. Select a date and choose **+ Entry**. You can record a personal entry or link one to a habit. The mood map shows the most recent entry for each day. Earlier entries remain searchable.
- Search across notes, habit names, dates and mood names. Combine words with spaces and narrow by mood or favorites. The star saves an entire date, even without an entry. Favorites are included in JSON backups.
- Activity indicators on Today and Health use animated circles. Each completed ring gets a glow and a bright tip. Completing all three adds a center check.
- Modes summarizes focus time against combined targets. Settings groups progress, controls, data and appearance. The journal moved out of Settings.
- Changes include Journal, JournalIndex, Insights, Backup, TrackerDao, AppsScreen, Overview, ActivityCalendar, HealthScreen, DailyCards, Modes and NudgeSettings. JournalSearchTest covers multi-word matches and combined filters.
- Device checks for the owner include favorite persistence, different moods on one day, search filters, ring animation and mode controls.

## Standard 0.8.0

- **Today** is the normal launch page. The top card counts completed daily goals across active habits, including linked apps and modes. Tap the activity summary, productive time or focus time to open the corresponding tab. Manual and health check-ins remain below.
- **Health** has two date controls. Tap the central Today or date button for the compact picker. Tap the top-right calendar for the full month. Select a heart to inspect a day, then tap its summary to open Health on that date. The header arrows move between months. Future dates are disabled.
- The three hearts show steps, distance and active calories. A highlighted date meets all three current display goals. The denominator includes every elapsed calendar day through today. Totals include only recorded values in the displayed month. Goals remain editable from the daily activity card.
- **Apps** shows target-weighted progress, the last seven days in minutes and per-app progress cards. Tap the chart or an app to open monthly totals and history. Manage opens the app picker. Paused apps retain their history.
- Changes span ActivityCalendar in core and UI, DailyCards, HealthScreen, Overview, AppsScreen, AppDashboard, AppPicker, Insights, navigation and version labels. ActivityCalendarTest covers alignment, leap days, missing metrics and month boundaries. Device checks are reserved for the owner.

## Standard 0.7.0

### T14 • Optional pickup detection

Enable notifications and the Pickup switch on a mode card. You can still start and stop with NFC or the buttons. The foreground service listens to the accelerometer only for a running mode with pickup enabled. NFC cannot detect removal from a tag.

The detector uses one-second windows of acceleration magnitude. Variance of at least 0.16 (m/s²)² counts as motion. A quiet window or a sensor gap above 500 ms interrupts the run. More than 25 continuous seconds ends the session at the beginning of motion. The notification offers Undo until a newer session starts. A brief lift or holding the phone still will usually leave the session running. Vehicle motion and vibration can cause false positives. Android may prevent background starts or pause sensor delivery while asleep. Reopening the app reconciles the session.

### T15 • Daily habits and tools

- **Today → Daily habits → + Add** creates a checkbox or daily count. Give related habits a common group name. Check the box to reach the target or clear the day. Use +1 for counts.
- **Settings → Insights & streaks** shows strength, streak, freezes, weekday averages and a two-habit comparison. Strength starts at zero and uses T02’s 0.08 smoothing factor. The Pearson result needs 30 shared readings in the latest 90 days and an absolute value over 0.4.
- **Rest & vacation** applies across habits. A freeze is earned for each seven consecutive completed due days, capped at three. A missed past due day spends a freeze and preserves the streak length. Today stays open. Scores recalculate from saved ratios and current rest rules, so changing the schedule or importing old data can change past streaks.
- **Journal** saves a note and mood for a habit and selected day. Search by note, habit, mood or date. **Reviews** covers Sunday-first weeks, months and years. Total counts completed habit-days. Best day uses summed ratios. Improvement compares the preceding equal-length period. Reviews use recorded progress independently of streak protection.
- **Group goals** uses the minimum member ratio for ALL, the mean of the best N ratios for ANY_N and the normalized weighted average for WEIGHTED. Each member enters on its creation date. Missing progress contributes zero. The health dashboard still shows the T09 average of measured readings.
- **Widgets & quick actions** lets you choose a manual habit for the Quick Settings tile, launcher shortcuts and a notification toggle. Add TrackMyAct habits through the launcher widget picker, then choose each instance’s view in Settings. Available views are Today with streaks, single habit, streak, day ring, week strip, 12-week heatmap and group. Tap manual rows for a check-in. Automatic rows open the app.
- **Automation** generates, rotates or disables a private token on demand. Send a package-targeted broadcast to com.example.habit with action com.example.habit.action.LOG and extras habitId, amount and token. Amount sets the manual habit’s absolute value for today. IDs are listed in Settings. Keep the token out of logs and shared links.
- **Backup & restore** exports daily progress CSV or a full Room JSON snapshot with appearance, protection and group options. Pick a writable folder to schedule daily JSON files via WorkManager. Android may delay jobs. Files contain sensitive plaintext. Keep them private. Restore replaces local records after confirmation, disables the automation token and leaves Android permissions, folder access, widgets and reminder configuration device-specific. Only restore trusted JSON. CSV is for analysis.
- **Appearance** offers system dynamic color, Jade, Ocean, Iris, Rose, Amber, Slate and an AMOLED black base.
- **Share & import** sends a compressed setup link with the current definition only. Open a trackmyact://setup/ link or paste it and review before importing. The scan button launches a compatible external ZXing scanner for a QR containing the link. A camera app can also open the link. TrackMyAct does not require camera access. App goals require the source app to be installed. Imported modes default to manual or tag control.

### T14 and T15 implementation and checks
 
Standard 0.7.0 passed 48 JVM unit tests and 10 nonvisual Android tests. Visual checks were skipped. Physical sensor behavior, notification delivery, home-screen controls, scanner compatibility and scheduled folder writes still need device checks.

- T14 changes Motion.kt, MotionService.kt, ModeRepository.kt, FocusNotifications.kt, Modes.kt, TrackerDao.kt and AndroidManifest.xml. PickupTest.kt covers stationary samples, interrupted motion and sustained movement. DatabaseTest.kt covers midnight and repeated Undo.
- T15 adds core/progress/Extras.kt, extras/{Habits,Insights,Actions,Widgets,Backup,Appearance,Share}.kt and res/xml/tracker_widget.xml. Wiring includes MainActivity, TrackMyAct, TrackerTheme, HealthScreen, AppsScreen, NudgeSettings, the manifest and app/build.gradle.kts. ExtrasTest.kt covers protection, scoring, correlations, group rules and review totals. DatabaseTest.kt checks manual progress, setup isolation, backup round trips and rollback.
- Run nonvisual Android tests with `adb shell am instrument -w -e dataOnly true com.example.habit.test/com.example.habit.DatabaseRunner`. The dataOnly filter skips the four screenshot methods.
- On the Vivo, leave an opted-in mode on a desk for an hour, briefly lift it, then walk with it for over 25 seconds. Check the backdated end, Undo, the original clock and service shutdown. Repeat with the screen locked. Check permission denial and normal manual modes too.
- Test quick check-ins with a disposable manual habit. Compare Today, widget and tile after toggles. Verify missing or wrong tokens do nothing. Test backup restore on an isolated installation first. Confirm the scheduled file, journal, group rules, streaks and imported setup have the expected data.

## Standard 0.6.0

### T12 • NFC tags

1. Open **Modes → + New**. Enter a name, daily target and check-in interval in minutes.
2. Enable NFC in Vivo Settings. Choose **Write NFC tag** on the mode card. Writing replaces the tag contents. Use a spare writable, NDEF-formatted NTAG213 or NTAG215. Metal surfaces require on-metal tags.
3. Choose **Write tag** and hold the tag still at the phone’s NFC antenna. Remove it before closing the dialog. The NDEF URI is `focus://mode/<modeUuid>`. It identifies a mode stored in this installation. No session history is written to the tag.
4. With the phone unlocked, tap to start, tap again to stop, or tap another mode to switch. Consecutive reads of the same mode within two seconds are ignored. If a tag is unknown, write it again with a mode from this installation.

### T13 • Sessions and history

- Use **Start** and **Stop** without NFC. Allow notifications for a live session clock and the “Still studying?” check-in. The default daily goal is 60 minutes and the check-in defaults to 120 minutes.
- The check-in leaves the session open. Android can defer the existing 20-minute background work. Opening the app or using **Refresh** also checks the session. The progress cards show a snapshot, and Android runs the live notification clock.
- Each session uses its starting time zone. The next check after midnight divides the session at local midnight. The clock and average session length count the continuous session across midnight. The list shows individual daily portions.
- Tap the mode ring to open the rolling week, yearly heatmap, best day, average session length, hourly distribution and session list. Tap a heatmap day to filter the list. Each mode creates a MODE_TIME habit. DayProgress stores milliseconds and the target snapshot. Remaining time is calculated from these values.
- Closing the app leaves the start time in Room. On reopening, elapsed time includes time while the app was closed.

### Files and verification

- T12 changes AndroidManifest.xml, NfcPayload.kt, ModeTapActivity.kt and TagWriter.kt. NfcTest.kt covers URI validation and debounce.
- T13 changes Focus.kt, ModeRepository.kt, TrackerDao.kt, FocusNotifications.kt, UsageSyncWorker.kt, MainActivity.kt and Modes.kt. ModeTest.kt covers transitions, midnight and time-of-day totals. DatabaseTest.kt exercises Room transitions, unknown IDs, daily progress and midnight continuity. Build and displayed versions are in app/build.gradle.kts and NudgeSettings.kt.
- On the Vivo, test two modes manually, then with tags. Check the app-closed launch, repeated reads, an unknown tag and screen lock behavior. Check elapsed time after reopening and rebooting, midnight continuity, notification permission denial and a short check-in interval.

## Standard 0.5.0

- **T08** — In Today or Health, choose **Health habits → + Add**. Set the source, target and group. Workout counts can filter by type and minimum duration. Bedtime and wake goals use the longest sleep ending on the selected day, with a strict cutoff. Bedtime compares times from noon through the following morning. The saved sleep zone applies to both ends of a session.
- New habits use up to 365 days of locally saved readings. Tap a habit to override a day, restore automatic tracking, archive it or set a target starting tomorrow. The dashboard display goals are independent. A day without readings can show **No data** until the next sync.
- **T09** — Personal bests cover all locally saved history. Longest run includes treadmill runs with distance. Most sleep uses the daily total including naps. Each group heatmap averages active health habits with recorded progress, including overrides and zeroes. Missing readings stay unshaded. Tap a trend date or heatmap cell in metric details to inspect the day.
- **T10** — After screen-off, foreground events are ignored until the display becomes interactive or the device shuts down.
- **T11** — Tap **Productive** for the combined heatmap, weekly bars and monthly time across currently enabled apps. The percentages use recorded daily targets. Total time includes minutes beyond the goal.

### Changed files and checks

- T08 uses AutoGoal, AutoRepository, HealthReader, HealthRepository, TrackerDao, AutoHabits, MainActivity and AppsScreen. AutoGoalTest covers sleep timing, session filters and target history. DatabaseTest checks sync, manual overrides, restoration and target snapshots.
- T09 uses HealthScreen, DailyCards, Trends, Highlights and TrackerDao. DatabaseTest checks recorded steps and group readings. The dashboard screenshot tests load synthetic health history.
- T10 uses UsageEventParser, UsageRepository and UsageTest, including a new screen-off and reboot case.
- T11 uses AppsScreen and AppDashboard. Existing AppSummaryTest covers target weighting. The version is updated in app/build.gradle.kts and NudgeSettings.

## Health dashboard

- Tap a day in the Sunday-first week strip, use the arrows to move by week, or tap the date to jump to another day.
- The three rings show steps, active calories and distance. Tap **Goals** to edit the display targets. They start at 8,000 steps, 300 kcal, 5,000 metres, 480 minutes of sleep and 30 minutes of exercise. These are customizable display defaults. The app does not infer goals from Samsung Health.
- Tap a measurement, Sleep, Heart rate or Workouts to open its trend. Switch among 7, 30 and 90 days. Tap the chart and then the date row to see that day. An outlined dot means a missing measurement. Recorded zeros count in averages.
- The 53-week grid uses five levels, relative to the current display goal. Heart rate is reported as a daily average with no goal. Editing display goals leaves Room records unchanged.
- Tap the refresh icon to sync immediately. The sliders icon opens **Health Connect & history** for permissions, background sync and imports.
- The dashboard uses HealthOverview, TrackerDao, HealthScreen, DailyCards, Trends, ImportedHealth and the shared navigation icons in Symbol. The Android dashboard screenshot tests use isolated synthetic data. Test data is excluded from the app APK.

## Samsung Health via Health Connect

1. In Samsung Health, open **Settings → Health Connect**. Allow Samsung Health to write the categories you want. Pull down on the Samsung Health home screen to refresh the watch.
2. In TrackMyAct, open **Health → Grant read access**. Choose steps, distance, active calories, sleep, workouts and heart rate as desired. TrackMyAct requests no health write permissions.
3. Tap the refresh icon for today and yesterday. Tap the date to view a saved day. Open the sliders icon and use **Import last 30 days** for older dates. **Allow 365 days of history** appears when the provider supports it. After granting access, start the 365-day import.
4. Optional background access enables hourly WorkManager sync. With foreground access only, keep TrackMyAct open during imports. Cancel or interrupt an import and use **Resume import** to continue. If the provider throttles requests, retry later.

Health Connect can include data from other authorized sources. Review source priorities in Health Connect if totals differ from Samsung Health. No account, cloud upload or direct watch connection is used by TrackMyAct.

### T06 and T07

- MainActivity, the manifest, HealthConnectGateway, HealthSetup and ui/health implement read access, rationale, feature checks and offline day details.
- HealthReader, HealthRepository, HealthWorkers, HealthRules and TrackerDao handle paginated reads, aggregate totals, per-session summaries and 30-day checkpoints. Health Connect provides offsets for session dates. Missing offsets default to the current device zone.
- Daily sleep combines Health Connect duration aggregates over non-overlapping windows ending on the wake date, including naps. Workout values cover each exercise interval. Displayed data is read from Room.
- Normal sync uses changes tokens and refreshes today and yesterday. Expired tokens or deletions without a known date can require a recheck of saved dates. Empty responses and revoked permissions retain existing snapshots. This is an offline history, so removing a record from the source may leave the previously imported session visible.
- HealthSetupTest, HealthRulesTest and HealthReaderTest use local synthetic data. DatabaseTest includes an Android-only duplicate import and partial permission check.
- On the Vivo, grant some permissions, confirm only the selected categories populate, then grant the rest and import again. Compare five dates against Samsung Health including a night and nap. Sync twice, cancel and resume history, and remove read access to confirm the saved data remains visible. Confirm hourly updates with background access enabled.

## Productive apps

Open Today, tap **Open usage access**, and enable the installed variant. Return to **Choose apps**,
search for a launcher app, check it, enter 1–1,440 minutes and save. A new app defaults to 30 minutes.
Today and Apps show progress. Tap a row for history. Paused histories remain under Apps.
In Settings, an optional daily reminder checks measured progress at the first sync after the chosen time.

## T10 accuracy fix in 0.2.1

- UsageEventParser and UsageRepository now combine overlapping foreground activity intervals
  inside one package. A delayed stop for a previous screen no longer ends the editor session.
  Android events identify screens by class when available. If Android omits the class or
  lifecycle events, the exact interval may be impossible to reconstruct.
- MainActivity and UsageSyncWorker separate foreground catch-up from scheduled work.
  Reopening the app and pressing Refresh each initiate an immediate event query on an IO thread.
  AppsScreen displays when that check finished using the query cutoff time. Usage totals
  still come from Room. Progress caps at 100% while recorded duration continues accumulating.
  AppSummary and AppDashboard show seconds for partial minutes.
- UsageTest covers a five-minute editor session, overlapping screens and midnight replay.
  DatabaseTest checks that two minutes completes the goal and that all five minutes survive
  repeat syncs. AppSummaryTest checks sub-minute display and rounding.
- **Vivo retest** — Note the current Notes total, fully close TrackMyAct, switch from the
  notes list to an editor, keep the screen on for five minutes and reopen TrackMyAct.
  Compare the increase with the phone's usage display. Tap Refresh and check that the
  timestamp changes without adding the same session twice. Only today and yesterday
  can be corrected from events Android still retains.

## Implementation and assumptions

- **T02** — `core/time`, `core/progress` and DomainTest. Times are epoch milliseconds with exclusive ends.
  A nonpositive target yields zero except for clean quit days. Streak input lists due days since creation.
  An unfinished today stays open. Freezes preserve length without adding a completion. Strength uses 0–100.
- **T10** — `data/usage`, TrackerDao, manifest and UsageTest. WorkManager requests sync on resume, every
  20 minutes and around 00:02. Android may defer background work. Only today and yesterday can change.
  A preceding day of events supplies carry-in context. Foreground intervals are per package, so concurrent
  apps can both count. The app remembers local zone transitions it observes. The first sync assumes the
  current zone for events before installation. App habit values and target snapshots are milliseconds.
- **T03** — HeatmapGrid, HeatmapView, HeatmapTest and Android screenshot tests. The last 53 Sunday-first
  columns end today. Five levels round to the nearest quarter. Outlines mean no measurement. A thin dark
  or light border indicates actual completion. Tap a cell for exact progress.
- **T11** — `ui/apps`, `core/apps`, UsageRepository, UsageNudge, MainActivity and AppSummaryTest.
  Daily group progress weights each measured app by target minutes and caps its contribution at its target.
  The dashboard shows seven rolling days and the current calendar month. Changing a goal takes effect
  tomorrow. Unchecking pauses updates and keeps history. Re-enabling can refresh today and yesterday.
  Permission loss stops data collection. The optional notification only checks enabled apps below 50%.

## Build and verify

Use JDK 17, SDK platform 37, Build Tools 36.0.0 and platform-tools. Set ANDROID_HOME or sdk.dir in local.properties.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.example.habit.test/com.example.habit.DatabaseRunner
adb exec-out run-as com.example.habit cat files/heatmap-light.png > light.png
adb exec-out run-as com.example.habit cat files/heatmap-dark.png > dark.png
```

Instrumented tests use isolated Room databases and generate screenshots from a synthetic year.

## Vivo checks

1. **T02** — Compare an overnight session across midnight. Check that previous days stay put after travel.
2. **T10** — Use a selected app for ten minutes with a two-minute screen lock midway. Compare foreground
   time to Digital Wellbeing. Refresh twice and check for duplicate time. Revoke Usage access, reopen,
   and verify the recovery card and stored history. Restore access. Check background updates after reboot.
3. **T03** — In light and dark mode, scroll back, then tap empty, partial and complete days.
   Confirm Sunday alignment and the dates, times, targets and percentages in the sheet.
4. **T11** — Set two goals of different lengths, exceed one, and check the group and app cards.
   Edit one goal and confirm today's saved target is unchanged. Pause and resume an app.
   Enable a reminder and verify a notification only for measured apps below half.
   On Funtouch OS allow autostart and background power use if scheduled refreshes are delayed.

5. **T08** — Override today’s steps, sync twice, verify the manual value, then restore automatic tracking. Edit the target and compare today and tomorrow.
6. **T09** — Import a year, check the group heatmap and bests offline, then open a workout and sleep day. Measure the 300 ms rendering target on the Vivo with a populated database.
