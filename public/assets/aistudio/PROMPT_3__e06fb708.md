# Build Polyfrost Support for Android

**Implementation brief for the coding agent · staff edition · 28 December 2026**

Build a production-ready native Android client for the Polyfrost Plus staff Support workspace. The person using this app is a staff member or maintainer answering real players. Optimize for a phone in one hand, an interrupted shift, a long crash report and several teammates working the same queue. The fastest path should be to understand one ticket, act safely and go back exactly where you were.

Treat this as an implementation assignment. Deliver runnable code, integrated behavior, tests, measurements and deployment notes. Use the two local Git checkouts as the source of truth. Preserve the existing web dashboard, underlying Rust service, staff identities, access policy, data, automation and audit history. Add the smallest reviewed integration changes required for mobile. Keep the application usable without any web runtime. An external system browser for Microsoft authorization and intentional external links is appropriate.

## 1. Start here

### 1.1 Reference material and evidence

The design was prepared by inspecting local shallow clones of the following default branches. These commit IDs identify the source reviewed for this brief. They do not certify what is deployed.

| Local reference | Git remote | Reviewed commit on main |
|---|---|---|
| `plus-admin-dashboard` | https://github.com/Polyfrost/plus-admin-dashboard.git | `1cb391314fde1d82a652841345e5310152e3ebb4` |
| `plus-backend` | https://github.com/Polyfrost/plus-backend.git | `99fc2fec2bca6f7b97673a4ee07cf5ad485e00f7` |

Prefer the existing local repositories. If missing, clone them with Git, record the actual revisions and check for drift. Do not scrape GitHub pages or substitute a similarly named project. Never reset a developer’s checkout. Inspect project instructions, local changes, licenses and build conventions before edits. The frontend carries GPL v3 license text and the backend AGPL v3 license text. Preserve applicable notices and have the owner review licensing and branding for distribution.

Read `Wireframes.pdf` for the numbered screen studies or open `Wireframes.html` locally for a navigable version. The HTML uses fictional, independent snapshots. Its buttons illustrate journeys and some jump to a representative state. It is not application source. Do not transfer demo IDs, arbitrary values, unavailable actions, simulated status bars or mock state transitions into the app. When only this prompt is available, use the layouts, state rules and route index below. The backend decides permissions and protocol. The dashboard decides which workflows must survive. The design specifies the Android interaction. Document conflicts explicitly.

Create a working parity ledger at `docs/support-parity.md`. One row per user-visible capability, including rarely used menus. Record web file and component, trigger, applicable roles and ticket states, method and route, payload and result, side effects, native destination, error recovery, test and evidence. Mark independently as verified, implemented but unverified, blocked by deployment, or absent from this revision. A route count alone does not establish parity.

### 1.2 Required source pass

Use these paths relative to each repository. Follow imports into utilities, tests and Rust handlers. Do not stop at route declarations or TypeScript types.

| Concern | Dashboard | Backend |
|---|---|---|
| Microsoft and session | `src/components/SignIn.tsx`, `src/lib/{microsoft,session,settings}.ts`, `src/main.tsx` | `src/api/v1/{dashboard,roles}.rs`, `src/api/v0/account/mod.rs`, `src/api/permissions.rs` |
| Permission and navigation | `src/lib/permissions.ts`, `src/lib/support/access.ts`, `src/routes/support/**`, `src/routes/__root.tsx` | `src/api/support/staff/{access,views,roster,notify}.rs`, `src/api/support/tracker/access.rs` |
| Data and errors | `src/lib/support/{api,types,copy,format,discord-text}.ts` | `src/api/support/{mod,error}.rs`, `staff/mod.rs` beneath it, database entities and migrations |
| Queue, feed, state | `src/components/support/{queue,feed,review,me}/**`, `src/lib/support/events.tsx` | `staff/{tickets,events,notify,reviews,ownership,handover}.rs`, `feed.rs`, `push.rs`, `away.rs` |
| Conversation | `src/components/support/ticket/**`, especially `Composer.tsx`, `ResolveDialog.tsx`, `TicketView.tsx`, `Timeline.tsx` and `stick-to-bottom.ts` | `staff/{tickets,replies,images,split,pause,escalation,tracked}.rs`, `agent/{drafts,approvals}.rs`, `requests.rs`, `solve_check.rs` |
| Investigations and integrations | `src/components/support/{incidents,crashes,test-builds,issues}/**`, `src/components/issues/**`, `src/lib/issues-api.ts` | `staff/{incidents,crashes,issues,issue_admin,releases,test_builds}.rs`, `tracker/**` and `outcomes.rs` |
| Operations | `src/components/support/{tools,settings}/**`, `src/lib/support/oauth.ts`, `public/support-sw.js` | `staff/{agent_settings,rollout,projects,macros,rules,stats,kb,server,release_notes}.rs`, `agent/{canary,regression}.rs`, `src/api/oauth/**` |

Short Rust paths above are relative to `plus-backend/src/api/support/`. Include the web tests for agent state, link approval, timeline, scroll anchoring, release sources, suggested sites, login and Discord formatting. Locate the backend’s route-specific tests and documentation helpers. Derive wire payloads from actual serializers, query structs, multipart extractors, response types and error handlers. Confirm mounting under `/v1`. Compare generated API descriptions when available. Never infer availability from a UI string.

### 1.3 Deliverables and boundaries

- Build a conventional Android Studio project in an appropriate new module or sibling directory, provisionally `plus-support-android/`. Display name **Polyfrost Support**, provisional application ID `org.polyfrost.support`. Have the owner confirm the signing identity and domain association before registering redirects or shipping. Use Gradle Kotlin DSL, a checked-in wrapper, version catalog and reproducible version pins.
- Implement all staff Support destinations, ticket-connected issue workflows, related account preferences, notifications and authorized settings. Include read-only, maintainer, management and admin variants. The login gate, Home, routing, failure paths, accessibility, live updates and performance are product features.
- Keep unrelated store administration, game client, Discord bot, general analytics, server management and agent service execution outside this client. Preserve the relevant player/order/report information and handoffs surfaced from Support. Use a native scoped detail view for work done inside Support. An intentional external handoff for an unrelated upstream site may remain a clearly labeled external action. Do not open the web ticket interface for missing features.
- Use a dedicated demo build with deterministic fake actors, clock and transport for review, screenshots and benchmarks. Isolate it at build time. A production build must never fall back to fake sign-in, data, notifications or success.
- Include debug/demo installation instructions, integration setup, configuration examples without secrets, test results, an APK when the build environment permits, a release build procedure using owner-provided signing, backend migration/rollback instructions and a list of remaining dependencies. Never sign with a made-up production identity. Do not deploy or make real support changes as part of a demonstration.

## 2. Resolve authentication before building the product around it

### 2.1 Existing behavior verified in source

1. The dashboard selects a known backend. Production is `https://plus.polyfrost.org` and staging is `https://plus-staging.polyfrost.org`. Local web development has a separate exception. Never deliver real Microsoft or Xbox credentials over insecure local HTTP. Keep the Android release build tied to approved HTTPS origins. Separate staging and production sessions, redirects, caches and push registrations.
2. The dashboard uses a consumer Microsoft authorization code flow. Read `microsoft.ts` for the registered OneClient client, `consumers/oauth2/v2.0` endpoints, `XboxLive.signin` scope, account selection, state and S256 PKCE. The dashboard redirect is its own origin and path. The hash route is restored separately. Do not assume that registration accepts an Android callback.
3. The web implementation exchanges the Microsoft access token for Xbox Live identity, then obtains XSTS for the Minecraft relying party in RETAIL. It posts `user_hash` and `xsts_token` to `POST /v1/dashboard/login`. Rust calls Minecraft’s Xbox login and profile services. It checks the player, blacklist and roles. Successful web login returns 204 with `__Host-plus_session`, a Secure, HttpOnly, SameSite=Strict, root-path cookie with a 12-hour lifetime in this revision. A dashboard permission of any kind can pass that initial login.
4. `DashboardOrigin` protects login and logout. The account extractor also checks the approved Origin when using the cookie. The permission extractor requires dashboard-scoped player access for roles. StaffGate rejects non-player callers. Game credentials, a generic Microsoft ID token, the app’s own user interface, a static API key and the MCP OAuth grants are all insufficient substitutes.
5. `GET /v1/me` returns account ID, username, roles and a decimal-string permission mask. `GET /v1/admin/support/me/status` returns the numeric staff identity and status for eligible callers. Keep those IDs distinct. A successful Microsoft login is only the start of authorization.

### 2.2 Recommended native bridge — new work, subject to backend-owner approval

First look for an approved mobile session flow added after these commits. If it meets the same controls, integrate it. Otherwise propose the following minimal bridge in a separate reviewable patch. Do not weaken the production dashboard or treat these proposed paths as existing routes.

**Preferred flow.** Retain the existing Microsoft → Xbox Live → XSTS → Minecraft account chain on the trusted dashboard and backend. Use Android’s system browser or Custom Tabs solely for the authorization ceremony. No embedded WebView, browser-cookie scraping, invented Origin or redirect to arbitrary hosts. The actual inbox, tickets, tools, settings and evidence viewers are Compose.

1. Generate a fresh high-entropy verifier, its S256 challenge and an independent random state for a single attempt using maintained libraries. Bind to the selected environment, approved public client identifier, exact verified HTTPS App Link and short expiry. Store minimal pending state in memory or short-lived Keystore-protected private storage for process death. Cancel any superseded attempt.
2. Proposed `POST /v1/mobile/support/authorizations` registers the challenge and exact registered callback and returns a short-lived request ID and approved dashboard authorization URL. Pin the allowed hosts in configuration. Validate the server-provided URL before opening. Never place bearer credentials or the verifier there. Apply request throttling and expiry.
3. A dedicated dashboard authorization route preserves the request across the existing Microsoft flow. Reuse its own PKCE and state unchanged. Require a deliberate account confirmation naming the account and app, including when browser SSO is active. On the trusted origin, an authenticated POST approves or denies this request. Verify browser session, request binding, CSRF controls, current roles and blacklist server-side. No code for unauthorized users. Do not accept arbitrary callback destinations. Redirect only a short-lived single-use authorization code plus state, or a minimal denial and state, to the registered link.
4. Android validates scheme, host, path, parameter multiplicity, active transaction and state before processing success or failure. Ensure verified App Links and Digital Asset Links include the right production signing certificate and have isolated staging associations. Exchange the code and verifier over TLS using a proposed `POST /v1/mobile/support/token`. The server atomically consumes the code, checks challenge, client, callback, expiry, account and authorization again and issues a revocable, support-scoped mobile session. Use a maintained authorization server or reviewed implementation. Do not write custom cryptography. A captured code alone must be unusable. Never place session credentials in deep links.
5. Integrate this session as an explicitly recognized **player** credential with a restricted mobile audience. Reuse existing per-request role resolution, blacklist checks, staff and object gates. Explicitly allow only required methods and routes, including `/v1/me`, authorized streaming and attachments. Use method-aware, router-level policy, deny by default and test cross-area denial. Do not map it blindly to unrestricted Dashboard across the service. Audit both `api/permissions.rs` and `api/v0/account/mod.rs` and any other direct access checks. Roles and scopes intersect. Never grant permissions through a mobile header.
6. Use a short-lived access credential. If persistent sign-in is approved, use server-revocable, rotating refresh credentials with replay handling, bounded overall lifetime and one coordinated refresh at a time. Otherwise require sign-in again on expiry. Recheck credentials on long streams and disconnect revoked sessions. Proposed `POST /v1/mobile/support/logout` revokes the device session and unregisters notification delivery. Clear local data even if offline and expire unreachable registrations server-side. Explain that browser Microsoft SSO may remain. Provide a deliberate switch-account path.
7. For existing cross-area calls such as global settings and connected-client grants, expose narrow mobile adapters that preserve the original checks and audit semantics. Never grant an app-wide global settings token just to edit one support key. Verify the authorized read and write scopes for each integration. Stage the bridge behind a server feature flag with rollback that leaves the web client operational.

A directly registered Android public client using a maintained native authorization library and the same approved Xbox/Minecraft identity chain is an alternative only when the app owner has verified Microsoft redirect registration, API entitlement and a suitable protected native session exchange. Do not implement two competing sign-in paths. If the backend cannot be changed and no approved exchange exists, isolate the transport, finish the demo and client-side contract tests, and report production sign-in as blocked. Never imitate the browser’s Origin, ship a shared secret, use debug login or claim a working production session without a staging test.

### 2.3 Authorization is a state machine

`SignedOut → Authorizing → VerifyingIdentity → VerifyingAccess → Authorized(capabilities, sessionEpoch)`. Branch to Cancelled, Denied, LockedNeedsVerification, ServiceUnavailable or Expired as appropriate. Render only the gate until verification completes. Do not compose protected screens underneath an opaque overlay. No prefetched tickets, previews in recents, notification content, stale back stack or accessibility nodes before entry. No data from a prior account on the first painted frame.

Parse decimal u64 masks using `toULongOrNull()` with strict input validation. Deny malformed or missing values. Do not use Float, Double, signed Int or role display names. Use the backend’s effective permission result. Match its administrator override for permission checks while respecting separate record, availability and workflow restrictions.

| Bit | Name | Application consequence |
|---|---|---|
| 0 | ADMINISTRATOR | May satisfy permission checks, subject to individual handler constraints. Explicitly confirm sensitive work. |
| 11 | VIEW_ORDERS | Order-related context only when authorized. Never general Support entry by itself. |
| 17 | VIEW_SUPPORT | Full-view queue and authorized support reads. No blanket mutation rights. |
| 18 | MANAGE_SUPPORT | Full view and normal ticket management. Do not infer assignment, rules, reports or issue-tracker rights. |
| 19 | MANAGE_SUPPORT_RULES | Project configuration and extra rule capabilities. Some rule operations also require manage. |
| 20 | ASSIGN_SUPPORT | Additional assignment and takeover authority when the underlying operation is available. |
| 21 | SUPPORT_DEV | Server-scoped maintained tickets, escalation and build work. Does not imply full view. |
| 22 | SUPPORT_AGENT | Service identity. Never use as a staff-app entry entitlement. |
| 24 | VIEW_REPORTS | Additional appeal visibility. Required for appeal tickets and related filters. |
| 25 | VIEW_ISSUES | Separate tracker reads and saved views according to its own gate. |
| 26 | MANAGE_ISSUES | Issue management and relevant alerts. Does not imply ticket access. |

Implement the Support layout gate from `routes/support/route.tsx` and `lib/support/access.ts`. Administrator or any of view, manage, dev, rules, manage-issues can enter the appropriate part of the Support shell. Never turn that OR into a blanket queue grant. Compute a nonempty authorized destination set. Rules-only staff should land on available project controls and never call the staff status or event endpoints solely by virtue of that flag. Issue-management-only staff get their permitted alerts and settings, never tickets based on that bit. General dashboard access, assignment alone, reporting alone, VIEW_ISSUES alone or a zero mask cannot unlock this dedicated Support app. Recheck against changes in the actual source.

