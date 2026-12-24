# TrackMyAct | Owner and engineering handbook

**Standard phone 1.1.0 (13) · Wear 1.0.0 (12) · Room schema 1**

This file describes the implemented app, its operational limits and how to extend it. It also contains the complete text shipped in Settings → Help & Q&A. For a new session, read the [build spec](AGENTS.md%20Personal%20Habit%20%26%20Focus%20Tracker%20%28Agent%20Build%20Spec%29.md) and the current owner request. The spec includes planned work. Check the implementation map before assuming a requested feature exists.

| If you need to… | Start here |
|---|---|
| Install or upgrade safely | [Installation](#installation) |
| Learn the app | [Start here](#start-here), [Habits](#habits), [Health](#health), [Apps](#apps), [Modes](#modes) |
| Understand saved data | [Journal](#journal), [Insights](#insights), [Backup and sharing](#backup--sharing) |
| Set up the watch | [Watch](#watch), [Sync protocol](#sync-protocol) |
| Find a class or check feature coverage | [Implementation map](#implementation-map) |
| Change persistence | [Data contracts](#data-contracts) |
| Produce an update | [Build and release](#build-and-release) |
| Diagnose failures | [Troubleshooting](#troubleshooting) |
| Plan a safe change | [Maintenance recipes](#maintenance-recipes), [Verification matrix](#verification-matrix) |

## Installation

The owner uses Standard on a Vivo X70 Pro with Android 14 and a separate Health Connect app. The companion targets a Galaxy Watch 8. Keep compatibility with the framework provider too. The phone app remains usable alone. No account, app-specific backend or analytics service is required. Google Play services handles paired-device transport.

1. Before upgrading an existing phone, open Settings → Backup & restore. Export JSON to a trusted location outside app-private storage. Keep this file private. CSV cannot recreate the database.
2. Install the Standard phone APK (the local `dist/` folder is not committed to this repository) over the old Standard installation, keeping its data. Do not uninstall as an update workaround. The previous phone build 1.0.0 has code 12. The database remains at version 1.
3. Pair the watch through its normal setup. Install the Wear APK on the watch separately. Sideloading the phone package alone does not install the watch package. For a developer installation use the serial-specific commands below. Never install both APKs on the same device. They use the same package ID.
4. Open the phone app once. Add one disposable daily count goal. Open the watch app and tap Sync. Verify both directions before relying on offline check-ins. The phone can use Health Connect independently of this companion.
5. Check launcher icons on each device yourself. Some launchers cache icons. Both modules use a lossless copy of the supplied 192×192 PNG. The monochrome notification glyph is intentionally separate.

The owner has requested Standard builds only and personally handles visual and physical device verification. Avoid screenshots, UI inspection, emulator visual tests, physical installs or changes to a paired device unless requested. Building and JVM tests do not install an app.

# User guide

The following section is generated from [help.md](app/src/main/assets/help.md). Edit that file first. The maintenance sections below the end marker are hand-written.

<!-- HELP-BEGIN -->

## Start here
### How do I set up my first day?
1. Start on Today. Open Daily habits → + Add. Give the habit a short action name, enter a daily count and choose a group name.
2. Use Health for imported measurements, Apps for time spent in selected apps and Modes for a session you deliberately start. Each source supplies its own goals. You can use them independently.
3. At the end of the day, open Journal to record how it went. Settings → Reviews compares days once you have history.
> Try Read with a count of 1 and Water with a count of 6. Put both in Daily. Complete Read and add three Water check-ins. One of your two goals is complete.
### Which permission do I actually need?
Manual habits, the journal and saved history work without health or usage access. Grant Health Connect read access for the measurements you want. Allow Usage access for app time. Enable notifications for reminders, focus clocks and pickup Undo. Turn on NFC only if using tags.
If Android stops asking, open phone Settings → Apps → TrackMyAct → Notifications or Permissions. Usage access and Health Connect have separate system control screens. On Vivo, check autostart and background power settings if work is consistently delayed.
> You can use a reading timer with no Health Connect connection. A separate Notes app time goal needs Usage access.
### What do the home cards mean?
The top count compares completed goals with active habits. The ring here counts completed goals. Partial progress is visible on the individual cards. Tap Daily activity to open Health, Productive apps for screen time or Focus modes for timers. The gear opens Settings.
The activity rings are separate display targets. They can fill even if you have never created an automatic habit. Only linked habits contribute to the home goal count.
> With one completed goal and two half-complete goals, Today shows 1 of 3. Finishing either of the others raises that to 2 of 3.
## Habits
### How do I count, finish or undo a habit?
Choose a target of 1 for a simple yes or no. For a larger target, tap +1 each time you do the activity. Checking the box fills the goal immediately. Unchecking a completed box clears the entire day's amount.
Use the same group name when creating related habits. Reusing a group lets you set a combined goal under Settings. Choose the count carefully because the daily card currently offers check-ins, not a manual goal editor.
> If you have logged 3 of 5 pages, +1 records 4. The checkbox jumps to 5. Unchecking returns to zero.
### How do I choose between a habit, an app and a mode?
A daily habit counts repetitions. An app goal credits Android foreground time in a selected package. A mode measures elapsed time from Start to Stop, including screen-off time unless pickup ends it. A health habit reads measurements already stored on the phone.
> For studying from paper, start Study mode. For ten minutes inside a language app, track the app. Creating both produces two independent goals, even if their times overlap.
### What do the heatmap shades mean?
Rows represent weekdays, starting with Sunday. Scroll horizontally for older weeks. An outline indicates a missing reading. A recorded zero and an absent reading are different. Five levels round progress to quarter steps. Full shading can appear near 100 percent, so check the completion indicator or open the date.
> A 15-minute result against 30 minutes earns half shading. Forty minutes earns full credit while preserving the actual duration.
## Health
### How do I connect Samsung Health and my watch?
1. Sync the Galaxy Watch with Samsung Health on your phone. In Samsung Health settings, find Health Connect and permit writing the categories you want to share.
2. In TrackMyAct → Health, choose Grant read access. If already connected, open the sliders and choose Allow more categories. Follow the phone's Health Connect settings or provider update prompt.
3. Tap sync in Health. Check the selected date and the sync status. TrackMyAct reads Health Connect and does not write corrections back to Samsung Health.
> For steps but no sleep, first confirm sleep exists in Health Connect for the wake date. Check Samsung Health write permission and TrackMyAct sleep read permission separately.
### How do I import older days or resume an import?
Open Health → sliders → Health Connect & history. Start the available recent import. If the provider supports history permission, choose Allow 365 days of history, grant permission and start the longer import. Granting access by itself does not create historical records.
Keep TrackMyAct open during foreground-only imports. Allow background sync if offered. Progress counts dates checked, including empty dates. Resume interrupted work. If the provider limits requests, wait before retrying.
> A 30-day import with seven days of watch use can finish with only seven populated days. A longer import cannot recover records Samsung Health never shared.
### Why do the numbers differ between apps?
Check that the watch finished syncing, the correct categories are present and both apps are showing the same local date. Review Health Connect source priorities if the phone and watch both supply steps. Sync again after the upstream records arrive.
TrackMyAct uses active calories, distance and steps for the rings. Workout minutes come from recorded sessions. General movement without a workout can increase steps without creating a workout.
> For a late Sunday run, check the workout start date. Overnight sleep appears on the date you wake up.
### How do I read the circles and both calendars?
Tap Goals or the large circles to change display goals. The outer ring tracks steps, the middle distance, and the inner active calories. Filled circles have a bright tip. All three completed together show a check.
Tap the central Today or date button for a compact picker. Tap the calendar at top right for the monthly overview. Use arrows to change months, select a day and tap its summary to open that date. Future dates are unavailable.
> On the 12th, four days with all three goals met show 4/12. Missing days still count toward elapsed days. Totals use recorded values. Changing display targets recalculates calendar shading.
### How do I inspect sleep, workouts, heart rate and bests?
Open a metric and switch between 7, 30 and 90 days. Tap a point and the date row for detail, or select a day in the goal heatmap. Averages use recorded days, including recorded zeroes. Heart rate has no completion goal.
Sleep details show available stages and bed and wake times. Workouts can include duration, distance, pace, calories and average heart rate. Missing details depend on the source. Tap a personal best to open its date. Longest run uses distance including treadmill runs. Most sleep uses the daily total including naps.
> If the stage bar is absent but total sleep is present, check whether the upstream provider shared stage records. A missing stage is not a measured zero.
### How do automatic health habits work?
Open Today or Health → Health habits → + Add. Choose steps, distance in metres, active calories, sleep minutes, workout count or a time cutoff. Enter the target, label and group. Saved readings for up to a year can populate the habit.
For workout count, select a type or Any workout and set minimum minutes per session. For sleep cutoffs the longest session ending that day supplies the time. Before is strict. Bedtime treats times after midnight as following the prior evening.
> A goal of two walks of at least 15 minutes counts 15 and 24 minutes, but excludes a 12-minute walk and a 30-minute bike ride. Bed before 23:00 fails at exactly 23:00.
### How do I correct just one day?
Select the date on Health and tap the habit. Override this day saves the corrected value and protects it from sync. Restore automatic value returns to the available reading. Edit future target starts tomorrow. Archive habit hides it and retains history.
A habit override changes its progress only. It leaves the source measurement and display rings alone. Health group maps average active health habits with readings. Group goals in Settings use a separate rule.
> Correct a missing 5,000-step check-in by entering 5000. When the watch syncs later, restore automatic tracking for that date.
## Apps
### How do I measure productive screen time?
Open Apps → Open usage access and allow TrackMyAct. Choose Manage or + Add. Search by label or package, check each app, enter 1–1,440 minutes and save. A target is a minimum goal. It does not block the app.
Open Apps again after using the chosen app. Refresh to request a recount. Tap an individual card to inspect monthly totals, weekly bars and daily history. Uncheck an app in Manage to pause it. Its history stays under Paused. Target edits start tomorrow.
> Set Notes to 2 minutes and write for 5. Expect approximately 5 minutes tracked with the goal capped at 100 percent. The extra 3 minutes still contribute to total time.
### How do I resume or delete a paused app?
Open Apps → Paused. History opens recorded days. Resume re-enables the same goal and keeps its existing history. If asked, restore Usage access.
Delete → Delete history permanently removes the app goal, saved time and progress from TrackMyAct. Linked journal entries become Personal. Android usage records, the installed app and previous backups are unaffected. If you add the app again, Android can provide today and yesterday again.
> Pause Reader during a break and resume it next week to keep your streak history. Choose Delete only if you want to clear that history.
### Why is screen time missing or different from Digital Wellbeing?
The app reconstructs foreground sessions from Android events. Screen-off closes sessions. Overlapping activities in one package count once. Different visible packages can overlap. Android and vendor summaries can count differently.
Confirm access and package selection. Unlock the phone after reboot, then reopen TrackMyAct and refresh. WorkManager requests periodic work around every 20 minutes and shortly after midnight. Android can defer these jobs. Only today and yesterday are recomputed.
> Try ten minutes with a two-minute lock midway. Compare roughly eight unlocked minutes and refresh twice. A repeated refresh should not double the total.
### How do group progress and reminders work?
Tap Productive time to open the group dashboard. Each measured app contributes up to its target minutes. Divide credited minutes by the sum of recorded targets. The total time figure includes time beyond the goal.
Settings → Daily app reminder lets you choose a time. Allow notifications. The first eligible sync after that time checks enabled measured apps below half their goals. Change the time or turn it off there.
> With goals of 10 and 30 minutes and usage of 20 and 15, the group earns 25/40 or 62.5 percent. Total time is 35 minutes. Exactly half does not trigger a below-half reminder.
## Modes
### How do I start a focus session and review it?
Modes → + New asks for a name, daily goal and check-in interval in minutes. Start begins a session. Stop closes it. Starting another mode switches immediately. The notification clock uses the saved start. Refresh updates the card. A check-in asks whether you are still studying and leaves the session running.
Tap the ring for a seven-day summary, year heatmap, best day, average session and time-of-day distribution. Select a heatmap day to filter sessions. Show all days clears the filter. Sessions survive closing the app and are reconciled on reopening.
> Studying from 23:30 to 00:15 gives 30 minutes to the first date and 15 to the next in the starting zone. The continuous session counts once for average length.
### How do I write and use an NFC tag?
Enable NFC and choose Write NFC tag on the mode. Use a spare writable NDEF-formatted NTAG213 or NTAG215. Writing replaces its contents. Choose an on-metal tag for metal surfaces. Press Write tag, hold still near the antenna, and remove after success before closing.
Tap to start and tap again to stop. A different mode switches sessions. Consecutive reads of the same ID within two seconds are ignored. Unlock the phone if locked reads fail. Unknown tags need rewriting for this installation. Keep tags private.
> Put Study on the desk and Practice on the piano. Tapping Practice while Study runs ends Study first. A read-only or undersized tag must be replaced.
### What ends a session automatically and how do I undo it?
Allow notifications and enable Pickup on the mode. A foreground service measures accelerometer variation. More than 25 seconds of continuous motion ends the session at the start of movement. Tap Undo in the notification before starting another session.
NFC cannot sense removal. A brief lift may do nothing. A vibrating desk or vehicle can cause a false stop. Battery restrictions and sleeping sensors may interrupt detection. Use manual Stop when precision matters.
> Start walking at 16:10. If sustained movement is detected later, the saved end should be around 16:10. Undo reopens the original session.
## Journal
### How do I record a mood without a habit?
Open Today → Journal. Select a calendar date, then + Entry. Leave Personal selected or choose an active habit. Choose a face from 1 Awful through 5 Great. Type an optional note, then Save. The calendar uses the last entry saved for that date. Earlier entries remain in the list.
Select an earlier date to backfill. Use Today to return. The Selected day chip restricts the list. Toggle it off to see other dates.
> Save Okay in the morning and Great in the evening. The day shows Great. Both check-ins remain available under that date.
### How do I find a note or favorite day?
Tap the star on an entry or Save beside a calendar date. A favorite covers the whole date and can exist without an entry. Tap the star again to remove it. Use Favorites to find saved dates. Tap a saved date chip to reopen that date.
Search accepts multiple words in any order across note text, habit names, mood labels and dates. Try a date in YYYY-MM-DD format. Search resets the day filter. Use the mood menu to narrow matches. Clear the search and return to All moods to see the map.
> Search reading great December, then enable Favorites. A starred December day with a Great entry linked to Reading matches. Stars are included in JSON backups.
## Insights
### How do streaks, freezes and strength work?
Open Settings → Insights & streaks and choose a habit. A completed due day adds one to the streak. Each seven consecutive completed due days earns a freeze, up to three. A missed past due day automatically uses one if available and keeps the streak length unchanged. A miss resets the run toward the next freeze. Today can remain unfinished.
Strength is a rolling score from 0 to 100. Each included day moves it 8 percent of the distance toward that day's percentage. Recorded partial days count. Missing past due days contribute zero. An empty current day is skipped.
> Seven completed days earn one freeze. Missing day eight spends it and leaves a streak of seven. Strength can fall even when a freeze protects the streak.
### How do I schedule rest or vacation?
In Settings → Rest & vacation, select weekdays to skip. For a trip enter both dates as YYYY-MM-DD and save. Both endpoints are included. Clear vacation to remove the range. These choices apply across habits and recalculate protection from saved data.
Recorded amounts are retained. Reviews and goal charts can still show activity on skipped days. Rest dates do not consume freezes or earn extra streak days.
> If Sunday is a rest day, completing Saturday and Monday keeps a two-day streak across Sunday.
### What do weekday averages and correlations tell me?
Insights shows the average ratio on each weekday with recorded data. Choose a different second habit to compare daily ratios over the latest 90 days. The app needs at least 30 shared dates, variation in both series and absolute Pearson r above 0.4. Missing readings are excluded.
A positive value means progress tended to rise together. A negative value means one tended to be higher when the other was lower. Correlation, not causation. A blank result can simply mean one habit was always complete.
> Compare Sleep and Study. A result of +0.65 describes the shared days. It cannot establish that changing sleep will cause the study goal to improve.
### How do I read a weekly, monthly or annual review?
Settings → Reviews opens the current week. The selector changes between week, month and year. Use Previous and Next to browse. Weeks begin Sunday. The current period ends today.
Goals met counts completed habit-days. Best streak measures consecutive completed dates for one habit inside the selected period. Best day uses the largest sum of ratios. Biggest improvement compares summed progress against the preceding equal number of days. It can reflect a newly created goal.
> Completing two habits on five dates gives ten goals met. A January 1–10 review compares those ten days with December 22–31.
### How do I combine several habits into one group goal?
Use the same group name when creating daily or automatic health habits. Open Settings → Group goals. ALL uses the lowest ratio. ANY_N uses the average of the best N ratios. Adjust Required habits with the buttons. WEIGHTED uses relative weights from 1 to 100 per member.
A missing due reading contributes zero. The group's streak uses its combined completion and protection rules. Health's separate summary includes only health habits with readings.
> With progress of 100, 50 and 0 percent, ALL gives 0 and ANY_N with two gives 75. Weights of 2, 1 and 1 give 62.5 percent.
## Shortcuts
### How do I set up all seven home widgets?
Long-press an empty area of the phone home screen. Open Widgets and add TrackMyAct habits. Then open Settings → Widgets & quick actions. Find the widget number, select its view and choose a habit or group when prompted. Add more instances for different views.
Today lists habits and streaks. Single habit shows one goal. Streak counts days. Day ring shows completion. Week strip shows the latest seven days. The 12-week heatmap shows Sunday-first weeks. Group shows its ratio and members. Resize for more space.
> Put Water in a day ring and Reading in a streak widget. Tap a manual habit row to toggle today's goal. Automatic rows open the app. If a new widget is absent from Settings, reopen the page.
### How do the Quick Settings tile, shortcuts and notification work?
In Widgets & quick actions choose a manual habit. Edit the Android Quick Settings panel and drag the TrackMyAct tile into it. Tap to toggle. Unlock if requested. Long-press the launcher icon for the habit shortcut or Focus modes.
Allow notifications, then choose Pin notification action. Use Toggle today in the notification or Remove notification in Settings. Repin after changing the selected habit. These toggles fill or clear the whole amount.
> For a one-time daily reading check, use a tile. For six individual repetitions, use +1 on Today instead of a toggle.
### How do I connect a trusted automation app?
Open Settings → Automation. Generate a token. Copy the numeric ID beside a manual habit. In your trusted automation tool create a broadcast targeting package com.example.habit with action com.example.habit.action.LOG. Supply habitId, amount and token. Use the exact spelling.
Amount sets the absolute value for today. A missing or incorrect token, invalid amount or automatic habit is rejected. Keep the token out of shared profiles and logs. Replace it to invalidate the previous value, or disable automation.
> For habitId 12, amount 3 and your private token, a six-count goal becomes half complete. Sending 3 again leaves it at three. Use the actual ID from your phone.
### How can I change colors or use AMOLED black?
Open Settings → Appearance. Choose System, Light, Dark or AMOLED. Choose Dynamic for system colors or pick one of twelve accent colors. Change text size and switch activity ring animation on or off. Reset appearance returns to system defaults without removing tracking data.
> Try Ocean with AMOLED and Large text. Switch to System to follow the phone’s light and dark schedule.
### How do I make the heatmap easier to read?
Go to Settings → Appearance → Heatmap spacing. Choose Compact, Roomy or Large. Toggle Rounded cells to change their shape. The sample shows example values only.
Health, Apps and Modes share this spacing. Swipe horizontally to explore older weeks. The weekday names stay in view.
> Choose Large for larger tap targets. Compact fits more weeks across a small screen.
## Backup & sharing
### How do I make a backup and read my progress in a spreadsheet?
Settings → Backup & restore → Export JSON opens the system file picker. Choose a private writable location. Wait for Done. JSON contains the Room records and selected preferences, including journal entries, favorites and health information. Files are unencrypted.
Export daily progress CSV creates a spreadsheet-friendly table. It includes date, ID, name, numeric value, target, ratio and flags. Values use each source's stored units. App and mode durations are milliseconds. CSV cannot restore the app.
> A duration of 1,800,000 ms equals 30 minutes. Divide that column by 60,000 only for duration sources that use milliseconds.
### How do I schedule and verify daily backups?
Choose daily backup folder and grant access to a private directory. WorkManager requests a daily file. Timing varies with power and storage availability. Check the latest filename and status after the first day. Keep a separate copy before reinstalling.
Change the folder if access expires or the storage device changes. Stop daily backups cancels future work. Existing files remain in the selected folder. Manage older copies yourself.
> If you see Backup failed, check free space and reselect the folder. Try a manual JSON export to confirm the provider is writable.
### What happens when I restore or change phones?
Export your current installation first. Stop running sessions and let the watch sync. Open Restore JSON and choose a trusted TrackMyAct backup. Read the replacement warning. Confirm only if you want to replace all local records. This is a replacement, not a merge.
Afterward check several dates, favorite days and modes. Reconnect Health Connect, Usage access, notifications and backup storage as needed. Reconfigure widgets and reminders. Generate a new automation token. A saved open session can resume from the stored start, so review it.
> A Monday backup restored on Friday replaces Tuesday through Friday's local changes. Save Friday separately before proceeding.
### How do I share a setup without sharing history?
Settings → Share & import → choose a habit → Share setup link. Review the name before sending. The compressed link contains definition fields such as name, type, target and source configuration. It excludes notes, historical readings and automation tokens. Compression is not encryption.
Open the link in TrackMyAct or paste it into Share & import. Review the habit and confirm Import habit. For a QR containing the link, use Scan a setup QR with a compatible external scanner or use a camera and paste the link. The app shares a link and does not generate QR images.
> Send a Reading count of 10. The recipient starts with their own data. An app goal needs the same launchable package installed. An imported mode gets a new tag ID. An imported health habit can populate from the recipient's existing readings.
## Watch
### How do I pair and install the Galaxy Watch companion?
Pair the watch and phone normally. Install the phone APK on the phone and the Wear APK on the watch. These are separate installations. Both must use the same package and signing key. Open the phone app, add a manual habit and open TrackMyAct on the watch. Tap Sync.
The watch relies on the paired phone and Google Play services for the Data Layer. The companion does not read Samsung Health directly. Keep the phone's Health Connect sharing enabled for health goals.
> Create Water with a goal of 6 on Today. Look for Water in the watch list. If it is missing, open both apps and retry Sync after pairing finishes.
### What can I change on the watch?
Scroll Today. Tap the circle to fill a manual goal and its check to reset it. For targets greater than one, use minus and plus for single steps. Automatic health, app and mode goals show progress only. Use the phone to change their source settings.
Pending means your local amount has not yet been confirmed by a newer phone reading. The completion count includes pending wrist changes. Watch check-ins are absolute amounts. Avoid editing the same goal on both devices while disconnected.
> At 2 of 6, press plus twice to reach 4. The circle fills to 6. The check resets to 0. Reopen Today on the phone to confirm.
### Where are the watch tile and complication?
Use the watch's tile picker to add TrackMyAct. The tile shows completed goals over total active habits. Tap its content to open the list. For the watch face, edit a compatible progress or ranged-value complication slot and select TrackMyAct.
A face without a compatible slot may hide this provider. The face controls how it draws the ring. Both surfaces use cached data. Open the app and tap Sync if they look stale.
> Three complete goals out of five show 3/5. A half-finished goal does not count as complete.
### What if my watch was out of range?
The watch keeps a local snapshot and queues check-ins through the Data Layer. Reconnect the devices and open both apps. Tap Sync. Compare the same date and habit on the phone. When edits collide on the same day, the newer timestamp wins. Keep automatic date and time enabled on both devices.
Connected indicates a reachable node. A phone app with a different signature can still prevent delivery. Check both installations and Google Play services. Avoid clearing app data or uninstalling while changes are pending.
> Mark Reading while offline. After reconnecting, look for a completed Reading row on the phone. A check-in made before midnight belongs to its original date.

<!-- HELP-END -->

# Engineering reference

## Phone 1.1.0 maintenance notes

AppsScreen routes Resume through updateApps and Delete through removePaused. The latter holds the sync mutex and uses a transaction. A conditional delete first verifies the package is paused. Only that package’s usage rows, linked APP_USAGE habits and progress are deleted. Notes are reassigned to Personal. Existing exported backups are unchanged. The original event stream belongs to Android and can repopulate recent dates if the owner re-adds the app.

Appearance uses LocalStyle and the extras preferences displayMode, palette, textScale, cells, roundCells and motion. The old amoled boolean is honored when displayMode is absent. Preserve integer option order for backups. HeatmapView uses 21, 28 or 36 dp pitches with 4, 6 or 8 dp gaps. HeatmapGrid.hit rejects gaps, pinned labels and future dates. The Wear app and wire format are unchanged. For this phone-only release copy the phone APK alone and keep the existing Wear artifact. The two-module packaging example below is for the original paired release.

## Implementation map

All phone paths below are relative to [the phone source root](app/src/main/java/com/example/habit). The watch root is [wear/src/main/java/com/example/habit/watch](wear/src/main/java/com/example/habit/watch). Kotlin sources are under java by convention. The project has two application modules and one shared root plugin declaration. There is no server or separate domain module.

| Spec | Main files | Contract and scope |
|---|---|---|
| T01 | TrackMyAct.kt, MainActivity.kt, data/db, ui/common/TrackerTheme.kt | Hilt application and Room singleton, navigation, Material 3. Today is normal entry. Focus intents can start on Modes. |
| T02 | core/time/DayBoundary.kt, core/progress/Progress.kt | Local-day slicing, ratios, initial streak engine, strength update. T15's score adds earned freezes and schedule exclusions. |
| T03 | core/heatmap/HeatmapGrid.kt, ui/common/HeatmapView.kt | Sunday-first, 53 columns, quantization, scroll and hit testing. A rolled year can include leading padding. |
| T04 partial | extras/Habits.kt, extras/Insights.kt, ui/apps/AppsScreen.kt | Daily boolean/count creation, check-off, +1 and groups. Generic duration creation, quit tracking, custom frequencies, drag reorder, long-press amount editing and a complete generic history editor are still open. Imported duration definitions have limited support. |
| T05 open | system/UsageNudge.kt, extras/Actions.kt, data/modes/FocusNotifications.kt | Existing app nudge, quick actions and session alerts are independent. Exact per-habit alarms, three reminder slots, snooze and reboot rescheduling from T05 remain separate work. |
| T06–07 | data/health/HealthConnectGateway.kt, HealthSetup.kt, HealthReader.kt, HealthRepository.kt, HealthWorkers.kt, HealthRules.kt, ui/health/HealthRationaleActivity.kt | Availability, category grants, rationale, date aggregation, changes, foreground catch-up and resumable imports. |
| T08 | core/health/AutoGoal.kt, data/health/AutoRepository.kt, ui/health/AutoHabits.kt | Automatic source rules, target history, override and restoration, archive. |
| T09 | core/health/HealthOverview.kt, ActivityCalendar.kt, ui/health/HealthScreen.kt, DailyCards.kt, ActivityCalendar.kt, Highlights.kt, Trends.kt, ImportedHealth.kt | Calendar arithmetic and Compose presentation, day sheets, trend windows and records. Benchmark target remains device-dependent. |
| T10–11 | data/usage, core/apps/AppSummary.kt, ui/apps, system/UsageNudge.kt | Event parser, local-zone history, picker, targets, foreground refresh, periodic work, reminders and aggregate dashboard. Overview.kt also hosts the home hero and shortcuts. |
| T12 | core/modes/NfcPayload.kt, ModeTapActivity.kt, ui/modes/TagWriter.kt | URI validation, two-second gate, reader lifecycle and NDEF writing. |
| T13–14 | core/modes/Focus.kt, Motion.kt, data/modes, ui/modes/Modes.kt | Transactional mode changes, split logic, ongoing chronometer, opt-in motion service, undo. |
| T15 | core/progress/Extras.kt, JournalIndex.kt, extras/* | Journal, protection, reporting, groups, shortcuts, themes, widgets, sharing, automation and backup. |
| T16 | WatchBridge.kt, core/progress/Watch.kt, wear module | Paired state replication, manual wrist edits, progress tile and ranged-value complication. Physical integration still needs owner verification. |
| Help | extras/HelpCenter.kt, extras/Insights.kt, app/src/main/assets/help.md | Offline topic chips, multi-word matching, expandable answers, example callouts. |

### Startup and state flow

1. Android starts TrackMyAct. StorageModule provides TrackerDatabase and TrackerDao. The application observes Room invalidations for Habit, DayProgress and HabitGroup. Conflation avoids a queue of redundant changes. Widget refresh and phone-to-watch publication are separate guarded calls. Neither should be required for committing a local edit.
2. MainActivity owns permission launchers, foreground refresh and navigation. Check onResume when a settings round trip leaves the UI stale. Health and usage access can change while the process is paused. TrackerTabs uses saved tab back stacks. Today and Apps share AppsScreen with a boolean selecting presentation. Journal is nested under Today. Settings has its own page state.
3. Compose reads Room flows. Keep Health Connect and UsageStatsManager off the composable path. OS integration belongs in a repository or worker. Produce derived calendars and charts from Room. Use a date key when switching query windows to avoid briefly presenting one day's values under another label.
4. Hilt supplies activities, service and receiver dependencies. Workers use application entry points. ExtrasAccess resolves the shared database for standalone tools. Opening a second database with a new name can make a working feature appear empty.
5. Phone UI changes should update Room first. A Room observer then drives the other screens and publication. Do not maintain another editable phone copy of today's counts in preferences.

## Data contracts

Database filename is tracker.db. See [Entities.kt](app/src/main/java/com/example/habit/data/db/Entities.kt), [TrackerDao.kt](app/src/main/java/com/example/habit/data/db/TrackerDao.kt) and [exported schemas](app/schemas/). Treat epoch day, epoch milliseconds, minutes, metres and kcal as different units. There are logical references without foreign keys. During restore or deletion, preserve those references explicitly.

| Table | Identity | Meaning and invariants |
|---|---|---|
| HabitGroup | id | Name, color, icon, sort order and rule. N and weights live in preferences. |
| Habit | id | Optional group, type, targetValue, unit, scheduleJson, sourceConfigJson, createdAt and archived. Keep stable IDs. Never use a display name as the watch ID. |
| DayProgress | habitId + epochDay | Numeric value, targetSnapshot, ratio, completed, manualOverride, updatedAt. One row per habit per local day. A missing row has different semantics from a measured zero. |
| HealthDaily | epochDay + metric | Aggregated provider measurement. STEPS is a count, DISTANCE_M metres, ACTIVE_KCAL kcal, SLEEP_MIN minutes, heart-rate fields bpm. Workout minutes are derived in the overview query. |
| ExerciseSessionEntity | hcId | Session start day, exercise type, start/end instants, zone and optional distance, calories and heart rate. Preserve previously available optional detail on partial rereads. |
| SleepSessionEntity | hcId | Wake day, start/end instants, saved zone and stage durations in minutes. Raw sessions can overlap even though daily windows are merged. |
| ProductiveApp | packageName | Label, dailyTargetMin, enabled. Pausing retains history. |
| AppUsageDaily | epochDay + packageName | foregroundMs and targetMsSnapshot. These are milliseconds even though the picker shows minutes. |
| FocusMode | id with UUID lookup | Local numeric ID connects the mode habit and sessions. The UUID identifies a tag. dailyTargetMin and maxSessionMin are minutes. |
| ModeSession | id | Mode reference, startTs, nullable endTs, zoneId and endReason. A null end is open. Only one open row is permitted by the transition transaction. |
| CheckInNote | id | Habit ID, date, text and mood 1–5. ID zero in habitId means Personal. Multiple entries per date are intentional. The highest insertion ID supplies the calendar face. |

### DayProgress writers

- Manual cards, the widget receiver, shortcut, Quick Settings tile and automation share extras/Habits.kt. log runs a Room transaction. A null amount toggles, an increment adds and an explicit automation amount replaces today's value. Only enabled manual habit types qualify. A checked box on a partially completed count jumps to target. Unchecking clears it.
- Health sync calls storeHealth and updateAuto in a single transaction. A source rule is stored as JSON with metric, target timeline, optional exerciseType and minMinutes. The initial timeline entry is a baseline. Later changes take effect tomorrow. Existing snapshots win during corrections. A manual override protects the habit row. Restore can remove an override when there is no reading to restore.
- App sync links the packageName in sourceConfigJson. It keeps prior target snapshots and guards against overwriting newer or manual progress. A missing event stream must not wipe a prior positive measurement. App goals use milliseconds in both the habit and progress layers.
- Mode transitions find the MODE_TIME habit by sourceConfigJson.modeId. Done is the sum of saved segments and any active portion at reconciliation. Remaining is derived as max(0, target − done). Stop, switch and midnight split update affected dates. No elapsed-second writes are needed.
- WatchBridge accepts only matching id and createdAt for active manual habits. It uses the event day's existing target snapshot when possible. Preserve the manual type check if adding new sources. See the protocol below.

### Time, aggregation and concurrency

Store raw timestamps in UTC epoch milliseconds. Derive calendar dates using the recorded zone or offset available for the event. Use DayBoundary.rangeFor and SessionSplitter for local midnight. A day does not always last 86,400,000 ms. Always test a spring-forward day, a fall-back day and an event ending exactly at midnight. The streak start for a manual habit currently derives from createdAt in the current system zone. A user crossing a date boundary can see the first due date move.

- HealthReader uses local windows and Health Connect aggregates. Exercise belongs to the start day. Sleep belongs to the wake day. HealthRules.sleepWindows merges overlapping intervals before requesting totals. AutoGoal picks the longest sleep for clock cutoffs. One saved session zone is used for both ends, a limitation when offsets change during sleep. Bedtime wraps at noon. Wake time uses normal clock ordering. Completion uses a strict comparison.
- HealthRepository uses a mutex and commits the next changes token together with pending dates before draining work. A current-day refresh includes yesterday and changed days in scope. An import captures its original anchor and advances in chunks of up to 30 dates. Keep permissions and scope in mind when diagnosing a changed token. The provider and local cache are not an exact deletion mirror. Revoking access preserves local history.
- UsageEventParser sorts events and tracks a set of resumed activities per package. Pauses or stops remove matching activities. Anonymous transitions use package boundaries. Screen-off and shutdown close open segments. Resume events while explicitly noninteractive are skipped until the screen returns or a reboot resets state. Parse a preceding day to establish carry-in. ZoneHistory records observed zone changes. Before the first observation it cannot reconstruct travel with certainty.
- ModeRepository serializes changes with a mutex plus a Room transaction. On a same-mode tap stop, on a different mode close then insert, on no mode start. Manual commands check expected state. A worker or foreground reconciliation materializes MIDNIGHT_SPLIT rows at exact boundaries, including an open zero-duration continuation at midnight. Walking the preceding slices recovers the original clock start. The notification uses Android's chronometer.
- MotionService samples acceleration magnitude and converts monotonic sensor time to a wall-clock instant. Motion.kt tests one-second windows with variance threshold 0.16, gaps over 500 ms reset the detector, and the run must exceed 25 seconds. endPickup checks mode identity, original start and policy before backdating. It can remove a just-created midnight continuation and repair day progress. Undo requires the latest pickup row and no active session. The service uses specialUse for the opted-in session. Do not add a permanent timer or infer tag removal from NFC.

### Schedules and side effects

| Trigger | Implementation | Operational detail |
|---|---|---|
| Phone resume | MainActivity | Reconcile modes, refresh access and recent data, schedule usage work and publish watch state. |
| health.hourly | HealthWork.configure | 60-minute periodic request with initial delay when background access is available. |
| health.refresh and health.history | HealthSyncWorker, BackfillWorker | Immediate refresh or chained history work. Foreground-only imports need the app open. |
| usage.periodic and usage.refresh | UsageSyncWorker | 20-minute periodic request plus immediate refresh where requested. The worker also checks mode safety and watch state. |
| usage.<instant> | UsageSyncWorker.scheduleMidnight | One-off request around local midnight plus two minutes. The next check reconciles delayed splits. |
| Daily app reminder | UsageNudge | Once per day at the first eligible sync after the selected minute. Under half means strictly less than 0.5. |
| daily-backup | BackupWorker | One-day periodic WorkManager request. Creates dated JSON files using persisted SAF permission. No automatic retention cleanup. |
| Phone widgets | WidgetReceiver and HabitWidget | Room invalidation, explicit toggles and platform widget refresh. Each instance uses the system widget ID. |
| Watch | WatchBridge, WatchSync | Phone publishes state on invalidation, resume, usage work and refresh requests. Watch requests tile and complication refresh when cache changes. |

### Non-Room state

| Private preferences | Important values |
|---|---|
| extras | rest, from, until, favorites, need followed by group ID, weight followed by habit ID, palette, amoled, folder, lastBackup, token, quick, quickName and widget-specific choices |
| display-goals | Display goal per Measure name. Independent of automatic habit target history. |
| health and health-sync | Permission request UX, last sync, changes token and scope, pendingDays, anchor, total and done. |
| usage-zones | Observed timestamp to zone mappings for event reconstruction. |
| daily-apps and mode-alerts | Reminder minute, last nudge date and deduplication key for long-session notifications. |
| Watch today | Cached state, pending per habit and retry records for transport writes. No Room database on Wear. |

JSON backup copies the 11 allowlisted Room tables and selected extras keys. It intentionally excludes automation credentials, picked folder, widget instance IDs, paired state, provider grants, display goals and worker state. Existing device-local preferences may persist on a same-device restore. Review sync cursors and selected shortcuts after switching data sets. Room replacement and preference changes are separate steps. A failure after the database commit can leave restored records even if a later refresh fails. Do not blindly retry a restore without inspecting the data.

## Sync protocol

### Roles and transport

[WatchBridge.kt](app/src/main/java/com/example/habit/WatchBridge.kt) runs on the phone. [Watch.kt](wear/src/main/java/com/example/habit/watch/Watch.kt) owns the wrist UI and cache. [Surfaces.kt](wear/src/main/java/com/example/habit/watch/Surfaces.kt) reads the cache for the tile and complication. Both manifests declare WearableListenerService subclasses. The phone namespace is com.example.habit. The Wear namespace is com.example.habit.watch. Both installed application IDs must be com.example.habit and both signing certificates must match. The Wear manifest requires watch hardware and marks the app non-standalone.

| Path | Direction | Format | Behavior |
|---|---|---|---|
| /tma/state | Phone → watch | DataClient DataMap with string key payload containing JSON | Latest complete snapshot. WatchSync accepts changes. WatchActivity also reads existing DataItems when opened or synced. |
| /tma/refresh | Watch → phone | MessageClient with empty bytes | Ask the phone to recompute state. Sync also reads the cached DataItems, so unchanged state can be loaded without a new notification. |
| /tma/log/{id}/{ts} | Watch → phone | UTF-8 JSON bytes, same content on MessageClient and DataClient | Message is the low-latency route. An urgent DataItem is the offline route. The phone deletes the event DataItem after handling and republishing. |

A simplified state payload for a manual goal follows. In the DataMap this object is serialized to a string. A read-only row omits target and value. A missing measurement is represented as zero ratio on the watch. Do not interpret that as a measured health zero.

~~~json
{
  "day": 20000,
  "rows": [
    {"id": 7, "created": 1727900000000, "name": "Water", "manual": true, "ratio": 0.5, "ts": 1728000100000, "target": 6, "value": 3},
    {"id": 8, "created": 1727900000000, "name": "Walk", "manual": false, "ratio": 0.75, "ts": 1728000100000}
  ]
}
~~~

A plus action for the first row sends the following absolute value. The timestamp and zone determine the authoritative event date. The day field supports the wrist's pending display.

~~~json
{"id":7,"created":1727900000000,"value":4,"ts":1728000200000,"day":20000,"zone":"UTC"}
~~~

### Walk one update end to end

1. A phone Room transaction reads active habits and today's progress. WatchState serializes names, identities, ratios and timestamps. Manual rows additionally include their target and amount. A mutex prevents overlapping snapshot publications in this process. The watch never receives the journal, automation token, sleep stages, individual workout history or raw app event stream. Names and ratios may still reveal sensitive information.
2. WatchActivity loads cached state and overlays a newer pending value for the same ID, creation time and day. It records the target amount locally before dispatch. Plus, minus and complete all become absolute values. Goal 7 going from 3 to 4 transmits 4. A second copy must leave it at 4.
3. Each edit gets a path containing ID and timestamp. The watch also keeps a retry record until Play services accepts the DataItem. That acceptance is transport storage, not confirmation from the phone. MessageClient sends immediately to connected nodes. A later sync retries remaining records.
4. WatchBridge parses the event and looks up an active manual habit with matching creation time. The Room transaction rejects events older than creation, timestamps no newer than the current row, times more than 60 seconds ahead of the phone and invalid amounts. Amounts must be finite and within 0 to 10¹². The first valid update uses the existing day's target or the current habit target. The same transaction writes value, ratio, completion, manual flag and event timestamp.
5. The phone republishes its current day. A row with timestamp at least as new as the pending edit wins. The watch stops displaying Pending for that row. Previous-day events update historical progress rather than today's count. Check a past date on the phone when testing midnight.
6. The tile and complication read the cached active goal count. The tile launches WatchActivity. ProgressRing advertises RANGED_VALUE. The denominator is the number of active habits, with a minimum range width of one when empty. Neither component independently edits Room. The system decides actual refresh timing.

### Known boundaries and improvements

- Delivery within seconds is a target for connected devices, not a measured guarantee. A successful Gradle build does not exercise Bluetooth, OEM process restrictions, pairing, Play services routing or watch face support.
- The conflict policy is last timestamp wins per habit and day. Equal timestamps are ignored. Concurrent plus gestures from separate devices can collapse into one update. The client assumes synchronized clocks and a single primary phone. Source-node selection and multi-phone arbitration are not implemented.
- The snapshot has an 80,000-byte guard and names are capped at 80 characters. Oversized snapshots are skipped. For large collections, add chunked state with generation IDs, counts and a final manifest. Assemble a whole generation before replacing cached state.
- A failed or rejected command has no separate user-visible error receipt. A persistent pending row warrants checking habit identity, time, pairing and phone state. A future protocol can add command IDs and explicit accepted, stale, invalid and removed acknowledgements. Avoid extra Room writes on retries. Keep old paths readable during mixed-version upgrades.
- The cache is private app storage and survives normal process restarts. It is not a disaster recovery mechanism. Avoid uninstalling either app with pending changes. A restore can rewind timestamps or reuse IDs. Let changes settle before backup and restore. Consider a database generation token in a future version.
- The current watch session refreshes on resume, on Sync and on incoming changes. If left open across midnight, reopen or sync. Tile freshness and complication requests are advisory. Watch list progress is a snapshot. Use the phone for active mode timing and Health Connect imports.
- Publishing happens automatically to matching paired installations. The phone's guarded publication calls tolerate absent Play services, so phone use should remain independent. Do not add raw provider records, credentials or journal details to this payload without an explicit privacy decision.

## Build and release

### Recreate the toolchain

Use the Gradle wrapper in the repository. The verified baseline uses Gradle 9.3.1, JDK 17, Android Gradle Plugin 9.1.1, Kotlin Compose compiler 2.2.10, KSP 2.3.6, Hilt 2.59.2, Room 2.8.4 and Compose BOM 2026.02.01. The phone uses WorkManager 2.11.0, Health Connect client 1.1.0, Navigation Compose 2.9.7 and Glance 1.1.1. Both modules declare play-services-wearable 19.0.0. Wear uses Compose Material 1.5.6, Tiles 1.4.1, ProtoLayout 1.2.1 and complication data source 1.2.1. Consult the actual Gradle scripts for later versions.

Both modules compile and target SDK 37. Phone minimum is 28 and Wear minimum is 30. Install the Android SDK platform 37, build-tools 36.0.0 and platform-tools through the SDK manager. The package listing may show platform 37.0. Set ANDROID_HOME or sdk.dir in an untracked local.properties. Use an SDK and JDK you are authorized to use. A fresh dependency cache needs access to Google's Maven repository, Maven Central and the Gradle plugin portal.

The previous workstation used temporary directories. Verify they still exist before using these exports. They may disappear after a reboot or workspace change. No build script depends on these particular paths.

~~~sh
export JAVA_HOME=/tmp/habit-jdk
export ANDROID_HOME=/tmp/habit-sdk
export GRADLE_USER_HOME=/tmp/habit-gradle
export ANDROID_USER_HOME=/tmp/habit-android
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/36.0.0:$ANDROID_HOME/platform-tools:$PATH"
java -version
./gradlew --version
./gradlew projects
~~~

### Repeatable checks and packaging

Run from the project root. The following commands compile the Android test sources without launching device tests. For a populated cache, add --offline. If a restrictive sandbox prevents Gradle's local lock service from binding, use the approved build execution environment. Avoid changing network or security settings on the user's machine.

~~~sh
python3 tools/sync_help.py --check
./gradlew --max-workers=2 :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug :wear:assembleDebug
~~~

| Output | Location |
|---|---|
| Phone APK | app/build/outputs/apk/debug/app-debug.apk |
| Watch APK | wear/build/outputs/apk/debug/wear-debug.apk |
| JVM test XML | app/build/test-results/testDebugUnitTest/ |
| JVM test report | app/build/reports/tests/testDebugUnitTest/index.html |
| Room history | app/schemas/com.example.habit.data.db.TrackerDatabase/ |
| Owner builds | dist/TrackMyAct-VERSION.apk and dist/TrackMyAct-Wear-VERSION.apk |

These are personally sideloaded debug builds. Keep the private .local-debug.keystore backed up securely outside source control. Never paste the key or credentials into chat, documentation, logs or backups. The phone script can fall back to a default debug certificate when the local key is missing. The Wear script explicitly selects the local file. A successful build by itself does not establish upgrade compatibility.

The public SHA-256 signing certificate digest for Standard 0.9.0 and both 1.0.0 builds is `6c63925138d9f2982d71f23603226c9a051bf0013b397b5feb0253caab5e358f`. A signing certificate digest identifies the signer. It is different from the per-file checksum in dist. If the key is missing, recover it before issuing an update. Never silently generate a replacement. The historical parallelInstall switch appends .preview on the phone and breaks companion identity. Leave that flag unset.

~~~sh
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
apksigner verify --print-certs wear/build/outputs/apk/debug/wear-debug.apk
aapt dump badging app/build/outputs/apk/debug/app-debug.apk
aapt dump badging wear/build/outputs/apk/debug/wear-debug.apk
unzip -p app/build/outputs/apk/debug/app-debug.apk assets/help.md | cmp - app/src/main/assets/help.md
cmp Assets/trackmyact-icon-192.png app/src/main/res/mipmap-xxxhdpi/trackmyact.png
cmp Assets/trackmyact-icon-192.png wear/src/main/res/mipmap-xxxhdpi/trackmyact.png
~~~

After checking both signatures, package IDs, version codes, watch feature, icon paths and tests, copy to new filenames. Do not overwrite a historical release when cutting a different build.

~~~sh
VERSION=1.0.0
mkdir -p dist
cp app/build/outputs/apk/debug/app-debug.apk "dist/TrackMyAct-$VERSION.apk"
cp wear/build/outputs/apk/debug/wear-debug.apk "dist/TrackMyAct-Wear-$VERSION.apk"
sha256sum "dist/TrackMyAct-$VERSION.apk" "dist/TrackMyAct-Wear-$VERSION.apk" > "dist/SHA256SUMS-$VERSION.txt"
sha256sum -c "dist/SHA256SUMS-$VERSION.txt"
~~~

### Owner installation using ADB

Only use developer tools on your own paired devices. The phone APK can also be installed by opening the file on the phone. For Wear, enable developer options and wireless debugging on the watch. On the same trusted network, pair using the pairing address and code shown by the watch. Then connect to the debugging address. The pairing and connection ports may differ. Do not store the pairing code. Choose the correct serial explicitly and disable wireless debugging when finished.

~~~sh
adb pair WATCH_IP:PAIR_PORT
adb connect WATCH_IP:DEBUG_PORT
adb devices -l
adb -s PHONE_SERIAL install -r dist/TrackMyAct-1.1.0.apk
adb -s WATCH_SERIAL install -r dist/TrackMyAct-Wear-1.0.0.apk
~~~

Do not issue an unqualified install when multiple targets are attached. A watch installation should resolve the launcher com.example.habit.watch.WatchActivity. The phone launcher is com.example.habit.MainActivity. A downgrade is not the normal rollback method. Preserve the previous artifacts, migration history and owner backup. Prefer a forward fix with a higher version code and the same signing identity.

## Troubleshooting

| Symptom | First evidence to inspect | Next action |
|---|---|---|
| Build cannot find Android SDK | JAVA_HOME, ANDROID_HOME, local.properties and installed platform path | Restore the SDK with its real package metadata. Do not lower compileSdk just to suppress the error. |
| Duplicate Kotlin plugin warning | Root and child plugin blocks | Keep versions once in the root with apply false. Apply plugin IDs alone in modules. |
| Missing Wear symbols | wear compile classpath and transitive dependencies | Inspect the resolved graph. Tile callbacks use ListenableFuture. The local immediate result avoids another helper dependency. |
| Android refuses an upgrade | Compare package ID, signing certificate, version code and target hardware | Recover the original signer or correct APK. Never erase the owner's data as a first response. |
| Health is connected but empty | Per-category read grants, upstream writes, day and last successful sync | Check provider records before changing calculations. Reproduce with an isolated stored day. |
| History stalls | health-sync pendingDays, anchor and done, provider permission scope, worker state | Resume a small import. Preserve partially imported records and distinguish throttling from a permanent denial. |
| Usage reads low | Activity class transitions, delayed STOP, screen lock, package name and access | Reproduce with synthetic events and compare real elapsed time on the owner device. Do not replace events with daily buckets. |
| Timer is running after the UI closes | Latest open ModeSession and starting zone | Expected behavior until an explicit transition. Compare reconciled slices and original start before editing duration code. |
| Pickup never fires | Policy, notification grant, foreground service availability and sample gaps | Try a continuous walk with screen unlocked. Check Vivo restrictions. Separate sensor delivery from detector logic. |
| Duplicate watch counts | Compare path, created, ts and stored updatedAt | Both transport routes should carry the same absolute amount and timestamp. Test reverse arrival and replay. |
| Connected but no watch rows | Confirm installed IDs, signing digests, companion presence and phone habits | Open both, tap Sync, confirm matching dates. Inspect snapshot size and filtered listener paths. A connected node alone is insufficient. |
| Tile or complication absent | Manifest service actions, binding permission and supported type | Confirm the watch APK is installed on the watch. Choose a ranged-value slot. Check system update scheduling. |
| Missing help question | Source headings, active topic, search query and assets/help.md inside the built APK | Run HelpTest, clear filters and regenerate this file. Titles must be unique across all topics. |
| Restore succeeded but dashboard looks wrong | Units, snapshots, local date, permissions, saved options and sync cursor | Inspect a few raw records on an isolated copy. Reconcile workers and watch state only after understanding the restored snapshot. |

Never capture or share a real health database, automation token, private journal or NFC ID as a test fixture. Prefer synthetic IDs and fake sample dates. If adding logging, use coarse success or failure reasons, byte counts and durations. Current publication failures can be silent. A useful follow-up is an opt-in diagnostic status with last successful transport time and pending count.

## Maintenance recipes

### Change a feature without losing existing behavior

1. Read the latest owner instructions, build spec and this map. Inspect actual files. Check for a usable repository before assuming version-control history is available. Preserve unrelated local edits.
2. Identify the authoritative writer, stored unit, source permissions, daily boundary, target history, restore implications and any watch projection. Add a focused plain Kotlin test before changing calculation logic. Make retries idempotent.
3. Update the DAO and repository before exposing controls. Keep observable state lifecycle-aware. Avoid scans of all history in recomposition. Query only the needed window where possible. Keep network and provider reads out of UI.
4. Reuse dashboardBackground, PageTitle, Hero, paper, tileShape, accent, muted, Mark and Symbol. Keep light, dark and AMOLED paths. Use semantic labels for canvases and non-text controls. Keep missing states distinct from zero, handle large text, and retain explicit recovery actions.
5. Update help, tests, this handbook and README. Build both modules if changing any plugin, shared contract, signing setup or phone state. Record verification boundaries accurately.

### Add a table or column

- Edit Entities.kt and TrackerDatabase.kt together. Increment the Room version. Implement a migration for every supported upgrade path, register it in StorageModule and in tests that construct their own database. Preserve the old schema JSON. Never use destructive migration for owner data.
- Build to export the new schema. Inspect defaults, nullability, compound primary keys and indexes. Add round-trip checks for old and new rows. The existing openExportedVersionOne test uses a version-one schema asset; adapt it to exercise migration explicitly when the schema changes.
- Update extras/Backup.kt. Its table list is explicit and restore binds every column returned by the installed schema. Adding a non-null column silently breaks older JSON unless a format migration supplies it. Room version and JSON trackMyAct version are separate contracts.
- Validate unexpected types, source JSON, timestamps, dates, ratios, mode links and duplicate active sessions before commit. Add an intentionally malformed import and verify rollback. If a new preference belongs in backup, add it to the allowlist and restore using the same type. Do not back up security tokens or URI grants.

### Add a new health source

Extend HealthType and the manifest read permission, then availability and category UX. Choose an aggregate versus raw record and document ownership of cross-midnight records. Add the stable metric identifier in the core model, reader, DAO overview and goal editor as appropriate. Add tests for missing permission, partial data, measured zero, duplicated imports and timestamps at midnight. Check unit formatting, health habits, bests, display rings, monthly totals and sharing. New metric names must not invalidate old serialized enums. Decide explicitly whether the metric should contribute to the three activity rings.

### Add a new manual habit or schedule

Trace addManual, Habit.manual, log, RatioCalculator, score, the Today controls, Widgets, Actions, WatchBridge and Share. A new frequency changes the set of due days for streaks, freezes, group progress, Today and Wear. Specify behavior before creation, during vacation, after archive and when offline edits arrive late. Implement a shared due-date function instead of separate screen-specific filters. QUIT requires a defined distinction between a clean zero and missing data. Do not infer it from an absent row by accident.

### Update help, icons and themes

- The editable Help source is app/src/main/assets/help.md. Use a double-hash topic heading, a triple-hash unique question, ordinary paragraphs and at least one line prefixed by a greater-than sign and a space for an example. The app renders this small format directly. It does not render general Markdown syntax. Keep one paragraph per source line. Include exact button labels, expected results and recovery steps.
- Run python3 tools/sync_help.py followed by python3 tools/sync_help.py --check. The script replaces only the section between the two HTML markers in this document. Keep engineering notes outside those markers. The HelpTest JVM test checks the question count, uniqueness and examples. Expand it when adding a new structural requirement.
- The supplied icon source is Assets/trackmyact-icon-192.png. Copy it to both mipmap-xxxhdpi resource paths as trackmyact.png. Both application manifests reference @mipmap/trackmyact. If an adaptive icon is later requested, obtain a suitable foreground and background and test masking independently on both form factors. Keep ic_progress as the notification silhouette.
- Palette choice lives in extras/Appearance.kt. TrackerTheme resolves dynamic colors, dark mode and AMOLED. Metric colors and the shared activity circle animation live in ui/health. Check small calendar cells as well as the large rings when visual verification is requested.

### Prepare a version bump

Increment versionCode in both module scripts beyond the last distributed builds. Change versionName in both. Update the Settings footer in extras/Insights.kt, artifact links, sample commands, checksum filenames and release notes. Consider deriving the footer from package metadata in a future refactor. Keep signing material local. Run the checks below, save the actual counts and record any remaining physical tests. Existing installs should update in place.

## Verification matrix

| Level | Checks | Status for 1.0.0 |
|---|---|---|
| JVM | Calendar boundaries, auto goals, app time, usage event unions, heatmaps, domain logic, motion, modes, NFC, analytics, journal search, health readers' pure helpers | Included in the 54 passing phone JVM tests |
| New JVM coverage | WatchTest rejects duplicate, older, invalid and far-future updates. HelpTest checks minimum topics, entries, example callouts and unique question keys. | Passed |
| Compilation | Phone application, Wear application and phone Android test sources | Passed |
| Artifact checks | Certificate, app ID, version, minimum SDK, Wear hardware feature, launchers, icon resources and Help asset equality | Checked without opening either UI |
| Android instrumentation | Room transactions, backup isolation and rollback, usage and midnight recovery | Compiled only for this release |
| Visual, NFC, sensors, paired delivery, tile and complication | Physical interaction and actual OEM behavior | Reserved for the owner |

Targeted JVM reruns can use the following commands.

~~~sh
./gradlew :app:testDebugUnitTest --tests 'com.example.habit.WatchTest' --tests 'com.example.habit.HelpTest'
./gradlew :app:testDebugUnitTest --tests 'com.example.habit.UsageTest' --tests 'com.example.habit.ModeTest'
~~~

For a future authorized isolated Android run, use a disposable target only. DatabaseRunner includes screenshot tests by default. The dataOnly flag explicitly excludes the four existing visual methods. Review the filter when adding new tests. Do not invoke the default runner under the current owner preference.

~~~sh
./gradlew :app:assembleDebugAndroidTest
adb -s TEST_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s TEST_SERIAL install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s TEST_SERIAL shell am instrument -w -e dataOnly true com.example.habit.test/com.example.habit.DatabaseRunner
~~~

### Owner acceptance pass

1. Upgrade over 0.9.0. Confirm a known prior journal favorite, a historical health day, mode duration and app goal. Check Settings → Help & Q&A and search for two terms such as “sleep cutoff”.
2. Create one Boolean and one count habit. Confirm phone and watch start from the same values. Tap the Boolean once. Time the phone update. Tap plus three times quickly, then minus. Confirm the final value on both. Check that app, health and mode rows cannot be edited from the watch.
3. Disconnect the watch from the phone and other transport routes. Edit the count and reopen the watch app. Reconnect. Confirm one final amount without double application. Test an intervening phone edit and a prior-day edit. Record time zones and relative order, not sensitive names.
4. Add the progress tile. Tap it to open the list. Add the complication on a compatible face. Change a goal on the phone and observe both surfaces after the system refresh. Repeat with zero habits and after midnight.
5. Test normal permission denial and recovery. A denied sensor or notification permission should not block manual check-ins. Validate the Notes two-minute target with five minutes of actual use. Check delayed Samsung Health sync, a real NFC switch, locked-screen pickup, Undo and reboot continuity.
6. On an isolated installation, export JSON and CSV, restore JSON, check an incomplete file rolls back and verify the daily folder job. Reconnect permissions manually. Record the exact app version, OS versions, device models and observed deviations without sharing private data.

### Suggested follow-up order

Prioritize paired delivery and offline conflict testing, then add explicit watch error receipts and a user-readable last-sync status. Next address full T04 scheduling before T05 alarms so reminders share due-day semantics. Benchmark health history on the Vivo before promising the 300 ms target. Keep future work scoped to the owner's request.
