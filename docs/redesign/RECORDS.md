# Zana Android rebuild: the Records package (package 7, pilot)

Why now: on the phone "add expense" cannot open. `FramePages.page` is `EmptyPage()`, the New button navigates to a
guessed `Page("<route>/new")`, and C10 removed the old record screens. This package gives every record type the
Engine publishes a list, a record page and a create/edit form, built only from what the Engine says.

Read first: `TICKETS.md` "Rules for every ticket" (all of it applies: worktree, 300 changed lines, own strings
file, screenshot test, run only your own tests once, no attribution), `~/projects/mobile-audit/AGENT-BRIEF.md`,
and `ARCHITECTURE.md` sections 4, 5 and 9. Stop and report at about 100 tool calls; never pass 150.

## 1. Decisions (architect; nothing here needs the owner)

1. **Same contract as Studio (decision 2).** `ST` = `~/projects/kora-studio-mvp/src`, read only.

   | Need | Engine call | Studio reference |
   |---|---|---|
   | Which page is this | `GET /api/v1/page-manifests?route=/<segment>` (404 = no composed page → plain record list) | `ST/routes/workspace/$doctype/index.tsx` 86–96, `ST/lib/api/page-manifests.ts` |
   | Record type | `GET /api/v1/system/doctype/<name>` → `{doctype, permissions{create,write,delete}, status, workflow, transitions}` | `ST/lib/api/system.ts` 99–109, `ST/types/kora.ts` 1–62, 143–149 |
   | List | `GET /api/v1/resource/<type>?limit&offset&order_by&search&fields&filters` → `{data[], meta{total}}` | `ST/lib/api/resources.ts` 17–43 |
   | One record | `GET /api/v1/resource/<type>/<name>` (child rows are arrays under the Table field; carries `_version`) | `ST/lib/api/resources.ts` 45–50 |
   | Create | `POST /api/v1/resource/<type>` + header `Idempotency-Key` | `ST/lib/api/resources.ts` 95–100; Engine `internal/api/router.go` `HandleCreate` |
   | Update | `PUT /api/v1/resource/<type>/<name>`, body carries `_version` from the loaded record, + `Idempotency-Key` | `ST/lib/api/resources.ts` 102–124; Engine `HandleUpdate` |
   | Link search | `GET /api/v1/resource/<target>?limit=10&fields=…&search=<term>`; chosen value = `name`, label = target `title_field` | `ST/components/forms/LinkField.tsx`, `link-search.ts` |
   | Image | `POST /api/v1/upload` multipart (`file`, `fieldtype`, `accept`) → `{path,…}`; field stores `path`; shown from `/api/files/<path>` | `ST/lib/api/files.ts` |
   | Errors | `{error:"…"}`, `{error:{code,message,field,details{fields[{doctype,field,message}]}}}`, `{error:{errors:[…]}}` | `ST/lib/api/client.ts` 257–278, `ST/lib/api/validation-errors.ts` |

   These REST writes are the kernel command path: the Engine turns them into `record.create` / `record.update`
   commands (audit, idempotency, expected version). The app sends `Idempotency-Key` (Studio does not yet) so a retry
   after a lost answer can never create a second record.
2. **Offline: records save online only in the pilot.** The Engine's offline queue (`/api/v2/offline/intents`) accepts
   only catalogue operations flagged `offline_eligible`; generic record writes are not among them
   (`data/offline/RestRecordDataSource.kt`, Studio has no offline record path either). So: the record type is cached
   (already), lists and records show a clear offline state, and the form keeps what was typed and disables Save with
   "You're offline. Save when you're back online." The till keeps its queue unchanged. Queued record writes arrive
   with RL5 below, for record types whose module publishes an offline-eligible operation.
3. **Owner-controlled record types** (`module_owner_id` set and not `module_access == "published"` with a mode other
   than `commands_only`; rule copied from `ST/components/views/owned-module-policy.ts`) are not written through the
   generic API. In the pilot they open as a list and record page when the Engine allows the read, with no New or
   Edit; if the read is refused the page says it is not on the phone yet. Pilot packs' plain types (for example the
   expense type in `pos-base`, which has no owning module) are generic.
