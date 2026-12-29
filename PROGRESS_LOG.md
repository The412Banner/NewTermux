# NewTermux Progress Log

## 2026-12-29 — Copy / Paste / More toolbar drawn by the app on Android 17+ (feature/own-selection-toolbar, device-tested, not merged, not released)
- **Why:** #32 (ChaliceChore, Pixel, Android 17): the toolbar appeared in 5 of 18 long presses. NOT reproduced on a RedMagic 12 Pro (API 37, same system toolbar service, flag on): 72 of 72 fine on 2.4.0+f774b56.
- **Built:** 4881dbf9: TextSelectionToolbar = an ActionMode with its own PopupWindow, used from SDK 37 (older versions unchanged; `setprop log.tag.NtOwnToolbar D` turns it on for testing). Selection code, menu items and actions unchanged.
- **CI:** Build 52630126271 GREEN. arm64 release APK sha256 c32d2207.
- **Device test (RedMagic 12 Pro, Android 17, 5:51 PM EST):** shown in every long press (still and moving finger), Copy, Paste (only listed with text on the clipboard), More, handle drag over two lines, Back (first closes the keyboard, then the selection); 0 crashes, no leaked windows.
- **Installed:** also on the Pocket FIT (Android 14, toolbar code not active there, not tested there).
- **Next:** link posted on #32; merge when the reporter confirms and the user says so.

## 2026-12-29 — Community PRs #26 #27 #29 #31 + release recipe (MERGED main, RELEASED in 2.5.0)
- **Why:** open PRs and issues checked before the next release. All four PRs by ChaliceChore reviewed and taken in as merge commits.
- **Built (fa87728c):** main 572869a7 + feature/release-recipe (releases ship the shrunk build) + #29 (closing a restored tab before it is shown killed the app) + #31 (drawer button: new / current / ask) + #26 (extra keys editor) + #27 (extra keys in terminal colors). On top: a button run in the current session sends \r (checked with a real Claude Code: \n leaves the text unsent); demo APKs out of releases and README (#30); rounded extra keys survive an app start and an editor save; a theme picked together with an editor save reaches the open sessions.
- **CI:** Build 52623643691 (fa87728c) GREEN; release dry run 52620290263 (0777d85a) GREEN: 5 app APKs, no demo, arm64 36.9 MB (2.4.0: 54.8 MB).
- **Device test (Pocket FIT, Android 14, 4:52-5:15 PM EST, driven over root):** #29 two unopened restored tabs closed, same app process; #31 all three modes; #26 macro key added, dragged, pressed, template saved and deleted, broken raw layout refused, discard warning, reset, only its own lines change in termux.properties; #27 Amber with rounded and flat keys, active CTRL in the accent color; both own fixes checked on fa87728c. 0 com.termux crashes.
- **Known, harmless:** text after the final ] in the raw layout counts as valid (the terminal's parser ignores it too).
- **Not tested:** landscape, second screen (Control Deck), other devices, Android 17.
- **Merge + release (user "merge and release", 5:20 PM EST):** backup refs/backup/20261229/main-before-community-prs = 572869a7; main fast-forwarded to 1f2f9c10 (release-cut: versionCode 36, 2.5.0, README; app code == tested fa87728c). Tag v2.5.0 -> 1f2f9c10, release run 52626395277 GREEN, Latest, 5 APKs, arm64 36.9 MB (sha ce7c24cc, vc 36, cert b6da0148, not debuggable).
- **Open:** #32 (copy bar missing on Android 17) not started; 2.5.0 APK itself and the in-app update to it not device-tested.

## 2026-12-25 — Chats: no more crash with big saved chats (MERGED main, installed Odin, not released)
- **Why:** on the Odin 3 Portal the app crashed at every open (7:04-7:06 AM EST, OutOfMemoryError at 256 MB in ChatSession.readerLoop): all saved chats were loaded at start, each one's whole history in one list; two logs were 297 and 260 MB.
- **Built:** ChatLog.kt makes every event light before the chat sees it: pictures of tool results go to files in the chat's pics folder, doubled results, thinking and sub-agent texts are left out, tool results are cut at 8000 characters (the screen shows 6000), long tool inputs at 20000 once finished. Messages are never cut. ChatCore: at start only chats with a running Claude or waiting messages load, the others when opened; one chat reads its history at a time, in parts of at most 200 events or 1 MB, waiting for the screen; a log over 8 MB is swapped for a light copy when no Claude runs (startLock keeps a start and a swap apart); running out of memory drops that part instead of the app; a log that got shorter is read from scratch.
- **Checked on the host (java -Xmx256m, both original logs):** 296,950,468 -> 14,106,678 bytes in 4.0 s, 259,899,798 -> 9,260,962 in 4.2 s; what the screen reads from the original and from the copy is identical (10678 and 10782 entries, 757 and 720 messages of Claude); slimming a second time changes nothing.
- **CI:** Build 51784048003 (f774b563) GREEN: chat log tests, both variants, release APKs.
- **Device test (Odin 3 Portal, 7:37 AM EST):** installed (sha 88715aa2, versionName 2.4.0+f774b56, data kept). Copies of both crash logs as extra chats: the 260 MB one with a stand-in for a running Claude loaded at start without a swap, the 297 MB one was opened and shrank itself to 14.3 MB (283 pictures as files); Java heap at most 67 MB in use, 58 MB settled, 0 com.termux crashes; the real chat resumed and works. Test chats removed again.
- **Merge:** user "yes merge both" 7:44 AM EST; backup refs/backup/20261225/main-before-chat-memory = 8059a3f1; main fast-forwarded (code == tested f774b563, only this log differs). Not released.
- **Resume:** the Red Magic needs the same build; originals in ~/.newtermux/fix-20261225/orig stay until the user says.
## 2026-12-21 — Releases ship the shrunk release build (feature/release-recipe, dry run GREEN, not merged, NOT released)
- **Why:** user "yes" (~11:0x EST) to: next release publishes the release build under the old file name so every in-app updater finds it, and the updater learns the new name too. Release build itself = 2026-12-20 entry below (merged main 8059a3f1).
- **Facts checked:** release.yml ran `assembleDebug assembleDemo` and uploaded apk/debug + apk/demo; v2.4.0 assets = termux-app_apt-android-7-debug_{arm64-v8a,armeabi-v7a,universal,x86,x86_64}.apk + 5 demo APKs; UpdateManager.pickAsset only matched "termux-app_<variant>-debug_<abi>.apk". attach_debug_apks_to_release.yml is active but last ran 04-26 (v1.5.5, failed); releases made with GITHUB_TOKEN do not trigger it.
- **Built:** 5c4a2809: release.yml = `assembleRelease assembleDemo` with TERMUX_SPLIT_APKS_FOR_RELEASE_BUILDS=1; app APKs copied to upload/termux-app_apt-android-7-debug_<abi>.apk (old names), demo APKs as before; job fails if any app APK is debuggable (aapt badging); sha256 printed; new workflow_dispatch input dry_run = artifact only, release step skipped. UpdateManager: tries -release_ names first, then -debug_ (demo unchanged).
- **CI round 1:** Build 50845585645 GREEN (updater change compiles); release dry run 50845613437 FAILED at Build APKs: `termux-bootstrap-zip.S: Could not find incbin file 'bootstrap-aarch64.zip'` (clean assembleRelease ran the NDK build before downloadBootstraps; only javaCompile depended on it; old recipe/Build job hid it because assembleDebug ran first). No release/tag created (checked: latest still v2.4.0, no dryrun tag).
- **Fix:** 273ed54c app/build.gradle: buildNdkBuild* tasks dependOn downloadBootstraps.
- **CI round 2:** Build 50847044023 GREEN; dry run 50847060990 FAILED later: zip fix worked (downloadBootstraps ran before buildNdkBuildRelease), new failure :app:packageDemo IncrementalSplitterRunnable x2. Round 3 with --stacktrace (8d9ef223, run 50848566114): ROOT CAUSE java.lang.OutOfMemoryError: Java heap space (zipflinger BytesSource) = 2 GB daemon heap (gradle.properties) too small for R8 release + 5 parallel demo split packagings in one invocation.
- **Fix:** cc20440d release.yml passes -Dorg.gradle.jvmargs=-Xmx4g (release only; gradle.properties unchanged for device builds).
- **CI round 4:** dry run 50849752811 (headSha cc20440d) GREEN; only "Upload to Release" skipped (as meant). Artifact release-dry-run checked on the Odin host: same 10 names as v2.4.0; termux-app_apt-android-7-debug_arm64-v8a.apk 36.7 MB, sha256 50eb1770..., com.termux vc 35 / 2.4.0, NOT debuggable, 2 dex, cert b6da0148 (== installed); universal 123 MB (was 141); demo APKs unchanged (debuggable demo as before, cert b6da0148). No release/tag created by any of the 4 dry runs (latest still v2.4.0, 0 dryrun tags).
- **Not provable before a real release:** the updater offering the next release to 2.4.0 installs (name match by code), the new -release_ preference. Merge = user word.
- **Resume:** worktree /root/src/NewTermux-wt/release-recipe. After CI: check dry-run artifact names, not debuggable, cert b6da0148, sizes; then merge = user word. Updater path itself only provable at the next real release.

## 2026-12-20 — Release build test: shrunk APK, same key (MERGED main, installed Odin, not released)
- **Why:** user asked how to make NewTermux smaller/faster/leaner. Audit on the Odin 3 Portal (installed 2.4.0+5081a4c): every GitHub release ships the DEBUG build (no R8, DEBUGGABLE flag); base.apk 54.8 MB with ~70 MB unpacked dex in 18 files (classes.dex 41.6 MB); oat 67 MB; libtermux-bootstrap.so 30.5 MB (also extracted to lib/ = on disk twice); dumpsys meminfo in the chat screen TOTAL PSS 335 MB (native heap 106 MB cause unknown, Java heap 124 MB with 98 MB free). User 22:2x EST: "build it to test in the morning on a new branch off main and stage the apk".
- **Built:** b50e6d00 off main cfc3f10b: release build type signed with the existing debug key (testkey_untrusted.jks, cert b6da0148 expected) so it installs over current installs and keeps data; proguard keeps all com.termux.** + com.newtermux.** (local-socket.cpp FindClass JniResult + GetFieldID, plugins/intents by name), R8 shrinks library code only (proguard-android.txt = no optimize pass); CI Build workflow also runs assembleRelease (apt-android-7, split APKs) and uploads release arm64-v8a + universal; workflow_dispatch added.
- **Trade-off to tell the user:** a non-debug build turns off `adb shell run-as com.termux` (our root tools do not use it).
- **CI:** Build 50721308000 (headSha b50e6d00) GREEN (both jobs; release step BUILD SUCCESSFUL, R8 no warnings, lintVital 0 errors / 3 old PendingIntent warnings).
- **Checked (host):** release arm64 APK 36.7 MB (debug 54.8 MB); dex 2 files 9.1 MB (debug 18 files ~70 MB); bootstrap .so 30.5 MB unchanged; aapt: com.termux vc 35, versionName 2.4.0+b50e6d0, no debuggable; cert SHA-256 b6da0148 == installed (update keeps data); R8 usage.txt lists no com.termux/com.newtermux class (app code untouched), JniResult/TermuxActivity/ChatCore/termux-am present in dex.
- **Staged 22:36 EST:** /sdcard/Download/NewTermux-release-build-b50e6d00.apk sha256 6864146c...ffe6 == CI sums == device. Rollback: /sdcard/Download/NewTermux-rollback-2.4.0-5081a4c.apk (= installed base.apk, sha256 ad95c556). NOT installed, NOT device-tested.
- **Baseline before install (12-21 08:31 EST, user "note memory used now before install"):** old debug 2.4.0+5081a4c, pid 7412 running 15 h 17 min, chat screen open, 5 child processes, 66 threads. dumpsys meminfo x3 (5 s apart): TOTAL PSS 322.6 / 306.5 / 305.2 MB, RSS 509.9 / 494.3 / 492.9 MB, swap PSS 80.5-80.9 MB; Native heap PSS 105 MB (+62 MB swapped, 167 MB allocated of 196 MB); Java heap 46-62 MB (Dalvik heap size 148 MB, 98 MB free); Code PSS 19 MB (RSS 262 MB); .dex mmap 18.6 MB; Graphics 19.4 MB (EGL 16.4). oat on disk 67 MB, base.apk 54.8 MB. Note: a fresh start after install will read lower just from being fresh; compare fresh vs fresh or after similar use.
- **Install (user "install", 12-21 ~08:4x EST):** detached root job /data/local/tmp/nt-install-rel.sh (sleep 45; pm install -r /data/local/tmp/nt-rel-b50e6d00.apk (sha 6864146c); am start TermuxActivity), log /data/local/tmp/nt-install-rel.out. This chat runs inside NewTermux and restarts at install. RESUME: check log Success + dumpsys versionName 2.4.0+b50e6d0 + installed base.apk sha 6864146c + logcat -b crash for com.termux + chat/terminal OK; then fresh-start meminfo + oat size; again after a few hours of use. Undo: pm install -r /sdcard/Download/NewTermux-rollback-2.4.0-5081a4c.apk.
- **Installed 12-21 08:33:59 EST (Odin 3 Portal):** log Success + am start; versionName 2.4.0+b50e6d0, flags no DEBUGGABLE, installed base.apk sha 6864146c == staged; granted permissions kept; chat resumed (user "check"). Crash buffer 0 com.termux lines since 08:33; no ClassNotFound/NoSuchMethod/UnsatisfiedLink in logcat; only "Not starting debugger since process cannot load the jdwp agent" (expected, non-debug). Native socket code works under R8: termux-am/am.sock recreated 08:34. Dexopt status run-from-apk (no oat yet, background compile later; old build had 67 MB oat).
- **Fresh memory (08:34-08:35 EST, process 23-55 s old, 2 child processes, 40 threads):** PSS 240 MB (first read, GC pending) then 101.2 / 105.0 MB; RSS 245-249 MB; swap 0; Native heap 23 MB; Java heap 34-35 MB; Code PSS 1.8 MB (was 19); .dex mmap 0.03 MB (was 18.6). NOT a fair compare with the 15-h-old baseline (fresh start); re-measure after hours of use. Device-proven so far: install/update keeps data, app + chat + shell + socket start, 0 crash. Not yet checked: Termux:API, plugins/RUN_COMMAND, start time.
- **RUN_COMMAND check 08:42 EST:** root `am startservice` RunCommandService (touch a test file) -> app refused with its own message "RunCommandService requires allow-external-apps property to be set to true in ~/.termux/termux.properties" (toast + notification, user saw it). = service code ran fine under R8; the refusal is the normal safety setting (not set on the Odin, same code as before). Setting NOT changed. Full plugin run untested.
- **Growth readings (same process 31789, chat in use, 2 BL AIO takeovers by root-ca in between, 0 crash):** 08:55 EST (21 min) PSS 137 MB; 09:08 (34 min) PSS 203 MB then ~137 MB breakdown: Native heap 23 -> 54 MB, Java heap ~35 MB (flat), Code 2.2 MB. Native heap = the growing part (old build: 105 MB + 62 MB swapped after 15 h) -> growth is NOT fixed by the release build; cause unknown (lead: bitmaps/text caches in the chat screen live in native heap; unproven). = item 4 of the plan.
- **10:43 EST (2 h 10 min, user "how's memory now"):** PSS 239 MB (Java GC pending) then 148 / 139 MB; Native heap 79 -> 74 MB (23 at start, 54 at 34 min), Java heap 34-41 MB settled, Code 1.3 MB, swap 0; readings 2-3 taken while root-ca's Bannerlator was in front (Graphics 19 -> 1.4 MB). Old build at 15 h: PSS 305-323 MB, native 105 MB + 62 MB swapped, Code 19 MB. Native heap keeps growing ~+25 MB/h in the first 2 h.
- **Merge (user "merge it", 12-21 ~10:5x EST):** after CI green (50721308000) + Odin install running 2 h 18 min with 0 crash. Backup refs/backup/20261221/main-before-release-build = cfc3f10b. main fast-forwarded to feature/release-build (code == tested b50e6d00; only PROGRESS_LOG.md differs). Not released. Still open: release.yml + in-app updater still ship/expect the debug APKs (switching releases to the release build = next step, user word); native-heap growth (both builds).
- **Morning test (ask before install):** save log; rootsh pm install -r, am start; check versionName 2.4.0+b50e6d0, no com.termux crash; then oat size (/data/app/.../oat), cold start (am start -W), dumpsys meminfo after the same chat flow, terminal + chat + Termux:API clipboard + plugin/RUN_COMMAND smoke; compare with the audit numbers. Undo = pm install -r the rollback APK (same key, same vc).
- **Resume:** worktree /root/src/NewTermux-wt/release-build. After CI: fastdl artifact, check dex size/count, debuggable flag off, cert == installed, stage /sdcard/Download/NewTermux-release-build-<sha8>.apk with sha256 host + device. Install = ask the user. Morning compare: APK size, oat size, start time, dumpsys meminfo vs numbers above.

## 2026-12-19 — Chat: tappable links (MERGED main, user-tested Odin, not released)
- **Why:** user (Odin 3 Portal, screenshot of a reply with a "Sources:" line): links shown in chat can't be tapped.
- **Cause (main 359319f):** Markdown.kt inlineMarkdown() styled [text](url) blue + underlined but dropped the address (no link annotation); bare https:// addresses were not detected at all.
- **Built:** 5081a4ca: [text](url), <url> and bare http(s) addresses become LinkAnnotation.Url; tap -> ACTION_VIEW (browsable, new task), "Can't open this link" toast if nothing opens it; works in paragraphs, headings, lists, quotes, tables; trailing punctuation and unbalanced ) are left out of the address. Code spans/blocks unchanged.
- **Checked:** bareUrlEnd() compiled from the real source with kotlinc 2.2.20 and run on 10 cases, 10/10 OK.
- **CI:** Build 50531522078 (headSha 5081a4ca) GREEN (both jobs). arm64 APK staged /sdcard/Download/NewTermux-chat-links-5081a4ca.apk, sha256 ad95c556... == build sums == device; cert b6da0148 == installed 2.4.0 (update keeps data). Install = asked; user "install it", installing 14:53 EST (pm install -r via rootsh, then am start). Resume: check versionName 2.4.0+5081a4c + /sdcard/Download/.nt-install.log + no com.termux crash, then user taps a link.
- **Installed:** Odin 3 Portal 14:54 EST (pm Success, versionName 2.4.0+5081a4c, 0 com.termux crashes in crash log, chat resumed).
- **Device test:** user tapped test links (plain, named, sentence end, brackets, table) on the Odin 3 Portal and said "good" (~14:55 EST); per-link results not listed by the user.
- **Merge:** user "merge it to main" ~14:55 EST. Backup refs/backup/20261219/main-before-chat-links = 359319ff; main fast-forwarded to this branch (code == tested 5081a4ca, only PROGRESS_LOG.md differs). Not released.
- **Resume:** worktree /root/src/NewTermux-wt/chat-links, branch feature/chat-links.

