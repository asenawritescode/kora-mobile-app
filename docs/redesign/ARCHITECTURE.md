# Zana Android app: architecture of the rebuild

Integration branch: `android/redesign`. Tickets: `TICKETS.md`. Owner decisions: `DECISIONS.md`.
Design authority, highest first: owner rulings (`~/projects/mobile-audit/NEXT-AGENT.md`, `DECISIONS.md`); the
**DS-Native** board (`~/projects/zana-design-export/html-refresh-2026-12-04/DS-Native.dc.html`: Compose rules, five
screen pairs, every component mapped to a Compose control); the rest of the design book (`specs/ds-specs.json`,
`ds-tokens.txt`, `RULES.md`); the boards (`html/WS-*.dc.html`); Studio (`~/projects/kora-studio-mvp`) as the working
reference. Phone web is the reference for layout; DS-Native says where Android differs.

## 1. Shape

One Gradle module (`:app`). Modules are split only when build time or reuse pays for it; today neither does.
Layers follow the Android architecture guide: UI → (domain where there is real logic) → data, one-way data flow.

```
com.kora.mobile
  design/theme/        ZanaTheme, ZanaTokens (colours, sizes, motion), ZanaType        (package 1)
  design/components/   one file per design-book component: ZanaButton.kt, ZanaTextField.kt (package 2)
  frame/               AppFrame, top app bar, navigation bar, Menu, Profile, Notifications (package 3)
  navigation/          Routes.kt (type-safe routes), ZanaNavHost.kt
  feature/<name>/      <Name>Screen.kt (stateless), <Name>ViewModel.kt, <Name>UiState.kt
                       signin, till, offline, states; later approvals, records, insights, assistant, settings
  domain/              pure Kotlin: till maths, quantity parser, navigation model, money formatting
  data/                repositories (kept): WorkspaceRepository, data/offline/*; new: SessionRepository,
                       NavigationRepository, TillRepository, PreferencesStore
  core/                kept as is: contracts, network, database, security, config
  di/AppContainer.kt   hand-wired dependencies (see 5)
```

The application id and Kotlin package stay `com.kora.mobile` (invisible to users; renaming breaks installed
builds and the contract-sync script). Users only ever see **Zana**.

## 2. Kept, replaced, deleted

| Kept untouched | Why |
|---|---|
| `core/contracts/*`, `generated/*`, `assets/contracts/engine-v2.json`, `scripts/check-engine-contracts.py` | Engine contract client and its CI check |
| `data/offline/*`, `OutboxSyncWorker.kt`, `core/database/KoraDatabase.kt` | Durable queue: idempotency keys, receipt lookup, no lost or double sale |
| `core/network/*`, `core/security/SecretVault.kt` | Session cookies in the keystore-backed vault |
| Session calls in `data/WorkspaceRepository.kt` (`/api/auth/me`, `/api/auth/logout`) | Reused by the Zana-account sign-in; the Engine magic-link calls are gone (D3): sign-in is by Zana account only |

| Deleted (in the ticket that replaces it, never before) | Replaced by |
|---|---|
| `ui/theme/KoraTheme.kt` (slate/teal, palette families, tenant recolouring), `res/font/inter.ttf` | `design/theme/*` |
| `ui/components/*` (CommonComponents, FormFields, Formatting) | `design/components/*`, `domain/Money.kt` |
| `ui/screens/WorkspaceShell.kt`, `DashboardScreen.kt`, `WorkScreen.kt`, `SyncScreen.kt` | `frame/*`, `feature/offline` |
| `ui/screens/PointOfSaleScreen.kt` and `AppViewModel.loadPosCatalog/completePosSale` (hard-coded `product_grid`, `selling_price`, `KES`, `mpesa`) | `feature/till` on the generic contract (section 7) |
| `ui/screens/SignInScreens.kt` (server setup, Site ID, server pill, scope picker) | `feature/signin`: Cloud sign-in then Engine hand-off (TICKETS package 4); server fields only in a debug-build page |
| `ui/screens/RequestsScreen.kt`, `ReportsScreen.kt`, `Record*Screen.kt` (raw JSON, engine ids) | removed from navigation in package 3; rebuilt in packages 7 to 9 |
| `app/AppViewModel.kt` (1,134 lines, one state holder for everything) | one ViewModel per screen; shrinks ticket by ticket, deleted when empty |

Old and new code coexist while the branch is open. New code never imports `ui/*`; old code is never restyled.

## 3. Theme: ws tokens to Compose

DS-Native rule: "Never hard-code a colour or size", tokens live in `ZanaTokens.kt`, theme = `ZanaLight` / `ZanaDark`
colour schemes, same values as the web. Source of the values: Studio `src/styles/index.css` lines 77–115 (light) and
153–189 (dark), identical to DS-Tokens. DS-Native says `ZanaTokens.kt` is generated from `tokens.json`; that file is
not in the export yet, so A2 writes it by hand in the same shape and a unit test pins every value.