- Full queue is VIEW_SUPPORT or MANAGE_SUPPORT. A developer without that combination starts with Escalated, Watching and All. The server scopes records by maintained projects, escalations, relevant staff authorship and linked issues. Render only the response. Do not reconstruct redacted records via search, linked issues, image caches, contact lookup or an older session.
- `TicketDetail.view`, `can_manage`, `can_note`, ticket status, ownership, maintainer status and operation-specific authority all matter. Mirror `useCanWrite` for ordinary sidebar mutations. A full-view observer may have no composer. A scoped maintainer can sometimes send a helper reply and an internal note. Permission to view and permission to speak are distinct.
- For appeals, omit filters, results, indirect links, push content and counts unless the server allows them. Never infer a hidden appeal from a missing record. Render inaccessible objects as “Ticket unavailable”. Purge stale data immediately.
- On task resume after backgrounding, process restoration, user switch, environment switch, incoming link, stream authorization failure or expiration, enter the appropriate verification state. Recompute capabilities on foreground and periodically during long sessions. Match or tighten the stream’s one-minute role refresh. A failed authorization check cannot be covered by an offline cache. Handle an object-specific 403 separately from a globally revoked session. On downgrade, remove protected destinations, pending actions and now-forbidden cached data before exposing any refreshed screen.
- Store the session epoch with every request, stream, draft and navigation result. On sign-out bump the epoch, cancel work, drop pending effects, clear secrets and caches, invalidate the navigation graph and cancel notifications. Discard late responses for old epochs. Unit-test logout during a slow file fetch and immediately signing in as a less privileged account.

## 3. Native architecture and rendering

Use Kotlin, Compose UI and Foundation, Material 3, the appropriate stable Material adaptive components, AndroidX lifecycle and ViewModel, coroutines and Flow. Prefer current mutually compatible stable releases and the Compose BOM where applicable. Document the tested toolchain, target the current stable Android SDK permitted by the deployment and propose minSdk 26 unless the actual staff device inventory says otherwise. Verify library minimums. Stick to one navigation solution with typed destinations, saved tab stacks and predictive back support. Do not mix two generations of navigation APIs.

Use Android’s hardware-accelerated UI pipeline. Verify hardware acceleration on the real window and relevant views, including any custom drawing. Android still uses CPU work for composition, measurement, draw commands, parsing and data preparation. Rendering work also runs on RenderThread and the device GPU. A custom Vulkan renderer, permanent offscreen layer or a forced refresh rate does not make a ticket app fast. No WebView, Chromium bundle, DOM, JS bridge, PWA wrapper or web-based chart/log viewer. Do not ask staff to turn on developer GPU options.

Suggested boundaries, using modules when they actually improve testability and build speed and packages otherwise:

```text
app                        composition root, links, signed-in graph, product flavors
core/model                 immutable IDs, wire-independent policy, clocks
core/network               approved origins, DTOs, errors, JSON, uploads, SSE
core/session               sign-in transactions, protected credentials, capabilities
core/design                tokens, typography, accessibility, shared components
data/support               repositories, in-memory cache, invalidation, reconciliation
feature/home               staff overview, feed, handover notices
feature/queue              queries, views, filters, selection
feature/ticket             timeline, composer, details, evidence, actions
feature/operations         incidents, issues, crashes, builds, release work
feature/automation         Frost review, approvals, macros, rules
feature/settings           administration, stats, status, notifications, grants
testing                    fixtures, scripted transport, roles, virtual clock
benchmark                  Macrobenchmark journeys and app-specific Baseline Profile
```

Use unidirectional state flow. A route-level ViewModel owns immutable UI state and accepts typed user actions. Keep composables stateless where practical. Collect state with lifecycle awareness. Expose pending operations and outcomes as durable state until handled. Avoid one-off effects that fire twice on rotation. Repositories own transport, normalization, session partitioning and cache invalidation. Inject clocks, dispatchers, session and HTTP services. Keep permission policy pure and testable. Network models never double as mutable UI state.

Prefer OkHttp with a typed API layer such as Retrofit plus Kotlin serialization, and a streaming SSE client tested against these endpoints. Use separate clients for first-party authenticated API, signed storage and public assets. Share connection pools where safe. Use Coil Compose for appropriately sized image loading with an isolated private loader. Use Paging 3 or an equivalently tested opaque-cursor paginator for suitable queues. Use DataStore for non-sensitive preferences. Keep session secrets out of ordinary preferences. Prefer an in-memory working set for ticket content. Add a protected local database only for a demonstrated need with documented eviction, backup exclusion, account separation and encryption. Use WorkManager only for deferrable, safe work. It is not a real-time socket.

### 3.1 Data discipline

- Represent ticket UUID, display number, account UUID, staff integer ID, message Long, request Long, project ID, external Discord snowflake string, contact ID, tracker ID and issue reference as distinct types. Never use a display number as a ticket resource path. Preserve full integer precision. Encode dynamic path segments individually.
- Preserve snake_case, arrays vs envelopes and known optional fields. Unknown enum values must fall back safely, especially when rendering permissions and actions. Ignore unknown display-only additions while surfacing a sanitized schema diagnostic. Use an explicit three-way field type for omitted, null and set. The Rust double-option fields include `assignee_id`, `suggested_resolution`, `language`, `snoozed_until` and `snooze_release`. A default serializer must not clear unrelated fields.
- Parse offset timestamps to instants. Display local times with an absolute date and zone on demand. Use server-provided deadlines. Calculate relative text with a shared clock scoped to visible rows. Avoid per-row timers. Respect UTC reporting windows and explicitly label server coverage hours.
- Distinguish 204 with no body, 201 with a created result, JSON, text, binary streams and structured errors. Preserve status, `error`, safe message, `retry_after`, owner and validation details internally. Redact URLs, raw reasons and bodies in telemetry. Match `lib/support/copy.ts` and backend error codes before falling back to a localized message.
- Use one in-flight mutation per conflicting operation on a ticket. Disable duplicate taps while retaining scroll. Never blindly retry non-idempotent calls. On uncertain delivery, fetch current state, reconcile and ask for an explicit decision if ambiguity remains. Do not invent a client-generated idempotency guarantee. If adding server-side idempotency, make it an explicit reviewed extension with a defined scope, storage duration and conflict semantics.
- A 401 triggers coordinated reauthorization. A 403 revalidates relevant gates and removes data no longer accessible. A 404 with a machine error can be a missing or concealed object. Bare 404/405 on an optional module may signal deployment drift. On 409 show the specific conflict. 410 signals gone or expired where defined. Distinguish 413, 422 validation, 429 claim_limit, other throttling, 5xx service outages, malformed responses and offline. Use bounded exponential backoff with jitter only for safe operations. Keep a manual retry path.

## 4. Design direction and interaction contract

The native experience should feel like a well-edited inbox. On every surface a staff member should immediately know what changed, who will see the next action and how to undo or recover when possible. Respect the existing vocabulary, especially “Up for grabs”, “Frost”, “Whisper”, “On hold”, “Needs you” and “Hand over”. A phone should never need a horizontal desktop table or a permanently open sidebar.

### 4.1 What to learn from the references

| Reference | Adapt for this product | Avoid |
|---|---|---|
| Current dashboard | Neutral surfaces, compact controls, Geist-like hierarchy, Lucide-style outline shapes, small meaningful labels. The checkout uses shadcn radix-nova and Tailwind. | Shrinking browser tables, hover-only actions, or copying its desktop density literally. |
| Material 3 and Expressive | Native text roles, adaptive panes, shape hierarchy, accessible targets, restrained motion and clear selected states. | Decorating every row with a new color, overshoot or oversized container. |
| shadcn/ui | Pair semantic surface and foreground colors. Use muted metadata, deliberate spacing and contextual action menus. | React, CSS or web popovers at runtime. |
| Signal | A stable bottom composer, explicit contextual actions, clear author grouping, visible cancellation and readable conversation rhythm. | Invented quoted-message support, disappearing messages or claims of Signal-style encryption. |
| Zendesk Support mobile | Separate conversations from secondary properties, show who can see a comment, keep ticket views and macros near the work. | Requiring a desktop-style multi-field submit for a simple reply. |
| Freshdesk and Intercom | Fast queue filtering, mobile assignment, private collaboration, reusable replies and personal notifications. | Assuming their ticket schema, channels or bulk actions exist here. |

Study the linked sources at the end. Design original layouts. Do not reproduce proprietary product interfaces or substitute a UI kit sample. Never add a ticket creation button, customer chat, bulk action, unread toggle, reaction, draft-sync promise or typing indicator unless the reviewed backend supports it or the owner has approved an extension. The staff queue has a GET list here. There is no generic staff-create POST at that same route.

### 4.2 Visual tokens

Use a single theme, light and dark from day one. Start with Android system sans / Roboto and real medium or semibold weights. Prefer system glyph fallback for international text. If the owner chooses a bundled font later, verify licensing, rendering in both weights, first-frame availability, fallback, numerals and x-height. Use a monospace only for logs, paths and technical fragments. Enable tabular figures where the font supports them for countdowns, counts and aligned data. Do not animate the width of a row as time changes.

| Text role | Size / line height in sp | Weight | Usage |
|---|---|---|---|
| Entry title | 30 / 36 | 650 or 700 | Sign-in and one focused empty-state headline |
| Page title | 24 / 30 | 600–700 | Home, Tickets, Feed, More |
| Detail title | 20 / 26 | 600 | Ticket number, sheet title, focused editor |
| Subject | 16 / 22 | 600 unread, 500 read | Two lines maximum in queue, full text in details |
| Conversation and editable text | 16 / 23 | 400 | Selectable message text and drafts |
| Metadata | 14 / 20 | 400–500 | Channel, author, time and secondary lines |
| Control | 14 / 20 or 15 / 20 | 500–600 | Buttons, tabs and filters |
| Compact labels | 12–13 / 16–18 | 500 | Secondary timestamps and short status text only |
| Evidence | 13–14 / 20 | 400 | Wrap toggle, zoom and line selection |

Use scalable sp with platform font scaling. Never cap the user’s font scale or shrink important text to fit. Prefer wrapping and layout changes. Use sentence case, concise action verbs and clear pronouns. Distinguish “Your reply was saved” from “Delivered on Discord”. Use the account’s configured name in a public preview, and staff identity only where the server permits it.

| Semantic role | Light | Dark |
|---|---|---|
| Window / primary text | `#FCFDFF` / `#162637` | `#101921` / `#EBF1FA` |
| Secondary surface / muted text | `#EFF3F8` / `#526579` | `#1C2835` / `#AEC1D3` |
| Primary action / on primary | `#1359AD` / `#FFFFFF` | `#A4CAFF` / `#101921` |
| Selected surface / text | `#E1EDFF` / `#123F77` | `#1D3960` / `#CDE2FF` |
| Staff note surface / text | `#FFF0CC` / `#845004` | `#44341E` / `#FFD184` |
| Frost surface / text | `#EEE9FF` / `#5940A0` | `#392E57` / `#D6C5FF` |
| Success surface / text | `#DEF5EC` / `#116E58` | `#153F37` / `#84E1C5` |
| Destructive surface / text | `#FFEAEC` / `#A7313A` | `#512834` / `#FFB5B9` |
| Decorative separator | `#DCE4EB` | `#334250` |

Treat these as starting pairs. Verify final composited contrast, including focused, disabled and dynamic theme states. Do not use a faint decorative divider as the only visible field boundary. Aim for at least 4.5:1 for ordinary text and 3:1 for large text and meaningful controls. Give privacy, urgency, state and errors redundant textual and semantic cues. Support System, Light and Dark. Device accent colors are optional only if note, Frost and destructive roles remain unmistakable.

- Use a 4 dp base increment. Default phone gutters 16–20 dp, smaller internal gaps 4/8/12 dp, related sections 20–24 dp apart. Main top app bar near 64 dp plus system insets. Tappable rows typically 64–88 dp, expandable for larger fonts. Icons 20–24 dp inside 48 dp or larger independent touch targets. Do not copy the schematic button sizes from the mockups.
- Use plain list surfaces. One emphasized next-ticket module on Home, a few meaningful section titles, dividers where needed. Avoid card-on-card panels, grids of vanity counts, permanent “online” chips, giant empty headers, decorative graphs, rainbow gradients, repeated logos and a floating action button without a primary action.
- Radius guidance in dp: 8–12 for compact labels/fields, 16–20 for grouped panels and bubbles, 24–28 for sheets and prominent controls. Prefer tonal contrast to heavy shadows. Give a sheet a visible handle and explicit dismissal. Use a full-screen form when the keyboard, error text or selection set makes a sheet cramped.
- Support edge-to-edge navigation bar and status bar insets, gesture navigation and three-button navigation. No content under the keyboard, cutout or hinge. Test 320, 360, 390, 411 and 480 dp width, landscape, split screen, 600 and 840+ dp windows, RTL and 200% text. Reflow toolbars into overflow or vertical actions. Preserve the selected ticket across changes in size.

### 4.3 Navigation and annotated layouts

Full staff bottom navigation has **Home · Tickets · Feed · More** with icons and visible labels. Preserve each destination’s scroll, search, filters and selection. Reselecting the current root may scroll up only after explicit reselect. A deep link must create a sensible Back destination. Staff who have fewer destinations see only useful ones. Do not show four tabs with three disabled. Profile is reachable via the avatar and More. A standalone conversation replaces root navigation with its composer. Back dismisses the IME, sheet, selection or detail in order. Guard unsaved forms and preserve drafts. Never lose a draft when opening an attachment.

```text
Compact Home                 Compact queue                Compact ticket
┌───────────────────────┐    ┌───────────────────────┐    ┌───────────────────────┐
│ Home          Find Me │    │ Tickets       Filter  │    │ ‹ #1842        Info ⋮ │
│ Next work   3/10      │    │ Search player or #    │    │ Open · Mine   Details │
│ Game closes on launch │    │ Up for grabs ▾  Mine  │    │     Today 09:32       │
│ #1842 · 3 min         │    │ Longest wait first    │    │ Niko · Launcher       │
│ [Open ticket]         │    │ Subject / age         │    │ It closes on launch.  │
│ Needs attention       │    │ # · name · channel    │    │          Your message │
│ Held link             │    │ Subject / age         │    │ [latest.log  126 KB]  │
│ Handover              │    │ # · name · channel    │    │ [New messages ↓]      │
│ Quick access          │    │ ...                   │    │ Reply  Note  Whisper  │
│ Queue / Incidents     │    │ Append / retry        │    │ Niko can see this     │
│ Home Tickets Feed More│    │ Home Tickets Feed More│    │ +   Macro   Send    ▾ │
└───────────────────────┘    └───────────────────────┘    └───────────────────────┘

Expanded window when both panes have usable minimum widths
┌──────┬─────────────────────┬──────────────────────────────────┐
│ Rail │ Queue and filters   │ #1842 · Subject     Details  ⋮   │
│      │ Saved scroll anchor │ Timeline / evidence / events     │
│      │ Selected row        │                                  │
│      │ Other rows          │ Audience · Editor · Send         │
└──────┴─────────────────────┴──────────────────────────────────┘
```

