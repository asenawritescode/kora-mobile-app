# Zana Android rebuild: tickets for packages 1 to 6 (pilot cashier app)

Read `ARCHITECTURE.md` first (layout, theme, conventions). Decisions: `DECISIONS.md`.

## Rules for every ticket

- Branch `android/<id>-<slug>` off `android/redesign` in your own worktree; merge back into `android/redesign`
  (no PR per ticket). One final PR goes to `main`. Never edit `~/projects/kora-mobile`. Never force-push.
- At most 300 changed lines, tests and golden PNGs excluded. Stop and report at about 100 tool calls.
- Touch only the files your ticket lists. **Only A1 edits Gradle files.** New code never imports `com.kora.mobile.ui.*`.
- Build from the board source, not by eye. `DX` = `~/projects/zana-design-export`, `DXR` = `DX/html-refresh-2026-12-04`
  (4 Dec refresh; where a board exists in both, `DXR` wins). Order of authority: owner rulings → **DS-Native**
  (`DXR/DS-Native.dc.html`, shots `DXR/shots/DS-Native__<light|dark>__light__phone.png`: "Platform rules" and
  "Every component, natively" tables, Android column) → spec `DX/specs/ds-specs.json` entry `<id>` (its `states`
  list is the test list; `DXR/DS-Specs.dc.html` adds a "Native app" line per spec) → board steps
  `DX/html/_step_<Board>__<step>__<theme>.dc.html` with shot `DX/shots/<Board>__<step>__<theme>__phone.png`
  (component boards: `_step_DS-Specs__<id>__<theme>.dc.html`, `DS-Specs__<id>__<theme>__phone.png`).
  Studio reference: `ST` = `~/projects/kora-studio-mvp/src` (read only).
- Android rules (DS-Native): use the Material 3 control it names, styled only through `ZanaTheme` tokens; touch
  targets ≥ 48 dp, full-width main actions 48 dp; Material Symbols icons; sheets are `ModalBottomSheet` with 28 dp
  corners; confirms are `AlertDialog`; toasts are `Snackbar`s.
- Owner rulings beat every board: input focus = accent border + 3 dp accent glow at 25 %; "(required)" /
  "(optional)" in words; nothing undrawn on a screen; cash only (no M-Pesa button, printer, receipt or custom item
  even where DS-Native draws one); the product is called Zana; no vertical names in code; fewest steps and screens.
- Screenshot test per ticket: `captureLightAndDark("<name>__<state>") { … }` (see ARCHITECTURE section 6). Run
  **only your own tests, once**: `./gradlew :app:recordRoborazziDebug --tests '*<YourTest>*'`, under
  `systemd-run --user --scope -q -p MemoryMax=6G -p MemorySwapMax=0`, output to a log file, read only the summary.
  Open your light and dark PNGs beside the design shot; list what still differs in your report.
- User text goes in your own file `res/values/strings_<area>.xml` (for example `strings_signin.xml`), never in a
  shared strings file, so parallel tickets do not collide.
- Commit with explicit paths. No attribution of any tool or agent anywhere.
- Report in under 15 lines: commits, files with +/-, test result, differences left, anything not done.

## Waves and merges

Tickets in one wave touch different files and run in parallel. When every ticket of a wave is merged into
`android/redesign`, the integrator runs the full pass **once**:
`./gradlew :app:ktlintCheck :app:detekt :app:lintDebug :app:testDebugUnitTest :app:verifyRoborazziDebug :app:assembleDebug`.
A red pass is fixed on the branch before the next wave starts.

| Wave | Tickets (model) | Notes |
|---|---|---|
| 0 | scaffold (done on the branch) | Roborazzi, `design/theme/ZanaTheme.kt` stub, `WsScreenshot.kt` |
| 1 | A1 (sonnet), A2 (haiku), A3 (haiku), A4 (haiku), C1 (sonnet), D1 (sonnet), E1 (sonnet), E2 (haiku); K1, K2 (sonnet, kora-cloud), K3a then K3b (sonnet, kora) | A1 is the only Gradle ticket; C1, D1, E1, E2 have no UI |
| 2 | A5 (sonnet) | wires the theme; everything after depends on it |
| 3 | B1 (sonnet), B2 (sonnet), B3 (haiku), B4 (haiku), B5 (sonnet), B6 (sonnet), B7 (haiku), C2 (sonnet), E3 (sonnet) | every component file is separate |
| 4 | B8 (haiku), B9 (sonnet), B10 (sonnet), C3 (haiku), C4 (haiku), C5 (haiku), C6 (haiku), C7 (sonnet), C8 (haiku), C9 (sonnet), H1 (haiku), H2a (sonnet), D2 (sonnet), E4 (sonnet), F1 (haiku), F2 (haiku) | frame pieces, sign-in screen |
| 5 | C10 (sonnet), H2b (sonnet), E5 (sonnet), E6 (sonnet), E7 (haiku), E8 (sonnet) | frame goes live; old shell deleted |
| 6 | D3 (sonnet), E9 (sonnet) | sign in with password and make a cash sale on the phone |
| 7 | D4 (haiku, after K1), D5 (haiku), F3 (sonnet), F4 (haiku), G1 (sonnet, after D3), E10–E13 (sonnet, each after its Engine item) | |
| 8 | E14 (sonnet), E15 (haiku), Z1 (sonnet) | offline proof, old code removed, device run, final PR |

Packages: A = 1 look, B = 2 components, C = 3 frame, D = 4 sign-in, E = 5 till, F = 6 offline and problem states, G = device security,
K = other repositories.

---

## Package 1: look and brand

### A1 Tooling and dependencies (sonnet) — Wave 1
- **Goal:** lint gates and every dependency later tickets need, so no other ticket edits Gradle.
- **Files:** `build.gradle.kts`, `app/build.gradle.kts`, `.editorconfig`, `config/detekt/detekt.yml`,
  `config/detekt/baseline.xml`, `.github/workflows/android.yml`.
- **Do:** add ktlint (org.jlleitschuh.gradle.ktlint) and detekt with a baseline for existing files. Add
  `androidx.navigation:navigation-compose` 2.8.x, the Kotlin serialization plugin + `kotlinx-serialization-json`,
  `androidx.lifecycle:lifecycle-runtime-compose`, `androidx.datastore:datastore-preferences`, CameraX + ML Kit
  barcode (for E14). Add `buildConfigField CLOUD_BASE_URL` from Gradle property `zanaCloudUrl` beside the existing
  `DEFAULT_SERVER_URL` (take the default from the Cloud deployment the website links to; do not guess, ask if not
  found). detekt: forbid `Color(0x…)`, `.sp` and literal `.dp` not in {0,1,2,4,8,12,16,24,32,44,48,64} outside
  `design/theme`; forbid the words `product`, `selling`, `price_list`, `KES`, `mpesa`, `pos` in identifiers and
  string literals under `feature/` and `domain/`. CI runs ktlintCheck, detekt and `verifyRoborazziDebug`.