- `ZanaTokens.kt`: `ZanaColors` (`@Immutable`, one field per `--ws-*` colour, so `--ws-line-control` →
  `colors.lineControl`), instances `ZanaLightColors` / `ZanaDarkColors`; `ZanaSpace` 4, 8, 12, 16, 24, 32;
  `ZanaRadius` 4, 6, 8, 12, 16, sheet 28, pill; `ZanaSize` touch 48, mainAction 48, navigationBar 64;
  `ZanaMotion` in 140, up 160, drawer 200 ms, easing `CubicBezierEasing(0.23f, 1f, 0.32f, 1f)`, all 0 when the
  system has "Remove animations" on.
- `ZanaType`: IBM Plex Sans (400/500/600/700) and Plex Mono from `res/font`, all in `sp` so font scale works:
  pageTitle 20/700, title 22/700, heading 18/700, subheading 16/700, body 15/400 line 1.5, input 16, button 14/600,
  small 13, caption 12/600, tabLabel 11/600, mono 13. Amounts use tabular figures and never truncate at the
  largest font scale.
- `ZanaTheme` builds Material 3 `ZanaLight` / `ZanaDark` `ColorScheme`s from the tokens (background = surface,
  surface = paper, primary = action, onPrimary = paper, secondaryContainer = sel, error = red, outline =
  lineControl, outlineVariant = line, surfaceTint = transparent), a Material `Typography` from `ZanaType` and
  `Shapes` from `ZanaRadius`, and also provides `ZanaTheme.colors` / `.type` for tokens Material has no slot for
  (status tint and ink pairs). Follows the system theme unless the person chose Light or Dark.
- No tonal elevation: cards are a 1 dp `line` border; overlays use the three shade levels.
- Focus (owner ruling): inputs get an `accent` border plus a 3 dp accent glow at 25 % on the same radius.
  Buttons get a 2 dp `ink` outline, offset 2 dp, for keyboard focus only.
- Literal colours and `sp` values are not allowed outside `design/theme` (detekt rule, section 9).

## 4. Components