On a medium window use a rail if helpful. On expanded windows use a native adaptive list-detail scaffold. Keep roughly 320–380 dp for readable list content when feasible. Add supporting details only if all panes remain useful. A fold hinge never cuts a message or input. At narrow widths turn details into a sheet or separate page. A resizable window changing panes must not issue a duplicate send, duplicate read or reset keyboard focus. Use actual available width after insets rather than device model.

### 4.4 Motion and accessibility

| Interaction | Proposed timing | Expected behavior |
|---|---|---|
| Press, chip and icon selection | 90–140 ms | Native ripple, tint and selected indicator. Immediate pressed feedback. |
| Top-level tab transition | 140–180 ms | Small crossfade or native indicator, preserve lists. |
| Ticket open and return | 200–260 ms | Short 12–24 dp directional shift with fade or appropriate native transition. Back tracks the gesture. |
| Bottom sheet | Platform motion or ~240–300 ms | Interruptible and velocity-aware. Focus first relevant control, restore focus on dismissal. |
| Incoming content | 120–180 ms | Animate only an actually new visible item. Maintain the reader’s anchor. |
| Composer and keyboard | IME insets animation | Follow platform insets. Never stack a second conflicting translation. |
| Confirmation | 120–180 ms | Change status in place. Optional light haptic for an intentional successful action. |

Use stable Material motion APIs when available. These durations are design defaults, not fixed waits. Do not delay API work for animations. Avoid bouncy chat bubbles, animated list-wide resort, infinite shimmer, blurred moving backdrops or motion on every recomposition. Respect disabled animations, reduced motion and system haptics. Never make an animation the only evidence of a change.

Provide TalkBack order and roles for tabs, selected filters, unread indicators, message author/time/audience, uploads, progress, sheet headings and action results. Use live regions sparingly. A new message should not interrupt dictation or cause a long timeline to be read aloud. Support switch access, focus recovery, touch alternatives for swipe/long press, text selection, keyboard navigation and hardware shortcuts from `lib/support/shortcuts.ts` where appropriate. Never intercept typing, accessibility or IME composing events as commands. Software Enter inserts a newline. Offer an explicit keyboard shortcut for Send. All app copy belongs in Android resources, with quantity strings, localized dates, Bidi-safe IDs and a way to reveal full truncated information.

## 5. Home, queues and Feed

### 5.1 Home is a new composition of existing information

Open Home on a normal authorized launch. Use an authorized incoming destination instead when requested. Start with one next action, a short list of exceptions and quick links. No invented `/home` endpoint. Compose a small number of role-appropriate reads. Share data with the destination screens and avoid fetching all eleven queues on every launch.

For managers, use returned claim load and availability. Prefer an unread open ticket assigned to this user, then a claim approaching release, then a waiting unclaimed ticket. Use the visible authorized data available. Label the recommendation “My next ticket” or “Next in queue” correctly. Do not suggest a fresh claim when away or at capacity. Show at most two actionable feed entries before a See all link. A scoped maintainer gets escalations or relevant builds. A viewer gets authorized read-only work. An alerts-only user gets their alerts, a configuration-only user gets permitted configuration. Never fill holes with fake counts.

Opening a summary must not count as reading the ticket. Prefer list data for Home. For an actual preview use `GET /v1/admin/support/tickets/{id}?mark_read=false`. A visible, intentionally opened ticket normally uses the default detail read, which marks messages read and affects queue unread state. Respect server read auditing. Avoid speculative bulk detail prefetches, background link previews and event refreshes that mark work read by accident.

### 5.2 Queue contract

Use `GET /v1/admin/support/tickets`. The reviewed page has `items`, opaque `next` and `incident_hidden`. Page size is 50. Pass the cursor unchanged with the same filters, stop on null, guard repeated cursors, deduplicate by UUID, cancel obsolete queries and preserve stable list keys. Treat the first page count as a lower bound when more pages exist. Never synthesize exact total counts or derive organization-wide metrics from the current page.

Define WORK as `open,pending,on_hold`. Match `queue/QueuePage.tsx`, `queue/search.ts` and the Rust list handler.

| Visible view | Query and behavior |
|---|---|
| Live | `ownership=agent` with WORK. Latest activity first among fetched records. Show working, paused and draft-ready filters with the web’s OR semantics. Keep pending link approvals accessible. |
| Up for grabs | `ownership=up_for_grabs` with WORK. Default staff view. Longest wait first. Show the server’s incident exclusion count with a path to incidents. |
| Review | Separate reviews endpoint, sampling/facets and pagination. No invented ticket status. |
| Mine | `ownership=mine` with WORK, managers only. Rank relevant release deadlines first. Differentiate claimed versus assigned, pending, on hold, snoozed and escalated. |
| Watching | `watching=true`. Preserve the ability to unwatch safely from the ticket. |
| Escalated | `ownership=escalated` with WORK and `sort=escalated`. Oldest escalation first. Default for scoped developers. |
| Open / Pending / On hold / Resolved | Corresponding `status`, optionally a compatible ownership filter. |
| All | No implicit status restriction. Include closed where returned. |

Keep a short current-view switcher, two to three recent/frequent choices and a complete chooser. Do not demand that the user swipe through eleven small pills. Preserve legacy stale routing as Open with ownership stale. Scope the supported ownership filter to agent, up_for_grabs, claimed, assigned or stale. Use category, project UUID, incident UUID, numeric assignee, tag, source, language and trimmed q. Sources are discord, ingame, launcher and panel. Category values include crash, bug, performance, how_to, cosmetics_store, account, feature_request, partnership, appeal and other. Respect configured additions. Use `build_project` only where appropriate and `sort=unread` only for incident-scoped queries.

Search by subject, contact name, Discord name or ID, Minecraft UUID or ticket number with optional #. The server does not search message bodies. Debounce typing approximately 250 ms, run an explicit search immediately and cancel stale loads. Surface active filter count, removable summaries, Reset, Apply and Search all. A local Live filter can empty the first page. Continue bounded loading or offer Load more before claiming no results. State whether any client-side order applies only to loaded pages.

Row order of emphasis: subject, age or waiting duration, ticket number and contact/channel, then at most one important exception. Include unread semantics, claim deadline, owner away, Frost state or player-says-solved as warranted. Show project, status or handoff detail in expanded context. Reveal all row actions via a tap menu. A row tap opens that ticket. A separate quick-claim affordance or long-press sheet can preview claims as illustrated on page 78. Never make viewing a ticket claim it.

Use the server’s `claims`, `max_claims` and `releases_at` when present. The web fallback is 10 and 36 hours, both configurable server-side. Avoid fabricated precision. Open waiting claims count toward the cap, excluding snoozed and escalated work. Assigned work does not auto-release. Provide near-release notices once per ticket/deadline, ownership and handover cues, actionable empty states and a cap recovery path to Mine.

### 5.3 Feed, realtime and contention

Feed uses `GET /v1/admin/support/feed`. Render distinct ticket and alert items. Put overdue work first and preserve web reason precedence for link approvals, drafts, flagged messages, escalation, pause, handoff and up-for-grabs. Preserve alert targeting, incident overflow, status failures, build and issue updates, item deep links and relevant actions. Show the server’s overdue value. Do not reconstruct protected details for alerts-only accounts.

Use one lifecycle-aware authenticated SSE connection to `GET /v1/admin/support/events` per active account/environment when authorized. It is neither the game socket nor the agent bridge. Treat events as scoped invalidation hints. Use a streaming parser for named events, multiline fields, heartbeats, malformed messages and clean closure. Match `lib/support/events.tsx` and `staff/events.rs`.

| Event | Native handling |
|---|---|
| `ticket_created`, `ticket_updated` | Refresh matching list partitions, Home and active detail when relevant. Never replace a full record with a summary. |
| `message` | IDs and flags can arrive without content. Refresh relevant details, unread and feed. Merge by stable ID, never append a guessed message. |
| `ticket_removed` | Immediately clear the ticket, attachment memory, drafts, previews, pending work and notifications. Purge every cached index referencing it. |
| `feed_upsert`, `feed_remove` | Refresh or reconcile the correct kind and key, including alerts without a ticket ID. |
| `handover_request`, `handover_kept` | Target the correct requester and owner. Deduplicate by request and ticket. Never steal keyboard focus. |
| `link_approval` | Refresh approvals, Feed and related ticket. A decision does not guarantee that the reply was sent. |
| `test_build_updated` | Refresh affected build groups, ticket and watches. Do not refetch every open project. |
| `agent_progress` | Keep transient per-turn progress only for allowed users. Do not persist, log or reconstruct it for maintainers. |
| `resync` | Drop stale assumptions, coalesce refresh of visible authorized state and refetch server truth. |

Coalesce normal invalidations over roughly 400 ms, bypass for removal or permission loss. Start reconnection around 2 seconds and cap around 30 seconds, adding jitter and supporting Retry now. Reset on successful open. Re-fetch queues, selected detail, feed, approvals and builds after a gap. The server rechecks permissions periodically and lag can trigger resync. Never rely on replay or presume event ordering. Stop streaming on logout and backgrounding. On foreground revalidate, reconnect and reconcile. Preserve the current row position while the user reads. A “New updates” affordance can apply a deferred reorder, except safety-critical removals.

## 6. The ticket workspace

Make the conversation the most carefully tested screen. The first viewport should answer “What happened?”, “Who owns it?”, “What is the player waiting for?” and “Who will see what I type?” without opening a properties panel. For the rest of this brief, a relative API path starts under `/v1/admin/support` unless a different prefix is given. Use `T` as shorthand for `/tickets/{ticketUuid}` in descriptions only.

### 6.1 Timeline and detail

Load `GET T` on intentional open. The reviewed endpoint returns a whole timeline. It is not a separately paginated message API. Fetching earlier messages via a fictional endpoint is unacceptable. Decode and combine the returned messages, events, requests, approvals, attachments and agent-turn cards off the main thread. Use a deterministic key containing item kind and stable ID, plus stable server order or the existing web tie-breaking rules. Read the actual timeline library and tests. Avoid rendering the same system event both as a card and a duplicate text row.

- Show the ticket number and recognizable subject, current state, owner, relevant warnings and a way into Details. Headlines expand to reveal long text. Restrict simultaneous banners to the most urgent current problem, with a labeled way to review others. Include merged tickets, loss of ownership, closed/resolved, blocked contact, unreachable delivery, handoff, information gathering, screening, pause, release clock, solve-check, suggested outcome, pending approvals and escalation.
- Preserve contact, staff, system, automatic and Frost authors. Distinguish public staff name from internal account name. Handle Discord, in-game, launcher and panel channel metadata. Group adjacent messages conservatively, never across different audiences, channels, meaningful events or dates. Support edited markers, historical edits where permitted, deleted placeholders, queued times, sent/held/dropped delivery, merges, mentions, attachment cards, request cards, quoted-looking text, readable code and ticket links. Preserve source redaction. Show unknown events through safe generic labels without dumping raw data.
- Third-party text is untrusted. Render supported styles using native annotated text, never arbitrary HTML. Match the web Discord-text fixtures, preserve line breaks, support copy and selection, suppress accidental mass mentions and do not auto-fetch URL previews. Display external host and destination for suspicious links. Accept only approved schemes and route internal links through the same gate.
- Initial placement should show the newest useful context or specifically requested item. Auto-follow while near the bottom. When the user scrolls up, preserve the first visible stable ID and offset through incoming data, expanded media, keyboard and rotation. Display a small new-message count leading back to the latest item. Test a long log, a deleted anchor and multiple arriving updates. On explicit send, reveal the newly accepted message without losing later draft edits.
- Public replies from the current person may sit on the trailing side. Align inbound public content to the leading side. Staff notes have a lock and “Staff only”, whispers show a distinct Frost identity and “Frost and staff”. Event text stays compact and selectable. Large diagnostics and detailed agent turns collapse behind accessible summaries. Never expose private notes in public-share previews, outgoing quotes or on the lock screen.

### 6.2 Composer as a safety boundary

Use a persistent dock above the IME. At normal width show three modes when authorized, an audience sentence, a growing text field, staged attachments, macro and request tools, and the labeled primary action. Collapse rare actions into an accessible menu before reducing touch sizes. At 200% font scale allow an expanded editor. Preserve cursor, selection, composing region and input when toggling panels. Do not show a send-and-resolve chevron in private modes.

Store unsent text separately by environment, account, ticket and audience, including the selected macro, pending file handles and intended send variant. Never silently move text across modes or send it after an ownership change. On a capability downgrade, remove unsafe send options and block private-to-public fallback. Keep drafts across rotation, back navigation, an authorization-preserving background interval and incoming SSE refresh. For process death use encrypted, short-retention drafts only if approved, excluding backups and requiring fresh access to the same object before revealing. Use a minimal protected pending-operation record to prevent duplicate work after process death. Do not place staff text in saved navigation arguments or ordinary saved-state bundles.

| Intent | `POST T/messages` wire semantics | UX rule |
|---|---|---|
| Reply | `content` and `internal:false` | Visible to player. Show configured public identity and relevant ownership effect. |
| Note | `internal:true`, omit or false `to_agent` | “Save note”. Mention picker uses the roster when available. No public action. |
| Whisper | `internal:true, to_agent:true` | “Whisper to Frost”. Show only in eligible agent-related context. A fresh whisper may supersede a draft. |
| Helper | `internal:false, as_helper:true` | Public. Keep current owner, no normal macro mutations. Label the helper action explicitly. |
| Triage | `internal:false, triage:true` or a triage macro | Avoid auto-claim. Do not claim that status cannot change. |
| Fix offer | `offers_fix:true` on a supported public reply | Rust supports a player confirmation prompt in this snapshot. Check deployed support first. Do not silently add it to every reply. |
| Macro and image | Optional `macro_id` and `image_ids` with the appropriate mode | Preview side effects. Send only successfully staged IDs from this ticket. |

The dashboard’s `PostMessage` type omits the backend’s `offers_fix` and `article_id` at these revisions. Inspect `staff/replies.rs` rather than relying on the narrower TS shape. Model backend-only enhancements separately from required web parity. Do not conflate a player’s confirmation with an already resolved ticket.

Example fixture payloads follow. UUIDs below represent test objects only.

```json
[
  {"content":"I’ll check the launcher log now.","internal":false},
  {"content":"@Mina Can you check the loader version?","internal":true},
  {"content":"Check the older loader configuration first.","internal":true,"to_agent":true},
  {"content":"I can confirm this also happens on Linux.","internal":false,"as_helper":true},
  {"content":"Which launcher version are you using?","internal":false,"triage":true},
  {"content":"","internal":false,"image_ids":["00000000-0000-4000-8000-000000000019"]}
]
```

Treat each entry as one separate request example. Match web character counting by Unicode code points, including non-BMP text. Default the UI hint to 4,000 where applicable. The backend’s configured limit is authoritative. Keep optional whitespace, trimming and content validation consistent with the source. Empty text is allowed with valid images. Show a counter near the limit, mark the problem inline and never silently truncate. Disable Send while rendering a macro, waiting for uploads or handling the same submission.

