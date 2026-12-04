# Records fixtures (ticket R0)

Real Engine answers, saved as returned (bodies only; HTTP status is in the table). Nothing here was written by hand.

- Captured 2026-12-04 from the package E2E stack: Engine `9a27ca50` (`/api/v1/ping` says 1.0.0), MySQL, port 8100.
- Workspace: Cloud template `retail-erp-2.2.3` (config version 2, "Apply package retail-erp-2.2.3"), with the optional
  `erp-books-2.1.3` and `erp-buy-2.1.3`; active module `erpsell.core` 6.0.0.
- Session: Cloud sign-in, then `POST /s/<tenant>/api/auth/cloud/handoff`; calls went to `/s/<tenant>/api/...` with the
  session cookie and `X-Kora-CSRF-Token`. Cookies, tokens and passwords are not in any file. `navigation.json` had the
  user's name, email and id replaced by `Fixture Owner`, `owner@example.test` and `usr_fixture`. `upload.json` keeps the
  stack's site hostname inside the stored path (a local test tenant).
- Records created for the capture (two expenses, one product, one currency, one image) were deleted afterwards; the stack
  holds none of them. Their names (`EXPE-0001`, `PROD-0001`, `CURR-0001`) appear in the files.

## The two record types

| | a: flat, many field types | b: child table and image |
|---|---|---|
| Resource | `expense` | `product` |
| Field types | Data, Date, Select, Link, Float, Currency, Text, User | Data, Select, Currency, Float, Int, Table, Attach Image |
| Access | **generic** (`/api/v1/resource/<type>`) | **generic** |
| Owner-controlled? | no: the schema carries no `module_owner_id` | no |

Decision 3 check: on this stack none of the 23 record types in the navigation has `module_owner_id`, `module_access` or
`module_ownership_mode`, so all use the generic resource API. The expense type is generic. The `retail-erp` pack here
has no owner-controlled type, so the owner-controlled branch has no real fixture yet.

## Files and the request behind each (all GET unless noted)

| File | Request | Status |
|---|---|---|
| `navigation.json` | `/v1/system/navigation` | 200 |
| `page-manifests.json` | `/v1/system/page-manifests` | 200 |
| `page-manifest.json` | `/v1/page-manifests?route=/pos` (a composed page) | 200 |
| `page-manifest-not-found.json` | `/v1/page-manifests?route=/expense` (a plain record type: no manifest) | 404 |
| `a/schema.json`, `b/schema.json` | `/v1/system/doctype/<type>` | 200 |
| `b/child-schema.json` | `/v1/system/doctype/product-price` (the Table's child type) | 200 |
| `link-target-schema.json` | `/v1/system/doctype/currency` (target of the Link fields) | 200 |
| `a/list.json`, `b/list.json` | `/v1/resource/<type>?limit=20&offset=0` (a also `order_by=modified desc`) | 200 |
| `a/list-page-1.json`, `a/list-page-2.json` | same with `limit=1&offset=0|1` | 200 |
| `empty-list.json` | `/v1/resource/supplier?limit=20&offset=0` (no rows) | 200 |
| `a/record.json`, `b/record.json` | `/v1/resource/<type>/<name>` | 200 |
| `a/create-ok.json`, `b/create-ok.json` | POST `/v1/resource/<type>` with `Idempotency-Key` | 201 |
| `a/create-error.json`, `b/create-error.json` | POST `{}` (required fields missing) | 400 |
| `a/create-error-constraint.json` | POST with an option not in the Select and a negative amount | 400 |
| `a/create-error-link.json` | POST with a Link value that does not exist (the Link takes the target's `name`) | 400 |
| `b/create-error-child.json` | POST with a child row missing its required field | 400 |
| `a/update-ok.json` | PUT `/v1/resource/expense/<name>` with the loaded `_version` | 200 |
| `a/update-conflict.json`, `b/update-conflict.json` | the same PUT sent again with the now stale `_version` | 409 |
| `link-search.json`, `link-search-none.json` | `/v1/resource/currency?limit=10&fields=["name","code"]&search=KE` and `search=zzz` | 200 |
| `upload.json` | POST `/v1/upload` multipart (`file`, `fieldtype=Attach Image`, `accept=image/*`) | 201 |
| `not-found.json` | `/v1/resource/product/<missing name>` | 404 |
| `unauthenticated.json` | a list call with no session cookie | 401 |

Permissions: the signed-in user is the workspace owner, so `permissions` in each schema is all true. A restricted user was
not created (no test data beyond the ticket), so there is no denied-permission fixture yet.

## Things the real answers show (differ from the plan's table)

- `error` has three shapes: plain `{"error":"authentication required"}` (401), `{"error":{"message":...}}` with no code
  (404), and `{"error":{"code","message","details":{"fields":[{doctype,field,message,type}]}}}` (400); the 409 has
  `code` and `message` only. Field `type` varies (`ValidationError`, `NotNullConstraint`, `LinkValidationError`).
- A list's `meta.total` is absent (not 0) when the page is empty.
- List rows carry `_version` but child rows are empty (`prices: []`); the record answer has them. A child row's own
  `_version` is the literal string `"<nil>"`, and its `name` is a ULID.
- List `search` is a prefix match on indexed fields only: on the expense type `search=Fixture` found nothing, while
  `search=EXPE-0002` (the name) found the row; the currency type matches its title field (`code`).
- A Link value is the target's `name` (`CURR-0001`), not its title; the label comes from a second read of the target.
- Computed or server-filled fields (`base_amount`, `recorded_by`) are returned in the create answer; `recorded_by` was null.
- `Idempotency-Key` was sent on every write; replays were not tested.
- Delete answers (not saved): `{"data":{"message":"deleted"}}`; file delete `{"data":{"deleted":"<path>"}}`.