4. **The form is a full page, not a sheet** (changes the note in ARCHITECTURE section 8): pickers, the date dialog and
   child-row editing open over it, and a sheet over a sheet is not allowed by DS-Native. Top bar "New <label>" /
   "<record title>", fields in one column, main action pinned at the bottom (48 dp, full width).
5. **Dispatch on `fieldtype` only.** `fieldtype` is contract vocabulary; record, module and field *names* never
   appear in Kotlin. An unknown `fieldtype` renders read-only text when it has a value and is skipped in the form
   unless required, in which case the form says "Finish this one on a computer" and hides Save. Never a crash,
   never an empty shell.
6. **Field types in the pilot:** Data, Int, Float, Currency, Percent, Select, Link, User (a Link to the user
   directory; pilot packs use it), Date, Datetime (pilot packs use it), Check, Text, Table, Attach Image. Layout
   types (Section Break, Column Break, Heading, Tab Break) become section titles or nothing. Computed fields are
   shown read-only and filled by the Engine on save (live calculation is RL4).
7. **Boards.** There is no Android drawing of record pages. Use the phone-width web boards for layout and DS-Native
   for the control: `DX/shots/WS-App__<step>__<light|dark>__phone.png` with steps `customers`, `cards`,
   `customers-compact`, `loading`, `empty`, `no-results` (list); `customer`, `sale` (record); `quick-create`,
   `customer-edit-error`, `sale-edit` (form); `DX/shots/WS-Fields__main__<theme>__phone.png` (every field type, its
   states, "On a phone"); `WS-Explore__picker-open|picker-search|picker-none|offline|no-permission`;
   `WS-Uploads__empty|uploading|image-done|errors|offline`; `WS-States__all`; specs `card-list`, `p-list`, `record`,
   `p-record`, `form`, `p-form`, `date-picker`, `upload`, `p-offline`, `empty` in `DX/specs/ds-specs.json`.
   DS-Native "Every component, natively" (Android column): lists are `LazyColumn` rows in the card-list layout with
   pull to refresh. It names Paging 3; that is not a dependency and only A1 edits Gradle, so R9 pages by hand.
8. **Fixtures are real.** R0 captures Engine answers; every later test reads them. Tests use at least two record
   types of different shape, and no test asserts on a type or field name.

## 2. Waves

Tickets in one wave touch different files and run in parallel. The integrator merges a wave and runs the full pass
once (TICKETS "Waves and merges"), then installs on the phone.

| Wave | Tickets (model) | Notes |
|---|---|---|
| R0 | R0 (sonnet) | alone; fixtures every other ticket reads |
| R1 | R1 (haiku), R2 (sonnet), R3 (haiku), R4 (sonnet), R5 (haiku), R6 (haiku), R7 (haiku), R8 (haiku) | no screen; one file each |
| R2 | R9 (sonnet), R10 (sonnet), R11 (sonnet), R12 (sonnet), R13 (sonnet), R15 (sonnet), R16 (sonnet) | screens and the form's state; none edits the frame |
| R3 | R14 (sonnet) | the form page |
| R4 | R17 (sonnet) | frame wiring: "add expense" opens on the phone |
| R5 | R18 (sonnet) | proof against a real Engine, phone check |

Pilot-critical for "add expense": R0–R5, R7, R9–R14, R17, R18. Pilot, but not blocking it: R6 (card look; R9 can
fall back to plain rows), R8 + R16 (image), R15 (child rows). After the pilot: RL1–RL6.

Shared rules for this package: code lives in `domain/records/`, `data/records/`, `feature/records/`,
`design/components/`; strings in `res/values/strings_records_<ticket area>.xml`; only R17 edits `frame/`,
`navigation/`, `di/AppContainer.kt`; only R3 and R16 edit `core/network/`. Reuse `domain/model/FieldSchema`,
`FieldConstraint`, `data/offline/FormPayloadSerializer` and `domain/Money.kt` as they are. The old screens are in
git at `6ee690b^` (`ui/screens/Record*Screen.kt`, `ui/components/FormFields.kt`, `app/AppViewModel.kt`): read
them for the contract handling only, never copy their look or their state holder.