On send, freeze the outgoing payload and draft revision, including attachments. Recheck permissions, ownership, status and audience. Show a bounded pending state. On the normal created response consume `message`, returned attachments and `claimed`. Update by message ID, clear only the submitted revision and consumed images, and invalidate affected detail, suggestions, queue, feed and claim counts. A later draft survives. Reconcile any SSE echo before it becomes a duplicate. A public reply normally moves the ticket to pending except for on-hold or resolved states. Use returned status. Server handles channel delivery.

### 6.3 Ownership, handover and escalation decisions

| Situation | Expected interaction and contract |
|---|---|
| Up for grabs | `POST T/claim` to claim explicitly. Normal first public reply can auto-claim. Show the effect before sending. A triage macro, explicit triage or helper avoids that automatic claim. |
| Claimed by me | Release via `DELETE T/claim`. Show the latest deadline. Update Home, Mine and staff count only from confirmed results. |
| Assigned to another person | Offer helper reply when permitted, request handover, or authorized takeover. Show who owns it. Do not post the original reply behind the prompt. |
| Frost owns it | Manager can take over or whisper. A scoped maintainer can use the helper exception if actually authorized. Explain takeover ends agent work and can affect solve-check or information gathering. |
| Someone wins a race | For `owned`, `not_owner`, `agent_owner` or `not_owned` refresh before showing the updated choices. Keep text. For `claim_limit` link to Mine. Never automatically choose a different audience. |
| Assignment | `PUT T` with numeric `assignee_id`. A self-assignment can claim, another person needs the additional assignment authority, null releases. Show roster, availability, away note, load and search. |
| Take over | `POST T/takeover`. From another human requires the extra assignment right. Taking from Frost has special cap behavior. If takeover succeeds but sending fails, show the new owner and retry only the pending reply. |
| Hand back to Frost | `POST T/hand-back` with an optional `whisper` in a JSON object. Explain the agent wakes and can speak to the player. Handle `agent_off`, `agent_owner`, `closed` and length errors. |
| Ask / accept / keep | `POST T/handover-request` then specific `/{request_id}/accept` or `/{request_id}/keep` beneath that path. Target the current owner. Expire stale requests after refresh. Retain the requester’s draft after acceptance for manual Send. |
| Pause | `PUT T/agent-pause` and `DELETE T/agent-pause`. Respect effective pause time and actual owner. Do not invent a local-only timer or a pause body. |
| Escalate | `POST T/escalate` with optional internal note. Show primary project, eligible maintainers and availability, then confirm the server-selected recipient and paused release behavior. |
| Pass | `POST T/escalate/pass` with exactly one of `user_id` or `project_id` plus optional note. A project change can replace the primary project. Handle unavailable, away and non-maintainer outcomes. |
| Clear escalation | `DELETE T/escalate` only when handler and per-ticket rules permit. Losing maintainer visibility after this action must clear the detail. |
| Watch | `PUT T/watch` and `DELETE T/watch` update personal watching. Distinguish this from player-facing release watches. |

Avoid automatic takeover when the user merely opens a ticket. Retain the dashboard’s mine/other/agent distinctions, helper-only state after losing ownership, requester notification and pending handover row. Compare owners with staff IDs, never names for authorization.

### 6.4 Editing, requests and evidence

**Fields.** Use `PUT T` as a sparse update. Subject is player-visible, trimmed, one line and 1–100 characters. An explicit subject stops automatic renaming. Support category, multiple project IDs, incident relationship through its own route, priority, tags, status, suggested resolution, language and assignee. Validate tags against the actual cleaner and limits (32 tags, 64 characters per tag in this snapshot). Language persists as a lowercase primary subtag. Display a local name and avoid accidental locale loss when editing something else.

**Snooze.** Allow common time presets and precise local date/time with timezone confirmation. Send future `snoozed_until` or `snooze_release` with project, appropriate bundle mod and version. Setting one replaces the other and puts work on hold. A player reply can end a time snooze. A release snooze ends when that version reaches that player. Moving off hold clears snooze. Expose unsnooze with the correct explicit null and refresh. Warn if a local time is ambiguous or nonexistent.

**Message actions.** Offer long press and an accessible menu for copy, related ticket, select for split, edit, delete and flag as appropriate. Only team content is editable here. Own staff content follows note capability. Other staff or automated content requires the corresponding admin authority, with manager deletion of agent messages as specified. Never edit player or system content. Confirm deletion, including the fact that deleting a pending draft or held reply can cancel approvals and deferred actions. Display `partly_sent`, `too_long` and `discord_update_failed` accurately. Do not silently claim all downstream messages were changed.

**Requests.** `POST T/requests` with `{"kinds":["latest_log","launcher_log"]}`, and `DELETE T/requests/{request_id}` for cancellation. Support latest_log, crash_report, launcher_log, hs_err, spark_profile, screenshot and mod_list. Show open, fulfilled, cancelled and declined, the most recent state per kind, re-request and appropriate instructions. Avoid duplicates. The server can skip already-open kinds and reopen declined ones. Only show added requests after reconciliation.

**Image staging.** Use the Android system picker, document selection and supported paste/receive-content paths. Validate file signature, type, unreadable or empty content and actual streamed size. PNG/JPEG/GIF/WebP, up to four files and 8 MiB each per the reviewed implementation. One multipart `file` part per `POST T/images`. Keep per-file preview, progress when knowable, remove, cancel, failed, retry and ready. Use return metadata `id, file_name, content_type, size_bytes, expires_at`. Uploads have a one-hour lifetime here. Handle `image_missing` by revalidating local access and restaging only when safe. Do not automatically resend the message. Never request broad media or filesystem access for a system picker.

**Evidence viewer.** Fetch `GET /attachments/{id}/content` through the authorized client. Account for stored and Discord-referenced sources, gone (410), not_ready, bot_offline, unavailable and network interruptions. Support image fit, zoom, pan and reset, animated content only on demand, metadata, safe file naming, selectable text, line numbers, wrap, literal search with previous/next, error and stack highlighting, redaction summary, jump to failure, request again and permitted download. Preserve placeholders for removed tokens, paths, UUIDs, emails, users and IP addresses. Treat logs as text. Never execute attachments. Follow the web viewer’s 50,000-line display guard with an explicit truncation notice and byte/memory limits. Decode and index incrementally off main. Bound huge lines, image dimensions and decompression. Do not place a giant unbounded Text in a scrolling column.

For sensitive downloads use explicit user selection of a destination and explain when data leaves app-private storage. Prevent cache leaks, log leaks and cross-user image reuse. For a share link use an approved ticket/file route with no secret-bearing query or signed storage address. Resolve file links only after checking ticket and file membership. Distinguish the web `file=issue` command from an attachment ID. Test both, plus stale and malformed IDs.

### 6.5 Resolution, merge and split

Allow open, pending, on_hold, resolved and closed with transitions enforced by the service. Give **Send**, **Send and resolve**, **Resolve without sending** and **Close** distinct explicit actions. Show the difference between resolving (reply may reopen) and closing (a new player message starts another ticket). Do not present Close as a faster form of Resolve. Preserve the existing resolution when closing a resolved ticket. Never fabricate reopening a closed ticket.

Valid manual outcomes in the reviewed UI are `fixed`, `answered`, `user_error`, `third_party_mod`, `player_setup`, `unsupported`, `self_resolved`, `bug_filed`, `no_reply`, `wont_fix`, `not_support` and `spam`. Explain each in plain language. `third_party_mod` requires a nonempty mod name in `resolution_detail`. `bug_filed` requires a filed linked issue that is not a draft or gone, otherwise recover from `no_issue`. `duplicate` comes from merging and `known_issue` from incident handling. Neither is a general staff choice. Suggested outcomes also exclude no_reply and spam. Reflect `player_says_solved`, `solve_check`, pending choices and manual overrides without silently resolving anything.

```text
Send and resolve
  validate both operations and the current ownership choices
  capture the reviewed message and outcome
  POST the message once
    definite refusal → keep draft, show reason, do not resolve
    unknown result   → reconcile, never blindly retry
    accepted         → remember message ID and status of step one
  refresh relevant state, check authorization and conflicts
  PUT only the necessary status and resolution fields
    failure          → “Reply sent. Ticket still pending.” using the actual state
                       offer Retry resolution only
    success          → clear operation, refresh queue and show outcome
```

If the macro has already applied a resolution, re-read first and avoid conflicting duplicate effects. Handle held delivery truthfully. If the app dies between operations, reconcile from current server state before enabling any repeat. If ownership or terms changed, request renewed intent.

For a split, enter selection mode with a visible count, cancel and confirmation. Submit `POST T/split` with `message_ids` and optional subject (separate split limit 120 here). Show the inherited owner, same contact, destination, which messages remain, and that future Discord and queued messages stay on the original. Issue links and tracked problems stay there too. Apply optional project and category edits in a separate PUT to the created ticket. If that fails, link to the already-created ticket and offer just the missing edit. Respect appeal restrictions.

For merge, use a number lookup via `q=#number` with correct URL encoding and exact result verification. Check same contact, distinct tickets, current access to both and a valid target. Present source → destination, ticket numbers, subject, owner and consequences. `POST T/merge` with `{"into":"<destination-uuid>"}`. The source becomes duplicate. The server moves or reconciles related issues, requests, release watches, test builds, queued messages and incident membership. Handle `different_contact`, `different_incident`, `resolved_target`, `issue_filing` and `closed`. Do not replay those actions individually. Offer a safe way to bring unsent work to the target after reauthorization, retaining its audience and never overwriting a target draft.

### 6.6 Contact, moderation and privacy

Provide native player details, linked Minecraft and Discord state, account context, relevant client and log summary, authorized prior tickets, screening and supported order/report links. Derive prior-ticket matching from `PlayerSection.tsx`. Minimize exposed identifiers. Never substitute another player’s record when matching by name. Use the authorized contact link-button endpoint only for an eligible Discord-only contact and valid ticket. Handle already linked, no Discord, closed and service failure.

Support clearing an individual screening event with the reviewed route. Keep automated screening evidence separate from staff conclusions. Blocking includes server-validated duration, custom future date or indefinite end, internal reason and eligible outcome. Mirror web options and defaults. Warn that open work can be resolved and queued messages dropped across the contact. If any affected ticket cannot be managed, handle refusal without guessing why. Display returned affected IDs or count. Unblocking does not reopen resolved tickets or override blacklisting.

Only eligible administrators may initiate or inspect exports and delete support data. Export requires an audit reason, at most 500 characters here. Model running, ready, failed and expired separately, including archive expiry versus temporary signed-link expiry, previous downloads and retry. Refresh signed links from the authorized endpoint and avoid logging them. Privacy deletion is a subject-wide request. Derive permitted `user_id` and/or `discord_user_id` from the active validated record. Show the scope and irreversible consequence, require deliberate confirmation, handle the returned counts and any external cleanup tasks, purge local references and react to ticket_removed. Never use production player data to test deletion.

## 7. Frost, human review and operational parity

### 7.1 Automation inside a human queue

Render the persona name from the server with Frost as the reviewed fallback. Model category mode, project override, agent ownership, temporary pause, typing, draft, handoff, human involvement, information gathering, pending fix confirmation, unresolved tracked issues and delivery as separate properties. Never infer that an agent who stopped typing has handed over the ticket. Preserve the backend’s current solve-check and confirmation behavior. Do not downgrade a ticket’s global agent configuration to draft simply because a human opened it.

Surface recent agent steps and progress at the same visibility as the web client. Keep ephemeral progress separate from durable timeline evidence. Show the relevant handoff reason and detail with a way to claim, answer as permitted, ask for a handover, or return work to the agent. Do not add model-side reasoning, guessed diagnostics, fake typing animation or an independently running AI agent to this app. Staff interacts with the backend’s existing automation.

A Frost draft is a server object, separate from a human’s unsent text. Represent pending, sent, superseded, discarded, held and blocked states. Expand proposed actions in readable order, including field changes, requests, release watches and removal, issue links, escalation or incident changes. Show which identity will send. `POST T/drafts/{message_id}/send` authorizes the agent path. Copying into the human editor must follow the actual dashboard semantics for takeover and editing. Never execute agent-side deferred actions on the client. Handle `draft_in_progress`, `draft_stale`, `draft_discarded`, `guardrail`, held approvals and server-skipped field changes. Re-fetch instead of offering another send of an outdated draft.

### 7.2 Link approvals

Open the same approval from a ticket, Feed or Live. Show the host in full, actual destination, safe message context, requestor and remaining time. Distinguish the link’s visible label and actual host. Do not navigate on tap of an approval button. Use the exact `decision` values `approve`, `deny` and, for administrators on non-shared hosts only, `always_allow`. Give persistent policy changes a second confirmation and optional audit reason up to the server limit. Disable both choices while a request runs. Handle `decided`, `shared_host`, expiry and cancellation by refreshing. If `reply_sent` is false, state that the reply is still held or awaiting regeneration. A denied or expired link can prompt one revised reply. Never display “Sent” just because one link was approved. Keep site suggestions and administrative host decisions distinct from a one-time approval.

### 7.3 Reviews and regression

- Review list has `status=open|reviewed`, optional source (sample, flag, thumbs_down, reopen, canary), `cursor` and response `next_cursor`, total, sampling and facets. Do not reuse the ticket page decoder unchanged. Read category, persona, model and prompt-version facets. At these commits the Rust query struct only takes status, source and cursor. Mirror secondary filtering across loaded items, make partial coverage clear and permit loading further results.
- Present the flagged or sampled message, context preview without unintended read changes, source, verdict history, category, player rating, persona arm, model and prompt version where available. Show sample-window information from the response. Preserve navigation to the next item without losing filters.
- `POST /messages/{id}/flag` uses wrong/tone/unsafe, optional note and an explicit retract Boolean. Retract is a separate consequence for a qualifying public delivered message. `PUT /reviews/{id}` records good/wrong/harmful and `fix_note` where appropriate. Review access and verdict authority differ. Respect a second reviewer acting first.
- Support adding a regression case from an eligible review, expected fields, human-only handoff, file requests and outcomes, existing-case indicators, deletion, authorized redacted export and retention. Follow the actual regression body and rules. Never use the agent export credential. Verify no restricted evidence is present in UI snapshots, debug analytics or logs.

### 7.4 Incidents

Implement Active, Fixed, Closed and All, counts based on actual data, candidate review/dismissal, active banner, incident create/edit/detail, activity counts, attached tickets, add and detach, unread-first drilldown, overflow confirmation, mark fixed and close. The default backend list can omit closed incidents. Fetch the right state explicitly and deduplicate an All aggregation if needed.

Match the form fields in `IncidentForm.tsx` and Rust CreateIncident and UpdateIncident. Include project, title, public message, outage, banner and status URL, applicable categories, keywords, log signatures, log mods and seed ticket IDs. Match indicators are advisory. Never claim a category alone will auto-enroll people. Empty matching criteria permit manual joins. Joining can send a public message. Explain that an outage forces the banner. Surface `banner_locked` and invalid pattern fields beside their controls. Avoid evaluating arbitrary patterns on the UI thread.

