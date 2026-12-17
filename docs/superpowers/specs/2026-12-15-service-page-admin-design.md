# Service Page Admin Control — Design

Date: 2026-12-15
Status: proposed (awaiting approval)

## Intent

Today the public Services page (`/services`, `/services/locations`, `/services/parts`)
and the homepage's "Find Service & Dealers" widget are entirely hardcoded in
frontend source files. Nothing on them — hero text, feature cards, the
"OFFICIAL OFFICES" grid, the FAQ, or the manuals/videos/images on the
Authorized Care & Spares detail pages — can be changed without a code
deploy. Two of those pages even maintain separate, incompatible, hardcoded
lists of the same real-world offices/dealers.

The admin needs to control all of this from the admin panel, the way they
already control the Home Page, without introducing duplicated or stale
image copies.

## Goals

- Admin can edit, from the admin panel, everything from the Services page
  hero down to the FAQ: hero (title/subtitle/highlight/background image),
  the two feature cards, the FAQ list, and per-category manuals & videos
  on the Authorized Care & Spares detail pages.
- Admin can add/edit/remove Official Offices / Dealers dynamically
  (location, address, phone, email, map link, type), from one shared list.
- That one list feeds both the Services page "OFFICIAL OFFICES" grid and
  the homepage "Find Service & Dealers" finder — no duplicate datasets.
- Images shown in the Authorized Care & Spares galleries come live from
  already-uploaded Products — never a separate static file, never a
  duplicated copy.
- Image lightbox backdrop is a normal light background, not near-black.
  (Already shipped, ahead of this doc, as a quick independent fix.)

## Non-goals

- No change to how Products/Categories themselves are managed (existing
  admin Products/Categories screens are untouched).
- No per-product manuals/videos (explicitly decided: manuals and videos
  are per-category, i.e. per tab, not per individual bike model).
- No curation UI for picking individual products into a gallery
  (explicitly decided: galleries are automatic from category membership).
- No real-time push updates; short cache/revalidate windows (as already
  used by the Home Page config) are acceptable for text/list content.

## Anti-goals

- A second place where "office" or "dealer" data can drift out of sync
  with the first.
- Any gallery image that is a copy/upload distinct from the product's own
  catalog image (that copy going stale the moment the product photo
  changes would recreate the exact problem being fixed).
