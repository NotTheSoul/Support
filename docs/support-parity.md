# Polyfrost Support — Android Parity Ledger & Backend Integration Notes

## Verified Upstream References
- **Backend**: `https://github.com/Polyfrost/plus-backend.git` — commit `99fc2fec2bca6f7b97673a4ee07cf5ad485e00f7` (AGPL-3.0)
- **Admin Dashboard**: `https://github.com/Polyfrost/plus-admin-dashboard.git` — commit `1cb391314fde1d82a652841345e5310152e3ebb4` (GPL-3.0)

> This Android client uses **real backend transport only** with zero demo fixtures, zero fake sign-in, and zero embedded WebView authentication.

## Transport & Deployment Status

| Capability | Endpoint / Contract | Status | Notes |
| --- | --- | --- | --- |
| Native Microsoft PKCE sign-in | `POST /v1/mobile/support/authorizations`, `POST /v1/mobile/support/token`, `POST /v1/mobile/support/logout` | **Blocked by deployment** | Not yet present in `plus-backend@99fc2fec`. App honestly shows `BlockedByDeployment` setup instructions on HTTP 404/405. |
| Verified App Links | `https://plus.polyfrost.org/.well-known/assetlinks.json` (and `plus-staging.polyfrost.org`) | **Blocked by deployment** | Must serve SHA-256 fingerprint of the release signing key for `com.aistudio.polyfrostsupport.pfkvwz`. |
| Background push alerts | Native FCM extension | **Not yet deployed** | App uses authenticated foreground-only SSE (`GET /v1/admin/support/events`) and preserves server-side preferences via `PUT /v1/admin/support/me/status`. Never sends Android tokens to Web Push `/me/push`. |
| Identity & permissions | `GET /v1/me` (`Perm` bits 0, 11, 17–22, 24–26) | **Implemented** | Strict unsigned decimal 64-bit parsing; `SUPPORT_AGENT` alone cannot enter. |
| Connected clients | `GET/PATCH/DELETE /v1/oauth/grants` | **Implemented** | Independent from Android app session; revoke confirmation. |
| Support queues, search, cursors | `GET /v1/admin/support/tickets` | **Implemented** | Debounced search, `incident_hidden` notice, opaque cursor pagination, role-filtered views. |
| Ticket conversation & drafts | `GET/PATCH /tickets/{id}`, `POST /tickets/{id}/messages` | **Implemented** | Separate per-`(env, epoch, ticketId, audience)` drafts for Reply / Note (amber lock) / Whisper (violet), 4,000 code-point counter, Photo Picker staging (4 × 8 MiB), Send & Resolve partial-failure retry, 409 ownership race recovery, send-outcome-unknown check. |
| Ownership & escalations | `/claim`, `/release`, `/take-over`, `/hand-back`, `/handover*`, `/escalate*`, `/watch` | **Implemented** | Full dialogs & sheets. |
| Diagnostics & evidence | `/requests`, `/attachments/{id}/content`, `/tickets/{id}/images` | **Implemented** | Bounded 50,000-line JetBrains Mono log viewer with search/error filter/wrap/SAF download + authorized Coil zoom/pan image viewer. |
| Split & merge | `/tickets/{id}/split`, `/tickets/{id}/merge` | **Implemented** | Exact `#number` lookup preview before merge. |
| Player & privacy controls | `/contacts/{id}/block`, `/unblock`, `/exports`, `/privacy/delete`, `/screen-flags/{eventId}/clear` | **Implemented** | Admin-only export & confirmed privacy deletion; never persists signed URLs. |
| Frost live, drafts & approvals | `/live`, `/link-approvals`, `/drafts/{msgId}/send`, `/pause`, `/resume` | **Implemented** | Approve once / deny / admin non-shared `always_allow`; honest `reply_sent` feedback. |
| Quality review & flagging | `/messages/{id}/flag`, `/reviews`, `/reviews/{id}` | **Implemented** | Verdict form + regression case draft entry. |
| Incidents & candidates | `/incidents`, `/incidents/candidates`, `/fix`, `/overflow/confirm` | **Implemented** | Separate Fix vs Close paths. |
| Crashes & Issues tracker | `/crashes`, `/v1/admin/issues/*`, `/file-issue`, `/send-to-tickets` | **Implemented** | Preview recipients before confirming bulk sends. |
| Test builds & release watches | `/test-builds`, `/release-watches` | **Implemented** | Streamed SHA-256 SAF `.jar`/`.zip` ≤150 MiB PUT via isolated `signedStorageClient` (zero auth headers). |
| Macros, Rules & Stats | `/macros`, `/rules`, `/rules/test`, `/stats` | **Implemented** | Live `MacroTemplate` OS/launcher preview & non-destructive rule dry-run tester; accessible bar chart + tables distinguishing missing vs zero. |
| 8 Support settings pages | Agent, Limits & safety, Rollout, Projects, Knowledge, Release notes, Discord, History | **Implemented** | Snapshot views + KB sync + admin emergency stop with audit reason. |
| Status, notifications & appearance | `/me/status`, `/me/public-name`, DataStore theme | **Implemented** | `PublicNameValidator`, Go Away claim-return warning, System/Light/Dark toggle. |

## Required Backend Hand-off for Production Sign-In
1. Add feature-flagged PKCE S256 mobile auth endpoints under `/v1/mobile/support/`:
   - `POST /v1/mobile/support/authorizations` returning `{ "authorization_url": "https://..." }`
   - `POST /v1/mobile/support/token` exchanging `{ code, code_verifier, redirect_uri, client_id }` for `{ access_token }` (`TokenAccess::Dashboard` or dedicated scoped mobile PASETO)
   - `POST /v1/mobile/support/logout` revoking the session token
2. Host `/.well-known/assetlinks.json` on `plus.polyfrost.org` and `plus-staging.polyfrost.org` matching `com.aistudio.polyfrostsupport.pfkvwz` and the release signing certificate SHA-256.
3. Optional: add an FCM device registration endpoint to deliver background Android alerts beyond foreground SSE.

## Attribution & Licensing
Contracts and domain rules were derived from `Polyfrost/plus-backend` (`99fc2fec`, AGPL-3.0) and `Polyfrost/plus-admin-dashboard` (`1cb39131`, GPL-3.0). Ensure downstream distribution complies with applicable license obligations before shipping externally.