For a fix, preview impacted tickets, exact message, version and mod target. A versioned fix can wait for each player’s release and resolve as known_issue. Eligible unversioned fixes can notify immediately. Do not mark every ticket resolved locally. Use `POST /incidents/{id}/fix`, with `version`, `mod_id` and `fix_message` as appropriate. The separate PUT to close uses status closed and can fail with `open_tickets`. Show the unresolved list and an authorized path to resolve or detach. Do not use Mark fixed to simulate Close. Overflow confirmation is a separate administrator operation.

### 7.5 Crash investigation, linked issues and the tracker

Crashes has All, No issue yet, Linked and Ignored. Keep the source’s project filters, fingerprint grouping, count and version data, representative authorized tickets, error details, existing issue links, link, ignore and unignore. Use the server-returned fingerprint and URL-encode it once. Preserve project-specific write rules. A new occurrence can change visibility. Reconcile on return and support stale linked issues.

Keep three concepts separate:

1. **Tracked problems on one ticket.** The Rust detail has `tracked_issues` and `findings` in addition to the web types. Present findings only within server scope. Where enabled, allow a manager to create, edit or remove a keyed tracked issue through `T/tracked-issues/{key}`. Preserve omitted fields, title, state, resolution and detail, release wait and linked issue reference. Reconcile returned lists. Opening a problem may wake Frost or reopen a ticket. Resolving or closing can complete unfinished problems. Never simulate these effects solely in the UI.
2. **Support GitHub issues.** From a ticket, search by repo, number and title, list linked and similar issues, select an existing allowed issue, link/unlink, file or manage an existing draft, handle possible duplicates, resolve a duplicate target, specify a fixed version and bundle mod, and see delivery or missing-issue state. Keep new-ticket filing distinct from editing or discarding a server draft. Verify a real draft-create contract before promising server-saved manual drafts.
3. **Issue tracker.** `src/routes/support/issues.tsx` redirects into `/issues`. Preserve mappings for drafts, open → all-open, and needs-you. Study `src/components/issues`, `src/lib/issues-api.ts` and Rust `tracker/**`. Implement the Support-related workflow natively, including saved views, facets, next work, issue lookup by reference, lists and detail, events, score breakdown, severity, pin, priority, reproducibility and regression overrides and clears, fingerprint links, scored ordering, GitHub connect/unlink, authorized scoring settings and history, workarounds and send-to-tickets. Provide native equivalents for the related Needs you tasks, including completion when permitted. Do not make the old route a dead link.

Tracker gates use their own aliases. The reviewed Rust `READ_ANY` is VIEW_ISSUES, SUPPORT_DEV or VIEW_SUPPORT, `WRITE_ANY` is MANAGE_ISSUES or SUPPORT_DEV and `SAVE_ANY` is VIEW_ISSUES or SUPPORT_DEV, with admin override and additional per-resource constraints. Do not assume MANAGE_SUPPORT itself satisfies every tracker read. Reconcile dashboard menu visibility with the actual gate. A role that can open an issue does not automatically gain the ticket’s contact details. GitHub authorization may require an external approved redirect and safe native return. Never request a personal access token as a workaround.

For filing from a ticket, use `POST T/github-issue` with `repo` and structured `fields` including title, summary, ordered steps, expected, actual, versions, logs, log_attachment_id and problem_areas as appropriate. Respect current limits (title 200, 30 steps, logs 100 lines and 30,000 characters in the reviewed source). Display an exact public-content preview, highlight personal_data by field and keep typed edits. Never include staff notes, identifiers or full raw logs by default. A successful filing can resolve the ticket as bug_filed. A `502 github_unavailable` can still mean a draft was created and the ticket put on hold. Follow the returned draft information instead of filing twice. Distinguish unavailable service, missing GitHub configuration, issue_filing and a non-allowlisted repository.

For send-to-tickets, always request the server preview with the selected issue, source build and intended message where applicable. Show inclusions, exclusions, message, potential recipients and confirmation. Refresh a stale preview. Submit once, follow the returned send record, display per-ticket states and retry only supported individual failures. Keep setting, approving, removing and sending a workaround as separate permission-checked actions. Never implement a mass-send as an Android list loop.

### 7.6 Test builds and releases

Support Outstanding, Bad, Expired and All, project selection, group state, uploader, sent/released times, failed or pending upload, expiry warning, mark bad with reason, target version edit, per-player install activity and fixed/still-broken results. Mirror the web model’s distinction between upload, sent link, download, install, removal, player response and final release. Show relevant follow-up and batch-issue links.

The upload requires an eligible maintainer with SUPPORT_DEV and project/ticket access. Select files via Android’s document picker. Accept .jar or .zip within the reviewed 150 MiB maximum. Do not execute, install or unpack user build artifacts. Validate the chosen project, ticket, label and file. Query eligible targets with `build_project` and the supported statuses. Stream the content to calculate the standard SHA-256 checksum using the platform library. Re-open a stable URI or protected temporary copy for the actual upload. Avoid double-buffering an entire file.

1. `POST /test-builds` with ticket_id, project_id, label, file_name, size_bytes, sha256 and optional target_version and mod_id. Validate the server’s returned file target, headers and expiry.
2. PUT the exact bytes directly to the approved HTTPS signed storage destination using only the required headers. Never pass dashboard headers, cookies or a generic authenticated redirect to storage. No multipart form for this PUT. Show progress, cancellation and expired URL recovery. The reviewed upload window is one hour.
3. Reconcile with the backend before declaring success. Object storage verification and `sent_at` are separate from transfer completion. A lost acknowledgment is not a reason to create a second player notification. Use the appropriate Android user-initiated transfer mechanism for long work, including notification and cancellation requirements on the actual target SDK.

Release watches belong to a ticket. List, add and remove using project, applicable mod, version and optional message up to 1,000 characters here. Several watches can coexist and each can fire once without reopening the ticket. Support project and issue Shipped now actions with clear version, target and audience confirmation. Release sources include Modrinth, GitHub releases, self, none and OneClient bundles. Match the actual release-check configuration, bundle rules and delivery feedback.

## 8. Staff tools, configuration and account

### 8.1 Macros and rules

Build a searchable macro library with permitted create, read, edit and delete, validation, triage, action preview and sample rendering. Support `{{player}}`, `{{ticket}}` and the `{{os}}` … `{{/os}}` blocks with Windows, macOS, Linux, OneClient and vanilla launcher variants. Follow `tools/template.ts` for combined variants, missing context, trimming and invalid nesting. Test localized content, unsupported tags, escapes and malformed blocks. Actual insertion uses `GET /macros/{id}/render?ticket_id=…`. Handle async changes without overwriting newer text or another ticket. The slash picker, explicit macro button and suggestions are all reachable. Show “Insert” and immediate send as different actions. Preserve resolution chips, tags, status, requests and triage behavior. A helper does not apply ordinary macro actions.

Rules have enabled state, order as supported, name, match, macro, suggest/auto_reply and set actions. Show all match fields and explain their any/all semantics. Categories and keywords match any entry in their lists. Log mods require all. Support first message only, backend log-signature validation and slow-rule diagnostics. Keep category, priority, project assignments, requests, tags, resolution and detail consistent with the server schema. Ordinary library reads require the correct library gate. Editing requires manage and editing or enabling automatic replies requires the additional rules authority. Preserve explicit clears. Make the stronger authority visible before a change is attempted.

`POST /rules/test` evaluates recent tickets rather than sending a sample to a user. Provide 1–30 days, matching and checked counts, log coverage where relevant, staff-sent and missed comparisons where a macro is given, matched tickets, timing and representative previews. The current implementation examines up to 2,000 recent tickets and limits log work. Do not download that many full timelines to emulate it.

### 8.2 Statistics

Use `GET /stats` with supported from/to, project_id and category filters and correct UTC conversion. Provide open breakdown, created/day, first-reply percentiles, median resolution time, category/project/resolution distributions, attributed bugs, persona outcomes, rule effectiveness, and authorized agent cost, volume, model and outcome sections. Preserve missing values, denominators and time units. Prefer a compact native chart with direct labels, selectable ranges and an accessible text table. Provide a list alternative for any chart. Do not graph a fake trend from a single aggregate.

### 8.3 Eight settings destinations

Use one role-filtered index with concise summaries, direct links to a specific key, native editors and a consistent save bar. Match `routes/support/settings.tsx` and every settings subcomponent. For every field record type, unit, default, limits, effective value, read/write gate, dependencies, unset semantics and audit behavior from the actual files. Preserve unknown fields. Use a before/after review and reason where supported. Avoid silent auto-save for high-impact changes. Reload current values when entering edit and surface concurrent change conflicts.

| Destination | Required behaviors |
|---|---|
| Agent | Category modes off/shadow/draft/send, per-project overrides, stricter effective mode, active persona and behavior fields, service status, downgrade notices, emergency off/on with confirmation while preserving modes. |
| Limits and safety | Reply/turn caps, hourly pacing, weekday weights, budgets and spend where exposed, link allowlist and shared hosts, suggested sites, human-only categories, multilingual keywords, screening, key-pool health, queue and escalation settings, wait/coverage controls. Never cache or echo sensitive keys in history. |
| Rollout | Status and gates, legal confirmation, evaluation results, canary options and configuration, stop/promote, persona experiment comparison and authorized pick, regression set export and removal. Show blockers and pending results truthfully. |
| Projects | Create, edit and delete subject to constraints, project identity, mod IDs, maintainer lookup and assignment, GitHub repo, configured release source, per-mod bundle settings, release message, check state and shipped confirmation. Include explicit administrator management of `support.github_repos` as present in the reviewed frontend commit. |
| Knowledge | Search/list articles, source and freshness, coverage, exclusions, unanswered gaps, authorized confirmation and sync, actionable failure state. When an article and macro conflict, present the knowledge source as authoritative. |
| Release notes | Read-only project/tag filters, change body, pagination as supported, links and unavailable/empty cases. Display release-tag changelog provenance. Do not invent manual editing. |
| Discord | Server and channels, support panel preview and authorized posting, forum tags, pointer settings and mode, reply history and states, convert replies to examples, yes/no labeling, edit/delete/export examples and inspect failures. Never bundle bot credentials. |
| History | Who changed what and when, readable before/after diff, key filters, reasons, pagination and navigation to the relevant setting. Redact secrets. Do not add an unverified one-tap rollback. |

In the reviewed Rust settings handler, caps, budgets, pacing and the kill switch require MANAGE_SUPPORT. Safety settings such as link policies, shared hosts, screening, key pool and overflow, plus any change that enables send for a scope, require ADMINISTRATOR. Removing an override can also enable send. A null entry in category_modes or project_modes removes the override. Check the actual effective change and the 500-character audit reason limit.

`PUT /agent/settings` accepts a configuration patch and optional reason query. `PATCH /settings/waits` is its own scoped operation. The dashboard can also use `GET` and `PATCH /v1/admin/settings` for authorized global settings. Limit the proposed mobile adapter to approved support-related keys and preserve validation, role requirements and audit attribution. For allowlisting, validate owner/repo and show the exact addition, re-fetch the current list, confirm, save the list separately and retry the project save only when appropriate. Never overwrite a concurrently edited list or silently broaden site access.

### 8.4 My status, identity and connected clients

Display account name, public name preview, availability, return time, team note, load and notification state where permitted. Public name is trimmed to 1–32 permitted characters in this revision, rejects special and invisible characters, and clears with null. Use the server’s `shown_name` on future public replies. Historical Discord messages keep their old name. Match `public_name.rs` exactly.

Going away requires a future instant. Show affected claimed and assigned counts if known and clearly describe the consequence first. Claimed tickets go back to Up for grabs immediately. Assigned tickets remain assigned and become stale while the owner is away. The away note is at most 500 characters. Back now sends the explicit nulls. Refresh roster, queue, Home and status after confirmation. Avoid defaulting to away during an incomplete form load.

Connected clients are a staff-account feature. Port the grant list, used/created dates, client identity, scope, read-only flag, restricted areas, edit/widen warnings and revoke flow from `ConnectClientCard.tsx` and `lib/support/oauth.ts`. Use reviewed `/v1/oauth/grants` GET and `/v1/oauth/grants/{id}` PATCH/DELETE with authorized scope or reviewed equivalent. If preserving consent handoffs, verify request ID, expiry, client, callback host, requested scope, limits, approve and deny endpoints. Never follow arbitrary redirects inside the app or use the MCP scope as this app’s login. Preserve the distinction between no limits and an invalid empty set of areas.

### 8.5 Notifications need a real mobile delivery path

The checked-in `/me/push` accepts Web Push subscription material. The dashboard has a service worker. Neither implies native Android delivery. Do not send a Firebase installation token to that endpoint. Keep existing web subscriptions working. Native remote delivery is a proposed extension and part of the end-state parity plan.

- Prefer the owner’s supported native push provider. For Google Play-enabled staff devices, use the current supported FCM Android configuration. Confirm registration APIs and backend SDK at implementation time. Keep provider credentials on the server. If non-Google devices are required, define a provider interface and verify a real alternative before describing those devices as supported for background delivery.
- Propose authenticated, revocable per-installation registration and unregistration, token/installation refresh handling, environment partitioning, server freshness tracking and invalid-registration cleanup. Bind each installation to the current staff member. Enforce the same audience and notification preference checks as `push.rs` at delivery. Send opaque references and minimal generic copy, never messages, bearer tokens, player names, logs, internal notes or details of appeals. Treat every push as untrusted until a fresh authorized read.
- Respect Android notification channels, system settings and Android 13+ runtime notification permission. Request after a relevant user choice, not on first launch. Permission refusal must leave foreground work functional. Distinguish notifications disabled on device, disabled on server, unregistered and service unavailable. Support grouped alerts and deduplication across foreground SSE and push. No indefinite foreground service to emulate web delivery.
- Preserve `new_ticket.enabled` and its project list (at most 100 here), owner_reply, assigned, mention, escalation, release_warning, overdue, delivery_failed, alert, test_build_result, issue_alert and admin_alert as allowed. `PUT /me/status` replaces `notify` when present. Preserve other properties and serialize rapid toggles so an old response cannot reverse a newer preference. Keep device permission and cross-device preferences distinct.
- Use safe explicit pending intents. Open the right authorized destination after verification, or return to Home if obsolete. For claim, approval and overflow actions represented in the web worker, provide a deep link to a confirmation or an equally protected native action. No high-impact one-tap lock-screen decisions. Cancel on logout, account change or revocation. If the provider extension is absent, say “Live updates while the app is open” and explicitly mark background delivery incomplete.

## 9. Security, resilience and performance acceptance

### 9.1 Concrete boundaries