## 2026-12-18 — Released: NewTermux 2.4.0 (stable, Latest)
- User 22:1x EST, after being told the Plan/API switch was not device-tested: "merge to main and release a new stable". Product decision recorded: ship without a device test of the new buttons.
- Backup refs/backup/20261218/main-before-api-credits = 9d21daf8. main fast-forwarded to feature/api-credits 00e422b9 (= the build installed on the Odin 3 Portal 14:47 EST, installed APK sha256 433e57e5 == CI build 50373474743).
- Version number: first release-cut 27753767 "Release 2.2.0 (versionCode 35)" was pushed, then found that tags v2.2.0 (-> ec2f29d1, 2026-03-04), v2.2.1-pre and v2.3.0 already exist with no releases. Old tags not moved. User picked 2.4.0 -> second release-cut 29212f7f5fe89305aca9d09c9095e36f1a6a9043 "Release 2.4.0 (versionCode 35)" (versionName only). Main Builds 50435987112 + 50436708895 GREEN (both jobs BUILD SUCCESSFUL).
- Annotated tag v2.4.0 (object c56579be) -> 29212f7f. Release run 50437174397 (headSha 29212f7f) GREEN. Release published ~22:28 EST, not a pre-release, releases/latest = v2.4.0, 10 APKs.
- Checked: arm64 termux-app_apt-android-7-debug_arm64-v8a.apk sha256 daff27d4...96e5 == GitHub digest; aapt: com.termux versionCode 35, versionName 2.4.0; signing cert SHA-256 b6da0148... == installed build (update keeps data).
- Contents since 2.1.1: b4cef02 (select text in chat, Copy/Share under answers), 5d86201 (zoomable pictures, videos), 9d21daf (live usage pill), 00e422b (Plan/API credits). Notes: plain opening, What's new, credit Material Icons help_outline (Apache 2.0), install text, compare link.
- Device status: b4cef02 user-proven 12-15; 5d86201 + 9d21daf installed on the Odin 12-15 (user "better"); 00e422b installed on the Odin, no com.termux crash in the crash log, new buttons not used yet. The 2.4.0 APK itself and the in-app updater offer not tested.
- Lesson: check `git ls-remote --tags` for the planned version before the release-cut commit (old tags from the March numbering exist up to v2.3.0).

## 2026-12-18 — Usage window: pay with Plan or API credits (feature/api-credits, building, NOT device-tested)
- **Why:** user: show the available API credits in the Usage window while chats use them, a simple switch between subscription and API, and a "Set up API key" button with a link to get the key and a help button. Today OpenCode set API mode up by hand (/etc/claude-code/managed-settings.json apiKeyHelper + /root/.config/anthropic/apikey in the Ubuntu rootfs).
- **Built:** ChatApi.kt: key kept encrypted (Android keystore, AES-GCM), Test = one 1-token request (x-api-key, then Bearer), Plan/API switch writes or removes the managed setting (other managed settings kept) and the key file, then ends the running chats' Claude so the next message restarts on the new choice; a key a manual set-up left is taken over. Spending = increase of each reply's total_cost_usd while the chat's init said apiKeySource apiKeyHelper/ANTHROPIC_API_KEY (live replies only; replays move the mark), against "left now" the user enters + monthly credit + renewal day (estimate; exact balance = billing page). Usage pill shows "API $N" in API mode; window: Pay with Plan | API credits, credits bar + line, Correct the credit, key …last4 with Set up / Change, Get a key (platform.claude.com/settings/keys, checked: console.anthropic.com redirects there), How? steps.

## 2026-12-08 — Released: NewTermux 2.1.1 (stable, Latest)
- User 20:3x EST (from the Odin 3 Portal, after installing main 906ae85 there: "installed, better"): "now this build, release as 2.1.1 stable".
- Backup refs/backup/20261208/main-before-release-2.1.1 = 906ae85a. Release-cut eea13a501d9f983f0105bf10308f13a215de9c99 "Release 2.1.1 (versionCode 34)" (app/build.gradle only: vc 33 -> 34, versionName 2.1.0 -> 2.1.1). Annotated tag v2.1.1 (object 4ead52fd) -> eea13a50.
- Release run 48206163689 (headSha eea13a50) GREEN; main Build 48206158252 GREEN. Release published 20:40 EST, not a pre-release, releases/latest = v2.1.1. 10 APKs, all with sha256 digests.
- Checked: arm64 termux-app_apt-android-7-debug_arm64-v8a.apk sha256 18d3b423...fec6 == GitHub digest; manifest com.termux, versionCode 34, versionName 2.1.1; signing cert SHA-256 B6DA0148... == installed builds (update keeps data).
- Contents since 2.1.0 = d4ba9ec (top bar icons, status line fit, chat tables fit), 4018b61 (landscape height), beaa848 (portrait two-line status line, Hide in Portrait) + docs screenshots. Same app code as 906ae85 (device-tested on the Odin 3 Portal, Duo; beaa848 on FIT, Elite, Red Magic).
- Notes: plain two-sentence opening, What's new, credits (Material Icons, Apache 2.0), install text, compare link.
- Not tested: the 2.1.1 release APK itself on a device; the in-app updater offering 2.1.1 (by code: 2.1.0+meta < 2.1.1, asset name unchanged).

## 2026-12-06 — Merged: portrait two-line status line + status bar hide (main)
- User 17:5x EST: "merge new termux to main". Backup refs/backup/20261206/main-before-status-two-lines = 9d24c19. main fast-forwarded to feature/status-two-lines (beaa848 + log commits); app code == the tested build beaa848 (git diff beaa8481..HEAD outside PROGRESS_LOG is empty).
- Pocket FIT install verified 17:5x EST: install log Success (17:46:38 EST), versionName 2.1.0+beaa848; no com.termux crash after the install. All 3 devices (FIT, Elite, Red Magic) run beaa848.
- Not checked on a device by me: the portrait layout itself (two-line status line, "Hide in Portrait"), the landscape switch rename.
- Not released (2.1.0 stays Latest). Branch feature/status-two-lines kept (delete = user word).