- **Done when:** the full pass in "Waves and merges" is green on the branch; baseline lists only pre-existing files;
  `ScreenshotHarnessTest` still passes.
- **Depends on:** nothing.

### A2 Tokens (haiku) — Wave 1
- **Goal:** every Zana token as Kotlin, light and dark (DS-Native "Tokens": `ZanaTokens.kt`, never hard-code).
- **Files (new):** `design/theme/ZanaTokens.kt`, tests `design/theme/ZanaTokensTest.kt`,
  `design/theme/TokensScreenshotTest.kt`. Do not touch `ZanaTheme.kt`.
- **Source:** `ST/styles/index.css` lines 77–115 (light), 153–189 (dark); `DX/specs/ds-tokens.txt`; `DXR/DS-Native.dc.html`.
  DS-Native says the file is generated from `tokens.json`; that file is not in the export, so write it by hand in
  one file with a header comment naming the source, ready to be replaced by a generator.
- **Values:** light / dark: surface #FFFFFF/#0F0F12, paper #FFFFFF/#18181D, surface2 #F7F8FA/#141418, canvas
  #F4F5F7/#0B0B0D, ink #0F0F12/#F4F4F0, ink2 #3A3A42/#CFCFC8, ink3 #5C5C66/#A4A49D, line #E7E9ED/#2C2C33, lineFaint
  #F1F2F5/#232329, line2 #DADDE3/#34343C, lineStrong #B9BDC6/#4A4A53, lineControl #84848C/#7A7A84, skeleton
  #F2F4F7/#24242B, skeletonHi #FFFFFF/#2E2E36, accent #6495ED both, onAccent #0F0F12 both, sel #EEF3FD/#1C2538,
  focusRow #F3F6FD/#1A2030, action #0F0F12/#F4F4F0, actionBusy #4A4A52/#A4A49D, successInk #1E6B3A/#8FD5A6,
  successTint #E3F3E8/#17301F, amberInk #7A4A00/#F1C46E, amberTint #FDEFD3/#3B2C12, infoInk #2A4A8C/#A8C2F7, infoTint
  #E6EDFC/#1F2B45, red #B42318/#FF8B7E, redInk #8A1C12/#FFB4AB, redTint #FDE7E4/#45201C, redWash #FFF4F2/#3A1B18,
  slate #45454F/#CFCFD6, slateTint #F0F1F4/#26262D, shade1/2/3 rgba(15,15,18,.06/.08/.12) / rgba(0,0,0,.35/.4/.5).
  `ZanaSpace` 4, 8, 12, 16, 24, 32. `ZanaRadius` 4, 6, 8, 12, 16, sheet 28, pill. `ZanaSize` touch 48, mainAction 48,
  navigationBar 64. `ZanaMotion` press 100, quick 120, in 140, up 160, drawer 200, panel 280 ms, shimmer 1200 ms,
  easing (0.23, 1, 0.32, 1).
- **Done when:** `ZanaColors` is `@Immutable` with `ZanaLightColors`, `ZanaDarkColors`, `LocalZanaColors`; a unit test
  checks every hex above; screenshot `tokens__swatches` (name + swatch grid) recorded light and dark.
- **Depends on:** nothing.

### A3 IBM Plex type (haiku) — Wave 1
- **Goal:** the design's type scale in IBM Plex.
- **Files (new):** `res/font/ibm_plex_sans_{regular,medium,semibold,bold}.ttf`, `res/font/ibm_plex_mono_{regular,medium}.ttf`
  (from the IBM/plex release, OFL; add `docs/redesign/licenses/IBM-Plex-OFL.txt`), `design/theme/ZanaType.kt`,
  test `design/theme/TypeScreenshotTest.kt`. Do not touch `ZanaTheme.kt` or `inter.ttf`.
- **Source:** DS-Native "Type" (IBM Plex Sans in sp, nothing truncates amounts at the largest font scale); `DX/specs/ds-tokens.txt` "Type"; `ST/styles/index.css` lines 260–261; tab label from `ST/components/layout/MobileBottomBar.tsx`.
- **Values:** pageTitle 20/700/-0.01em; title 22/700; heading 18/700; subheading 16/700; body 15/400 line 1.5;
  bodyStrong 15/600; input 16/400; button 14/600; small 13/400; smallStrong 13/600; caption 12/600; tabLabel 11/600;
  mono 13/400 (Plex Mono). A `tabular()` extension sets font feature `tnum`.
- **Done when:** `ZanaType` data class, `DefaultZanaType`, `LocalZanaType`, all sizes in `sp`; screenshot `type__scale` shows each style with
  its name and "KES 1,240.00" in tabular figures, light and dark, plus `type__scale-largest` at font scale 2.0.
- **Depends on:** nothing.

### A4 Zana name, icon and system bars (haiku) — Wave 1
- **Goal:** the phone shows Zana, not Kora.
- **Files:** `app/src/main/AndroidManifest.xml` (label only), `res/values/strings.xml` (new, only `app_name` = Zana),
  `res/values/colors.xml`, `res/values/styles.xml`, `res/values-night/styles.xml` (new),
  `res/drawable/ic_launcher_foreground.xml`, `res/mipmap-anydpi-v26/ic_launcher.xml`,
  `design/components/ZanaMark.kt` (new), test `design/components/ZanaMarkScreenshotTest.kt`.
- **Source:** mark from `~/projects/kora-website` `LogoMark` component (rounded ink square, white Z stroke, cornflower
  dot; copy the path data). System bars: surface #FFFFFF with dark icons / #0F0F12 with light icons.
