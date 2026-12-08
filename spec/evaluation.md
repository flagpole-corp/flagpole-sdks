# Flag evaluation spec

Every server SDK must turn a flag plus an evaluation context into the same `true`/`false`.
This document is the contract. [`evaluation-vectors.json`](./evaluation-vectors.json) holds
shared test cases, and each SDK's test suite must run all of them.

Version: **1**

## Inputs

- **flag**: the object returned by `GET /api/feature-flags/sdk`, using `name`, `isEnabled`,
  `environments` and `conditions`.
- **context**: a string-keyed map supplied by the caller. It may be empty or absent. Recognized keys:

  | key        | type    | used by |
  | ---------- | ------- | ------- |
  | `userId`   | string  | user, percentage (default bucketing key) |
  | `tenantId` | string  | user |
  | `email`    | string  | user |
  | `userType` | string  | user |
  | `country`  | string  | geo (ISO 3166-1 alpha-2) |
  | `region`   | string  | geo |
  | `browser`  | string  | device |
  | `os`       | string  | device |
  | `version`  | string  | device |
  | `mobile`   | boolean | device |

  Any other key may be used as a percentage `attribute`.
- **now**: the current instant. SDKs must let tests inject it.

Values are compared as strings unless stated otherwise. A context value that is missing, `null` or
an empty string counts as **missing**.

## The client's environment

`GET /api/feature-flags/sdk` answers with an `X-Flagpole-Environment` header:

- **An environment key** (e.g. `production`): the API key is scoped to that environment. The
  server already returned only that environment's flags, so the SDK **replaces its configured
  environment filter with exactly that environment**, for this response's flags and for every
  later realtime update. A configured `environments` option is ignored. Log it once at
  debug level if it differs.
- **`*` or no header** (a legacy project-wide key, or an older API): keep the configured filter.

Read the header on every fetch (initial load and refreshes), since a key can be rotated to one with
another scope. Browsers can read it because the API exposes it through CORS.

## Algorithm

1. If `isEnabled` is not `true`, return **false**.
2. Environment check: if the flag lists environments and none of them is among the client's
   environments (see "The client's environment" above), return **false**.
3. Read `conditions`. If it isn't an object with a `conditions` array, or that array is empty,
   return **true**. This also covers legacy shapes such as `{}`, which keep their old meaning
   (plain on/off).
4. Evaluate each condition (below). Combine the results with `conditions.operator`:
   - `"OR"`: **true** if any condition is true.
   - Anything else, including a missing operator: `"AND"`, **true** only if all are true.

A condition of unknown `type`, including `custom` (not supported yet), evaluates to **false**.
Evaluation never throws. Malformed input makes that condition **false**.

### List fields

Many rules are lists of strings. Before use, drop entries that are not strings or are empty after
trimming. A list that ends up empty is **not specified**: it adds no constraint.

## Condition types

### `percentage`

Fields: `value` (number, 0–100) and `attribute` (optional string).

1. If `value` is not a number, the condition is **false**. If `value <= 0`, **false**. If
   `value >= 100`, **true**.
2. Bucketing key: `context[attribute]` if `attribute` is a non-empty string, otherwise
   `context.userId`. If the key is missing, the condition is **false**.
3. `bucket = fnv1a32(utf8(flag.name + "." + String(key))) mod 10000`
4. The condition is **true** if `bucket < value * 100`.

`fnv1a32` is 32-bit FNV-1a: offset basis `0x811C9DC5`, prime `0x01000193`, applied to each byte,
with arithmetic mod 2³². The same user always lands in the same bucket for a given flag, so
raising the percentage only ever adds users.

### `user`

Fields under `rules`: `email`, `emailDomain`, `userId`, `userType`, `tenantId`, all lists.

Every **specified** list must match (AND across fields; any entry within a list matches). If no
list is specified, the condition is **true**.

| field         | matches when |
| ------------- | ------------ |
| `email`       | `lower(context.email)` equals `lower(entry)` for some entry |
| `emailDomain` | the part of `context.email` after its last `@`, lower-cased, equals `lower(entry)` with any leading `@` removed. Exact match: subdomains don't match. |
| `userId`      | `String(context.userId)` equals an entry, case-sensitive |
| `userType`    | `String(context.userType)` equals an entry, case-sensitive |
| `tenantId`    | `String(context.tenantId)` equals an entry, case-sensitive |

If a specified field's context value is missing, that field doesn't match, so the condition is **false**.

### `time`

Fields under `rules`: `startDate` and `endDate` (ISO 8601 strings, optional), `timeZone` (IANA
name, default `"UTC"`), `daysOfWeek` (0 = Sunday … 6), `hours` (0–23).

All specified parts must hold:

- `startDate`: `now >= startDate` (inclusive).
- `endDate`: `now < endDate` (exclusive).
- `daysOfWeek` (non-empty): the weekday of `now` in `timeZone` is in the list.
- `hours` (non-empty): the hour (0–23) of `now` in `timeZone` is in the list.

Dates are absolute instants. A date-time without an offset (`2026-12-01T09:00:00`) and a
date-only value (`2026-12-01`) both mean UTC. `timeZone` only affects `daysOfWeek` and `hours`.
An unparseable date or an unknown time zone makes the condition **false**. Empty-string dates are
not specified.

### `geo`

Fields under `rules`: `countries` and `regions` (lists) and `allowList` (boolean, default `true`).

- If neither list is specified, the condition is **true**.
- If a specified list's context value (`country` / `region`) is missing, the condition is **false**.
- `inList` = every specified list contains the context value. The comparison ignores case.
- If `allowList` is `false` (deny list), the result is `!inList`. Otherwise it's `inList`.

### `device`

Fields under `rules`: `browsers`, `os` and `versions` (lists), and `mobile` (boolean).

- `browsers` and `os` compare without regard to case. `versions` compares exactly.
- Every specified list must contain its context value. If the value is missing, the condition is **false**.
- `mobile: true` requires `context.mobile === true`. `mobile: false` or a missing `mobile` adds
  **no** constraint. The dashboard stores `false` by default, and it must not exclude mobile users.
- If nothing is specified, the condition is **true**.

## Changelog

- **1**: First version. Adds `tenantId` to user rules.