---

## 3. Tickets

### R0 Real fixtures and contract check (sonnet) — Wave R0
- **Goal:** the Engine's real answers on disk, so no ticket guesses a shape.
- **Files (new):** `app/src/test/resources/records/<a|b>/{schema,list,record,create-error,update-conflict}.json`,
  `records/link-search.json`, `records/upload.json`, `records/README.md` (how each was captured),
  test `data/records/RecordFixturesTest.kt` (each file parses; the two schemas differ in field types).
- **Do:** capture from the package E2E Engine (`/dev/shm/pkg-e2e`, port 8100, real pilot packs) with a signed-in
  session: type **a** = a flat type with Data, Date, Select, Link, Float, Currency (the expense type fits);
  type **b** = one with a Table child and, if any pilot type has one, Attach Image. `create-error` = a POST missing
  required fields and one breaking a constraint; `update-conflict` = a PUT with a stale `_version`. Record for each
  type whether it is generic or owner-controlled (decision 3). Delete the records you created. Do not start or
  change anything in `~/projects/kora`; if the stack is not running, stop and report.
- **Done when:** fixtures committed; README lists Engine commit, pack versions and, per type, generic or
  owner-controlled; the report states plainly whether the expense type is generic.
- **Depends on:** nothing.

### R1 Record type model (haiku) — Wave R1
- **Goal:** the schema as an immutable model.
- **Files (new):** `domain/records/RecordType.kt`, `domain/records/RecordTypeDecoder.kt`, tests.
- **Source:** `ST/types/kora.ts` 1–62, 143–149; `ST/components/views/owned-module-policy.ts`; decoder at
  `6ee690b^:app/AppViewModel.kt` (field parsing only).
- **Do:** `RecordType(name, resourceName, label, titleField, searchFields, sortField, sortOrder, isChildTable,
  isSubmittable, fields: List<FieldSchema>, permissions: Permissions(create, write, delete), access: Generic |
  OwnerControlled)`; `RecordTypeDecoder.decode(JSONObject)` reads the schema envelope; missing keys take safe
  defaults, a missing `permissions` block means all false.
- **Done when:** both R0 schemas decode; table tests for permissions, access (the three Studio cases) and a field
  with constraints, `depends_on`, `linked_field`, `accept`.
- **Depends on:** R0.

### R2 Record repository (sonnet) — Wave R1
- **Goal:** every Engine call of decision 1 except upload, behind one interface.
- **Files (new):** `data/records/RecordRepository.kt` (interface + `EngineRecordRepository`),
  `data/records/RecordQuery.kt`, tests with a fake `KoraHttpClient` transport as `NavigationRepository`'s tests do.
- **Do:** `schema(scope, type)` (through `WorkspaceRepository.schema`, cached), `pageKind(scope, route)` → `List(type)`
  | `Composed(layout)` using `NavigationModel.manifestRoute` and `EngineFrameSources.resourceOf`, `list(scope, type,
  RecordQuery(search, orderBy, limit = 50, offset))` → rows + total, `get`, `create(scope, type, body, idempotencyKey)`,
  `update(scope, type, name, body, version, idempotencyKey)` (strips system columns like Studio, adds `_version`),
  `searchLinks(scope, target, term)` → `(name, label)` using the target's `title_field` and `search_fields`.
  Path segments are URL-encoded (type names contain spaces). Results are a sealed type: `Ok`, `Offline`, `Refused`
  (403), `NotFound`, `Invalid(KoraError)`, `Conflict` (409 with no field), `Failed`.
- **Done when:** tests replay the R0 fixtures for both types; a create retried with the same key sends the same
  header; no `/api/v2` call; nothing in the file names a record type.
- **Depends on:** R0.

### R3 Field errors from the Engine envelope (haiku) — Wave R1
- **Goal:** the app knows which field the Engine rejected.
- **Files:** `core/network/KoraHttpClient.kt` (`decodeError` only), `domain/model/Models.kt` (`KoraError` gains
  `fields: List<FieldFailure> = emptyList()`), new `domain/records/SaveFailure.kt`, tests.