## 2026-12-06 — Portrait: status line on two lines always, status bar hide (feature/status-two-lines, INSTALLED on all 3, MERGED)
- Why: user 17:1x EST (Red Magic screenshot vs Pocket FIT): sessions should be listed above, icons below. Verified: fitStatusLine (TermuxActivity ~1519 @ 9d24c19) chose two lines only when one line left the tabs < STATUS_TABS_MIN_DP (124 dp): Red Magic 440 dp wide + 10 buttons -> two lines; Pocket FIT 501 dp (1080 px @ 345 dpi) + 6 buttons -> one cramped line, tabs cut off. User "do it".
- Then user: "hide Android top notification bar also on portrait" -> new setting KEY_HIDE_STATUS_BAR_PORTRAIT (default on), Settings > Status Bar: "Hide in Portrait" (+ existing landscape switch renamed "Hide in Landscape"); applyLayoutMode picks the orientation's switch (onResume re-applies after Settings). Root view fitsSystemWindows (activity_termux.xml:8) -> no overlap with a camera cutout.
- Built beaa848: portrait twoLines always (fit key includes orientation); landscape unchanged (automatic). CI Build 47709279601 (headSha beaa8481) GREEN (apt-android-5 + 7). arm64-v8a APK sha c6d4d3e0 == CI sums, signer b6da0148 (= installed), new key in dex. STAGED sha-OK on FIT, Elite, Red Magic: Download/NewTermux-status-two-lines-beaa848-arm64-v8a.apk. Install = ask -> USER "all 3": INSTALLED Elite 17:42:43 EST (pm, sshd 9055 + tmux 9133 + TUI Claude 9134 + chat Claude 16591 all protected and survived), Red Magic 17:42:58 EST (adb stream; its in-app Claude ended as warned; app reopened in front); installed base.apk sha c6d4d3e0 == staged on both, no crash. Pocket FIT: USER "install" 17:46 EST -> detached root job (sleep 60; pm install -r; log /sdcard/Download/.nt-install.log), ends the FIT chat session; RESUME: check log Success + versionName 2.1.0+beaa848 + base.apk sha c6d4d3e0 + crash buffer. (Earlier hold reason: its chat Claude runs in the app cgroup (/uid_10183/pid_2266, oom 0) and hosts the DInput vibration helper agent.) Layout not yet checked on any device.

## 2026-12-05 — Merged: bars + chat tables fit, landscape height (main)
- User 17:5x EST: "merge it". Backup refs/backup/20261205/main-before-toolbar-fit = ec1ab94. main fast-forwarded to feature/toolbar-fit (d4ba9ec bars/tables + 4018b613 landscape + log commits); app code == the tested build 4018b613 (git diff 4018b613..HEAD outside PROGRESS_LOG is empty).
- Device-proven on the Red Magic 12 Pro (user screenshots): top bar icons + name (upright + sideways), status line on two lines (upright), landscape (no status bar, tabs in the top bar, no preview row, chat full height with the header words, extra keys under the terminal only). No crashes in logcat after either install.
- Not tested on a device: chat tables fitting the width, long-press button names, status line single-line mode (wide screens), landscape with the keyboard open, the header-word pickers, upright after the landscape build, other devices (FIT/Elite/Duo).
- Not released (2.1.0 stays Latest). Branch feature/toolbar-fit kept (delete = user word).