DS-Native: the app uses Android's own controls and navigation, styled with Zana tokens. So each design-book
component is a thin `Zana<Name>` composable over the Material 3 control DS-Native names for it (`Button` /
`OutlinedButton` / `TextButton` with `ZanaButtonDefaults`, `OutlinedTextField`, `SingleChoiceSegmentedButtonRow`,
`FilterChip`, `Snackbar`, `ModalBottomSheet` with 28 dp corners, `AlertDialog`, `NavigationBar`, `SearchBar`, …);
only what Material lacks is custom (status badge, avatar, skeleton, inline alert). Icons are Material Symbols.
Touch targets are 48 × 48 dp minimum on Android (this also meets the owner's 44 px floor); full-width main actions
are 48 dp. Each component lives in its own file, is stateless with hoisted state, has `@Preview`s and one
screenshot test that renders every state in its spec's `states` list. Screens use only `Zana*` components, never a
raw Material control, so the look is defined in one place. TalkBack names follow each spec's screen-reader list.
Haptics only on scan, confirm and error.

## 5. State, dependencies, navigation

- Each screen has a ViewModel exposing one immutable `StateFlow<UiState>` and taking events as functions.
  Screens are `Screen(state, onEvent…)` composables with no repository access; a thin `Route` composable
  collects state with `collectAsStateWithLifecycle()`.
- Dependencies: the repo wires by hand in `KoraApplication`. That stays, moved into `di/AppContainer.kt`
  (constructor injection, ViewModel factories). Hilt is not added: it would bring a second annotation processor
  and a rewrite of working wiring for five repositories. Revisit if the container passes about 15 bindings.
- Navigation (DS-Native: "Scaffold + NavigationBar (4 + Menu); Navigation Compose; system back"): Navigation
  Compose 2.8 with type-safe `@Serializable` routes (`navigation/Routes.kt`). Routes are generic
  (`Page(route: String)`, `Record(type, name)`, `Till(pageRoute)`), mirroring the DS-IA addresses, so system Back
  works. A `Scaffold` holds the top app bar (Up button shows the parent; no breadcrumb), the navigation bar, the
  FAB for New, the snackbar host and the offline banner; Menu and Profile are full-screen destinations; the till
  and sign-in are full-screen without tabs. A cashier lands on the till: one tap from opening the app to selling.
- Tabs and Menu are data: `NavigationRepository` reads `/api/v1/system/navigation` and `/api/v1/system/page-manifests`
  like Studio's `sidebar-model.ts` and `MobileBottomBar.tsx`; a pure `domain/NavigationModel.kt` picks the tabs
  for the role. Nothing in code names a module or record type.

## 6. Screenshot tests (how agents check their work without an emulator)

Roborazzi 1.43.1 on Robolectric (already a test dependency), run on the JVM by `testDebugUnitTest`.
Paparazzi was not chosen: it wants library modules and cannot run Robolectric tests in the same module.

- Helper: `app/src/test/java/com/kora/mobile/design/WsScreenshot.kt` → `captureLightAndDark("<component>__<state>") { … }`.
  It renders at `w390dp-h844dp-mdpi` (390 px wide at 1x, the size of `shots/*__phone.png`) in light and dark.
- Record: `./gradlew :app:recordRoborazziDebug --tests '*<Name>ScreenshotTest*'`. Output:
  `app/src/test/screenshots/<name>__<light|dark>__phone.png`, committed as golden files.
- Check: `./gradlew :app:verifyRoborazziDebug` fails on any pixel change. It runs once per wave, not per ticket.
- Each ticket's agent opens its two PNGs next to the named design shot and lists every difference it could not remove.
- On a device: AVD `KoraApi35` runs headless (`emulator -avd KoraApi35 -no-window -no-audio -gpu swiftshader_indirect`).
  Maestro flows in `maestro/` are run there once at the end of packages 4 and 5, not per ticket.

## 7. The till without hard-coding

The till is a page the Engine publishes, not a screen the app knows. The app follows Studio (`src/lib/till-*`,
`src/manifest/runtime/*`): a till is any view in `/api/v1/system/navigation` whose page manifest has layout type
`register`. Its manifest names the published queries (items, categories, the cashier's session) by
`owner_module_id` + `query_name` and gives the field bindings (title, price, code, image). Operations (open
session, reserve numbers, record sale, hold, pay in or out, return, close) are found in `/api/v2/modules/catalog`
by owner module and input shape, as Studio's `till-operations.ts` does, never by a name written in Kotlin.
Reads are `POST` to the query's published `Route`; writes are `POST /api/v2/modules/operations/{ref}/execute`
with an idempotency key. Currency and number format come from workspace settings.
Sales are enqueued through the existing `OfflineRecordRepository.enqueue(…, idempotencyKey)`; the screen shows the
queue's state. A detekt rule forbids vertical words (`product`, `sale`, `price`, `KES`, `mpesa`, `pos`) in string
literals and identifiers under `feature/` and `domain/`; sample words live only in tests and previews.
Details and the Engine dependencies are in `TICKETS.md`, package 5.

## 8. Packages 7 to 11 (notes only, no tickets yet)

- **7 Lists, records, forms.** `feature/records` on the v1 resource API Studio uses (decision 2): card list, record
  page with Details and History tabs, create and edit in a sheet built from field metadata. Online-first; only till
  sales use the offline queue. Needs the card-list, tabs, toolbar and form components added to `design/components`.
- **8 Approvals.** `feature/approvals` on `/api/v2/requests?view=needs_action` (already called by the app): approval
  cards with Approve and Reject-with-reason; the operator workflow tooling is not rebuilt.
- **9 Insights.** `feature/insights`, waiting for the Engine insights contract and a phone drawing (decision 5).
  Stat tiles and bar chart become `design/components`; no chart library until the drawing shows what is needed.
- **10 Ask Zana.** `feature/assistant` as a bottom sheet over the frame on `/api/v1/ai/chat` and `/api/v1/ai/runs`;
  the server owns the transcript, the app sends only the new turn. Agent status, plan and approval cards are components.
- **11 Settings.** `feature/settings` (DS-Native: a `LazyColumn` of list items → navigation) from Studio's 1 Dec settings design, not the stale export board: profile,
  theme, help, sign out, notification choices. Preferences move from `PreferencesStore` to the account when the
  Engine can store them.

## 9. Kotlin conventions (every ticket follows these)

- Official Kotlin coding conventions and the Compose API guidelines. ktlint and detekt are added in ticket A1 and
  run in CI; existing files go into a baseline that only shrinks, new files must be clean.
- Composables: `PascalCase` nouns; first optional parameter is `modifier: Modifier = Modifier`, applied to the
  root only; state is hoisted (`value` + `onValueChange`); no ViewModel, repository or `Context` lookups inside
  `design/` or `frame/` composables; no business logic in composables.
- UI state: immutable `data class` or `sealed interface`, exposed as `StateFlow` via `stateIn`/`MutableStateFlow`
  kept private. No `mutableStateOf` in ViewModels. Lists in state are read-only `List`.
- Coroutines: `viewModelScope` or an injected scope, never `GlobalScope`; dispatchers are injected; repositories
  expose `suspend` functions and `Flow`; cancellation is never swallowed (rethrow `CancellationException`).
- Errors: sealed result types at the data boundary; the user never sees `error.message`, engine ids or JSON.
- Names: no `Utils`, `Helper` or `Manager` files; a type or a file named for what it is. Do not repeat the package
  in the name (`till.SaleLine`, not `till.TillSaleLine`).
- No vertical names in code (section 7). All user text is in `res/values/strings.xml`; the product name is Zana.
- No literal colours or font sizes outside `design/theme`. Touch targets are at least 48 dp.
- Tests: JUnit4 with `kotlinx-coroutines-test`; table-style cases for pure logic in `domain/`; one screenshot test
  per component or screen state; fakes over mocks.
- Size: a function over about 60 lines or a file over about 300 is split. At most 300 changed lines per ticket,
  tests and golden images excluded.
- No attribution of any tool or agent in code, commits or docs.