- **Source:** `ST/lib/api/client.ts` 257–278, `ST/lib/api/validation-errors.ts` 30–75.
- **Do:** decode all three envelope forms, including `details.fields[]` and `errors[]`; delete the hard-coded
  `uq_tabProduct_reference` message. `SaveFailure.from(error, type)` → `byField: Map<fieldname, message>`,
  `byTable: Map<tableField, message>` (an entry whose `doctype` is a child type of this form), `general: List<String>`.
  The user never sees a code or JSON.
- **Done when:** the R0 `create-error` fixtures map to the right fields; table tests for each envelope form; till
  tests still pass (run `*Till*` once).
- **Depends on:** R0.

### R4 Form rules (sonnet) — Wave R1
- **Goal:** what a form shows, requires and refuses, as pure Kotlin.
- **Files (new):** `domain/records/FormRules.kt`, `domain/records/FieldCheck.kt`, tests.
- **Source:** `ST/components/forms/form-runtime.ts` 40–101 (defaults), 144–152 (hidden, `depends_on`,
  `mandatory_depends_on`, `reqd`), 164+ (constraints).
- **Do:** `initialValues(fields, today)`; `visible(field, values)`; `required(field, values)`; `editable(field, isNew)`
  (`read_only`, `editableOnCreate`, computed → false); `check(fields, values)` → `Map<fieldname, FieldProblem>` where
  `FieldProblem` is an enum plus the constraint's own `message` (text for the enum is the screen's job);
  `supported(fields)` for decision 5. Port the Studio expression handling as it is; an expression it cannot read
  means visible and not required.
- **Done when:** table tests cover each rule with the R0 schemas plus small inline ones; no string of user text and
  no field name in the main file.
- **Depends on:** R0.

### R5 Showing a value (haiku) — Wave R1
- **Goal:** one place that turns a stored value into what a person reads.
- **Files (new):** `domain/records/FieldDisplay.kt`, `domain/records/ListColumns.kt`, tests.
- **Do:** `display(field, value, currency, locale)`: Currency through `Money`, Float/Percent/Int grouped, Date and
  Datetime in the device's format, Check → a `Shown.YesNo`, Link/User → the stored name until a label is known,
  Attach Image → `Shown.Image(path)`, empty → `Shown.Empty`. `ListColumns.pick(type)` → title field (falls back to
  `name`) plus up to three `in_list_view` fields that are not layout, Table or image.
- **Done when:** table tests per field type; two fixture types give different columns.
- **Depends on:** R0.

### R6 Record card (haiku) — Wave R1
- **Goal:** the phone list row.
- **Files (new):** `design/components/ZanaRecordCard.kt`, test `ZanaRecordCardScreenshotTest.kt`.
- **Source:** spec `card-list`; `DX/shots/WS-App__customers__*__phone.png`, `WS-App__cards__*__phone.png`;
  DS-Native card-list row.
- **Done when:** `ZanaRecordCard(title, lines: List<Pair<label, value>>, onClick, badge?, marker?)`, 48 dp minimum,
  long text wraps and amounts never truncate at font scale 2.0; screenshots `record-card__default`, `__long`,
  `__badge`, `__largest`.
- **Depends on:** nothing.

### R7 Date field (haiku) — Wave R1
- **Goal:** Date and Datetime input.
- **Files (new):** `design/components/ZanaDateField.kt`, test.
- **Source:** spec `date-picker`; `WS-Fields__main` date rows; DS-Native: Material 3 `DatePickerDialog` (and
  `TimePicker` for the time part), styled by `ZanaTheme`.
- **Done when:** `ZanaDateField(value: LocalDate?, onValueChange, label, required, error, withTime = false…)` built
  on `ZanaPickerField`; clear action when optional; screenshots `date-field__empty`, `__filled`, `__error`,
  `__dialog`, `__time`.
- **Depends on:** nothing.