## 2026-12-05 — Landscape gives the terminal and chat the height (feature/toolbar-fit, building)
- Why: user (17:1x EST) "landscape having sessions basically all cutoff, can't read anything". Measured on the Red Magic landscape screenshot: 440dp = status bar 45 + top bar 48 + preview row 81 + terminal/chat 186 + extra keys 80 (under both panes); the chat had ~14dp for messages.
- Mockups (Download/NewTermux-mockups/4-landscape-ideas.png, 5-landscape-chat-typing-area.png); user: steps 1+2+3 + "add step 4"; 3a (recommended) used since no other pick.
- Built 4018b613: (1) landscape Standard: tabs in the top bar's free middle (top_tabs_scroll, filled with the status line tab code), preview row hidden, follows Show Session Tabs; (2) extra keys ViewPager moved into nt_terminal_column (DrawerLayout full height) → keys only under the terminal in the split; (3) landscape chat: model · effort · context · mode as tappable words in the header line (ChatChip compact), pill row hidden; (4) Settings › Landscape › Hide Status Bar (default on), setSystemBarsState 0/1/2 (fullscreen property respected).
- CI: run 47577556945 (headSha 4018b613) GREEN, both jobs. APK staged /sdcard/Download/NewTermux-landscape-4018b613.apk sha256 b4045987…7c19 (= CI sums), 2.1.0+4018b61 vc33, cert b6da0148 = installed. Installed by the user 17:41:43 EST (installed sha b4045987… = staged); no crash in logcat to 17:42. Layout check: waiting for the user's landscape screenshots.
- User landscape screenshot 17:4x EST (Termux Version 2.1.0+4018b61): PASS all four — no status bar, tabs in the top bar (1:#1 + both chats, current one highlighted), no preview row, chat full height with model · effort · context · Bypass in the header line (~10 lines of messages visible, composer one row), extra keys only under the terminal. Not yet seen: keyboard open in landscape, header-word pickers, portrait after this build. Side note: the user's terminal banner script prints `awk: fatal: cannot open file /proc/uptime ... Permission denied` (banner.sh line 42), not related to this change. Watch: keyboard in landscape with the status bar hidden (TermuxActivityRootView margin), extra keys text-input page, drawers now reach over the keys row.

## 2026-12-05 — Bars and chat tables fit narrow screens (feature/toolbar-fit, building)
- Why: user screenshots (Red Magic 12 Pro, 2.1.0, display 442 dpi = 440dp wide): Standard layout name wrapped "NewT/ermu/X" and clipped; Status line hid the session tabs and pushed the keyboard button off screen; a 4-column chat table hid its first column behind a sideways scroll. Cause: 2.1.0 added the chat button (8 buttons ~420dp); status_buttons wrap_content took the whole line; TableView widths = longest cell × 8dp.
- User picked from mockups (no "More" menu): idea 1 (icons only in the top bar) + idea 4 (status line on two lines) + tables fit the width.
- Built d4ba9ec: AC/Packages/Clear → icons (spellcheck / inventory_2 / cleaning_services, AC tint = on/off with the accent colour), all toolbar buttons 40dp; name shows only when it fits, else logo (fitAppTitle); status line moves the tabs to their own line and spreads the buttons evenly when tabs would get < 124dp (fitStatusLine, wide screens keep one line); tooltips with the button name on long-press (Android 8+, buttons with their own long-press keep it); tables shrink columns to the width (min 64dp, cells wrap), scroll only if still too wide.
- CI: run 47573421033 (headSha d4ba9ec) GREEN, both jobs.
- Installed on the Red Magic 17:03:25 EST (user "install"; system installer opened via termux-am, user tapped Update): installed APK sha256 e4e70175… = staged; no com.termux crash in logcat 17:03–17:04. Layout check: waiting for the user's screenshots (no screen capture without root).
- User screenshots 17:04–17:05 EST (Termux Version 2.1.0+d4ba9ec shown): PASS Standard portrait (name on one line + all 8 icons, nothing cut), PASS Status line portrait (tabs on their own line incl. both chats, 10 icons evenly spread, keyboard button visible), PASS Standard landscape (name + icons, nothing cut). Not yet seen: chat table, long-press labels, Status line one-line mode (landscape layout is set to Standard).
- APK staged on the Red Magic: /sdcard/Download/NewTermux-toolbar-fit-d4ba9ec.apk, sha256 e4e70175…3fca (= CI sums = staged copy), versionName 2.1.0+d4ba9ec vc 33, cert b6da0148… = installed 2.1.0 (in-place update keeps data).
- Resume: install only after the user's yes. The Red Magic runs Claude inside NewTermux (no protected session there), so installing restarts the app and this chat; after reopening, check the installed APK hash, logcat for FATAL, then both layouts (Standard + Status line, portrait + landscape) and a wide table.

## 2026-12-05 — Pocket FIT updated to 2.1.0 with the in-app updater (device-proven)
- User picked the in-app updater. Settings › Updates › Check now found v2.1.0 (from 2.1.0-pre.1+c30106b, 52.2 MB, highlights from the release notes) → Update now → download + SHA-256 check → Android installer → Update, 14:44 EST.
- Result: versionName 2.1.0, versionCode 33, installed APK sha256 0c6fd00d… = the GitHub release digest; NewTermux reopened, no crashes; the protected chat kept running.

## 2026-12-05 — v2.1.0 release screenshots (main, docs)
- User: add screenshots of the new chats, menus and features to the release.
- Made on the Pocket FIT in a clean Demo chat (neutral prompts) and a cleared terminal session (no system-info banner: it shows the IP and weather location); every image checked for private data; the picture-chooser shot cropped to the dialog (the chat behind it showed the time zone); "/" list cropped above the keyboard; all resized to half size.
- 10 images committed to main as docs/screenshots/2.1.0/ (e4555f5); the v2.1.0 release notes got a Screenshots table (raw links pinned to e4555f5). Release stays Latest.
- Cleanup: Demo chat deleted (⋮ › Delete chat), the extra terminal session closed, raw screenshots removed.

## 2026-12-05 — v2.1.0 stable released (main, Latest)
- User: "merge it" (chat avatars) → backup refs/backup/20261205/main-before-chat-avatars = 5316506; main fast-forwarded to 0d6b119; main CI 47557132907 green.
- User: "then release a new stable" → release-cut b1229621 "Release 2.1.0 (versionCode 33)", main CI 47557611131 green; annotated tag v2.1.0 → b122962163b0d4a389f87f84bd6fc60f18c5e5fb; release run 47557986519 green; 10 APKs; not a pre-release; GitHub latest = v2.1.0 (2.0.2 no longer Latest).
- Notes: title "NewTermux 2.1.0", What's new since 2.0.2, credits (ChaliceChore #24/#25; JetBrains Mono + Fira Code — OFL 1.1; Material Icons — Apache 2.0).
- arm64 asset digest sha256:0c6fd00d…. Not installed on a device yet (Pocket FIT runs the same app code as 2.1.0-pre.1+c30106b).

## 2026-12-05 — Header mascot + choose Claude's picture (feature/chat-avatars, device-proven)
- User: a mascot in the chat header next to Chat | Terminal, and a way to replace the Claude logo with it or with their own picture by a tap. Claude Code's own mascot (Clawd) is Anthropic's character, so NewTermux gets original ones: Termy, Shelly, Bitbot (16x16 pixel drawings in Mascots.kt). User picked my suggestion: one picture for all chats, each chat can override.
- Built c30106b: header mascot (Settings › New look › Header mascot, default Termy, or Off; blinks, bobs while Claude works); tap the header avatar → All chats / This chat → Claude mark, Termy, Shelly, Bitbot or Your picture… (center-cropped 256 px PNG); "Use the all-chats picture" clears a chat's own choice.
- CI 47555747736 green; installed on the Pocket FIT 13:52 EST. Tested: mascot in the header, per-chat Shelly, own picture via the photo picker, reset, all-chats Bitbot and back — all pass; settings restored (Claude mark). Not tested: the Header mascot setting's other choices, the bob animation while busy.

## 2026-12-05 — ChaliceChore PRs: reviews posted, #24 + #25 tested and merged (main)
- Re-reviewed #24–#27 against main 7410d2f (= installed 2.1.0-pre.1 app code); all merge cleanly; all four together build (feature/chalice-prs-combined-test c06b827, CI 47551924792).
- User: post the reviews, merge #24 + #25 after a device test, ChaliceChore fixes #26/#27, #27's default is his call.
- Reviews posted: #24 approved, #25 approved, #26 changes requested (templates file can be wiped by one bad entry; symlinked termux.properties; duplicate-name crash), #27 changes requested (key bar colour set by both ModernHost.applyKeys and applyExtraKeysColors; default on vs description; unused themeColors(); swipe popup at 15 %).
- Test build feature/pr24-25-test 2e14cea (main + #24 + #25), CI 47553670884, installed on the Pocket FIT 13:31 EST. #24: running session (sleep 999) closed from the tab menu → tab and process gone, no "[Process completed]". #25: with rounded keys off a pressed key keeps the untouched keys' background (pixel check); rounded keys switched back on.
- Merged on GitHub (merge commits): #24 → 668f6ac, #25 → e7a5cb4; backup refs/backup/20261205/main-before-pr24-pr25 = 7410d2f; main tree = tested build tree (9a06508); main CI 47554514160 green. Not released (2.1.0-pre.1 stays the newest pre-release).

## 2026-12-05 — Merged + pre-release v2.1.0-pre.1 + dependabot (main, released as pre-release)
- User go: "finish everything you just mentioned … hand me finished working installed app".
- Backup `refs/backup/20261205/main-before-new-look` = 33c9a7fc; main fast-forwarded to feature/new-look 7f06c866 (tree = tested build ad9270f + PROGRESS_LOG only).
- Release-cut a7aba026 "Release 2.1.0-pre.1 (versionCode 32)"; main CI 47505456939 green; tag v2.1.0-pre.1 → a7aba026; release run 47505908906 green; pre-release with 10 APKs, Latest still v2.0.2; notes: What's new + credits (JetBrains Mono, Fira Code — OFL 1.1; Material Icons — Apache 2.0).
- Release arm64 APK (sha 0c1b89d2…, = GitHub digest) installed on the Pocket FIT 04:52 EST: versionName 2.1.0-pre.1, vc 32, no crash.
- Dependabot #12 (gradle/actions 6), #13 (checkout 7), #18 (setup-java 6) squash-merged after backup `main-before-dependabot` = a7aba026; main CI 47506619267 green.
- Cleanup: test chat deleted (through its ⋮ › Delete chat), Start model back to Default, test files removed. 17 intermediate test APKs left in the FIT Download (delete = user word); branch feature/new-look kept.
- Open: "Set up Claude" sign-in step not run on a device; ChaliceChore PRs #24–#27 need a rebase onto the new main (review findings in notes).

## 2026-12-05 — Batch 2 + Set up Claude + full device test round (feature/new-look, device-proven)
- User (03:3x EST): "run the tests yourself using root, finish everything you just mentioned … hand me finished working installed app".
- Built dd9fb89: long-press Copy/Share/Select text; permission question inside its tool card; held cross-session messages (set_peer_delivery / peer_message_hold / decide_held_peer_message, formats read from Claude Code 2.1.337); chat names from the first message; Start model / Start effort / Chat button settings; toolbar chat button + "Set up Claude" (installs proot-distro Ubuntu if needed + Claude Code via the official install.sh, then sign-in).
- Setup script proven 03:50 EST in a throwaway container (`NT_DISTRO=nt-setup-test NT_NO_LOGIN=1`): Ubuntu + Claude Code 2.1.337 installed, exit 0; container removed afterwards. Sign-in step not run (would touch the real Ubuntu).
- Device tests (me driving the Pocket FIT with input/uiautomator/screencap, test chat on Haiku): Settings rows, Start model, + long-press → New chat, auto name, "/" list + filter + /context, live model switch (set_model → claude-sonnet-5-5 and back), live effort switch, Stop, Ask first, in-card permission Deny/Allow/Always, AskUserQuestion card, plan Approve, held message Deliver, long-press Copy/Share/Select, saved-picture Saved → delete → Save → Saved, offline queue with real airplane mode (held while offline, sent 2 s after the network came back) — all pass.
- Bugs found and fixed in ad9270f: chat button missing in the status-line bar; notification tap hit Android's auto bundle (own group per chat now); list did not follow a question that appears inside a card; mode chip ignored status frames; delivered peer message showed the raw envelope.
- ad9270f (CI 47504386880 green) installed 04:33 EST; all five fixes retested on the device — pass.
- ChaliceChore PRs #24–#27 reviewed read-only (merge cleanly onto the new look; #24/#25 fine, #26 needs a templates-file fix, #27 needs rework — details in notes). Nothing posted.
- My slips: a Back key with no keyboard open closed NewTermux and Discord came to the front (no taps there, reopened at once); helper reused a stale screen dump once (fixed).

## 2026-12-05 — Chat: offline queue (feature/new-look, building)
- Device: menu outline/dividers (ff57874) user-proven 03:0x EST ("better it worked").
- Why: user asked for offline use. Claude itself needs Anthropic's servers; a local model is possible later (llama-server and Ollama speak the Anthropic Messages API) but was only offered. User picked option 1: queue messages while offline.
- Built b9b094f: network watcher; with no network a message stays in the chat as "Waiting for connection" (Cancel), saved to queue.json (text + images) so it survives a restart; sent oldest first when the network returns, when the app comes back to the front, or when the chat loads online; the message box says "Offline · sends when back online"; guard against starting two Claude runners when several messages flush.
- CI: running. Device test: not yet.

## 2026-12-05 — Menus: thin outline + hairline dividers (feature/new-look, CI green)
- Device test of 67f86de (installed 02:45 EST): 02:46 screenshots — chips Bypass · Opus 5.5 · xhigh · 24 %, model menu, effort menu and context dialog all work. Not yet tested: "/" list, notifications, a live model/effort switch.
- User: menus need a thin outline and thinner dividers between options.
- Built ff57874: shared NtMenu (rounded corners, 1 dp outline) + MenuDivider (0.5 dp hairline) for the chat ⋮, mode, model and effort menus and the settings choice menus; the mode menu also ticks the current mode.
- CI: run 47495871779 green. APK NewTermux-new-look-ff578744.apk staged (sha 215d9b71…, CI = host = device). Device test: not yet.

## 2026-12-05 — Chat: model / effort / context chips, "/" commands, notifications (feature/new-look, CI green)
- Why: user asked for a model chip like the Bypass chip plus other useful chat controls; picked items 1–5 ("do it").
- Checked live first (Claude Code 2.1.337, throwaway stream-json runs): set_model works mid-chat ("default" → claude-opus-5-5), initialize lists 14 models with effort levels and 69 slash commands, apply_flag_settings {effortLevel} changes effort for the session only (~/.claude/settings.json untouched), get_context_usage gives used/max/percent + categories, `/effort` and `/context` typed as messages work (cost 0), `--effort` flag exists.
- Built bd5c54f: model chip (live switch, kept per chat, older models under "More"), effort chip (levels of the current model), context chip (% full, breakdown, Compact now), "/" button + matching commands while typing, notifications when Claude finishes / stops / needs an answer while NewTermux is in the background (tap opens the chat; Settings › New look › Chat notifications).
- CI: bd5c54f failed to compile (my functions setModel/setEffort clashed with the property setters) → renamed in 67f86de; run 47494392312: apt-android-7 hit a Maven Central 429 rate limit, rerun → both green. APK NewTermux-new-look-67f86deb.apk staged (sha 5d7b809f…, CI = host = device). Device test: not yet.

## 2026-12-05 — Chat image viewer: Saved state (feature/new-look, device-proven)
- Why: user — the Save button should read Saved when that picture is already in Pictures/NewTermux and still there.
- Built 3693b16: content hash (SHA-256) → saved name + MediaStore uri in prefs `newtermux_saved_images`; check = file exists (folder readable) or MediaStore row exists; folder scan by size + hash also finds pictures saved with earlier builds; deleted file → Save again. Button: ✓ Saved (green), tap shows where it is.
- CI: run 47491354544 GREEN. APK NewTermux-new-look-3693b165.apk (sha 1e8f1460…, CI = host = device), installed on the Pocket FIT 02:01 EST.
- Device test: 02:04 EST user screenshot — ✓ Saved shown for a picture saved at 01:51 with the previous build (found by content). The 01:51 save itself is confirmed by the file in Pictures/NewTermux. Not tested: delete the file → button back to Save.

## 2026-12-04 — New look: terminal look + Claude chat + shell cards + landscape split (feature/new-look, CI GREEN a27da81a, APK staged, NOT device-tested)

- 22:0x EST CI: run 47469922543 (950485a9) FAILED = 4 Kotlin errors (GradientDrawable.colors shadowed the host
  colors inside apply{}); fix a27da81a (+ Stop shows "Stopped", runner check trusts pid file when /proc is not
  readable, OSC 133 cmdline cut at 1500 chars before the 8192 OSC limit, terminal clears focus under overlays)
  -> run 47470292139 GREEN (both apt-android-5/-7, BUILD SUCCESSFUL, no errors).
- Local checks on the FIT (no device install yet):
  - zsh hook run in a real zsh 5.9 under `script`: A/B/C;cmdline_url/D;exit and OSC 7 emitted, exit codes right
    (echo 0, ls missing dir 2), folder updates after cd.
  - terminal-emulator compiled standalone (javac + small android stubs) and fed that zsh output + synthetic
    streams: blocks with right command/exit/cwd, running snapshot, 120-line scroll kept, 2500 lines -> last
    1999 kept + truncated flag.
  - chat runner end-to-end as the Termux user (uid 10183, Termux mount ns, env -i Termux env): the exact
    runner.sh + claude-cmd.sh the app writes, haiku: proot ubuntu, cd /tmp, replayed user message, Bash tool,
    result; 2nd message via in.jsonl append = 2nd result; kill -TERM runner -> nt_exit 143, fifo + pid removed,
    no leftover processes. Test folder removed.
  - `tmux -L cc new-session -d` from the Termux user works: pane cgroup 0::/, oom_score_adj -1000 (protected).
- APK: termux-app_v2.0.2+a27da81-apt-android-7-github-debug_arm64-v8a.apk sha256
  c019209b6fe184572496e07b68dbeb92970544bbc6f5b85b86bed509bdd3b5aa (= CI sums), versionName 2.0.2+a27da81 vc31,
  cert b6da0148...e5e1 (= installed 2.0.2), fonts + new classes inside. Staged
  /sdcard/Download/NewTermux-new-look-a27da81a.apk (host == device sha).
- 22:4x EST backup of installed 2.0.2 (APK = official release sha dc079594…, prefs, config) + restore.sh on FIT
  /sdcard/Download/NewTermux-backup-20261204 and Elite/Red Magic (fit-restore.sh; dry-run proven from both).
  FIT sshd moved to root cgroup (survives the install).
- 22:5x EST user: "install". Install run by a protected helper in the cc tmux server (~/.nt-install/helper.sh,
  results ~/.nt-install/check.txt); this chat's process was unprotected and closes at install, the helper
  reopens it as tmux session claude-resume.
- 22:59 EST INSTALLED a27da81a (helper: pm Success, sha c019209b…, no FATAL). 23:08 user screenshot after
  "Use new look": panel, spacing, tab chips, bar cursor, smooth lines WORK; extra keys flat (MaterialButton
  tint hides custom backgrounds), tabs all "Shell" (no title through tmux).
- Fix ec11a918: keys via MaterialButton corner radius + fill; tab label from the foreground process / title /
  folder. CI 47477263911 GREEN; APK staged /sdcard/Download/NewTermux-new-look-ec11a918.apk sha 98957f80….
- 23:17 EST INSTALLED ec11a918; 23:21 keys rounded + tab labels claude/claude/~ DEVICE-PROVEN (screenshot).
- 23:22 EST SHELL CARDS CRASH LOOP (3x, app would not open; user turned cards off from the Elite):
  IllegalStateException "Horizontally scrollable component was measured with an infinity maximum width".
  Root cause = nt_content_row LinearLayout (weighted 0dp children, default baselineAligned=true) measures
  children with UNSPECIFIED width; the Compose overlay then had infinite width. Fix c208412:
  baselineAligned="false" + crash guard (crash while overlay shown / in new-look code -> shell cards off,
  toast next start).
- Lessons learned: ComposeView inside a weighted LinearLayout needs baselineAligned=false; new full-screen
  overlays ship with a crash guard.
- 23:35 c2084121 installed: cards crash fix DEVICE-PROVEN 23:36; 23:43 shell cards DEVICE-PROVEN (ok/fail cards,
  colors, Ask Claude, history). 23:46 chat UI + landscape split DEVICE-PROVEN; Claude did not start
  (detection: File.exists() on the container symlink ~/.local/bin/claude) -> b67d9686 (lstat), installed 23:55;
  23:59 CLAUDE CHAT DEVICE-PROVEN end to end (reply, tool card, permission Always, Working/Stop, markdown).
- 12-05: fe57bd2 image attach (stream-json image input verified live) + chats default Bypass + clear ask titles;
  5a75454 StickToBottom (keyboard hid the newest messages); installed 00:21; image attach + keyboard PROVEN.
- User: chats must be automatic + '+' must open a terminal -> old chat switched live to bypass (control request);
  51f40b4 cards_default=false + mode pill follows Claude; 3ebc7ee pinch-zoom text in chat/cards. Installed 00:41,
  user: all working.
- 00:50 this conversation handed off into a chat ("NewTermux new look", --resume, history imported), protected.
- Later fixes (all device/user-proven on the FIT): 12463c8 per-chat/session scroll memory + jump-to-newest
  button; 1de66b7 real Markdown tables + images in replies (![alt](/path), proot paths resolved) + tool-result
  image previews + CHAT_HINT system prompt; 0e808a1 Save button in the image viewer (MediaStore
  Pictures/NewTermux); a950c57 + 61a5b44 typing after an app switch: Termux focused the TerminalView hidden
  behind the chat -> covered terminal locked (non-focusable) + input box focused once the window has focus.
- Resume: open = fresh-install setup (visible New chat, Set up Claude; install route + defaults = user picks),
  fold permission question into its tool card, held cross-session messages in chats. Merge/release = user word. After install: Settings > New look (Use new look / Shell cards /
  Claude chat), long-press + for a new chat. Check logcat for FATAL (com.termux) after each step.

- Why: user wants sessions to look modern ("like a chat session"), picked A (cleaner terminal) + C (Claude
  chat screen, and command cards for normal shell sessions) + landscape split after HTML mock-ups
  (/sdcard/Download/NewTermux-new-look-mockups.html). User: build all of it on one branch, one APK to test at
  the end; leave ChaliceChore's PRs #24-#27 for now.
- Plan / built (first commit):
  - terminal-view: TerminalRenderer line spacing (row height factor, glyph centred, cursor on glyph area) +
    smooth box drawing (light/heavy/dashed lines, rounded corners, diagonals, block elements, ⎿; double lines
    stay font glyphs). TerminalView.setLookOptions().
  - terminal-emulator: OSC 133 (A/B/C;cmdline_url/D;exit) + OSC 7 parsed into ShellIntegration (command
    blocks with styled output captured from the buffer; absolute row counter mAbsScrolled).
  - termux-shared: ExtraKeysView.setModernStyle() (rounded keys with gaps).
  - app: com.newtermux.look (LookSettings prefs `newtermux_look`, LookColors, NewLookScreen in Settings),
    com.newtermux.modern.ModernHost (chat/cards overlay over the terminal, split pane, cards chip, look apply),
    com.newtermux.chat (Claude Code in stream-json mode via runner.sh: in.jsonl -> claude -> out.jsonl, runs in
    the protected `tmux -L cc` server when it exists; tool cards, permission Allow/Always/Deny, AskUserQuestion,
    mode switch, Stop = interrupt, open in terminal = `--resume`), com.newtermux.cards (CardsScreen, zsh hook
    ~/.config/newtermux/shell-marks.zsh + one marked line in ~/.zshrc only when the user turns cards on).
  - Fonts JetBrains Mono 2.304 + Fira Code 6.2 bundled with their OFL licence files (assets/fonts).
  - Paper (light) terminal theme added to the theme list.
  - New chat: long-press + . Chat tabs in the status line and the preview row.
- Protocol checked live on the Pocket FIT (Claude Code 2.1.337, haiku test runs): control_request
  can_use_tool -> control_response allow/deny works, set_permission_mode works, init carries session_id.
- Resume: branch feature/new-look in /root/work/NewTermux-newlook (FIT). Next = CI build, fix compile errors,
  then stage ONE APK and ask the user before installing.

## 2026-11-22 — NewTermux 2.0.2 RELEASED (stable, Latest)

- main Build 45085514935 on the release-cut 9d4f08f9: attempt 1 apt-android-5 failed with Maven Central
  HTTP 429 Too Many Requests (kotlin-gradle-plugin pom) — not our code; `gh run rerun --failed` →
  attempt 2 green (19:03 EST, both jobs BUILD SUCCESSFUL).
- 19:03:44 EST annotated tag v2.0.2 (object ce2486f8) → 9d4f08f9770600dcfedc84b11fed7342ef1f9214.
- Release run 45086554931 (headSha 9d4f08f9) success: BUILD SUCCESSFUL, 0 errors, 0 warnings, no
  annotations → the Node 20 warning seen at v2.0.1 is gone (action-gh-release v3, PR #14, proven).
- Published 00:09 UTC (19:09 EST), 10 assets, all with sha256 digests. Notes from
  /root/work/release-notes-v2.0.2.md, title "NewTermux 2.0.2", `--latest` → releases/latest = v2.0.2.
- Verified arm64 APK: sha256 dc07959407e54606e2fca6c43dd580262f8172904eb02dfdd05478a9768bb4fa = digest;
  cert b6da0148…e5e1; versionName 2.0.2 / versionCode 31; RUN_COMMAND protectionLevel 0x1 (dangerous).
- Not device-tested as a release yet: the Pocket FIT (2.0.1+126a19c, same code) should be offered 2.0.2
  by the in-app updater.

### Start of this release (log written before the tag)

User (~18:50 EST): "make a new stable release". Version 2.0.2 / versionCode 31 (patch: the changes are
fixes; tag v2.0.2 not used by the old numbering line). Contents since v2.0.1: PR #23 (typing box,
user-proven on the Pocket FIT), PR #22 (RUN_COMMAND `dangerous`, fresh installs only), PR #14
(action-gh-release v3 — this release is its first real run). Notes: /root/work/release-notes-v2.0.2.md
on the Pocket FIT (2 in-app highlights, ChaliceChore credited).
Plan: release-cut commit → main Build green → annotated tag v2.0.2 at the full sha → release.yml →
replace notes + `--latest` → verify (latest, tag→commit, run headSha, assets, arm64 sha == digest,
cert, versionName 2.0.2, no Node 20 warning). The FIT (2.0.1+126a19c) should then be offered 2.0.2 by
the in-app updater.


## 2026-11-22 — Dependabot PR #14 merged (action-gh-release v2 → v3); issue replies drafted

User: "yes do that" (merge #14; post replies for #21 + #20 after showing the text; decline + close #19;
leave #8, #10, #11 open as maybe later; #12/#13/#18 left open: no gain, no warnings on normal builds).
- Why #14: the v2.0.1 release run 41130305467 warned "Node.js 20 is deprecated … being forced to run on
  Node.js 24: softprops/action-gh-release@v2". v3.0.0 only moves the runtime to Node 24 (action.yml
  `using: node24`); every input we use (files, tag_name, prerelease, generate_release_notes, body) still
  exists in v3. PR checks (Build apt-android-5/-7) green; a normal Build does not run this action, so the
  real proof is the next release run.
- Backup `refs/backup/20261122/main-before-pr14` = cad978ce; merged with `--match-head-commit 170c050e`
  → merge e4daf5c7 (3 one-line changes: release.yml, build-bootstrap.yml, build-bootstrap-source.yml).
- Earlier note "29e042a5 supersedes the Dependabot PRs" was wrong: it bumped other actions.
- Replies posted after the user's "do it" (11-22 18:39–18:40 EST): #21 issuecomment-7087741415 (PRs merged,
  #23 test result, #22 fresh-install-only finding, extra-keys editor PR welcome; issue left open);
  #20 issuecomment-7087741645 + closed as completed (same cause as #22, workaround: allow-external-apps +
  reinstall Script Runner); #19 issuecomment-7087742273 + closed as not planned (package name is built
  into all Termux packages).