1. Key storage by account ID and environment, and protect keys with Android Keystore using maintained authenticated-encryption APIs. Exclude secrets, evidence and drafts from backups and device transfer. Define expiry and invalid-key handling. On revocation or sign-out destroy protected local material and clear image caches, activity snapshots, drafts, work IDs and notification content. A device unlock never substitutes for backend access.
2. Separate public identity provider requests and approved first-party requests. Validate exact hosts before attaching credentials and prevent credentials following cross-origin redirects. No trust-all certificates, cleartext release overrides, embedded service keys, bot tokens, GitHub private keys or impersonation controls. Treat signed downloads as bearer secrets.
3. Keep exported Android components minimal. Verify every supported link, type-check the ID, reauthorize and fetch fresh. An incoming URL can select only a known destination. Never use a query parameter to choose the API host, run an action or overwrite a draft. Older dashboard hash links need a tested parsing or handoff path. Do not assume the OS routes on a hash fragment.
4. Do not record user text, logs, contact identifiers, raw request URLs with search terms, approval destinations, notification extras, images, settings secrets, token responses or OAuth callback URLs in analytics, crash reports, HTTP logs or performance traces. Use opaque coarse event categories and low-cardinality route names. Redact sensitive UI in recents and determine screenshot policy with the owner. Never upload diagnostic material outside the authorized service flow.
5. A brief network interruption during an already verified session may retain the currently visible authorized in-memory view with a freshness warning. Disable unsafe actions when current state cannot be checked. Lock on expiry, failed permission verification or account switch. Cold offline launches remain at the gate. Preserve a permitted encrypted draft, never a persistent unsupervised outbox of staff mutations. A generic 5xx is not evidence that an earlier mutation failed.
6. Test with a staging identity and synthetic players only. Disable external messaging, GitHub filing, real exports, notifications to staff and destructive integrations in fixtures. Never run a destructive or mass-action verification against production.

### 9.2 Smoothness is a measured property

Use the normal accelerated Compose pipeline. Start with efficient composition and layout before any custom rendering. Large lists use stable keys, accurate content types, viewport-aware loading and bounded prefetch. Precompute expensive row formatting and timeline grouping off main. Do not annotate mutable data as stable to suppress redraws. Keep text input state local to the composer. A cursor blink, character typed, clock tick or upload progress change must not recompose the entire ticket list.

Keep JSON decoding, storage, regular expressions, large text search, hashing, image processing and database work off the UI thread. Throttle progress updates to useful increments. Reserve image aspect ratios, decode near display size, bound memory and concurrency, cancel obsolete work and avoid allocating full-resolution bitmaps just for thumbnails. Do not allocate bitmaps, measure large texts or repeatedly convert rich text inside draw callbacks. No per-row socket, duplicate stream during navigation or network request issued from raw recomposition. Profile overdraw, offscreen compositing and GPU texture upload. Use graphics layers only when a trace shows a benefit.

Create an app-specific Baseline Profile covering authorized fixture launch → queue scroll → ticket → keyboard → macro → preview → return. Ship and test an optimized R8 release-like build. Measure with Macrobenchmark, StartupTimingMetric, FrameTimingMetric and Perfetto. Use JankStats or equivalent scoped telemetry to attribute slow frames without private data. Separate UI thread, RenderThread, GPU and I/O delays. Do not use debug FPS or an emulator as release evidence.

Proposed engineering targets below are acceptance criteria to measure and refine on agreed hardware. They are not observed results or promises about latency of Microsoft, Discord, GitHub or Polyfrost.

| Journey | Measurement and target |
|---|---|
| Cold launch | On a representative midrange physical Android device, p95 time to first meaningful gate or authorized fixture shell ≤ 1.5 s. No visible private data before verification. Report time to usable data separately. |
| Warm interaction | p95 local control feedback under 100 ms. Already loaded ticket transition begins within 100 ms. No artificial delay for network actions. |
| Scroll and IME | After warm-up, aim for ≤ 2% deadline-missed frames in each standard journey and no repeated visible stutter. On API 31+ report p50/p90/p95/p99 frame overrun and percentage above zero. Investigate every app-caused stall ≥ 100 ms. |
| Refresh rate | Test a 60 Hz device and an available 90/120 Hz device at their actual active refresh rates. Nominal intervals are 16.67, 11.11 and 8.33 ms respectively. Use platform deadlines rather than a hardcoded 16 ms everywhere. |
| Memory | Scroll through a 1,000-ticket fixture, open 50 tickets, view images and a 50,000-line log, return and repeat. No OOM or retained screen chain, no monotonic retained heap growth under comparable post-GC snapshots. Document peaks. |
| Streaming | Under a synthetic burst of 20 small events per second for 60 seconds, no duplicated timeline items, repeated entire-list refetch per event, draft loss or sustained typing delay. Final state must reconcile even if the stream drops. |
| Large upload | A near-limit build uses streaming I/O without file-sized heap growth. Confirm cancellation, isolation of credentials and truthful upload versus delivery states. |

Use fixed synthetic data and the same device, power state, orientation, compilation mode and run procedure for before/after. Record environment, build SHA, number of iterations, thermal state, relative deltas, profiles and representative traces. Use at least 20 measured launch samples for any p95 launch claim and enough repeated interactions for meaningful frame distributions. Include one low-memory or lower-end device when available. Report blocked measurements explicitly. Avoid claiming 120 FPS on untested devices.

### 9.3 Design evaluation with an 8.5/10 target

Run a moderated pass with representative support users where available. Aim for five or more participants covering at least one frequent responder and a maintainer, then conduct a separate accessibility pass. If only engineering review is possible, label it as such and leave real-user scores unmeasured. Do not self-award 8.5 based on screenshots. Use the same fixtures and tasks before and after revision. For each task record success without guidance, time, taps, backtracks, error type, accidental public sends and a 1–10 ease rating. Count taps separately from text entry and system authorization.

| Evaluation area | Weight | Evidence required |
|---|---:|---|
| Workflow and ease | 25% | Locate, claim, reply and return without losing position. Complete at least 90% of routine tasks unassisted. |
| Audience and action safety | 20% | Users predict who sees a note, whisper, helper reply and public reply. No wrong-recipient, unintended bulk operation or destructive action. |
| Visual hierarchy | 15% | A short glance reveals subject, waiting state, next action and owner. Compare both themes and real long text. |
| Perceived and measured speed | 15% | Device traces plus staff ratings for scrolling, typing, switching, upload and back navigation. |
| Accessibility and adaptability | 15% | TalkBack, focus, contrast, large text, keyboard, reduced motion, rotation and two panes. |
| Recovery and parity | 10% | Every expected action accounted for. Safe retry, conflict, loss of access and interrupted uploads verified. |

Rate each area from 1–10 using observations and the user trials. A 5 means repeated help or a material work interruption, 8 means reliable independent completion with minor friction, 9 means efficient and clear even under interruption, 10 needs repeatable evidence across roles and devices. Calculate the sum of each score times its decimal weight. Aim for ≥8.5 overall and ≥8.5 separately for workflow, hierarchy and perceived speed. Report each score with sample count, notes and outstanding issues. No average can offset a privacy leak, bypass, accidental public message, duplicated mutation, blocked core task or critical accessibility failure. Fix and retest those before release.

### 9.4 Test plan and reproducible scenarios

Make fixtures for each role and meaningful combination. Include administrator, full viewer, manager without assign, manager with assign, rules only, developer only with and without maintained projects, manager plus developer, issue-management only, reports and non-reports, unrelated dashboard role, revoked, blacklisted and malformed permissions. Test API denial independently of hidden controls. Include 64-bit mask cases and deleted resources.

| ID | Action under test | Required result |
|---|---|---|
| A01 | Deep link to an appeal while signed out, then sign in without reports | No protected flash, title, cached body, badge, accessible node or notification leak. |
| A02 | Cancel Microsoft, replay a callback, mismatch state, lose process, use an unregistered callback or wrong environment | Safe refusal and restart. No second code redemption. Never expose raw provider details. |
| A03 | Open as full staff, revoke role while viewing, then sign in as a maintainer | Old content disappears, stale response ignored, new view matches server redaction. |
| A04 | Open project controls with rules only and Feed with issue management only | No forbidden queue, roster, event or settings fetch outside the approved gates. |
| Q01 | Scroll beyond 100 tickets, open one, return, apply then clear filters during a slow query | Correct UUID, preserved anchor, cursor reset, no duplicate or stale rows. |
| Q02 | Preview a ticket on Home, then intentionally open it | Preview leaves unread untouched. Open updates it. A subsequent player message restores unread. |
| Q03 | Competing staff claim, claim cap, stale assignment and active incident exclusion | Accurate state, useful recovery, no unauthorized takeover and no mistaken counts. |
| T01 | Type a staff note mentioning a teammate, switch to public and back, rotate | No text carried into public. Original note and audience restored. |
| T02 | Send a normal reply, triage, helper and whisper on separate eligible fixtures | Assert exact request fields, resulting owner, visible audience, UI status and expected server events. |
| T03 | Take over succeeds, reply fails. Reply succeeds, resolution fails. HTTP disconnects after a commit. | Retry the missing operation only. For ambiguity reconcile manually. No duplicate public content. |
| T04 | Scroll into history while files and new messages arrive, then open keyboard | Stable anchor, visible new-message affordance, keyboard never covers Send or active field. |
| T05 | Stage expired file, unsupported MIME, oversized selection, valid four images, emoji at character boundary | Accurate limits, per-file retry, no mixed ticket IDs and no silent deletion of typed content. |
| T06 | Split succeeds but field update fails. Merge races with another owner. | Correct target recovery, no second split, no stolen claim, drafts remain safely scoped. |
| T07 | Suggest third_party_mod without name, bug_filed without issue, close a resolved ticket | Local guidance plus server rejection where needed. Existing valid outcome survives close. |
| F01 | Pending draft becomes superseded, link becomes decided elsewhere, approval denied on a shared host | No duplicate send or unauthorized allowlist. Show actual held/released state. |
| F02 | Review event, retract eligible reply, add a regression case and reopen filters | Role checks, verdict data and sampling context preserved. |
| O01 | Create test incident, attempt to close with open items, then apply a versioned fix | Visible blockers, accurate affected set and no false immediate resolution. |
| O02 | GitHub returns a saved draft with an error, issue broadcast has one failed recipient | Resume existing draft. Retry only failed recipient. |
| O03 | Large test build, network interruption, expired signed PUT, storage success before sent_at | Bounded memory, no auth header to storage, no false “player notified” result. |
| S01 | Go away with both claimed and assigned work, return early, change notification preferences rapidly | Correct impact summary, refreshed counts, no lost preference changes. |
| S02 | Change an agent override, remove it with null, attempt admin field as manager | Correct patch and diff, no broad settings rewrite, server refuses prohibited changes. |
| S03 | Export, expire link, privacy-delete synthetic subject during another client’s session | Recheck permission, clean caches, remove search references, surface follow-up tasks. |
| R01 | Disconnect SSE, receive malformed/duplicate events, hit resync, background and resume | Exactly one authorized stream, coherent data, no dead retry loop or backlog replay. |
| R02 | Deny push permission, rotate device registration, open stale alert after sign-out | Foreground works, no unauthorized destination or disclosure. |
| U01 | TalkBack, RTL, 200% type, narrow landscape, hardware keyboard, tablet and fold changes | No unreachable controls, clipped critical words or focus trap. Confirm navigation order and Back. |

For the smallest daily path, aim for one tap from Home into highlighted work, one additional explicit Send after typing, and one Back gesture to the retained queue when opening from a queue. A private note from an open conversation takes one mode change and one Save after typing. Reach filtering in one tap, and reach an exact number from a query without traversing settings. Never remove a safety confirmation to hit a tap target.

## 10. Implementation sequence and handoff

Work in independently testable vertical slices. Do not treat the end of a slice as permission to stop. When an external identity or deployment dependency blocks one path, keep building and verifying the remaining work through the approved test transport.

1. **Contract and proof.** Record revisions, inventory routes, identify integration dependencies and build the typed client, role-policy tests, environment safeguards and session state machine. Get the approved login round-trip running on staging when available. Document blocked credentials instead of asking anyone to post a secret into chat.
2. **First usable shift.** Implement Home, queue chooser, filters, authorized detail, Reply/Note/Whisper, claim, handover and resolution, plus the first benchmark journey. Demonstrate that no preview marks a ticket read and no private text can be sent publicly through mode switching.
3. **Live collaboration.** Add SSE, Feed, approvals, draft review, attachment upload/view, diagnostic requests, macros, ownership races, notifications, deep links, stale-session recovery and foreground reconciliation.
4. **Full operational reach.** Complete field editing, moderation and privacy, split/merge, incidents, crashes, builds, watches, linked issues and tracker workflows. Exercise partial failures on every multi-step action.
5. **Administration.** Complete all rules, staff preferences, status, connected-client controls, reporting, eight settings groups, server-safe mobile adapters, audit and error handling.
6. **Release readiness.** Execute the test matrix, physical-device profiling, typography and adaptive review, staff usability pass, accessibility checks and final ledger comparison. Fix defects and rerun regressions. Preserve existing server and browser tests.

At handoff provide commands that work in the checked-in project for lint, tests, assembly, connected UI tests, benchmark and profile generation. Document actual variant names. Include a safe configuration matrix covering callback host, app association, identity registration, API base, push provider, build flavor and signing ownership. Supply migration and rollback notes, support parity ledger, screenshots from the real Compose app, accessibility and performance evidence, known issues, which server changes are required, and what was actually run. Never present a mock screenshot, passing compilation or a route inventory as proof of working production parity.

## 11. Wireframe index and task walkthroughs

The page numbers correspond to the companion PDF. The fragment after each page is the screen name in the standalone HTML walkthrough. The wireframes are individually illustrative. A production action must preserve the actual selected object, authorization, input and history. The HTML quick-claim example focuses on a representative unclaimed ticket while the Android app must support direct row opening. In a conflict between an illustrative button and the documented authenticated handler, obey the handler.

| Scenario | Pages to inspect in order |
|---|---|
| Start work and claim | 01–04 → 05 → 78 → 79 → 10 → 14 |
| Privacy check | 10 → 11 → 12 → 13, then 23 for the scoped maintainer |
| Ownership conflict | 18–20 → 80 → 08 |
| Fix and close | 81 → 25 → 82 → 27 → 26 → 84 → 83 |
| Evidence and escalation | 28–31 → 22 → 23 → 56–57 |
| Automation and review | 39–44 → 64 |
| Incident to release | 46–49 → 50–57 → 85 |
| Sensitive account work | 34–38 → 76 |
| Configuration | 45 → 58–69 → 70–73 |
| Recovery | 74–77 → 86–87 |


### Access

| Page | HTML fragment | Screen |
|---:|---|---|
| 01 | `#login` | Staff sign-in |
| 02 | `#check` | Verify access |
| 03 | `#denied` | Permission denied |

### Triage

| Page | HTML fragment | Screen |
|---:|---|---|
| 04 | `#home` | Start with the next decision |
| 05 | `#queue` | Up for grabs |
| 06 | `#views` | All queue views |
| 07 | `#filter` | Search and filters |
| 08 | `#mine` | My work |
| 09 | `#feed` | Feed and alerts |

### Conversation