### R8 Image field (haiku) — Wave R1
- **Goal:** the Attach Image control, stateless.
- **Files (new):** `design/components/ZanaImageField.kt`, test.
- **Source:** spec `upload`; `DX/shots/WS-Uploads__empty|uploading|image-done|errors|offline__*__phone.png`.
- **Done when:** `ZanaImageField(state: Empty | Uploading(progress) | Done(image) | Failed(message) | Offline, label,
  required, onPick, onTakePhoto, onRemove, onRetry)`; the image is passed in as a painter (no network in `design/`);
  screenshots for the five states.
- **Depends on:** nothing.

### R9 Record list (sonnet) — Wave R2
- **Goal:** the list behind every navigation entry that is a record type.
- **Files (new):** `feature/records/list/RecordListScreen.kt`, `RecordListViewModel.kt`, `RecordListUiState.kt`,
  `RecordListRoute.kt`, `strings_records_list.xml`, tests.
- **Source:** spec `p-list`; `WS-App__customers|loading|empty|no-results__*__phone.png`; `WS-Explore__offline`.
- **Do:** load type then first page ordered by the type's `sort_field`/`sort_order`; search box (debounced 300 ms,
  `search` param); next page when the list end is reached; pull to refresh; rows from `ListColumns` + `FieldDisplay`
  on `ZanaRecordCard`. States: loading skeleton, empty (with the New action only when `permissions.create`), no
  results, offline, refused (`NoAccessPage`), failed with Try again. `RecordListRoute(type, onOpen, onNew)`.
- **Done when:** view-model tests with both fixture types (paging, search, each state); screenshots per state.
- **Depends on:** R1, R2, R5, R6.

### R10 Field editors (sonnet) — Wave R2
- **Goal:** one composable that draws the right control for a field.
- **Files (new):** `feature/records/form/FieldEditor.kt`, `strings_records_fields.xml`, test.
- **Source:** `WS-Fields__main__*__phone.png` (types, states, "On a phone"); owner rulings on "(required)" /
  "(optional)" and focus.
- **Do:** `FieldEditor(field, value, onChange, problem, enabled, slots)`: Data → `ZanaTextField`; Text →
  `ZanaTextArea`; Int, Float, Percent → `ZanaTextField` with the number keyboard; Currency → `ZanaMoneyField` with
  the workspace currency; Select → `ZanaSelect` (options split by line); Check → `ZanaSwitch`; Date, Datetime →
  `ZanaDateField`; Link, User → `slots.link`; Table → `slots.table`; Attach Image → `slots.image`; read-only →
  plain value row; layout types → section title. The field's `description` is the help line; `problem` text comes
  from the constraint message or this ticket's strings.
- **Done when:** one screenshot per field type in default and error state; a `when` over `fieldtype` with an `else`
  branch that follows decision 5.
- **Depends on:** R4, R5, R7, R8.

### R11 Link picker (sonnet) — Wave R2
- **Goal:** choose a linked record by searching.
- **Files (new):** `feature/records/form/LinkPicker.kt`, `LinkPickerViewModel.kt`, `strings_records_link.xml`, tests.
- **Source:** `WS-Explore__picker-open|picker-search|picker-none__*__phone.png`; `ST/components/forms/LinkField.tsx`,
  `link-search.ts`; for User fields follow what Studio's form does for `fieldtype` User (grep `ST/components/forms`).
- **Do:** field shows the chosen record's label; tap opens a `ZanaSheet` with a search box, first 50 on open, search
  from 2 letters (150 ms debounce), "No match" state, offline state, Clear when optional. Returns `(name, label)`.
  No "add new" in the pilot.
- **Done when:** view-model tests (open, search, none, offline, stale answers dropped); screenshots of the four
  states.
- **Depends on:** R2.

### R12 Record page (sonnet) — Wave R2
- **Goal:** read one record.
- **Files (new):** `feature/records/detail/RecordScreen.kt`, `RecordViewModel.kt`, `RecordUiState.kt`,
  `RecordRoute.kt`, `strings_records_detail.xml`, tests.