- A new bespoke storage mechanism when an existing, proven one
  (the Home Page's `SystemConfig` JSON pattern) already fits.

## Current state (recon findings)

- **Frontend (`apsonicui`)**: `/services` (`app/[locale]/services/page.tsx`)
  renders hero text from next-intl message files, feature cards from
  `lib/data/service-page.ts`, offices from `lib/data/contact-page.ts`
  (`offices[]`), and FAQs from `lib/data/faq.ts` — all hardcoded.
  `/services/locations` and `/services/parts`
  (`components/service/ServiceDetailPage.tsx`) render per-category tabs,
  manuals, videos and galleries from `lib/data/service/two-wheeler-manuals.ts`
  and `tricycle-manuals.ts` — also hardcoded, including a placeholder PDF
  (`/pdf/simpple.pdf`) and a placeholder YouTube ID on every manual/video.
  The homepage's "Find Service & Dealers" widget
  (`components/features/service-support.tsx` → `useServiceSupport` hook)
  reads a *second*, incompatible hardcoded list, `lib/data/stores.ts`
  (`STORES[]`), which carries the comment
  `// Mock store data - replace with fetchStores() from lib/api/stores.ts`
  — that API was never built.
- **Backend**: no office/dealer/service-content persistence exists at all.
  But the Home Page editor already proves the right pattern: a generic
  `SystemConfig` key→JSON table (`modules/cms`), with a public cached GET
  (`/api/v1/cms/config/{key}`) and an authenticated admin PUT
  (`/api/v1/admin/cms/config/{key}`). `MediaUploadController` already
  accepts and optimizes image, video (MP4/WEBM), and PDF uploads. Category
  (`parentType` = `two-wheeler` / `three-wheeler` / `atv`, with slugs like
  `underbone`, `standard`, `tricycle`, `cargo-tricycle`) already models
  exactly the tab structure the service detail pages hardcode today, and
  Products within those categories already carry real uploaded images.

## Approaches considered

**Storage mechanism** — reuse the existing `SystemConfig` JSON pattern
(as the Home Page editor does) vs. new dedicated relational tables.
Reuse wins: the data is small, never needs server-side filtering/paging,
and a second storage mechanism for equivalent complexity would be pure
duplication of working infrastructure. No migrations needed.

**Gallery sourcing** — automatic (tabs = Categories, gallery = that
category's active Products, live) vs. admin-curated (explicit per-tab
product picklist). Automatic was chosen: it requires no new admin UI,
can never drift out of sync with the catalog, and matches the "per
category, not per product" decision already made for manuals/videos.

## Decisions made (in conversation)

1. Lightbox background fix: done now, independent of the rest. ✅ shipped.
2. Admin layout: **one unified "Service Page" admin screen** for
   hero/cards/FAQ/manuals/videos, with **Offices/Locations as its own
   shared manager** (since it also feeds the homepage widget).
3. Manuals/videos scope: **per Category** (per tab), not per Product.
4. Storage: reuse `SystemConfig` JSON config, no new tables.
5. Galleries: **automatic** from Category → Product, not curated.
6. Homepage finder scope: shows only locations explicitly flagged
   `showOnHomepage` — not the full list. HQ/back-office entries stay out
   of the customer-facing finder by default; dealer/service entries
   default to shown. Resolved after a design-check pass (see "Resolved
   from design check" below); this is why `service_locations_config`
   carries a `showOnHomepage` field.

## Resolved from design check

A fresh-eyes review of this document (before building) raised five
points. Four are settled here, consistent with conventions already in
the codebase; the fifth (homepage finder scope, above) was a real
product question and is folded into decision 6.

- **Save coordination**: the section editors
  (`HeroSectionEditor`/`FeatureCardsEditor`/`FaqEditor`/`CategoryContentEditor`)
  share one parent page state and one Save button — exactly like the
  Home Page admin page does today. They do **not** each PUT
  independently. `AdminCmsController`'s PUT is an unconditional full-document
  replace with no version/ETag check, so independently-saving panels
  would let one admin's save silently clobber another's. One shared
  state + one save avoids that entirely, with no new locking needed.
- **Category content keying**: `service_page_config`'s per-category
  manuals/videos are keyed by the Category's **stable numeric ID**, not
  its slug, so renaming a category never orphans its manuals/videos.
  Categories are soft-deleted (`@SQLRestriction("deleted = false")`
  already on the entity), so a deleted category's content block simply
  stops rendering — no cleanup job needed, and it comes back intact if
  the category is ever restored.
- **Which categories get a `CategoryContentEditor` block**: only
  Categories whose `parentType` is `two-wheeler` or `three-wheeler` —
  matching the two pages that exist today (`/services/locations`,
  `/services/parts`). `atv` categories get no block; there is no
  `/services/atv` page to show them on.
- **FAQ / manual / video text localization**: follows the exact
  convention `HomePageConfig` already uses — one JSON blob with
  locale-suffixed fields per item (`questionEn`/`questionFr`/`questionZh`,
  `answerEn`/`answerFr`/`answerZh`; same pattern for manual/video
  `title*`/`description*`), not separate arrays per locale and not a
  locale parameter on the GET/PUT endpoints (which don't take one today).
- **Office migration data gaps**: entries that exist only in
  `offices[]` today have no `name` or coordinates. The migration backfills
  a display name from city/country and leaves `lat`/`lng` empty for those;
  the UI must treat missing coordinates as "list this location, skip its
  map pin" rather than erroring. This is a one-time content gap, expected
  to be cleaned up by admin after launch, not a build blocker.

## What gets built

### Backend

- No new tables. Two new `SystemConfig` keys, following the exact
  pattern `homepage_config` already uses:
  - `service_page_config` — hero (title/subtitle/highlight/background
    image URL), the two feature cards (title/description/cta/href/image
    URL — image still a normal upload here, since these are generic
    category tiles, not tied to one product), the FAQ list (array of
    {questionEn/Fr/Zh, answerEn/Fr/Zh}), and per-category manuals/videos
    (keyed by the Category's stable numeric ID, not its slug: array of
    {titleEn/Fr/Zh, descriptionEn/Fr/Zh, pdfUrl, size, updated} and
    {titleEn/Fr/Zh, descriptionEn/Fr/Zh, videoUrl or youtubeId, thumbnail}).
  - `service_locations_config` — the shared list of offices/dealers:
    array of {id, name, type (office/dealer/service), country, city,
    address, phone, email, mapEmbedUrl, lat, lng, workingHours, active,
    showOnHomepage, displayOrder}. `showOnHomepage` defaults true for
    dealer/service types and false for office/HQ types. This single list
    replaces both `offices[]` and `STORES[]`.
- Both ride the existing `PublicCmsController` (cached GET, no auth) and
  `AdminCmsController` (authenticated PUT) — no new controllers needed
  beyond possibly typed DTOs for validation.
- Gallery images: no new storage. The public Products endpoint
  (`GET /api/v1/categories/{slug}` products / existing product listing
  filtered by category) is called from the frontend per tab, at render
  time, to get each category's live product images.

### Admin frontend (`apsonicui`)

- New admin route, e.g. `app/[locale]/admin/(portal)/service-page/`,
  mirroring the existing Home Page editor's shape: a page component +
  section editors under `components/admin/service-page/`:
  - `HeroSectionEditor` (title/subtitle/highlight + `CompactMediaField`
    for the background image) — same component Home Page already uses.
  - `FeatureCardsEditor` (the two cards: text fields + `CompactMediaField`
    per card).
  - `FaqEditor` (add/edit/reorder/delete FAQ items, per-locale fields).
  - `CategoryContentEditor`, one block per existing Category (grouped by
    `parentType`): manuals list (title/description + PDF upload via the
    existing media upload endpoint) and videos list (title/description +
    either a video upload or a YouTube ID field + thumbnail upload).
    Category names/tabs themselves are *not* edited here — they come
    from the real Categories admin already has.
- Separate new admin route for the shared list, e.g.
  `app/[locale]/admin/(portal)/service-page/locations/` (or its own
  top-level `locations` admin page) — a CRUD table/grid for
  offices/dealers (add/edit/delete/reorder), feeding
  `service_locations_config`.
- A `services/service-page-service.ts` (or similar) mirroring
  `services/homepage-service.ts` 1:1 for both config keys.

### Public frontend (`apsonicui`)

- `/services` page: replace `getFeatureCards`, `offices`,
  `getLocalizedFaqs` calls with fetches from `service_page_config` and
  `service_locations_config`.
- `/services/locations`, `/services/parts`: category tabs generated from
  real Categories filtered by `parentType` (`two-wheeler` /
  `three-wheeler` only); manuals/videos per tab from `service_page_config`
  looked up by that Category's numeric ID; gallery images per tab from
  live Products in that category (no static `lib/data/service/*-manuals.ts`
  files left).
- Homepage `ServiceSupport` widget: `useServiceSupport` reads
  `service_locations_config` filtered to `showOnHomepage === true`
  instead of `lib/data/stores.ts`; the Services page "OFFICIAL OFFICES"
  grid reads the same config unfiltered (full list). `Store` and `Office`
  shapes are reconciled into one shared type.
- Caching: same short-revalidate pattern already used for
  `homepage_config` (so admin edits show up within ~1-2 minutes without
  needing a deploy); this is about list/text content, not about image
  duplication, which is solved structurally by referencing live product
  images rather than copying files.

## What's left to the builder

- Exact DTO/validation shape for the two config JSON payloads (follow
  `HomePageConfig`'s existing validation conventions).
- Exact reconciliation of the `Store` and `Office` TypeScript types into
  one shared shape, and updating all current consumers.
- Whether the Offices/Locations admin screen lives under
  `/admin/service-page/locations` or its own top-level `/admin/locations`
  — either is fine; pick based on how the admin nav is organized today.
- Migration/backfill: seeding `service_locations_config` once from the
  current hardcoded `offices[]` + `STORES[]` data (de-duplicated by the
  builder) so the admin doesn't start from an empty list.
- Removing the now-dead static data files
  (`lib/data/contact-page.ts` offices export, `lib/data/stores.ts`,
  `lib/data/service-page.ts`, `lib/data/faq.ts`,
  `lib/data/service-detail-data.ts` and its two manual files) once their
  replacements are live.