| Page | HTML fragment | Screen |
|---:|---|---|
| 10 | `#thread` | Public reply |
| 11 | `#note` | Internal note |
| 12 | `#whisper` | Whisper to Frost |
| 13 | `#private` | Staff-only confirmation |
| 14 | `#sent` | Public message accepted |
| 15 | `#details` | Ticket details |
| 16 | `#actions` | Actions by consequence |
| 17 | `#fields` | Edit ticket fields |
| 18 | `#owner` | Ownership |
| 19 | `#handover` | Handover request |
| 20 | `#conflict` | Ownership changed |
| 21 | `#snooze` | Snooze and resume |
| 22 | `#escalate` | Ask a maintainer |
| 23 | `#restricted` | Maintainer view |
| 24 | `#message` | Message menu |
| 25 | `#resolve` | Send and resolve |
| 26 | `#resolved` | Resolved ticket |
| 27 | `#partial` | Partial success |

### Evidence and tools

| Page | HTML fragment | Screen |
|---:|---|---|
| 28 | `#request` | Request diagnostics |
| 29 | `#images` | Image attachments |
| 30 | `#log` | Log viewer |
| 31 | `#macro` | Insert a macro |
| 32 | `#split` | Split selected messages |
| 33 | `#merge` | Merge with a preview |
| 34 | `#player` | Contact context |
| 35 | `#privacy` | Sensitive actions |
| 36 | `#block` | Block review |
| 37 | `#delete` | Deletion confirmation |
| 38 | `#export` | Data export |

### Frost and quality

| Page | HTML fragment | Screen |
|---:|---|---|
| 39 | `#frost` | Live automation |
| 40 | `#draft` | Review a Frost draft |
| 41 | `#approval` | Held link review |
| 42 | `#review` | Quality review |
| 43 | `#flag` | Flag a reply |
| 44 | `#regression` | Regression case |

### Operations

| Page | HTML fragment | Screen |
|---:|---|---|
| 45 | `#more` | Support workspace |
| 46 | `#incidents` | Incident directory |
| 47 | `#incident` | Incident and affected tickets |
| 48 | `#incidentForm` | Incident editor |
| 49 | `#fix` | Bulk action preview |
| 50 | `#crashes` | Crash fingerprints |
| 51 | `#issues` | Linked issue tracker |
| 52 | `#issue` | File or link an issue |
| 53 | `#tracker` | Issue details |
| 54 | `#broadcast` | Message linked tickets |
| 55 | `#builds` | Test builds |
| 56 | `#upload` | Upload a test build |
| 57 | `#release` | Release watches |

### Configuration

| Page | HTML fragment | Screen |
|---:|---|---|
| 58 | `#macros` | Macro editor |
| 59 | `#rules` | Rule editor and test |
| 60 | `#stats` | Statistics |
| 61 | `#settings` | Support settings |
| 62 | `#agent` | Agent modes |
| 63 | `#limits` | Limits and safety |
| 64 | `#rollout` | Rollout |
| 65 | `#projects` | Projects |
| 66 | `#knowledge` | Knowledge |
| 67 | `#notes` | Release notes |
| 68 | `#discord` | Discord |
| 69 | `#history` | Change history |

### Account and recovery

| Page | HTML fragment | Screen |
|---:|---|---|
| 70 | `#status` | Status and availability |
| 71 | `#notify` | Android notifications |
| 72 | `#account` | Account and clients |
| 73 | `#client` | Connected client access |
| 74 | `#offline` | Connection interrupted |
| 75 | `#empty` | No matches |
| 76 | `#gone` | Ticket unavailable |
| 77 | `#night` | Dark appearance |

### Additional states

| Page | HTML fragment | Screen |
|---:|---|---|
| 78 | `#claim` | Claim from the queue |
| 79 | `#unowned` | Before the first reply |
| 80 | `#limit` | Claim limit reached |
| 81 | `#sendOptions` | Public send options |
| 82 | `#outcomes` | Resolution choices |
| 83 | `#closed` | Closed ticket |
| 84 | `#confirmClose` | Close confirmation |
| 85 | `#problems` | Tracked problems |
| 86 | `#uncertain` | Send outcome unknown |
| 87 | `#load` | Loading state |

## 12. Research references and implementation checks

These references ground design choices and validation methods. Use current stable official documentation when pinning versions. The screen arrangement, numeric performance targets, colors, timings, suggested integration endpoints and usability criteria are proposals for this app. They are not vendor promises or measurements.

**Design and agent behavior**