- **Source:** specs `record`, `p-record`; `WS-App__customer__*__phone.png`, `WS-App__sale__*__phone.png`.
- **Do:** title from the title field; visible fields (R4) in sections, values through `FieldDisplay`; Link labels
  looked up once per distinct value; child tables as a titled list of rows (columns via `ListColumns` on the child
  type); image shown. Edit in the top bar only when `permissions.write`, access is generic and `doc_status` is 0.
  States: loading, not found, refused, offline, failed. `RecordRoute(type, name, onEdit)`.
- **Done when:** tests with both fixture types and each state; screenshots `record__read`, `__with-rows`,
  `__no-edit`, `__offline`.
- **Depends on:** R1, R2, R4, R5.

### R13 Form state (sonnet) — Wave R2
- **Goal:** create and edit, with every save outcome, no UI.
- **Files (new):** `feature/records/form/RecordFormViewModel.kt`, `RecordFormUiState.kt`, tests.
- **Do:** new: `FormRules.initialValues`; edit: load the record and keep its `_version`. `onChange(field, value)`
  clears that field's problem; choosing a Link fills fields whose `linked_field` points at it
  (`ST/components/views/use-record-document.ts` 194–200). Save: `FormRules.check` → body via `FormPayloadSerializer` →
  `create`/`update` with one idempotency key kept until a definite answer. Outcomes: saved (emit the record's
  name), `Invalid` → `SaveFailure` onto fields, tables and a summary, `Conflict` → "changed by someone else" with
  Reload, `Offline` → values kept, Save waits, `Refused`, `Failed` → Try again with the same key. Typed values
  survive process death (`SavedStateHandle`). `canSave` is false when not `supported` (decision 5), offline, or the
  person lacks create (new) / write (edit).
- **Done when:** tests for each outcome with both fixture types, the retry-same-key case, linked-field fill, and
  that nothing is sent while offline.
- **Depends on:** R1, R2, R3, R4.

### R15 Child rows (sonnet) — Wave R2
- **Goal:** edit a Table field on a phone.
- **Files (new):** `feature/records/form/ChildRows.kt`, `ChildRowEditor.kt`, `strings_records_rows.xml`, test.
- **Source:** `WS-App__sale-edit__*__phone.png`; `WS-Fields__main` Table rows and "On a phone".
- **Do:** rows as cards (title + up to three values through `ListColumns`/`FieldDisplay` on the child type), "Add
  row", tap a row to edit it in a full-height `ZanaSheet` whose fields are drawn by a passed-in
  `editor: @Composable (FieldSchema, Any?, (Any?) -> Unit, problem) -> Unit`, Remove with an undo snackbar, the
  table's own error line. New rows get a `local:` name (what `FormPayloadSerializer` expects). Pure state in/out.
- **Done when:** screenshots `child-rows__empty`, `__rows`, `__editor`, `__error`; a unit test for add, edit, remove.
- **Depends on:** R1, R4, R5.

### R16 Image upload (sonnet) — Wave R2
- **Goal:** send a photo to the Engine.
- **Files:** `core/network/KoraHttpClient.kt` (add `upload(scope, path, parts, file, onProgress)` only),
  new `data/records/UploadRepository.kt`, new `feature/records/form/ImagePick.kt` (photo picker and camera
  launchers, `rememberImagePick()`), tests.
- **Source:** `ST/lib/api/files.ts` 12–104, `ST/components/forms/attachment-utils.ts`; R0 `upload.json`.
- **Do:** multipart `file`, `fieldtype`, `accept` with the CSRF header as other writes; check `accept` and
  `KORA_MAX_UPLOAD_MB`-style refusals from the Engine's answer, not a number in the app; result `path`; display
  address for a stored value as Studio's `attachmentUrl`. Scale very large photos down before sending (longest side
  2048 px). Online only: offline gives the field's Offline state.
- **Done when:** repository tests against a fake transport (success, refused type, too large, offline); nothing
  else in `KoraHttpClient` changes.
- **Depends on:** R0.