- Open now: issues #8 #10 #11 #21; PRs #12 #13 #18.


## 2026-11-22 — Community PRs #22 + #23 MERGED to main (user go)

User: "yes go ahead with 1-3" (merge #23, merge #22, reply to ChaliceChore after showing the text).
- Backup ref `refs/backup/20261122/main-before-pr22-pr23` = 0a5aa461 (pushed).
- `gh pr merge --merge --match-head-commit`: #22 (7e0c02f2) → merge d74085e2, #23 (c059c197) → merge
  0c14b565. Contributor commits kept as they are (authorship ChaliceChore).
- Merged main tree == tested code commit 0831d5c (git diff empty); vs the installed test build 126a19c4
  only PROGRESS_LOG differs.
- Proof: #23 USER-PROVEN on the Pocket FIT; #22 CI-green but its effect is only on fresh installs
  (Android keeps `normal` on update, see below) → fresh-install behaviour NOT device-tested.
- No release (user's call). Test branch feature/pr22-23-test kept until the user says.

## 2026-11-22 — Test build: community PRs #22 + #23 (feature/pr22-23-test, CI pending, NOT device-tested)

**Why:** ChaliceChore (issue #21) sent two fixes on 11-09:
- PR #22 (7e0c02f2): RUN_COMMAND permission back to `dangerous` (as upstream Termux). fa8d1eb (04-21)
  made it `normal` for the Claude Chat button; 7799e1f removed the button but kept `normal`, so apps
  installed before NewTermux (e.g. MiXplorer "Open in terminal") never get it and fail silently.
- PR #23 (c059c197): toolbar text-input page wraps + scrolls vertically; new HorizontalSwipePageSwitcher
  makes a sideways swipe switch pages instead of moving the caret.

**Review (reading only):** both correct. All users of R.id.terminal_toolbar_text_input use findViewById,
so the new LinearLayout wrapper is safe; drawer mode has no ViewPager. Follow-up idea (not a blocker):
Shift+Enter newlines go raw through session.write; TerminalEmulator.paste() (\n→\r + bracketed paste)
would be safer. Nothing on the Pocket FIT requests RUN_COMMAND except com.termux itself.

**User decision (11-22):** "yes build the test version".

**Built:** branch feature/pr22-23-test = 7e0c02f2 + merge of c059c197 (0831d5c), files identical to the
PR heads; this log commit on top. Not for main: if the test passes, the PRs themselves get merged.

**Test plan (Pocket FIT, Android 14, runs NewTermux 2.0.1 and hosts the Claude session):**
- #23: long text wraps + vertical scroll; swipe right → extra keys, swipe left → text input; tap places
  caret, long-press selects, long-press-drag extends selection; keyboard Send sends text, empty Send =
  Enter; Shift+Enter via `input keycombination KEYCODE_SHIFT_LEFT KEYCODE_ENTER` → new line; accent line
  below text with keyboard open/closed; one-row extra keys height.
- #22: `dumpsys package com.termux` shows `prot=dangerous`; a client app (MiXplorer) can request it and
  "Open in terminal" opens a session in the folder (needs a client app installed - user's call).
- logcat FATAL/ANR check for com.termux.

**CI:** Build run 45080644739 on 126a19c4 (headSha checked) — success, both jobs (apt-android-5/-7);
apt-android-7 job log: BUILD SUCCESSFUL, no `##[error]`, no warnings in the changed files.
**APK checked:** arm64-v8a sha256 5e5a353c0c244620536b809629c05a6d3f307765566133a989eda6ae95d3d8c1
(= CI sha256sums); versionName 2.0.1+126a19c, versionCode 30 (= installed 2.0.1); cert b6da0148…e5e1
(= installed 2.0.1, sha 8765cccd… → in-place update keeps data); manifest RUN_COMMAND
protectionLevel 0x1 = dangerous; class TerminalToolbarViewPager$HorizontalSwipePageSwitcher present.
**Staged:** /sdcard/Download/NewTermux-pr22-23-126a19c4.apk (CI = host = device sha256 5e5a353c…).

**User 11-22 ~18:25 EST: "yes install it".** Install by Claude via `pm install -r` (root). Before it: all
3 Claude panes (tmux -L cc: claude/claude-2/claude-3) checked in cgroup 0::/ oom -1000, outside
Termux's /uid_10183/pid_2913 → expected to survive; reattach = open NewTermux, `cc` once per tab.
First real test of a session surviving an app UPDATE.

**Device test (11-22, Pocket FIT, Android 14):**
- Installed 18:19:17 EST by `pm install -r` → Success; versionName 2.0.1+126a19c, base.apk sha256 5e5a353c…
- All 3 protected Claude sessions (tmux -L cc) SURVIVED the app update: AM killed com.termux pid 2913
  (exit-info reason 16 PACKAGE UPDATED), panes kept pids 14127/20894/23143; `cc` reattached them.
- **#22:** Android refused the change on update: `W/PackageManager: Package com.termux trying to change a
  non-runtime permission com.termux.permission.RUN_COMMAND to runtime; keeping old protection level`;
  dumpsys still `prot=normal`. → #22 only affects FRESH installs; updating users keep `normal`. Not
  tested on a fresh install (would wipe NewTermux data).
- **#23: USER-PROVEN** ("all works", 18:24 EST): wrap + vertical scroll, swipe back to extra keys,
  tap/long-press/long-press-drag, Send + empty Send = Enter, accent line. Shift+Enter not tested.
- No crash-buffer entries, no FATAL/ANR for com.termux after 18:19:17; app pid 18667 unchanged since
  launch 18:19:22.

**Open / Next (user decides):** merge #23 (and #22?) on GitHub; reply to ChaliceChore with the #22
update finding; issue #21 extra-keys editor question; no release until the user says.

**RESUME POINT (11-22 18:06 EST, superseded):** waiting for the user's yes to install (ends the Claude session
running inside NewTermux on the FIT). After restart: verify installed base.apk sha256 == 5e5a353c… and
versionName 2.0.1+126a19c, then run the test plan above, then logcat FATAL/ANR check. No background
jobs. Old note kept for history: wait for the Build run on this commit (assert headSha), download
apt-android-7 arm64-v8a, sha256 vs sha256sums + cert B6:DA:01:48… + versionName 2.0.1+<sha7>, stage
/sdcard/Download/NewTermux-pr22-23-<sha8>.apk (hash host == device), save memory, ASK before install
(install ends this session).


## 2026-10-30 — Cleanup: merged branches + old v2.3.0 release deleted (user)

User: "delete the merged branches and the v2.3.0 release".
- Branches (all verified ancestors of main 3efa7aef) backed up, then deleted on GitHub + locally:
  feature/layout-modes 0f248d60 → `refs/backup/20261030/branch-feature-layout-modes`;
  feature/updater-dual-screen d06c0ee4 → `refs/backup/20261030/branch-feature-updater-dual-screen`;
  feature/deck-session-refresh 4ab3b161 → `refs/backup/20261030/branch-feature-deck-session-refresh`.
- Release v2.3.0 (old numbering, published 2026-03-06, 10 APKs / 554 MB) deleted; its JSON (notes,
  asset names/sizes/sha256 digests) saved locally at /root/work/backups/newtermux-release-v2.3.0-
  20261030.json (APK files not kept). Tag v2.3.0 KEPT (lightweight → 51b96a8d). Releases list now
  starts with NewTermux 2.0.1 (Latest), 2.0.0, 1.6.2.
- Then (user: "delete feature/compose-migration too"): e52ac5ee (2026-08-09, merged into main) →
  backup `refs/backup/20261030/branch-feature-compose-migration`, deleted on GitHub (no local copy).
- Left as they were: claude-integration, test, feature/session-pip-view, 4 dependabot branches;
  old-numbering tags.

## 2026-10-30 — NewTermux 2.0.1 RELEASED (stable, Latest): deck session list + long-press menu

- **Updater proven end to end with a real release (22:12 UTC):** the Duo (test build 2.0.0+c586f49)
  updated itself to v2.0.1 through the in-app updater: cache/updates/termux-app_apt-android-7-debug_
  arm64-v8a.apk (53975850 bytes, sha256 8765cccd… = release asset) → package installer InstallSuccess
  → installed versionName 2.0.1 / versionCode 30, base.apk sha256 8765cccd…. No ANR/FATAL.

- Release run 41130305467 (headSha 61c13912) success; 10 assets; notes from
  /root/work/release-notes-v2.0.1.md (2 highlights), title "NewTermux 2.0.1", `--latest`;
  releases/latest = v2.0.1. Verified: arm64 APK sha256 8765cccdef1e6f69c09d49580bea5079d69c72ccfca064402a93bed6be67f54e
  = GitHub digest; cert B6:DA:01:48…; manifest versionName 2.0.1; tag → 61c139123f07.
- Slip: PROGRESS_LOG commit ffce3e5e was pushed to main during the release run; the run built
  61c13912 (from the tag), so the release is unaffected.

- Release-cut 61c13912 "Release 2.0.1 (versionCode 30)"; main Build 41129393649 green.
- Annotated tag v2.0.1 → 61c139123f073508166fd5bfb6b67b286b6b6a78; release workflow run 41130305467.
- **RESUME POINT (21:20 UTC, user going offline):** when back: confirm run 41130305467 success →
  `gh release edit v2.0.1 --title "NewTermux 2.0.1" --notes-file /root/work/release-notes-v2.0.1.md
  --latest` → verify latest = v2.0.1, assets, APK sha256 == digest, cert, versionName 2.0.1.

**User decision (2026-10-30):** "go ahead and release it as v2.0.1". Tested build = c586f49b; branch
head differs only in PROGRESS_LOG.md. Backup ref before the merge:
`refs/backup/20261030/main-before-deck-session-refresh` = 6fe69410.

## 2026-10-30 — Fix: dual-screen deck showed no sessions + long-press menu (feature/deck-session-refresh, DEVICE-PROVEN)

**Device test (c586f49b installed 16:57 EDT; sha256 21d52cfb… verified):** user: "installed and it's
working correctly". Evidence: notification went 5 → "1 session" (Close session on the deck);
screencap display 2 (20:58 UTC) shows the long-press menu for "1:Claude" (Rename / Close session /
Cancel over the dimmed deck), deck lists 1:Claude + New; no new ANR (newest still 14:31 from
95ff96a2), no com.termux FATAL; tombstone_28 = Magisk `content` notice. Copies:
/sdcard/Download/NewTermux-dual-screen-{top,bottom}-20261030-2058.png. → Ready for v2.0.1 on the
user's word.


**CI:** Build run 41125794792 on c586f49b — success (BUILD SUCCESSFUL, 0 errors, no Kotlin w:/e:).
**Staged:** `/sdcard/Download/NewTermux-deck-longpress-c586f49b.apk` (versionName 2.0.0+c586f49,
versionCode 29), sha256 21d52cfb99f339d18cfb113a2757a240212fd911a25159e540c574468a2d8cbf
(CI = host = device), same cert.

**CHECKPOINT / RESUME POINT (21:00 UTC):** user installs (ends the session). After `cc -c`: verify
sha256 21d52cfb… + versionName 2.0.0+c586f49; test long press on a deck session → menu; Rename →
dialog on the main screen, keyboard on the bottom; Close session → tile disappears, notification
count drops; Cancel / tap outside closes the menu; no ANR/FATAL. Then v2.0.1 only on the user's word.


**Device test (df01851c installed 16:42 EDT; sha256 5a70ea38… verified):** session list FIXED —
screencap display 2 shows 3:#3 (current, highlighted), 4:#4, 5:#5, New with 1–2 scrolled off left;
notification "5 sessions". No new ANR. User: "I cannot long press any of them to rename or close"
→ tiles only had onClick. Added: long press → menu drawn inside the deck (label, Rename, Close
session, Cancel; scrim tap = cancel), calling new TermuxActivity.renameSession/closeSession (same
as the session tab menu; rename dialog on the main screen).


**CI:** Build run 41123994051 on df01851c — success (BUILD SUCCESSFUL, 0 errors, no Kotlin w:/e:).
**Staged:** `/sdcard/Download/NewTermux-deck-refresh-df01851c.apk` (apt-android-7 arm64-v8a,
versionName 2.0.0+df01851, versionCode 29 = installed release → in-place), sha256
5a70ea388bb25ade7019ad32e5e19c61d94b7779281943f0d0fb14220cad877e (CI = host = device), same cert.

**CHECKPOINT / RESUME POINT (20:42 UTC):** user installs (ends the session). After `cc -c`: verify
sha256 5a70ea38… + versionName 2.0.0+df01851; screencap display 2: SESSIONS shows every session the
notification counts; open/close/switch a session → deck follows; no ANR/FATAL. Then (user's word)
release as v2.0.1: merge to main with backup ref, release-cut commit (versionCode 30, 2.0.1), tag,
notes, --latest, verify.


**Found on v2.0.0 (installed 16:27 EDT via the in-app updater; base.apk sha256 e31821f6… = release
asset, versionCode 29):** user: "my second screen is not showing all of my open sessions and I know
there should be three or four". screencap display 2: SESSIONS row = only "New"; the service
notification: "4 sessions (wake lock held)"; one TermuxActivity (t169) bound to TermuxService.
Cause: with strong skipping (Kotlin 2.2.20 Compose compiler) Sessions(act, colW) was skipped on
every recomposition (same args) → it kept its first composition from before the service bound
(cold start) → empty forever; same latent issue for Commands/Header and the current-session
highlight. Fix: each reads DeckBridge.version itself.

## 2026-10-30 — NewTermux 2.0.0 RELEASED (stable, Latest)

- Release-cut commit 639078bf "Release 2.0.0 (versionCode 29)"; main Build 41116534274 green.
- Annotated tag `v2.0.0` (tagger The412Banner) → 639078bfaead88081d8efe3ef32e773b3efff5b4; release
  workflow run 41117352348 (headSha 639078bf) success; 10 assets (termux-app_apt-android-7-debug_
  {arm64-v8a,armeabi-v7a,x86,x86_64,universal}.apk + newtermux-test-coexist_demo_*), not prerelease.
- Notes replaced (title "NewTermux 2.0.0"; What's new = 4 "- **Title.**" highlights for the in-app
  dialog; updating/installation; updater credited as ported from Bannerlator) and `--latest` set
  (old v2.3.0 release has higher semver); releases/latest = v2.0.0.
- Verified: downloaded arm64 APK sha256 e31821f6fddd6faa4f85a20d5d91910be15561cda2332f0b8732203b824b070f
  = GitHub asset digest; cert B6:DA:01:48… (same as 1.6.2); manifest versionName 2.0.0; dex has
  UpdateManager + ControlDeckPresentation.
- Open (user's call): old v2.3.0 release page (old numbering) still listed; merged branches
  feature/layout-modes + feature/updater-dual-screen kept (delete only on the user's word).

## 2026-10-30 — Updater + dual screen MERGED to main (e70fdfd5); stable v2.0.0 release

**User decision (2026-10-30, after ✕/reopen and leave/return checks):** "all good, merge and
release a new stable". Tested build = c39726b4; branch head differs only in PROGRESS_LOG.md.
Backup ref before the merge: `refs/backup/20261030/main-before-updater-dual-screen` = ca866a17.
Merge e70fdfd5 (--no-ff): tree == branch tree, code == tested c39726b4.
**Version decision:** v1.7.0 is taken by an old-numbering tag; user first picked v1.6.3, then:
"make it 2.0 actually" → versionName 2.0.0 / tag v2.0.0 (free: no tag, no release), versionCode 29.
Release-cut commit next, tag after main CI is green.

## 2026-10-30 — In-app updater + dual screen (feature/updater-dual-screen, updater + dual screen DEVICE-PROVEN; ✕/reopen + leave/return pending)

**Device test round 6 (c39726b4, user-driven, 15:29–15:30 EDT):** updater end to end with the
test-build "Pretend 0.0.0" switch: check → pill "Update available · v1.6.2 · 51.3 MB" (Screenshot_
20261030-153016, top-right of the terminal); download to cache/updates/termux-app_apt-android-7-
debug_arm64-v8a.apk = 53818921 bytes, sha256 8caee7f25efdc1749916af76bb63e81fe3e17c3ba5b5eece4b971ad12570048f
= the GitHub asset digest; installer opened (logcat: InstallStaging → PackageInstallerActivity
displayed 15:29:43); user cancelled (installed build unchanged). Deck back on the bottom screen
with Gboard over it. No new ANR/FATAL. → Updater: DEVICE-PROVEN. "Pretend 0.0.0" still ON
(user should turn it off). Remaining before merge: ✕/reopen button, leave/return.


**Device test round 5 (c39726b4 installed 15:22 EDT; verified sha256 451713b3…, versionName
1.6.2+c39726b; tree clean):** driven by Claude with `input -d 2` (announced to the user first):
- Deck up (screencap display 2), focus: display 0 TermuxActivity, display 2 launcher.
- `input -d 2 tap 1043 56` (deck ⚙) → SettingsActivity task #163 on display 2 (mFocusedApp there);
  screencap: bottom = Settings, top = terminal still visible and updating. PASS.
- `input -d 2 keyevent KEYCODE_BACK` → Settings gone, display 2 focus = launcher, deck back
  (screencap; Gboard over it as the terminal regained focus). PASS.
- No ANR since install (newest still 14:31 from 95ff96a2), no com.termux FATAL.
- Remaining before merge: updater flow on device, ✕/reopen button, leave/return.


**CI:** Build run 41113058327 on c39726b4 — both jobs success. The API showed some steps as
in_progress/null after completion (GitHub reporting glitch); verified via the job log instead:
BUILD SUCCESSFUL, 0 ##[error], all 6 apt-android-7 artifacts uploaded. dex has openOnSecondScreen,
isSecondScreenBusy, setLaunchDisplayId, ControlDeckPresentation.
**Staged:** `/sdcard/Download/NewTermux-updater-dual-c39726b4.apk`, sha256
451713b3f072c22d503889b23afe1288ddf150ae8394d06764db05bbeb2dedd1 (CI = download = host = device),
same cert.

**CHECKPOINT / RESUME POINT (19:20 UTC):** user installs (ends the session). After `cc -c`: verify
sha256 451713b3… + versionName 1.6.2+c39726b, no ANR/FATAL. Test: deck ⚙ → Settings on the bottom
screen, terminal readable on top (screencap both: display 0 = terminal, display 2 = Settings);
Appearance from there stays on the bottom; Back out of Settings → deck returns; status-line ⚙ with
the deck closed → Settings on top as before; then the updater flow + ✕/reopen + leave/return.


**User request (Screenshot_20261030-150724: Settings covering the top screen):** "because we are
using dual screen and the settings cog is on the second screen below, can the app settings open on
the second screen leaving the session viewable and readable on the top screen still?"
→ openSettings(): with the deck showing, SettingsActivity starts on the second display
(setLaunchDisplayId, NEW_TASK|MULTIPLE_TASK). DeckBridge tracks our activities on that display
(ActivityLifecycleCallbacks, weak set); the deck is hidden while any exist and returns when the last
is destroyed (also after a 3 s launch timeout). applyLayoutMode keeps the top screen terminal-only
meanwhile. Settings' own screens (Appearance, Package/SSH/File manager, installer prompt) open on
the same display.


**Device test round 4 (4a57e94a installed 14:46 EDT; verified sha256 340106bb…, versionName
1.6.2+4a57e94):** user: "things look like they are working now". Measured 18:47 UTC:
- screencap display 0 (1920×1080): terminal only, system bars hidden. screencap display 2
  (1280×960): deck with Gboard drawn over it. Copies: /sdcard/Download/NewTermux-dual-screen-
  {top,bottom}-20261030-1447.png.
- dumpsys: display 2 mCurrentFocus/mFocusedApp = SecondaryDisplayLauncher; display 0 =
  TermuxActivity; mDisplayIdToShowIme=2, mInputShown=true.
- No ANR since install (only the 14:31 one from 95ff96a2; /data/anr unchanged), no com.termux
  FATAL. → Dual screen: DEVICE-PROVEN (deck, keyboard over deck, typing, no ANR — user + dumpsys).
- Still to test: updater flow on device (pretend 0.0.0 → dialog → download → cancel at the
  installer; pill), ✕/reopen button, leave/return.


**CI:** Build run 41108355586 on 4a57e94a — success (both jobs; BUILD SUCCESSFUL, no Kotlin w:/e:).
APK: manifest has no ControlDeckActivity; dex has ControlDeckPresentation (extends
android.app.Presentation), its onCreate addFlags(0x00020008).
**Staged:** `/sdcard/Download/NewTermux-updater-dual-4a57e94a.apk`, sha256
340106bbc5e038aae678fb8ac449347df96dd00d49fb5507f3551d05dcac002d (CI = host = device), same cert.
User had set Landscape → Status line (interim advice) — must set Dual screen again to test.

**CHECKPOINT / RESUME POINT (18:55 UTC):** user installs (ends the session). After `cc -c`: verify
sha256 340106bb… + versionName 1.6.2+4a57e94, crash buffer + `ANR in com.termux` (must be none).
Test: Landscape → Dual screen; deck on the bottom screen; tap the terminal → keyboard on the bottom
screen over the deck AND typing works (dumpsys: display 2 mFocusedApp = launcher, not com.termux);
press the bottom ▼/Back → no ANR; tap deck buttons/keys/scroll pad → terminal keeps input; ✕ →
status line + reopen button; leave/return; then the updater flow (pretend 0.0.0 → CANCEL at the
installer; pill).


**Device test round 3 (95ff96a2 installed 14:30 EDT; verified sha256 20f1d1bc…):**
- User: "getting an error now and the keyboard still does not show despite getting a navigation
  button and when I press that the keyboard does appear for a second until I try to type then it
  disappears again" + "not responding pop-up still keeps happening".
- logcat: `ANR in com.termux (com.termux/com.newtermux.deck.ControlDeckActivity)`, Reason:
  `Input dispatching timed out (Application does not have a focused window)` (14:31:05; trace
  /data/anr/anr_2026-10-30-14-31-03-321). Cause: an Activity on display 2 = that display's focused
  app; with a NOT_FOCUSABLE window, key events to display 2 (its Back/▼ button) have no target →
  ANR. Touching it also moved focus off the terminal (this device does not multi-resume) → the
  keyboard closes on typing. The translucent theme could not fix focus.
- Fix: deck = `ControlDeckPresentation` (android.app.Presentation of TermuxActivity on display 2,
  FLAG_NOT_FOCUSABLE | FLAG_ALT_FOCUSABLE_IM, Compose with the activity's lifecycle owners). No
  activity on display 2 → launcher stays focused/visible there (keys + keyboard work as without the
  deck). Removed ControlDeckActivity, its manifest entry and Theme.NewTermux.Deck. Interim advice
  to the user: Landscape → Status line until the new build.


**CI:** Build run 41106177559 on 95ff96a2 — success (both jobs; BUILD SUCCESSFUL, no Kotlin w:/e:).
resources.arsc contains Theme.NewTermux.Deck.
**Staged:** `/sdcard/Download/NewTermux-updater-dual-95ff96a2.apk`, sha256
20f1d1bc23606efa9a02e0fdf5208579b686407b82ab95b34fd1382cd21d7b96 (CI = host = device), same cert.

**CHECKPOINT / RESUME POINT (18:35 UTC):** user installs it (ends the session). After `cc -c`:
verify base.apk sha256 == 20f1d1bc… + versionName 1.6.2+95ff96a + crash buffer. Test FIRST: tap
the terminal with the deck up → Gboard visible on the bottom screen over the deck (dumpsys:
launcher task visible=true behind the translucent deck). Then ✕ → status line stays (touching the
terminal must NOT reopen the deck) → dual-screen button reopens it; leave/return reopens it; then
the updater steps (pretend 0.0.0 → dialog → download → CANCEL at the installer; pill).


**Device test round 2 (9edc8ab0 installed 14:16 EDT; verified sha256 13d1f3c3…, versionName
1.6.2+9edc8ab; no NewTermux crash):**
- Deck grid layout as requested (screencap of display 2): New tile = preview size, 4 aligned
  columns, uniform 36dp header buttons, scroll pad right column. OK.
- Events log: deck launched 14:17:51 (394 ms), finished 14:18:00 by app-request right after a tap
  (✕). The Duo pauses/resumes TermuxActivity when focus moves between screens
  (`wm_pause_activity … top-resumed-changed`) → resetting userHidden in onResume would reopen a
  closed deck → moved to onStart.
- BUG (user): "keyboard still does not show up on the second screen like it should on top of the
  app". dumpsys: IME window #21 above deck #22 (ALT_FOCUSABLE_IM works), isVisible=true,
  mInputShown=true, nav bar shows the IME-back ▼ — but nothing drawn. Cause:
  `imeControlTarget in display# 2` = SecondaryDisplayLauncher, which is `visible=false` under the
  opaque deck → never runs the IME show animation. Fix: translucent deck theme (launcher stays
  visible behind it). Making the deck focusable was rejected: Gboard text would go to the deck.


**CI:** Build run 41104339557 on 9edc8ab0 — success (both jobs, no failed steps; job log BUILD
SUCCESSFUL, no Kotlin w:/e: lines). APK checked with dexdump: ControlDeckActivity.onCreate loads
0x00020008 (FLAG_NOT_FOCUSABLE | FLAG_ALT_FOCUSABLE_IM) before addFlags; onStop → finish();
status_btn_deck and ic_dual_screen present.
**Staged:** `/sdcard/Download/NewTermux-updater-dual-9edc8ab0.apk` (apt-android-7 arm64-v8a),
sha256 13d1f3c3a61b378c795b67de08b9d5e334a283777650d5862615022d0d21b72e (CI = host = device),
cert B6:DA:01:48… (same as installed 1.6.2+8a761e9) → in-place update.

**CHECKPOINT / RESUME POINT (18:16 UTC):** user installs it (ends the session). After `cc -c`:
verify base.apk sha256 == 13d1f3c3… + versionName 1.6.2+9edc8ab + crash buffer. Then test:
deck grid (+ New tile = session size, columns line up, header buttons equal), scroll pad on the
right, keyboard (tap the terminal → Gboard shows on the bottom screen ABOVE the deck), switch to
another app → deck closes / bottom screen back → return → deck back, ✕ → status line +
dual-screen button → tap → deck back, Home on the bottom screen → deck closes + status line;
then the updater steps (Updates → Check now, pretend 0.0.0 → dialog → download → CANCEL at the
installer, pill).


**Device test round 1 (8a761e9c installed 14:01 EDT; verified base.apk sha256 3dbb7f7d…,
versionName 1.6.2+8a761e9):**
- Startup update check ran: cache/update_latest.json = v1.6.2 at 14:01, prefs update_last_check
  set; correctly no pill (installed 1.6.2+…). Release asset has a GitHub digest (sha256:8caee7f2…).
  Highlights parse to 4 items; title kept backticks → fixed. (Info-level logcat lines from the app
  are not shown on this ROM, so file evidence was used.)
- Dual screen works (Screenshot_20261030-140244, both screens 1920×2040): top = terminal only,
  bars hidden; deck on the bottom with header, sessions (live preview), commands, keys.
- BUG: scroll pad had zero height (deck content > 480 dp minus the bottom nav bar).
- BUG (user): "my keyboard pops up on the second screen but it wouldn't with that on it".
  Cause: Retroid system setting `ime_show_on_second=1` → IME on display 2
  (`mDisplayIdToShowIme=2`, InputMethod window mDisplayId=2); a FLAG_NOT_FOCUSABLE window is
  Z-ordered above the IME, so the deck covered the keyboard. Also the deck stayed up while the user
  was in Discord on the top screen.
- User: how does the second screen come back after closing it? (was: only by resuming NewTermux)
- User: "+" tile was bigger than the session tiles; wants everything lined up and organized.

**Fix commit e2d02ab:** deck FLAG_ALT_FOCUSABLE_IM (keyboard above the deck); deck closes in
TermuxActivity.onStop and reopens in onResume, and closes itself when covered on the second
screen; status-line button `status_btn_deck` (ic_dual_screen) reopens it; deck on one 4-column
grid (session/new/command tiles one column wide, 8dp gaps, 36dp header buttons, scroll pad right
column, keys full width); highlight titles without backticks; deck refresh before early returns.


**Why:** user: "do we have an app updates also and update notification pills similar to how
bannerlator works? if not can we add it also" (verified: NewTermux had no update code) and then
"merge what we have then build the updater and phase 2 together on the same branch and hand me
a new APK to test". Branch `feature/updater-dual-screen` off main ca866a17 (layout modes merged).

**Built (commit 2d50b1d):**
- Updater `com.newtermux.update` — ported from Bannerlator `core/UpdateManager.kt` +
  `ui/UpdateCards.kt` (@9846e8c6, same author), simplified: GitHub releases API only
  (`releases/latest`, or the newest release when "Include prereleases" is on), 6 h cooldown,
  semver compare on the tag vs BuildConfig.VERSION_NAME (`+build` ignored → CI builds don't
  nag). Asset: `termux-app_<TERMUX_PACKAGE_VARIANT>-debug_<abi>.apk` (demo:
  `newtermux-test-coexist_demo_<abi>.apk`, fallback universal). Download to cacheDir/updates,
  size + GitHub asset `digest` sha256 check, install via `UpdateFileProvider`
  (`${applicationId}.updates`). UI: pill (top-right of the terminal, below the header),
  highlights from "- **Title.** text" bullets in the release notes, download/failed cards;
  overlay ComposeView never takes focus. Settings → Updates (check now, notify, prereleases,
  skipped version, release page, test-build-only "pretend 0.0.0").
- Dual screen `com.newtermux.deck` — Landscape → "Dual screen" (only offered when
  `DisplayManager.DISPLAY_CATEGORY_PRESENTATION` has a non-private display; the Duo's display 2
  has FLAG_PRESENTATION|FLAG_TRUSTED). Top: terminal only + system bars hidden.
  `ControlDeckActivity` on the second display via `setLaunchDisplayId` (FLAG_NOT_FOCUSABLE,
  own taskAffinity): toolbar actions (performClick on the real buttons), live session previews
  (MiniTerminalPipView), drawer commands (reuses the drawer's buttons, long-press = edit),
  extra keys (TermuxActivity.getExtraKeysView() returns the deck's keys while up, so CTRL/ALT
  work), scroll pad (new `TerminalView.scrollByRows`). Deck closed (✕/Back/system) → status
  line on the top screen until NewTermux is resumed; launch not seen in 3 s → same fallback.

**CI:** Build run 41099978064 on 8a761e9c — success (both jobs, no failed/skipped steps; job log
BUILD SUCCESSFUL). Checked in the APK: manifest has ControlDeckActivity, UpdateFileProvider with
authority com.termux.updates, deck taskAffinity com.termux.deck; dex has the update/deck classes and
TerminalView.scrollByRows; res/xml/newtermux_update_paths.xml present.
**Staged:** `/sdcard/Download/NewTermux-updater-dual-8a761e9c.apk` (apt-android-7 arm64-v8a),
sha256 3dbb7f7d0ef2d75e6cb5d23cfdd27ef04d64061f50ad9c2acf3ad7bd76a1aac2 (CI list = host = device),
cert B6:DA:01:48… (same as installed 1.6.2+3541ee1) → in-place update.

**CHECKPOINT / RESUME POINT (17:56 UTC):** user installs it (ends the session). After `cc -c`:
verify base.apk sha256 == 3dbb7f7d… and versionName 1.6.2+8a761e9, crash buffer. Test plan:
1. Settings → Updates: installed version, Check now ("up to date (v1.6.2)").
2. Test build → "Pretend this is version 0.0.0" on → Check now → dialog for v1.6.2 (highlights
   from the release notes) → Update now → install-permission prompt if needed → download card →
   Android installer appears → CANCEL there (installing v1.6.2 would remove the test build).
3. Back on the terminal (pretend still on, Dismiss not used): pill top-right below the header.
4. Settings → Appearance → Landscape → Dual screen → back: top = terminal only, bars hidden;
   bottom screen = deck. Try: tabs/previews switch, a drawer command, extra keys incl. CTRL+C,
   scroll pad, AC/mic/settings/+, ✕ → status line returns on top; reopen NewTermux → deck back.
5. Hardware/controller input still goes to the terminal while the deck is up.
6. logcat NT_UPDATE / NT_DECK, crash buffer (ignore Magisk `content` tombstones, gms lowpool).

## 2026-10-30 — Layout modes phase 1 MERGED to main (status line); next: updater + dual screen on one branch

**User decision (2026-10-30):** "merge what we have then build the updater and phase 2 together on
the same branch and hand me a new APK to test". Merged with three small confirmations still open
(drawer −/+ row fully visible at the end of the scroll, AC/mic colors, status line above the soft
keyboard). Tested build = 3541ee19; the branch head differs from it only in PROGRESS_LOG.md.
Backup ref before the merge: `refs/backup/20261030/main-before-layout-modes` = 6001da84.

## 2026-10-30 — Layout modes: status line + dual screen (feature/layout-modes, phase 1 fix build 3541ee19 installed, round 3 mostly PASS)

**Device test round 1 (Duo, build ec53f974 installed 12:39 EDT, verified: base.apk sha256 1338690f…,
versionName 1.6.2+ec53f97):**
- OK: Settings → Appearance → Layout section renders (screencap); Landscape → Status line works
  (bottom line: ☰, tabs `1:Claude` `2:#2`, toolbar buttons, ⌨); ☰ opens the left drawer; ⌨ opens
  the right keys drawer (user has extra keys in drawer mode); tabs listed per session.
- BUG (pre-existing, more visible now): left drawer not scrollable — buttons past the bottom are cut
  off (Screenshot_20261030-124127).
- BUG: long-press on a status-line tab → NtPopupMenu `showAsDropDown()` clipped by the nav bar
  (tiny box under the tab, Screenshot_20261030-124250). Cause: popup height WRAP_CONTENT, so
  PopupWindow can't detect the overflow and never flips above the anchor.
- Request: thin divider under the status line (separate it from the nav bar).
- Crash buffer: one tombstone at 12:39:09 = Magisk's `content call … notify from.uid 10122` (root
  notice when NewTermux's startup `su -c id` ran) → ClassNotFoundException: this ROM has no
  `/system/bin/content` / `content.jar`. Not NewTermux code (RootToggleManager unchanged on branch).
- Not yet tested: AC/mic colors, rotation to portrait, portrait status line, soft keyboard.

**Fix commit 118134e1:** left drawer → ScrollView (`left_drawer` id kept; not referenced in Java),
NtPopupMenu measures its final height (EXACTLY width) and sets it, 1dp divider under the status line.

**Device test round 2 (still on ec53f974):** rotate to portrait → standard header back, toolbar
buttons restored in original order (Screenshot_20261030-124940, 1080×1920); rotate back →
status line again (…-125012). Prefs file: `layout_landscape=status_line`, no `layout_portrait`
(portrait status line not tried yet). No NewTermux crash/FATAL/ANR since install (only the Magisk
`content` tombstone; 07:32–08:47 FATALs are com.google.android.gms). Not yet confirmed: AC/mic
colors, portrait status line, soft keyboard with the status line.

**CI:** Build run 41092918904 on 3541ee19 — success (both jobs, no failed/skipped steps).
**Staged:** `/sdcard/Download/NewTermux-layout-modes-3541ee19.apk`, sha256
0f575fb6a3e8f93a6cc7eeebc31789c13476178f817a72cbe295a525118c9f38 (CI list = download = host =
device), cert B6:DA:01:48… (same as installed) → in-place update.

**Device test round 3 (build 3541ee19 installed 12:58 EDT; verified base.apk sha256 0f575fb6…,
versionName 1.6.2+3541ee1):**
- Divider under the status line: measured on screencap, #333333 at rows 982–983 (top divider
  902–903), nav bar below. PASS.
- Left drawer scrolls (Screenshot_20261030-131009: EXPORT SCREEN scrolled off, all three "Long
  press to set" slots reachable). The −/+ row is half visible in that shot — asked the user
  whether it shows fully at the end of the scroll.
- Tab long-press → Rename/Close opens ABOVE the tab, fully visible (…-131021). PASS.
- Portrait status line (…-131057, 1080×1920): fits, dividers both sides. PASS. Prefs:
  layout_portrait=status_line, layout_landscape=status_line.
- No com.termux FATAL/ANR; newest tombstone = Magisk `content` notice (12:58); 13 FATALs = gms.
- Not confirmed yet: AC/mic colors, soft keyboard with the status line.

**CHECKPOINT (16:53 UTC) — RESUME POINT:** user installs 3541ee19 (ends the Claude session). After
`cc -c`: verify `pm path com.termux` base.apk sha256 == 0f575fb6… and versionName 1.6.2+3541ee1;
then test: left drawer scrolls; tab long-press menu opens ABOVE the tab; divider under the status
line; AC/mic colors; Portrait → Status line; soft keyboard (tap terminal) with the status line;
crash buffer + FATAL check. Then ask the user about phase 2 (dual screen).

**Why:** On the Retroid Pocket Duo in landscape (1920×1080 top screen) the terminal only gets
685 px of height (≈22 rows): the toolbar (95 px) and session preview row (158 px) take the rest.
The user picked two layouts from a mockup page (`/sdcard/Download/NewTermux-landscape-layouts.html`):
6 = tmux-style status line (portrait AND landscape) and 12 = dual screen (Duo bottom screen).
They go in Settings → Appearance as optional layouts, default Standard.

**Plan:**
- Phase 1 — status line, both orientations (this commit).
- Phase 2 — dual screen: control deck activity on display 2 (Duo bottom screen, 1280×960,
  `dumpsys display` id 2, runs Launcher3 SecondaryDisplayLauncher), top screen terminal only.

**Built (phase 1, commit 2c5dcadf):**
- `NewTermuxSettings`: `layout_portrait` / `layout_landscape` (String: `standard`, `status_line`).
- `newtermux_status_line.xml` (40dp, included at the bottom of `activity_termux.xml`):
  ☰ (left drawer), text session tabs `1:name` (tap = switch, long-press = Rename/Close),
  toolbar buttons, ⌨ (right drawer in drawer mode, else show/hide the extra keys row).
- `TermuxActivity`: `applyLayoutMode()` from `onResume()` and a new `onConfigurationChanged()`
  (the manifest's configChanges includes orientation, so the activity is not recreated).
  `setStatusLineMode()` MOVES the toolbar buttons between the toolbar row and the status line,
  so their listeners and state colors (root, STT, AC) keep working. `updateSessionTabs()` also
  fills the status-line tabs.
- `ThemePickerActivity` (Settings → Appearance): new "Layout" section at the top with
  Portrait / Landscape choices.

**CI:** Build run 41087636857 on ec53f974 — success (both jobs; no failed/skipped steps; no
warnings in changed files).

**Staged:** `/sdcard/Download/NewTermux-layout-modes-ec53f974.apk` (apt-android-7 arm64-v8a,
sha256 1338690f87d37a491607c22747b3264d089b00010460e761228a08d6c7c98663, same on CI list, host,
device). Signed with the same cert as the installed v1.6.2 (sha256 B6:DA:01:48…E5:E1), versionCode
28 → in-place update, data kept.

**Device test:** not done. CHECKPOINT 2026-10-30 ~16:45 UTC: the user is installing the staged APK
themselves. The Claude session runs inside NewTermux on the Duo (cgroup `/apps/uid_10122/…`, plain
`cc` alias, no tmux), so the install ends it. Memory (newtermux-project, newtermux-log, devices,
termux-setup, device-launch-tests, session-workflow, confirmed-issues + index) updated and synced
before the install. Restart with `cc -c` (continues the last chat).

**Resume point:** branch `feature/layout-modes` in `/root/work/NewTermux` (Duo). If the install
happened: check `dumpsys package com.termux` lastUpdateTime + base.apk sha256 == 1338690f…, then
test: Settings → Appearance → Layout (Portrait/Landscape), status line in both orientations,
rotate while open, ☰ / ⌨ / tabs / long-press menu / toolbar buttons (root, mic, AC colors),
`logcat -b crash` + FATAL check.

## 2026-04-25 — Session Pip View (feature/session-pip-view)

**Status: CI green, NOT merged to main. Awaiting user testing.**

### What was built
Replaced the flat Material chip session tabs with live mini terminal previews ("pips").

**Files changed:**
- `app/src/main/java/com/termux/app/terminal/MiniTerminalPipView.java` (NEW)
  - Custom View using `TerminalRenderer.render()` scaled via `Canvas.scale()` to fit 72×48dp
  - Renders full session screen: all colors, cursor, output — scaled down
  - `notifyUpdate()` calls `postInvalidate()` (thread-safe) for live updates
  - Active session: accent-color border (#BB86FC); inactive: dim border (#444444)
- `app/src/main/res/layout/newtermux_toolbar.xml`
  - Removed `ChipGroup` (`session_chip_group`)
  - Added `LinearLayout` (`session_pip_container`) inside existing `HorizontalScrollView`
  - Row height: 40dp → 56dp
- `app/src/main/java/com/termux/app/TermuxActivity.java`
  - Field: `mSessionChipGroup` (ChipGroup) → `mSessionPipContainer` (LinearLayout)
  - `updateSessionTabs()` now creates `MiniTerminalPipView` instances (72×48dp, 4dp margin)
  - Added `notifyPipUpdate(TerminalSession)` — finds and invalidates only the changed pip
- `app/src/main/java/com/termux/app/terminal/TermuxTerminalSessionActivityClient.java`
  - `onTextChanged()` now calls `mActivity.notifyPipUpdate(changedSession)` for live refresh
- `.github/workflows/debug_build.yml`
  - Added `feature/**` to push trigger list so feature branches build automatically

**CI:** Run 24946104721 — success on `feature/session-pip-view`

### Next steps after testing
- If pips look good → merge `feature/session-pip-view` to `main`, bump version, trigger release
- Possible follow-ups:
  - Add close button drawn in pip corner (currently close is via long-press rename; no X on pip)
  - Swipe-to-close gesture on pip
  - Tweak pip size (currently 72×48dp) if too small or too large on device

---

## 2026-04-21 — v1.5.4 (claude-integration merged to main)

**Status: Released, tagged v1.5.4**

- Claude Chat button in toolbar (removed in later commit — see note below)
- Background kill fix: START_STICKY + PARTIAL_WAKE_LOCK in onStop/onStart
- RUN_COMMAND permission: dangerous → normal
- Settings toggle for Claude Chat button

**Note:** Claude Chat button was subsequently removed (commit 7799e1f) — not in current main.
Current main also has: "Allow scrolling terminal while a command is running" (commit 158231c).