- **Done when:** label and launcher icon are Zana; no teal (#146C5A, #0F766E) or #F6F7F5 left in `res/`;
  `ZanaMark(size)` screenshot `zana-mark__sizes` at 24, 32, 56 dp light and dark.
- **Depends on:** nothing.

### A5 Theme wiring and focus (sonnet) — Wave 2
- **Goal:** one `ZanaTheme` (DS-Native "Theme": follows the system; `ZanaLight` / `ZanaDark` colour schemes).
- **Files:** `design/theme/ZanaTheme.kt` (replace the stub), `design/theme/ZanaFocus.kt` (new),
  `MainActivity.kt` (wrap content in `ZanaTheme`, edge-to-edge bars), test `design/theme/ThemeScreenshotTest.kt`.
- **Do:** `ZanaLight` / `ZanaDark` Material 3 schemes from the tokens (background=surface, surface=paper,
  primary=action, onPrimary=paper, secondaryContainer=sel, error=red, outline=lineControl, outlineVariant=line,
  surfaceTint=transparent); Material `Typography` from `ZanaType`; `Shapes` (small 8, medium 12, large 16,
  extraLarge 28); provide `LocalZanaColors`, `LocalZanaType`; `object ZanaTheme { colors, type }`; mode light, dark
  or system. `Modifier.zanaInputFocus(focused, radius)`: 3 dp accent glow at 25 % behind an accent border.
  `Modifier.zanaKeyFocus()`: 2 dp ink outline, offset 2 dp, keyboard focus only.
- **Done when:** screenshots `theme__material-sample` (a Material `Button`, `OutlinedTextField`, `Switch` showing no
  purple), `focus__input`, `focus__button`, light and dark; the old `KoraTheme` still compiles for old screens.
- **Depends on:** A2, A3.

---

## Package 2: shared components

All in `app/src/main/java/com/kora/mobile/design/components/`, tests in the same package under `src/test`. Each
ticket creates only its own files, takes all text as parameters and depends on A5. "Compose base" is the control
DS-Native's "Every component, natively" table names; style it through defaults objects, do not rebuild it.

| Id | Files | Spec ids | Compose base (DS-Native) | Board steps to match | Key values | Model | Wave |
|---|---|---|---|---|---|---|---|
| B1 | `ZanaButton.kt` (+ `ZanaButtonDefaults`), `ZanaIconButton.kt` | button, icon-button | `Button` / `OutlinedButton` / `TextButton`; `IconButton` with contentDescription | WS-Components `main`; WS-App `notifications` (bell dot) | variants primary (action fill, paper text), secondary (paper, line2 border), quiet, dangerQuiet (paper, red text, line2 border), danger (red fill, paper text); radius 8; text 14/600; min height 48, full-width main 48; busy = spinner, same width, actionBusy; icon 16; icon button 48 × 48, red unread dot | sonnet | 3 |
| B2 | `ZanaTextField.kt`, `ZanaTextArea.kt`, `ZanaFieldLabel.kt` | text-input, textarea, form | `OutlinedTextField` with `supportingText` / `isError`, `KeyboardOptions`; `minLines` for the area | WS-Fields `main`; WS-App `inline-error` | min height 48; text 16; radius 8; border lineControl; focus via `zanaInputFocus` (accent border + glow); error red border + message under the field; label 13/600 with "(required)" / "(optional)" in ink3; counter "0 / 70", amber at 90 % | sonnet | 3 |
| B3 | `ZanaCheckbox.kt`, `ZanaSwitch.kt`, `ZanaSegmented.kt`, `ZanaChoiceCard.kt` | checkbox, switch, segmented, choice-cards | `Checkbox`; `Switch` with `SwitchDefaults.colors(checkedTrackColor = accent)`; `SingleChoiceSegmentedButtonRow`; `Card` + `selectable`, `Role.RadioButton` | WS-App `profile` (Theme); WS-Lists `select-all` | checkbox radius 4, lineControl border, accent fill, off/on/mixed; switch accent on, lineStrong off, paper thumb; segmented track surface2, selected paper + shade2; choice card radius 12, selected ink border 1.5 + sel fill; every target 48 | haiku | 3 |
| B4 | `ZanaChip.kt`, `ZanaBadge.kt`, `ZanaAvatar.kt` | chips, badge, avatar | `FilterChip` / `InputChip`; custom `Surface` pill, `BadgedBox` for counts; `Box(CircleShape)` + `Text` | WS-App `filtered`, `sales`, `profile`; DS-Native "Customers list" | chip pill, on = sel fill + accent border, off = line2 border, kinds toggle / removable / choice, 48 target; badge height 22, 12/600, tones neutral (slateTint/slate), info, success, warning (amberTint/amberInk), danger (redTint/redInk); avatar 24/32/40/56, initials, fill chosen by name from accent, infoTint, amberTint, slateTint | haiku | 3 |
| B5 | `ZanaAlert.kt`, `ZanaSnackbar.kt` (host + state) | alert, toast, undo-confirm | `Surface` with tonal colour; `Snackbar` via `SnackbarHost` with action for Undo | WS-States `all`; WS-App `undo` | alert radius 12, tones danger (redWash, redInk), warning (amberTint/amberInk), info, success; snackbar ink fill, paper text, bottom centre above the navigation bar, 3.2 s, 6 s with Undo | sonnet | 3 |
| B6 | `ZanaSheet.kt`, `ZanaDialog.kt`, `ZanaMenu.kt` | drawer, dialog, popover | `ModalBottomSheet`; `AlertDialog`; `DropdownMenu` | DS-Native "Filter sheet", "Destructive confirm"; WS-App `profile` | sheet paper, 28 dp top corners, scrim 35–40 %, close ✕, sticky main action 48; dialog title + text, red confirm text button that names the action ("Delete 3 customers"), buttons stack when the label is long; menu rows 48, radius 12 | sonnet | 3 |
| B7 | `ZanaSkeleton.kt`, `ZanaEmptyState.kt`, `ZanaProgress.kt` | skeleton, empty, progress | placeholder modifier with shimmer; `Column` with icon, title, text, button; `LinearProgressIndicator` | WS-App `loading`, `empty`, `no-results`, `notifications-empty` | skeleton fill `skeleton`, shimmer to `skeletonHi` 1.2 s, static when animations are off; empty text ink3, kinds firstUse / noResults / nothingInFilter / noAccess, one action; progress lineFaint track, accent fill | haiku | 3 |
| B8 | `ZanaMoneyField.kt`, `ZanaPhoneField.kt`, `domain/PhoneNumber.kt` | money-input | `OutlinedTextField` with prefix, `KeyboardType.Decimal` / `Phone` | DS-Specs `money-input`; WS-Till `pay-cash` | built on B2; prefix from a parameter (currency code, dial code); tabular figures; decimals 0 or 2; phone accepts 07…, 7…, +2547… and stores +254 form (pure function, table tests, country passed in) | haiku | 4 |
| B9 | `ZanaSelect.kt`, `ZanaRadioGroup.kt`, `ZanaCombobox.kt` | select, radio, combobox | `ExposedDropdownMenuBox` (full-screen searchable list when long); `RadioButton` rows with `selectableGroup`; `SearchBar` in a sheet with results and an add-new row | DS-Specs `select`, `radio`, `combobox` | field looks like B2; rows 48; selected radio row ink border + sel fill; combobox active row sel, optional "Add … as new" row; all data passed in | sonnet | 4 |
| B10 | `ZanaDateField.kt` | date-picker | `DatePickerDialog` + preset chips | DS-Specs `date-picker` | selected day ink fill, today accent ring, colours through `DatePickerDefaults.colors`. Not used by the pilot till; may slip without blocking | sonnet | 4 |

**Done when (each B ticket):** stateless composables with `modifier` and hoisted state; `@Preview` light and dark;
one screenshot test covering every state in the spec's `states` list (plus disabled and error where the spec has
them), light and dark; a test that every touch target is ≥ 48 dp; a semantics test for role, label and state
(TalkBack names from the spec's screen-reader list); no raw colour; report lists differences from the shot.
B8, B9, B10 also depend on B2 and B6.

---

## Package 3: app frame

DS-Native "App shell": `Scaffold` + `NavigationBar` (4 role tabs + Menu), top app bar with an Up button (no
breadcrumb), FAB for New, Menu opens a full-screen list, Profile is a screen, popovers become sheets. Layout
reference: DS-Native "Customers list" (Android side) and WS-App phone steps. Behaviour reference:
`ST/components/layout/` (`MobileBottomBar.tsx`, `MenuDrawer.tsx`, `NotificationsPopover.tsx`, `sidebar-model.ts`,
`module-navigation.ts`). UI files in `frame/`, tests beside them. Who lands where is ticket H1: anyone with a till
lands on the till, everyone else on Today (H2a, H2b).

### C1 Navigation data and model (sonnet) — Wave 1
- **Goal:** tabs and Menu come from the Engine, per role, with no names in code.
- **Files (new):** `data/NavigationRepository.kt`, `domain/NavigationModel.kt`, tests with JSON fixtures in
  `src/test/resources/navigation/`. May read but not edit `data/WorkspaceRepository.kt`.
- **Do:** load `/api/v1/system/navigation` and `/api/v1/system/page-manifests`; port the rules of
  `ST/components/layout/sidebar-model.ts`, `module-navigation.ts` and `MobileBottomBar.tsx`: Menu groups (module →
  pages), up to 4 tabs + Menu, Approvals count; a view with layout type `register` is the first tab and the start
  page for a person whose navigation gives it first. Output an immutable `FrameModel`.
- **Done when:** table tests for owner, cashier, many modules, empty navigation; a cached copy is used offline.
- **Depends on:** nothing.

### C2 Routes, NavHost and container (sonnet) — Wave 3
- **Files (new):** `navigation/Routes.kt`, `navigation/ZanaNavHost.kt`, `di/AppContainer.kt`; edit `KoraApplication.kt`
  (build the container; keep existing fields).
- **Do:** `@Serializable` routes `SignIn`, `Page(route)`, `Till(route)`, `Menu`, `Profile`, `Notifications`,
  `Today`, `Search`, `SignedOut`, `Problem(kind)`; ViewModel factory helper. Each destination calls a `<Name>Route` composable
  in its feature package; C2 creates one-line placeholders `feature/signin/SignInRoute.kt`,
  `feature/till/TillRoute.kt` and `feature/today/TodayRoute.kt`, which D2, E9 and H2b replace, so later tickets never edit `ZanaNavHost.kt` in the same wave.
  Not yet the activity content.
- **Done when:** a Robolectric test navigates Page → Till → system Back; start destination comes from session state.
- **Depends on:** A1, A5.

### C3 Top app bar (haiku) — Wave 4
- **Files (new):** `frame/ZanaTopBar.kt`, test. **Source:** DS-Native "Customers list" (Android top app bar) and
  "Breadcrumb: not used; Up button"; spec `shell`; WS-App `customers` phone.
- **Values:** Material `TopAppBar`, paper, 1 dp line under it, title = page title 20/700 (pageTitle); Up arrow on
  pushed pages; actions passed in as B1 icon buttons (bell with red dot, avatar 32 that opens Profile).
- **Done when:** screenshots `top-bar__root`, `top-bar__pushed`, `top-bar__unread`, light and dark.
- **Depends on:** B1, B4.

### C4 Navigation bar and New button (haiku) — Wave 4
- **Files (new):** `frame/ZanaNavigationBar.kt`, `frame/NewFab.kt`, test. **Source:** DS-Native "Customers list"
  (navigation bar, FAB for New) and rule "Same 4 tabs + Menu; role decides the tabs"; spec `tabbar`; WS-App `cashier`.
- **Values:** `NavigationBar` paper with a top line, 64 dp + inset; items icon 22 + label 11/600; active accent,
  others ink3, indicator sel; Approvals count in a `BadgedBox` (amberTint / amberInk); FAB action fill, paper "+",
  shown only when the page can create something.
- **Done when:** screenshots `nav-bar__owner`, `nav-bar__cashier`, `nav-bar__approvals-count`, `nav-bar__with-fab`.
- **Depends on:** B1, B4.

### C5 Signed-out page and session-ended cover (haiku) — Wave 4
- **Files (new):** `frame/SignedOutPage.kt`, `frame/SessionEnded.kt`, strings, test. **Source:** spec `app-states`;
  WS-App `signed-out`; DS-Native "App-wide states" (session ended is a full-screen cover).
- **Done when:** copy matches the board ("You're signed out. What you saved is kept…", "Sign in again", 48 dp);
  screenshots `signed-out__page`, `session-ended__cover`.
- **Depends on:** B1.

### C6 Menu (haiku) — Wave 4
- **Files (new):** `frame/MenuPage.kt`, test. **Source:** DS-Native "Menu opens a full-screen list"; content and
  order from WS-App `menu-phone`; `ST/components/layout/MenuDrawer.tsx`.
- **Values:** full-screen `LazyColumn`; header workspace name 16/700 (dropdown arrow only when `canSwitch`); groups
  with caption 12/600 ink3; rows 48 with icon, label, Approvals count; Settings and Ask Zana rows only when the
  model has them; last row opens Profile.
- **Done when:** fed only by `FrameModel`; screenshots `menu__owner`, `menu__cashier`, `menu__many-modules`.
- **Depends on:** B4.

### C7 Profile and device preferences (sonnet) — Wave 4
- **Files (new):** `frame/ProfilePage.kt`, `data/PreferencesStore.kt` (DataStore: theme mode), tests.
  **Source:** DS-Native "Account menu → Profile screen: theme, language, biometric unlock, sign out"; spec
  `account-menu`; WS-App `profile`.
- **Values:** avatar 56 accent, name 16/700, email small ink3, role pill infoTint; Theme row with B3 segmented
  System / Light / Dark; Help and support; Sign out last, red. Language and biometric unlock are not shown until
  they work (nothing that does nothing).
- **Done when:** theme choice survives restart (decision 6); screenshot `profile__default` light and dark.
- **Depends on:** B1, B3, B4.

### C8 Notifications list (haiku) — Wave 4
- **Files (new):** `frame/NotificationsPage.kt`, test. **Source:** DS-Native "Notifications: in-app list"; spec
  `notifications`; WS-App `notifications`, `notifications-empty`; `ST/components/layout/notification-time.ts`.
- **Values:** rows 48+, unread row sel fill + accent dot, time small ink3; B7 empty state.
- **Done when:** takes an immutable list; screenshots `notifications__list`, `notifications__empty`.
- **Depends on:** B7.

### C9 Notifications feed (sonnet) — Wave 4
- **Files (new):** `data/NotificationsRepository.kt`, `domain/NotificationKind.kt`, tests. **Source:**
  `ST/components/layout/notification-kind.ts`, `ST/lib/realtime.ts` (`/api/v1/system/realtime`).
- **Do:** collect realtime events as a `Flow`, keep 30 days on the device, unread count. Same approach as Studio
  (there is no server list). Push (FCM channels in DS-Native) is not part of the pilot.
- **Done when:** tests with a fake event source cover kinds, unread count, 30-day trim, reconnect.
- **Depends on:** C2.

### C10 Frame assembly and old shell removal (sonnet) — Wave 5
- **Files:** `frame/AppFrame.kt`, `frame/FrameViewModel.kt`, `frame/SearchPage.kt` (Material `SearchBar` over
  pages from `FrameModel`; record search arrives with package 7) (new); `navigation/ZanaNavHost.kt`,
  `MainActivity.kt` (content = `AppFrame`); delete `ui/screens/WorkspaceShell.kt`, `DashboardScreen.kt`,
  `WorkScreen.kt`, `RequestsScreen.kt`, `ReportsScreen.kt`, `Record*Screen.kt` and their `AppViewModel` sections
  (deletions do not count to the limit).
- **Done when:** signed-in app shows top app bar, navigation bar, Menu, Profile, notifications; a cashier starts on
  the till route; system Back walks the stack; no engine ids, JSON or "Published workspace" anywhere;
  screenshots `frame__owner`, `frame__cashier`, light and dark.
- **Depends on:** C1–C9, H1 (start route and tab order come from `StartPage`), H2a (Today state). The Today
  destination already exists from C2; H2b fills it in the same wave without touching frame files.

### H1 Who lands where (haiku) — Wave 4
- **Goal:** one tested rule for the first page after sign-in and for where the Today tab sits.
- **Rule:** (a) a person whose navigation gives a view with layout type `register` starts on the till (one tap to
  selling); (b) everyone else starts on **Today**; (c) Today is a tab for everyone: first tab (DS-Native shell:
  Today, then the role's tabs, then Menu), except that the till stays first for a person who has one.
- **Files (new):** `domain/StartPage.kt` (`startRoute(model)`, `tabsWithToday(model)`), `domain/StartPageTest.kt`
  (table tests: cashier, owner with a till, owner without a till, bookkeeper, empty navigation). Pure Kotlin on
  `FrameModel`; no UI, no screenshot. Does not edit C1's files.
- **Design source:** DS-Native "Customers list" navigation bar (◷ Today first) and rule "Same 4 tabs + Menu; role
  decides the tabs"; WS-App `cashier` ("cashiers get Till first", spec `tabbar`).
- **Done when:** tests pass; no role name and no module name in the code (the rule reads only the model).
- **Depends on:** C1.

### H2a Today: data and view model (sonnet) — Wave 4
- **Goal:** the Today page's content, from data the Engine already publishes. Owner exception to the
  nothing-undrawn rule: people without a till need a real home now; sections mirror Studio's home
  (`ST/routes/workspace/index.tsx`, `ST/lib/home-manifest.ts`).
- **Sections kept (in this order):** Welcome (name from `/api/v1/system/navigation` `user.full_name`); Needs your
  attention (`/api/v2/requests?view=needs_action&kind=task`, at most 5, plus "more" flag); Quick actions (the
  person's pages from `FrameModel`, till views first, capped like Studio's `maxQuickActions`); Apps (module groups
  from `FrameModel`). **Dropped, no Engine data on the phone yet:** Resume work (favourites, recents and drafts are
  kept in the browser by Studio; returns with package 7), metrics, setup checklist.
- **Files (new):** `feature/today/TodayUiState.kt`, `feature/today/TodayViewModel.kt`, `data/AttentionRepository.kt`
  (the requests call; may read but not edit `data/WorkspaceRepository.kt`), tests with fakes.
- **Done when:** one immutable `TodayUiState` with a state per section (loading, items, empty, failed) so one
  failed call never blanks the page; tests: all loaded, no requests ("You're all caught up"), requests fail while
  the rest shows, offline with cached navigation, empty workspace; no module or record-type name in code.
- **Depends on:** C1, C2.

### H2b Today: page (sonnet) — Wave 5
- **Goal:** the Today page built only from B components and DS-Native phone rules; no new visual pattern.
- **Layout (DS-Native "Customers list" pattern: top app bar, then one scrolling column, 16 dp gutters, navigation
  bar):** top app bar title "Today"; "Welcome, <name>" as a 16/700 subheading line; section headings caption
  12/600 ink3; **Needs your attention** = rows in the card-row pattern (title, one detail line, chevron) with a B4
  warning badge for the count, B7 empty state "You're all caught up", B5 alert + Retry on failure; **Quick
  actions** = B1 buttons, full width, 48 dp, first one primary and the rest secondary; **Apps** = rows 48 dp with
  icon, module name and chevron, opening that module's pages in Menu. B7 skeleton while loading. Section titles
  and copy are Studio's.
- **Files:** `feature/today/TodayScreen.kt` (new), `feature/today/TodayRoute.kt` (replace C2's placeholder),
  `res/values/strings_today.xml`, `feature/today/TodayScreenshotTest.kt`.
- **Design source:** `DXR/DS-Native.dc.html` (Android "Customers list"; shots `DXR/shots/DS-Native__<light|dark>__light__phone.png`);
  spec `card-list`, `empty`, `alert`, `button`; content from `ST/routes/workspace/index.tsx`. There is no Today
  board: when the designer draws one, this page is rebuilt to match it.
- **Done when:** stateless `TodayScreen(state, on…)`; screenshots `today__loaded`, `today__caught-up`,
  `today__loading`, `today__requests-failed`, `today__empty-workspace`, light and dark; touch targets ≥ 48 dp;
  amounts and names never truncate at the largest font scale.
- **Depends on:** H2a, B1, B4, B5, B7.

---

## Package 4: sign-in with the Zana account

Owner ruling: Zana account only; no server, no site, fewest steps. Board: `DXR/SignIn.dc.html` ("Sign in to
Zana"; read the source, it has no rendered shot yet). Checked against Cloud `origin/main` f41eefb and the Engine:
1. Email → Continue → password → `POST {CLOUD}/api/cloud/auth/signin {email, password}` →
   `{user, tenant_id, hostname, handoff_code}` (401 wrong details; 202 `workspace_provisioning`). Works today.
2. `POST {ENGINE}/s/<tenant>/api/auth/cloud/handoff {code}` → Engine session cookies (kept in the vault as today)
   → straight into the workspace. No scope picker, no "check server", no "Open <shop>" step.
3. "Email me a sign-in code" (drawn on the board) needs K1; the link is hidden until K1 is live. The old emailed
   link is not used by the app: it would need the link to open the app, which costs more than a typed code.
Left out to save steps (owner rule): the "Is this your own phone?" question (the app keeps people signed in; Sign
out is in Profile) and the "Open <shop>" confirmation. Several workspaces: Cloud opens the oldest today; "last
used" and switching need K2 and are not in the pilot.

### K1 Emailed sign-in code (sonnet, repo=kora-cloud) — Wave 1
- **Goal:** request and verify a short emailed code for a Zana account; verify answers exactly like
  `/api/cloud/auth/signin`. Same rate limits and lifetime rules as the magic link. Follow kora-cloud's `CLAUDE.md`.
- **Done when:** endpoints, tests and the email template exist. **Blocks:** D4.

### K2 Last-used workspace and switching (sonnet, repo=kora-cloud) — Wave 1, not needed for the pilot
- **Goal:** sign-in and `POST /api/cloud/auth/handoff` open the workspace the person used last, and accept an
  optional `tenant_id` (membership checked). **Blocks:** the workspace switcher (DS-Native: dropdown from the top
  app bar title; WS-App `switcher`), to be ticketed when K2 lands.

### D1 Cloud and session data (sonnet) — Wave 1
- **Files (new):** `data/SessionRepository.kt`, `data/CloudAuthClient.kt`, tests with a fake HTTP server.
  May reuse, not edit, `core/network/*`, `core/config/InstanceStore.kt`, `core/security/SecretVault.kt`.
- **Do:** steps 1 and 2 above; confirm the `<tenant>` path segment against `ST/lib/api/cloud-signin.ts`
  (`redeemTenantHandoff`); save the instance with `InstanceStore.save`; expose `StateFlow<SessionState>`
  (SignedOut, Opening, Preparing, SignedIn, Failed(reason)); sign out keeps the offline queue.
- **Done when:** tests cover success, wrong password (401), provisioning (202), no membership, offline, 503.
- **Depends on:** nothing at compile time (takes the Cloud URL as a constructor parameter; A1 supplies `CLOUD_BASE_URL`).

### D2 Sign-in screen (sonnet) — Wave 4
- **Files:** `feature/signin/SignInScreen.kt`, `SignInViewModel.kt`, `SignInUiState.kt` (new),
  `feature/signin/SignInRoute.kt` (replace the placeholder), `res/values/strings_signin.xml`, tests.
- **Source:** `DXR/SignIn.dc.html`; DS-Native "Form pattern" (errors under fields, focus the first error).
- **Build:** `ZanaMark`, title "Sign in to Zana" 20/700; step email (B2, "Continue" 48); step password (email
  shown with "Change", password with show / hide, primary 48, "Forgot password?" opens the Cloud reset page in the
  browser); offline notice "You're offline. Connect to sign in. What you type stays here."; form error alert;
  footer "No workspace yet? Create one" (opens the website), "Privacy and terms", "Help". No language picker yet.
- **Done when:** screenshots `signin__email`, `__password`, `__error`, `__offline`, `__busy`, `__preparing`, light and dark.
- **Depends on:** D1, B1, B2, B5, A4.

### D3 Landing and old sign-in removal (sonnet) — Wave 6
- **Files:** `navigation/ZanaNavHost.kt` (start: SignIn or the role's first page), `MainActivity.kt`,
  `app/src/main/AndroidManifest.xml` (remove the `/s/` link filters), delete `ui/screens/SignInScreens.kt` and the
  `AppViewModel` sign-in, server-setup and scope-picker code; `maestro/signin.yaml` (new).
- **Done when:** Robolectric test: sign in → first page for the role (till for a cashier) with no screen in
  between; sign out → signed-out page → sign in again with the email kept; the Maestro flow is written.
- **Depends on:** D2, C10.
- **Note (Engine origin):** D1 assumed the Engine origin is `InstanceStore.defaultUrl()`. D3 must confirm this before
  wiring the landing: check whether the `hostname` in Cloud's sign-in response should drive the Engine origin instead,
  and use that if so. Production Cloud base URL is `https://cloud.kora.mradiafrica.com`.

### D4 Sign in with an emailed code (haiku) — Wave 7, after K1
- **Files:** `feature/signin/SignInScreen.kt`, `SignInViewModel.kt`, `data/CloudAuthClient.kt`, tests.
- **Source:** `DXR/SignIn.dc.html` code step: "Email me a sign-in code", Code field, "Send a new code",
  "Use password instead", "A new code is on its way."
- **Done when:** screenshots `signin__code`, `__code-error`, `__code-resent`; tests for wrong and expired codes.

### D5 Hidden developer page (haiku) — Wave 7
- **Files (new):** `app/src/debug/java/com/kora/mobile/feature/developer/DeveloperPage.kt`, debug manifest entry.
- **Do:** Engine URL and site fields for local Engines, debug builds only, a second launcher activity. Nothing in
  release builds. **Depends on:** D3.

---

## Package 5: till

Rules: match WS-Till and WS-POS-Search one to one (phone steps, light and dark), with every touch target ≥ 48 dp
(DS-Native "Till: full-screen; CameraX + ML Kit; 48 dp pay buttons"). Cash only: do not build `pay-mpesa`,
`mpesa-failed`, `credit-over`, receipts, printing or custom items, even though DS-Native draws an M-Pesa button. Read `DX/specs/till-match.md` and
`till-gap-audit.md` for the section your ticket names. Engine contract (on kora main): commands `open_session`,
`reserve_numbers`, `record_sale`, `hold_sale`, `delete_held_sale`, `record_pay_in`, `record_pay_out`, `return_sale`,
`void_sale`, `close_session`; found by shape, never by these names in Kotlin (tests may use them as fixtures).

| Engine item (repo=kora, existing issues, all open) | Needed by |
|---|---|
| #645 held sales: status, list, device sync, keep or void at close | E10, E13 |
| #639 cash in and out: reasons, approval over the limit | E11 |
| #644 refunds: reason, restock, approval limit, find by sale number | E12 |
| #643 Z report numbering and contents; #642 X report query | E13 |
| #571 best sellers per location (Favourites order) | E5 (falls back to recent) |
| K3a + K3b (new, repo=kora, sonnet, Wave 1; sections below): people's names instead of login ids in till query results | E8, E13 |

### K3a Names of people in query results: the generic mechanism (sonnet, repo=kora) — Wave 1
- **Goal:** any published query can return a person's display name next to a field that holds a user id, so no
  client ever shows a login id. Generic core feature; no vertical name in Engine code.
- **Decisions:** (1) opt-in per query: `user_names: [<field>, …]`. Resolved at read time with a `LEFT JOIN` on
  `_kora_user` built through the dialect. Not copied at write time (a renamed person would keep the old name on
  every past record) and no dotted `field.full_name` syntax (that opens general joins, a much larger surface).
  (2) Additive: the id field stays as it is; the result gains `<field>_name`. (3) `<field>_name` is `null` when
  the user row is missing or `full_name` is empty; never fall back to the id or the email. (5) Privacy: only
  `full_name` is ever exposed, only in queries that opt in, and the query's own capability, permission and scope
  still decide who may run it; names of removed users still resolve.
- **Rules at config load (reject with a clear error):** each listed field must be in `fields` and be a Link to the
  User record type or the system column `owner` / `modified_by`; `<field>_name` must not collide with an existing
  field; `user_names` is not allowed together with `group_by` / `aggregates` in this ticket.
- **Files:** `internal/query/config.go` (key + validation), `internal/query/executor.go` (join, select, row
  shaping; extract named steps, do not grow an existing function over the complexity ratchet), `internal/db/`
  only if a dialect helper for the join is missing, `internal/query/config_test.go`, `executor_test.go`,
  `dialects_integration_test.go`; contract regen (`go run ./contract/gen -write`) so `<field>_name` is published in
  the query's allowed fields; the query section of the docs.
- **Done when:** table-driven tests cover: name returned, missing user → null, empty name → null, two fields in one
  query, each validation error, table-prefix and quoted names; integration tests pass locally against real
  `mysql:8.0` and `postgres:16` containers (result stated in the PR); `make lint-all` and contract conformance
  green; a query without `user_names` produces byte-identical SQL to before. One PR, ≤ 300 lines plus tests.
- **Depends on:** nothing.

### K3b Till queries return cashier names (sonnet, repo=kora) — after K3a is merged
- **Goal:** the till shows "Joseph", not a login id, on the open session, the last close, the cashier's sales and
  the X report.
- **Decision (4), scope:** add `user_names` to `my_session` (cashier), `last_close` (cashier), `my_sales` (owner)
  and `x_report_session` (cashier). `recent_sales` is not changed: no board shows who made each recent sale, and
  nothing undrawn is added. Colleagues in the same shop see each other's names on these four results; that is
  intended (a cashier must see who closed the till before them).
- **Files:** `config/pos/queries/my_session.yaml`, `last_close.yaml`, `my_sales.yaml`, `x_report_session.yaml`,
  `internal/query/pos_pack_test.go`, the pos pack version and changelog as the pack rules require.
- **Done when:** pack test asserts each query publishes `<field>_name`; one integration run per database shows a
  real name returned for a seeded session and sale; Studio and the Android app need no change to keep working
  (ids unchanged). One PR, config and tests only.
- **Depends on:** K3a. **Unblocks:** E8, E13 (and the Studio item "cashier names instead of ids").

### E1 Till contract resolver (sonnet) — Wave 1
- **Files (new):** `domain/till/TillContract.kt`, `domain/till/TillContractResolver.kt`, tests + fixtures
  `src/test/resources/till/` (copy the Engine's register view and POS catalogue as JSON fixtures).
- **Do:** port `ST/lib/till-operations.ts`, `ST/manifest/runtime/session-gate.ts`, `product-finder-source.ts`,
  `ST/lib/cash-movement.ts`, `close-till.ts`: from a page manifest (layout `register`) + application catalogue
  produce `TillContract` (item query, category query, bindings, session query, and each operation ref or null).
- **Done when:** tests: full contract, missing optional operations give null (the UI hides that action), two
  candidates for one role give a clear error; no vertical word in `main` code.
- **Depends on:** nothing (pure Kotlin on `core/contracts`).

### E2 Sale maths and quantity typing (haiku) — Wave 1
- **Files (new):** `domain/till/Cart.kt`, `domain/till/QuantityQuery.kt`, `domain/Money.kt`, table tests.
- **Do:** immutable cart (add, set quantity, remove, totals in minor units, change from cash given, short amount);
  parse "3 jogoo 2" as Studio does (`DX/specs/ws-pos-search.txt`, WS-POS-Search `quantity`); money formatting
  from currency code + decimals (no literal currency).
- **Depends on:** nothing.

### E3 Till data (sonnet) — Wave 3
- **Files (new):** `data/TillRepository.kt`, tests. Reuse `data/offline/OfflineRecordRepository` (do not edit).
- **Do:** read published queries by `Route` (paged, cursor), cache the catalogue for offline in `offline_facts`;
  writes through `OfflineRecordRepository.enqueue(…, idempotencyKey)` with a fresh UUID per intent kept until a
  receipt; expose the session, items and queue state as `Flow`.
- **Done when:** fake-server tests: catalogue paging, offline read from cache, a sale enqueued once per key.
- **Depends on:** E1.

### E4 Sale numbers (sonnet) — Wave 4
- **Files (new):** `data/SaleNumberStore.kt`, tests. **Source:** `ST/lib/till-numbers.ts` (block 50, refill at 10).
- **Done when:** numbers never repeat across restart; refill is one idempotent call; offline uses the remaining
  block and shows a clear state when it runs out.
- **Depends on:** E3.

### E5 Finder (sonnet) — Wave 5
- **Files (new):** `feature/till/Finder.kt`, `feature/till/ItemTile.kt`, test.
- **Source:** WS-POS-Search `favourites`, `recent`, `categories`, `category-open`, `typing`, `quantity`, `code`,
  `no-results`, `swahili`; spec `till`; `DX/specs/ws-pos-search.txt`.
- **Values:** search field "Search name, code or barcode" 48 + camera icon button; B3 segmented Favourites / Recent
  / Categories; tiles 3 columns, radius 12, name, size line small ink3, price tabular, count badge ink fill, accent
  border when in the sale, out of stock greyed with "Out".
- **Done when:** stateless, one screenshot per step above, light and dark.
- **Depends on:** B2, B3, B4, B7, E2.

### E6 Header, sale bar and sale sheet (sonnet) — Wave 5
- **Files (new):** `feature/till/TillHeader.kt`, `SaleBar.kt`, `SaleSheet.kt`, test.
- **Source:** WS-Till `empty`, `cart`, `phone-sheet`, `stock-error`.
- **Values:** header back, "Till" title, "● Online" chip (successInk dot), ⋯ menu; sale bar ink fill, inset 12,
  height 52, radius 14, "6 items · KES 985 · Review ›" paper text; sheet top radius 16, chevron-down close, lines
  with − / + steppers (48 targets), Hold in the sheet header, total, main action 48.
- **Done when:** screenshots `till__empty`, `till__cart`, `till__sheet`, `till__stock-error`.
- **Depends on:** B1, B4, B6.

### E7 Cash payment and done (haiku) — Wave 5
- **Files (new):** `feature/till/PayCash.kt`, `SaleDone.kt`, test. **Source:** WS-Till `pay-cash`, `pay-cash-short`, `done`.
- **Values:** payment replaces the lines inside the same sheet; B8 money input "Cash given"; change line title
  22/700 tabular; short state amber alert; done screen with the sale number and "New sale" 48.
- **Depends on:** B1, B5, B8.

### E8 Open till (sonnet) — Wave 5
- **Files (new):** `feature/till/OpenTill.kt`, `feature/till/SessionGate.kt`, test.
  **Source:** WS-Till `open-till`; `ST/manifest/runtime/SessionGate.tsx`, `open-till.ts`.
- **Done when:** with no open session the till route shows only this step (one screen, opening cash, one button);
  screenshot `till__open-till`. **Depends on:** B1, B8, E1.

### E9 Till screen and view model: the cash sale (sonnet) — Wave 6
- **Files:** `feature/till/TillScreen.kt`, `TillViewModel.kt`, `TillUiState.kt` (new), `feature/till/TillRoute.kt`
  (replace the placeholder), `maestro/till_sale.yaml` (new), tests.
- **Done when:** open app → till → add items → Review → Cash → Done in a ViewModel test with fakes, online and
  offline; the sale is enqueued exactly once; the UI never shows an operation ref; Maestro flow `maestro/till_sale.yaml` written.
- **Depends on:** E3–E8, C10.

### E10–E13 Shift features (sonnet each) — Wave 7, each waits for its Engine item
| Id | Scope | Files (new, `feature/till/`) | Boards (WS-Till) |
|---|---|---|---|
| E10 | Hold and held list | `HeldSales.kt`, `HeldSalesViewModel.kt` | `held-list`; `till-match.md` S17 |
| E11 | Till menu, cash in and out | `TillMenu.kt`, `CashMovement.kt` | `till-menu`, `pay-out` |
| E12 | Refund | `Refund.kt`, `RefundViewModel.kt` | `refund` |
| E13 | X report, close count, difference, Z report, till closed | `CloseTill.kt`, `ShiftReport.kt`, `CloseTillViewModel.kt` | `close-count`, `close-difference`, `z-report`, `till-closed` |
Each: screenshots per step light and dark; action hidden when its operation is absent from the contract.

### E14 Camera scan (sonnet) — Wave 8
- **Files (new):** `feature/till/Scanner.kt`, manifest camera permission. **Source:** WS-Till `scanning`, WS-POS-Search `scan`.
- **Do:** CameraX + ML Kit (DS-Native "Till with camera scanner"), haptic tick on each scan, "✓ <item> added" line.
- **Done when:** a scanned code goes through the same search as typing; permission asked on first tap only.

### E15 Remove the old till (haiku) — Wave 8
- **Files:** delete `ui/screens/PointOfSaleScreen.kt`, `ui/components/*`, `ui/theme/KoraTheme.kt`, `res/font/inter.ttf`,
  the rest of `app/AppViewModel.kt`; empty the detekt baseline of deleted files.
- **Done when:** `grep -ri "product_grid\|selling_price\|mpesa\|\"KES\"" app/src/main` is empty.

---

## Package 6: offline and problem states

### F1 Offline banner and markers (haiku) — Wave 4
- **Files (new):** `design/components/ZanaOfflineBanner.kt`, `design/components/ZanaSyncMarker.kt`, test.
- **Source:** DS-Native "App-wide states: offline banner below the top app bar"; spec `p-offline`, `app-states`; WS-States `all`, `back-online`; `ST/components/layout/ConnectionBanner.tsx`.
- **Values:** thin banner amberTint fill, amberInk text small, "Try now" link; back online = successTint, fades after
  3.2 s; marker "● Waiting" amberInk, "● Sent" successInk, caption 12/600.
- **Done when:** screenshots `offline-banner__offline`, `__back-online`, `sync-marker__both`.

### F2 Problem pages (haiku) — Wave 4
- **Files (new):** `feature/states/NoAccessPage.kt`, `LoadErrorPage.kt`, test. **Source:** WS-States `all`;
  `ST/components/layout/RouteError.tsx`.
- **Values:** icon tile surface2 radius 12; page title 20/700; body ink2; no access says who to ask, with one way
  out; load error shows a short code, "Your data is safe", Retry 48.
- **Done when:** screenshots `problem__no-access`, `problem__load-error`; no raw `error.message`.

### F3 Connection state in the frame (sonnet) — Wave 7
- **Files:** `data/ConnectivityRepository.kt` (new), `frame/FrameViewModel.kt`, `frame/AppFrame.kt`; delete `ui/screens/SyncScreen.kt`.
- **Do:** banner on every page from connectivity + `OfflineRecordRepository.observeIntents` (count waiting, last
  synced time, Try now runs `OutboxSyncWorker`); routes errors to F2 pages and the session-ended dialog.
- **Done when:** ViewModel tests for offline, waiting count, back online, session ended. **Depends on:** C10, F1, F2.

### F4 Waiting sales list (haiku) — Wave 7
- **Files (new):** `feature/till/WaitingSales.kt`, test. **Source:** WS-States `all` (queued records with markers).
- **Done when:** each waiting sale shows its number, amount and marker, never an operation ref. **Depends on:** E9, F1.

### G1 Biometric unlock after 5 minutes idle (sonnet) — Wave 7
- **Files:** `security/IdleLock.kt` (new), `frame/AppFrame.kt` (lock cover), `app/build.gradle.kts` and
  `gradle/libs.versions.toml` (add `androidx.biometric`), tests. A1 is done, so G1 itself may add this one dependency.
- **Do:** after 5 minutes without use, cover the app and ask for fingerprint or face through Android `BiometricPrompt`
  (device credential as fallback). Rule from DS-Native; owner approved it for the pilot on 2026-12-04. The sale in
  progress and the session are kept; only the screen is covered.
- **Done when:** unit tests for the idle timer (locks at 5 minutes, unlock restores the page, activity resets the
  timer); screenshot `lock__cover`; no biometric data is read or stored by the app.
- **Depends on:** D3.

### Z1 Offline proof and final pass (sonnet) — Wave 8
- **Files:** tests only: `data/offline/TillOfflineScenarioTest.kt`.
- **Done when:** scenarios pass: app killed mid-send, timeout with unknown outcome then receipt lookup, replay
  after sign-out and sign-in, 200 queued sales in order; no lost and no double sale. Then the integrator runs the
  full pass, the two Maestro flows are run once on the headless AVD `KoraApi35`, and the single PR `android/redesign` → `main` is opened.