### R14 Form page (sonnet) — Wave R3
- **Goal:** the create and edit page.
- **Files (new):** `feature/records/form/RecordFormScreen.kt`, `RecordFormRoute.kt`, `strings_records_form.xml`, test.
- **Source:** specs `form`, `p-form`; `WS-App__quick-create|customer-edit-error__*__phone.png`; `WS-States__all`.
- **Do:** one column of `FieldEditor`s for visible fields with the slots wired to R11, R15, R16 + R8; summary alert
  at the top after a refused save ("Check N fields") and scroll to the first; pinned Save (busy state while
  sending); offline alert and waiting Save (decision 2); leaving with changes asks Discard / Keep editing; the
  "Finish this one on a computer" state (decision 5). `RecordFormRoute(type, name?, onSaved(name), onClose)`.
- **Done when:** screenshots `record-form__new`, `__errors`, `__saving`, `__offline`, `__edit`, `__unsupported`, with
  both fixture types; keyboard does not cover the focused field or Save (state it in the report).
- **Depends on:** R10, R11, R13, R15, R16.

### R17 Frame wiring (sonnet) — Wave R4
- **Goal:** pages open: tap a menu entry → list; New → form; row → record; Edit → form.
- **Files:** `navigation/Routes.kt` (`Record(type, name)`, `RecordForm(type, name?)`), `navigation/ZanaNavHost.kt`,
  `navigation/FramePages.kt`, `frame/AppFrame.kt`, `frame/FrameChrome.kt`, `di/AppContainer.kt`, new
  `feature/records/RecordPageRoute.kt`, `strings_records_page.xml`, tests.
- **Do:** `FramePages.page` → `RecordPageRoute(route)`: `RecordRepository.pageKind` → record list, or for a composed
  page / module page / anything unknown a "Not on the phone yet. Open Zana on a computer for this page." state
  (never blank). New button → `RecordForm(type)`; remove the `"<route>/new"` guess; the button shows only for a
  list page whose type is generic and has `permissions.create` (replace `EngineFrameSources.canCreate`'s direct
  schema read with the repository). Saved → replace the form with `Record(type, name)` and refresh the list; Up and
  system Back walk the stack. Record and form pages: top bar with Up, no navigation bar. Today's quick actions and
  the Menu already navigate to `Page(route)`; check both reach a list.
- **Done when:** navigation tests with the `cashier`, `owner`, `many_modules` and `empty` navigation fixtures: every
  menu route opens a list or the not-yet state; New → form → saved → record → Edit → form; no route string is built
  by appending to another.
- **Depends on:** R9, R12, R14.

### R18 Proof on a real Engine and the phone (sonnet) — Wave R5
- **Goal:** evidence it works for real shops, for two different record types.
- **Files (new):** `maestro/records-create.yaml`, `maestro/records-edit.yaml`, `docs/redesign/RECORDS-PROOF.md`.
- **Do:** on AVD `KoraApi35` against the package E2E stack: create a record of fixture type a from the Menu, see it
  in the list, edit it, trigger a required-field error and a constraint error, create one of type b with two child
  rows, go offline mid-form and back. Then the integrator's phone check: open the owner's shop, open the list and
  the New form of one record type, type nothing, **save nothing**, read `adb logcat -d -s ZanaHttp:W`.
- **Done when:** both flows pass; RECORDS-PROOF.md has the screenshots list and any difference left against the
  boards; phone screenshot at `~/projects/mobile-audit/phone-records.png`.
- **Depends on:** R17.

---

## 4. After the pilot (not scheduled)

- **RL1 History tab** (`GET …/<name>/history`), needs a `ZanaTabs` component.
- **RL2 Filters and sort** from `in_standard_filter` (DS-Native filter sheet; `WS-App__filtered`).
- **RL3 Delete, and status actions** (`POST /api/v1/kernel/workflow.status_transition`, submit / cancel).
- **RL4 Live computed fields** (`ST/lib/computed-fields.ts`).
- **RL5 Owner-controlled types**: list through the published query, write through the published operation; queue
  through `OfflineRecordRepository.enqueue` when the operation is `offline_eligible`, with a waiting marker on the row.
- **RL6 Other field types**: Attach, Attach Audio, Time, Dynamic Link, Text Editor, JSON; "add new" in the link picker.