- [Material Design 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3) for type roles, color, shape, components and Expressive direction. [Compose animation guide](https://developer.android.com/develop/ui/compose/animation/quick-guide) for interruptible native transitions.
- [shadcn/ui theming](https://ui.shadcn.com/docs/theming), [Typeset](https://ui.shadcn.com/docs/typeset) and [Table](https://ui.shadcn.com/docs/components/aria/table) for semantic pairings, readable content and contextual actions. Translate the hierarchy to Android.
- [Signal reply interaction](https://support.signal.org/hc/en-us/articles/6851465208986-Reply-to-a-specific-message) for cancelable compose context. Do not assume the Polyfrost API has the same reply model.
- [Working with tickets in Zendesk Support mobile](https://support.zendesk.com/hc/en-us/articles/4408825697434-Working-with-tickets-in-the-Support-mobile-app), [Freshdesk mobile](https://www.freshworks.com/freshdesk/mobile/) and [Freshdesk ticket-list filtering](https://support.freshdesk.com/support/solutions/articles/37559-understand-the-ticket-list-view) for mobile review, routing and queues.
- [Intercom mobile conversations](https://www.intercom.com/help/en/articles/447-respond-to-users-and-visitors-on-the-go-with-the-intercom-conversations-app) and [team collaboration](https://www.intercom.com/help/en/articles/6525765-loop-teammates-or-teams-into-conversations) for teammate workflows and private discussions.

**Native client and measurement**

- [Android architecture recommendations](https://developer.android.com/topic/architecture/recommendations), [Compose architecture](https://developer.android.com/develop/ui/compose/architecture), [adaptive list-detail](https://developer.android.com/develop/adaptive-apps/guides/list-detail) and [accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).
- [Android hardware acceleration](https://developer.android.com/topic/performance/views/hardware-accel-views), [Compose performance](https://developer.android.com/develop/ui/compose/performance), [composition, layout and draw](https://developer.android.com/develop/ui/compose/performance/phases), [graphics layers](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers) and [UI jank detection](https://developer.android.com/studio/profile/jank-detection). Verify the real pipeline in device traces.
- [Create Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile), [Macrobenchmark metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics), [Coil Compose](https://coil-kt.github.io/coil/compose/) and [Square’s Android libraries](https://square.github.io/).

**Identity, storage and delivery**

- [Microsoft authorization code flow](https://learn.microsoft.com/en-us/entra/identity-platform/v2-oauth2-auth-code-flow), [redirect registration](https://learn.microsoft.com/entra/identity-platform/how-to-add-redirect-uri), [RFC 8252 on native OAuth](https://www.rfc-editor.org/info/rfc8252/) and [Android App Link verification](https://developer.android.com/training/app-links/verify-applinks). These do not establish registration or authorization for a new Polyfrost client.
- [Android Keystore](https://developer.android.com/privacy-and-security/keystore), [backup controls](https://developer.android.com/privacy-and-security/risks/backup-best-practices), [notification permissions](https://developer.android.com/develop/ui/compose/notifications/notification-permission), [FCM for Android](https://firebase.google.com/docs/cloud-messaging/android/get-started) and [registration management](https://firebase.google.com/docs/cloud-messaging/manage-tokens).

## 13. Source-derived REST operation index

This index locates 142 Support and 40 adjacent tracker method/path pairs in the checked-out Rust source. The references are handler locations at the recorded backend commit, not proof that a deployment exposes them. It includes operations whose UI use is conditional, and some backend-only behavior. No permission to call a route follows from inclusion. Re-run the source comparison if the branch changes.

Read paths relative to the indicated prefix. The handler column points to the function definition. The gate name is a local Rust alias, not a global role. Open the imports and the handler body for object checks, field-level rules, deployment settings, possible status codes and side effects. Query/JSON hints are abbreviated names from signatures. A dash means no simple matching typed query or JSON extractor was listed. Inspect other extractors, including multipart images, optional values, signed uploads, path fields, untyped patches and streaming responses. Do not generate a client from this table alone.

The route sources are `staff/mod.rs`, `staff/issue_admin.rs`, `agent/mod.rs`, `requests.rs`, `wait.rs` and `tracker/routes.rs` under `src/api/support`. The index deliberately excludes machine-only `/agent/support` endpoints, public player routes and speculative mobile extensions. Authentication, `/v1/me`, global settings and connected-client routes are discussed in their own sections.


### Support operations under `/v1/admin/support`

| Method | Relative route | Handler under `src/api/support/` | Gate alias | Query / JSON hint |
|---|---|---|---|---|
| DELETE | `/agent/canary` | `agent/canary.rs:1007` delete | `AdminGate` | — |
| GET | `/agent/canary` | `agent/canary.rs:754` get | `ReadGate` | — |
| PUT | `/agent/canary` | `agent/canary.rs:934` put | `AdminGate` | StartBody |
| GET | `/agent/canary/options` | `agent/canary.rs:848` options | `ReadGate` | — |
| POST | `/agent/canary/promote` | `agent/canary.rs:1050` promote | `AdminGate` | — |
| GET | `/agent/incident-candidates` | `staff/reviews.rs:795` candidates | `ReviewReadGate` | CandidatesQuery |
| DELETE | `/agent/incident-candidates/{id}` | `staff/reviews.rs:964` dismiss_candidate | `ManageGate` | — |
| GET | `/agent/kb-gaps` | `staff/reviews.rs:727` gaps | `ReviewReadGate` | GapsQuery |
| POST | `/agent/legal-check` | `staff/rollout.rs:272` legal_check | `AdminGate` | — |
| GET | `/agent/rollout` | `staff/rollout.rs:484` rollout | `SettingsReadGate` | — |
| POST | `/agent/rollout/persona-test/pick` | `staff/rollout.rs:527` pick | `AdminGate` | PickBody |
| GET | `/agent/settings` | `staff/agent_settings.rs:64` get | `SettingsReadGate` | — |
| PUT | `/agent/settings` | `staff/agent_settings.rs:99` put | `ManageGate` | ReasonQuery, Value |
| GET | `/agent/status` | `staff/rollout.rs:185` status | `SettingsReadGate` | — |
| GET | `/attachments/{id}/content` | `staff/attachments.rs:86` content | `ReadGate` | — |
| DELETE | `/contacts/{id}/block` | `staff/contacts.rs:272` unblock | `ManageGate` | — |
| PUT | `/contacts/{id}/block` | `staff/contacts.rs:158` block | `ManageGate` | BlockBody |
| POST | `/contacts/{id}/export` | `staff/exports.rs:230` start | `AdminGate` | ExportBody |
| GET | `/contacts/{id}/exports` | `staff/exports.rs:365` list | `AdminGate` | — |
| POST | `/contacts/{id}/link` | `staff/contacts.rs:301` link_button | `ManageGate` | LinkButtonBody |
| GET | `/crashes` | `staff/crashes.rs:459` list | `ReadGate` | CrashQuery |
| GET | `/crashes/{fingerprint}` | `staff/crashes.rs:578` get | `ReadGate` | — |
| DELETE | `/crashes/{fingerprint}/ignore` | `staff/crashes.rs:667` unignore | `NoteGate` | — |
| PUT | `/crashes/{fingerprint}/ignore` | `staff/crashes.rs:653` ignore | `NoteGate` | — |
| POST | `/crashes/{fingerprint}/link` | `staff/crashes.rs:627` link | `NoteGate` | LinkBody |
| GET | `/discord/server` | `staff/server.rs:233` server | `ViewGate` | — |
| GET | `/events` | `staff/events.rs:345` events | `StaffGate<STREAM_ANY>` | — |
| GET | `/exports/{id}` | `staff/exports.rs:321` get | `AdminGate` | — |
| GET | `/feed` | `staff/notify.rs:86` get_feed | `MeGate` | — |
| GET | `/incidents` | `staff/incidents.rs:217` list | `IncidentReadGate` | ListQuery |
| POST | `/incidents` | `staff/incidents.rs:399` create | `ManageGate` | CreateIncident |
| GET | `/incidents/{id}` | `staff/incidents.rs:282` get | `IncidentReadGate` | — |
| PUT | `/incidents/{id}` | `staff/incidents.rs:500` put | `ManageGate` | UpdateIncident |
| POST | `/incidents/{id}/fix` | `staff/incidents.rs:761` fix | `ManageGate` | FixIncident |
| POST | `/incidents/{id}/overflow/confirm` | `staff/agent_settings.rs:249` confirm_overflow | `AdminGate` | ReasonQuery |
| POST | `/incidents/{id}/tickets` | `staff/incidents.rs:667` add_tickets | `ManageGate` | AddTickets |
| DELETE | `/incidents/{id}/tickets/{ticket_id}` | `staff/incidents.rs:719` detach | `ManageGate` | — |
| GET | `/issues` | `staff/issue_admin.rs:659` list | `ListGate` | IssueQuery |
| DELETE | `/issues/{id}` | `staff/issue_admin.rs:1267` discard | `ManageGate` | — |
| PUT | `/issues/{id}` | `staff/issue_admin.rs:747` update | `FixGate` | IssueUpdate |
| POST | `/issues/{id}/file` | `staff/issue_admin.rs:1022` file_draft | `ManageGate` | — |
| POST | `/issues/{id}/shipped` | `staff/releases.rs:228` ship_issue | `ShipGate` | ShipIssue |
| DELETE | `/issues/{id}/tickets/{ticket_id}` | `staff/issue_admin.rs:1574` unlink | `ManageGate` | — |
| POST | `/issues/{id}/tickets/{ticket_id}` | `staff/issue_admin.rs:1382` link | `ManageGate` | — |
| GET | `/kb/articles` | `staff/kb.rs:103` list | `LibraryGate` | ArticlesQuery |
| POST | `/kb/articles/{id}/confirm` | `staff/kb.rs:163` confirm | `ManageGate` | — |
| GET | `/kb/coverage` | `staff/kb.rs:197` coverage | `LibraryGate` | — |
| POST | `/kb/sync` | `staff/kb.rs:145` sync | `ManageGate` | — |
| GET | `/link-approvals` | `agent/approvals.rs:514` list | `ApprovalReadGate` | ApprovalsQuery |
| PUT | `/link-approvals/{id}` | `agent/approvals.rs:628` decide | `ManageGate` | ReasonQuery, DecideApproval |
| GET | `/link-sites` | `agent/approvals.rs:855` list_sites | `ApprovalReadGate` | — |
| PUT | `/link-sites/{host}` | `agent/approvals.rs:923` decide_site | `AdminGate` | ReasonQuery, DecideSite |
| GET | `/macros` | `staff/macros.rs:282` list | `LibraryGate` | MacroListQuery |
| POST | `/macros` | `staff/macros.rs:345` post | `ManageGate` | NewMacro |
| DELETE | `/macros/{id}` | `staff/macros.rs:451` delete | `ManageGate` | — |
| GET | `/macros/{id}` | `staff/macros.rs:319` get | `LibraryGate` | — |
| PUT | `/macros/{id}` | `staff/macros.rs:393` put | `ManageGate` | MacroUpdate |
| GET | `/macros/{id}/render` | `staff/macros.rs:494` render | `LibraryGate` | RenderQuery |
| GET | `/me/public-name` | `staff/public_name.rs:143` get | `MeGate` | — |
| PUT | `/me/public-name` | `staff/public_name.rs:150` put | `MeGate` | PutPublicName |
| DELETE | `/me/push` | `staff/notify.rs:365` unsubscribe | `MeGate` | PushEndpoint |
| POST | `/me/push` | `staff/notify.rs:339` subscribe | `MeGate` | PushSubscription |
| GET | `/me/status` | `staff/notify.rs:194` get_status | `MeGate` | — |
| PUT | `/me/status` | `staff/notify.rs:201` put_status | `MeGate` | PutMyStatus |
| POST | `/messages/{id}/flag` | `staff/reviews.rs:433` flag | `NoteGate` | FlagBody |
| GET | `/needs-you` | `staff/needs_you.rs:197` list | `ListGate` | — |
| POST | `/needs-you/{id}/done` | `staff/needs_you.rs:330` done | `AdminGate` | — |
| GET | `/panel` | `staff/server.rs:257` get_panel | `ViewGate` | — |
| POST | `/panel` | `staff/server.rs:307` post_panel | `ManageGate` | PanelInput |
| GET | `/pointer/examples` | `staff/server.rs:618` list_examples | `ViewGate` | — |
| POST | `/pointer/examples` | `staff/server.rs:697` post_example | `ManageGate` | ExampleInput |
| GET | `/pointer/examples/export` | `staff/server.rs:781` export | `ViewGate` | — |
| DELETE | `/pointer/examples/{id}` | `staff/server.rs:757` delete_example | `ManageGate` | — |
| PUT | `/pointer/examples/{id}` | `staff/server.rs:726` put_example | `ManageGate` | ExampleInput |
| GET | `/pointer/replies` | `staff/server.rs:467` replies | `ViewGate` | RepliesQuery |
| POST | `/pointer/replies/{id}/example` | `staff/server.rs:553` reply_example | `ManageGate` | LabelInput |
| GET | `/pointer/settings` | `staff/server.rs:374` get_pointer | `ViewGate` | — |
| PUT | `/pointer/settings` | `staff/server.rs:415` put_pointer | `ManageGate` | SupportPointerSettings |
| POST | `/privacy/deletions` | `staff/privacy.rs:616` delete | `AdminGate` | Subject |
| GET | `/projects` | `staff/projects.rs:616` list | `ProjectListGate` | — |
| POST | `/projects` | `staff/projects.rs:669` post | `ProjectWriteGate` | ProjectInput |
| DELETE | `/projects/{id}` | `staff/projects.rs:799` delete | `ProjectWriteGate` | — |
| GET | `/projects/{id}` | `staff/projects.rs:641` get | `ProjectReadGate` | — |
| PUT | `/projects/{id}` | `staff/projects.rs:713` put | `ProjectWriteGate` | ProjectInput |
| POST | `/projects/{id}/shipped` | `staff/releases.rs:207` ship_project | `ShipGate` | Shipped |
| GET | `/regression-cases` | `agent/regression.rs:720` list | `StatsGate` | ListQuery |
| GET | `/regression-cases/export` | `agent/regression.rs:859` export | `ExportCaller` | — |
| DELETE | `/regression-cases/{id}` | `agent/regression.rs:776` delete | `ManageGate` | — |
| GET | `/release-notes` | `staff/release_notes.rs:65` list | `NotesGate` | NotesQuery |
| GET | `/reviews` | `staff/reviews.rs:609` list | `ReviewReadGate` | ReviewsQuery |
| PUT | `/reviews/{id}` | `staff/reviews.rs:660` put | `ManageGate` | VerdictBody |
| POST | `/reviews/{id}/regression-case` | `agent/regression.rs:458` add | `ManageGate` | CaseBody |
| GET | `/rules` | `staff/rules.rs:323` list | `LibraryGate` | — |
| POST | `/rules` | `staff/rules.rs:383` post | `ManageGate` | NewRule |
| POST | `/rules/test` | `staff/rules.rs:546` test | `LibraryGate` | TestBody |
| DELETE | `/rules/{id}` | `staff/rules.rs:496` delete | `ManageGate` | — |
| GET | `/rules/{id}` | `staff/rules.rs:351` get | `LibraryGate` | — |
| PUT | `/rules/{id}` | `staff/rules.rs:432` put | `ManageGate` | RuleUpdate |
| GET | `/settings/history` | `staff/agent_settings.rs:179` history | `SettingsReadGate` | HistoryQuery |
| GET | `/settings/waits` | `staff/agent_settings.rs:352` waits | `SettingsReadGate` | — |
| PATCH | `/settings/waits` | `staff/agent_settings.rs:372` patch_waits | `ManageGate` | ReasonQuery, WaitsPatch |
| GET | `/staff` | `staff/roster.rs:60` list | `RosterGate` | — |
| GET | `/stats` | `staff/stats.rs:508` stats | `StatsGate` | StatsQuery |
| GET | `/test-builds` | `staff/test_builds.rs:289` list | `BuildsGate` | BuildQuery |
| POST | `/test-builds` | `staff/test_builds.rs:828` create | `UploadGate` | NewBuild |
| PUT | `/test-builds/{id}` | `staff/test_builds.rs:901` update | `UpdateGate` | BuildUpdate |
| GET | `/tickets` | `staff/tickets.rs:290` list | `ReadGate` | TicketQuery |
| GET | `/tickets/{id}` | `staff/tickets.rs:643` get | `ReadGate` | TicketReadQuery |
| PUT | `/tickets/{id}` | `staff/tickets.rs:1132` put | `ManageGate` | TicketUpdate |
| DELETE | `/tickets/{id}/agent-pause` | `staff/pause.rs:159` resume_now | `ManageGate` | — |
| PUT | `/tickets/{id}/agent-pause` | `staff/pause.rs:121` pause | `ManageGate` | — |
| DELETE | `/tickets/{id}/claim` | `staff/ownership.rs:299` release | `ManageGate` | — |
| POST | `/tickets/{id}/claim` | `staff/ownership.rs:251` claim | `ManageGate` | — |
| POST | `/tickets/{id}/drafts/{message_id}/send` | `agent/drafts.rs:505` send | `ManageGate` | — |
| DELETE | `/tickets/{id}/escalate` | `staff/escalation.rs:218` clear | `NoteGate` | — |
| POST | `/tickets/{id}/escalate` | `staff/escalation.rs:144` escalate | `ManageGate` | EscalateBody |
| POST | `/tickets/{id}/escalate/pass` | `staff/escalation.rs:174` pass | `NoteGate` | PassBody |
| POST | `/tickets/{id}/github-issue` | `staff/issues.rs:277` file | `ManageGate` | IssueRequest |
| POST | `/tickets/{id}/hand-back` | `staff/ownership.rs:416` hand_back | `ManageGate` | HandBackBody |
| POST | `/tickets/{id}/handover-request` | `staff/handover.rs:245` request | `ManageGate` | — |
| POST | `/tickets/{id}/handover-request/{request_id}/accept` | `staff/handover.rs:327` accept | `ManageGate` | — |
| POST | `/tickets/{id}/handover-request/{request_id}/keep` | `staff/handover.rs:402` keep | `ManageGate` | — |
| POST | `/tickets/{id}/images` | `staff/images.rs:150` upload | `NoteGate` | — |
| POST | `/tickets/{id}/issue-link` | `staff/issue_admin.rs:1404` link_existing | `ManageGate` | LinkBody |
| POST | `/tickets/{id}/merge` | `staff/split.rs:631` merge | `ManageGate` | MergeBody |
| POST | `/tickets/{id}/messages` | `staff/replies.rs:478` post_message | `NoteGate` | PostStaffMessage |
| DELETE | `/tickets/{id}/messages/{message_id}` | `staff/replies.rs:1023` delete_message | `NoteGate` | — |
| PUT | `/tickets/{id}/messages/{message_id}` | `staff/replies.rs:1007` edit_message | `NoteGate` | EditStaffMessage |
| GET | `/tickets/{id}/release-watches` | `staff/releases.rs:126` list | `ReadGate` | — |
| POST | `/tickets/{id}/release-watches` | `staff/releases.rs:140` add | `ManageGate` | AddWatch |
| DELETE | `/tickets/{id}/release-watches/{watch_id}` | `staff/releases.rs:174` remove | `ManageGate` | — |
| POST | `/tickets/{id}/requests` | `requests.rs:1437` staff_add | `ManageGate` | AddRequests |
| DELETE | `/tickets/{id}/requests/{request_id}` | `requests.rs:1470` staff_cancel | `ManageGate` | — |
| POST | `/tickets/{id}/screen-flags/{event_id}/clear` | `staff/screening.rs:63` clear | `ManageGate` | — |
| POST | `/tickets/{id}/split` | `staff/split.rs:251` split | `ManageGate` | SplitBody |
| GET | `/tickets/{id}/suggestions` | `staff/rules.rs:817` suggestions | `ReadGate` | — |
| POST | `/tickets/{id}/takeover` | `staff/ownership.rs:329` take_over | `ManageGate` | — |
| DELETE | `/tickets/{id}/tracked-issues/{key}` | `staff/tracked.rs:96` delete | `ManageGate` | — |
| PUT | `/tickets/{id}/tracked-issues/{key}` | `staff/tracked.rs:52` put | `ManageGate` | TrackedFields |
| DELETE | `/tickets/{id}/watch` | `staff/notify.rs:451` unwatch | `ReadGate` | — |
| PUT | `/tickets/{id}/watch` | `staff/notify.rs:443` watch | `ReadGate` | — |
| GET | `/wait-estimate` | `wait.rs:319` estimate | `StatsGate` | — |

### Issues operations under `/v1/admin/issues`

| Method | Relative route | Handler under `src/api/support/` | Gate alias | Query / JSON hint |
|---|---|---|---|---|
| GET | `(root)` | `tracker/routes.rs:138` list | `ReadGate` | ListQuery |
| GET | `/by-ref/{owner}/{repo}/{number}` | `tracker/routes.rs:896` by_ref | `ReadGate` | — |
| GET | `/facets` | `tracker/routes.rs:297` facets | `ReadGate` | FacetQuery |
| DELETE | `/me/github` | `tracker/edits.rs:959` unlink_github | `ReadGate` | — |
| GET | `/me/github` | `tracker/edits.rs:785` my_github | `ReadGate` | — |
| POST | `/me/github/link` | `tracker/edits.rs:828` start_link | `ReadGate` | — |
| GET | `/next` | `tracker/routes.rs:201` next | `ReadGate` | NextQuery |
| GET | `/settings` | `tracker/edits.rs:606` get_settings | `SettingsGate` | — |
| PUT | `/settings` | `tracker/edits.rs:626` put_settings | `SettingsGate` | ReasonQuery, Value |
| GET | `/settings/history` | `tracker/edits.rs:714` history | `SettingsGate` | HistoryQuery |
| GET | `/views` | `tracker/views.rs:188` list | `ReadGate` | — |
| POST | `/views` | `tracker/views.rs:264` create | `SaveGate` | ViewBody |
| DELETE | `/views/{slug}` | `tracker/views.rs:364` delete | `SaveGate` | — |
| GET | `/views/{slug}` | `tracker/views.rs:237` get | `ReadGate` | — |
| PUT | `/views/{slug}` | `tracker/views.rs:329` update | `SaveGate` | ViewBody |
| GET | `/{id}` | `tracker/routes.rs:877` get | `ReadGate` | — |
| GET | `/{id}/crash-picks` | `tracker/fingerprints.rs:506` picks | `WriteGate` | PicksQuery |
| GET | `/{id}/events` | `tracker/routes.rs:993` events | `ReadGate` | EventsQuery |
| DELETE | `/{id}/fingerprints/{fingerprint}` | `tracker/fingerprints.rs:484` remove | `WriteGate` | — |
| PUT | `/{id}/fingerprints/{fingerprint}` | `tracker/fingerprints.rs:466` add | `WriteGate` | — |
| DELETE | `/{id}/pin` | `tracker/edits.rs:481` unpin | `WriteGate` | — |
| PUT | `/{id}/pin` | `tracker/edits.rs:462` pin | `WriteGate` | PinBody |
| DELETE | `/{id}/priority` | `tracker/edits.rs:518` clear_priority | `WriteGate` | — |
| PUT | `/{id}/priority` | `tracker/edits.rs:499` set_priority | `WriteGate` | PriorityBody |
| DELETE | `/{id}/regression` | `tracker/edits.rs:588` clear_regression | `WriteGate` | — |
| PUT | `/{id}/regression` | `tracker/edits.rs:570` set_regression | `WriteGate` | RegressionBody |
| DELETE | `/{id}/repro` | `tracker/edits.rs:553` clear_repro | `WriteGate` | — |
| PUT | `/{id}/repro` | `tracker/edits.rs:535` set_repro | `WriteGate` | ReproBody |
| GET | `/{id}/score` | `tracker/routes.rs:937` score | `ReadGate` | — |
| POST | `/{id}/send-to-tickets` | `tracker/send.rs:949` send | `SendGate` | SendBody |
| POST | `/{id}/send-to-tickets/preview` | `tracker/send.rs:707` preview | `SendGate` | PreviewBody |
| GET | `/{id}/send-to-tickets/{send_id}` | `tracker/send.rs:1375` get | `SendGate` | — |
| POST | `/{id}/send-to-tickets/{send_id}/tickets/{ticket_id}/retry` | `tracker/send.rs:1437` retry | `SendGate` | — |
| DELETE | `/{id}/severity` | `tracker/edits.rs:444` clear_severity | `WriteGate` | — |
| PUT | `/{id}/severity` | `tracker/edits.rs:425` set_severity | `WriteGate` | SeverityBody |
| GET | `/{id}/source-builds` | `tracker/send.rs:606` sources | `SendGate` | SourceQuery |
| DELETE | `/{id}/workaround` | `tracker/workaround.rs:467` clear | `ClearGate` | — |
| PUT | `/{id}/workaround` | `tracker/workaround.rs:335` set | `WriteGate` | WorkaroundBody |
| POST | `/{id}/workaround/approve` | `tracker/workaround.rs:408` approve | `ApproveGate` | ApproveBody |
| POST | `/{id}/workaround/send` | `tracker/workaround.rs:596` send | `ApproveGate` | — |

## 14. Final instruction to the implementer

Begin by recording repository revisions and a short dependency map. Then build the first secure vertical slice and continue through the remaining ledger. Deliver an app that lets staff finish a real shift from Android. Demonstrate what is working, list what still needs deployment access, and separate demonstrated results from design targets. An attractive inbox without its permission checks, private composer, recovery behavior or less common administrative tools is incomplete.
