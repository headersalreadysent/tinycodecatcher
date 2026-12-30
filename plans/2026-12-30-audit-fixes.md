# CodeCatcher Audit Findings & Fix Plan

**Date:** 2026-12-30
**Scope:** whole repo (Kotlin/Compose/Room Android app), load assumed: single user, tens of SMS/day, service running 24/7.
**Device check:** adb 192.168.1.100:5555, Android 12, 1080x2280, app installed, no recent crashes in logcat.

## Completed — Must fix (commit 2ddb721, branch development)

- [x] 1. Exported components security (`AndroidManifest.xml`, `app/src/debug/AndroidManifest.xml`, `ActionActivity.kt`)
  - ActionActivity exported=false, DEBUG intent-filter moved to debug manifest overlay; DebugActivity exported=false; debug toggle gated by `BuildConfig.DEBUG`.
- [x] 2. BootReceiver exported (`AndroidManifest.xml`)
  - BootReceiver exported=false; system BOOT_COMPLETED and internal alarm intents still delivered.
- [x] 3. SMS DB cloud backup (`res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`)
  - database, sharedpref, app_logs.txt, crash excluded from cloud backup and device transfer.
- [x] 4. TTS volume restore (`sms/actions/TTSAction.kt`)
  - restoreVolume() now restores saved ringer mode/volume instead of re-reading modified values; volumeChanged reset.
- [x] 5. ActionRunner error handling (`sms/ActionRunner.kt`)
  - invalid regex caught and logged (returns false); `catch (e: Error)` -> `Exception`; DB failure callback logs instead of `error(it)` crash.
- [x] 6. Infinite loop on malformed HTML (`helpers/util.kt`)
  - unclosed `<b>`/`<i>` now appended literally and loop advances.
- [x] 7. DB not initialized before service (`App.kt`)
  - `DB.getDatabase(this)` called in App.onCreate before SmsService.setupService.

## Completed — Should fix (commit f05cfe3)

- [x] 8. No `goAsync()` in SmsReceiver (`sms/SmsReceiver.kt:21-39`): process can be killed before DB/actions complete. Call `goAsync()` and finish in callbacks.
- [x] 9. Regex compiled per catcher per SMS (`sms/ActionRunner.kt:92`, `sms/actions/BaseAction.kt:24`); user-defined invalid regex can throw in Add test UI (`pages/add/Add.kt:534`). Precompile once per catcher load; try/catch in test UI.
- [x] 10. No Room migration policy (`database/AppDatabase.kt:25`, `database/DB.kt:20-24`): version 1, exportSchema=false, no migrations. Enable schema export and plan migrations.
- [x] 11. TTS engine created per invocation, never shutdown (`sms/actions/TTSAction.kt:52`, :198). Use shared instance or shutdown after speak.
- [x] 12. Unbounded history + O(n^2) pagination (`pages/history/HistoryViewModel.kt:43-48`, `database/code/CodeDao.kt:19-20`, DB): loadMore refetches prefix; code table never pruned; getAllText loads all SMS bodies. Keyset pagination + optional prune setting.
- [x] 13. DB seed thread race (`database/DB.kt:36-102`): fillDatabase runs in raw thread; first UI open may see empty regex/action lists; values/actions.kt mutates shared lists on each call. Seed via Room callback or synchronized flag.
- [x] 14. UI state issues (`DashboardViewModel.kt:55` observeForever leak; `CatcherPage.kt:652-662` infinite spinner on empty day; `CatcherPageViewModel.kt:121-128` delete leaves orphan codes, not transactional; `Add.kt:523` hardcoded tabs, no user-defined regex UI). Fix observers, empty state, transactional delete, string resources.

## Completed — Nice to have

- [x] 15. Notification id `actionId * Random(1..300)` collides (`sms/actions/NotificationAction.kt:81`). Use stable catcher/code id.
- [x] 16. EventBus SharedFlow has no replay/buffer: publish suspends forever without subscriber (`helpers/event.kt:12-17`, `sms/ActionRunner.kt:149`). Use tryEmit/extraBufferCapacity.
- [x] 17. Dead code: AppViewModel init `EventBus.subscribe` never returns so `calculatePermissions` never runs (`AppViewModel.kt:38-46`).
- [x] 18. `SmsService.setupService` alarm PendingIntent FLAG_MUTABLE (`sms/SmsService.kt:72`) -> FLAG_IMMUTABLE.
- [x] 19. Deprecated `SmsManager.getDefault()` (`sms/actions/SmsAction.kt:41`) -> `context.getSystemService(SmsManager::class.java)`.
- [x] 20. Small leftovers: hardcoded UI strings (BaseAction "No settings", Settings.kt:45, MainActivity "Star"), SmsService re-register receiver leak, `catch (Error)` in Notification/Sms actions, AppLogger shared SimpleDateFormat not thread-safe, crash files unbounded.

## UI / stability suggestions

- Add loading/error state to LiveData driven screens (currently failures are silent).
- User-defined regex creation/editing UI (AGENTS.md mentions it, UI only shows presets).
- Add screen: live regex test result, invalid regex warning, string resources for tabs.
- Dashboard: skeleton loading, empty state; touchable 30-day summary.
- History: swipe-to-delete, search/filter.
- Catcher delete: confirmation dialog + clean related actions/codes.
- Settings: localize "Settings", add history retention toggle and export/backup.

## Verification

- Build check: CI dev-build workflow run for commit 2ddb721 (push to development).
- Manual device check on 192.168.1.100:5555 after release APK deployed.