# Feature Cards → Categories Design

## Intent and why

Today a Service Page "Feature Card" (shown as the two big tiles under the Services hero — "Two-Wheelers" and "Tricycles") is four free-typed fields (title, description, button text, a hand-typed link) plus an image. Nothing ties a card to anything real. Separately, two pages exist with their own hardcoded title/hero/colors baked into the page file (`/services/locations`, despite its name, is "Two-Wheeler Support"; `/services/parts` is "Tricycle & ATV"), and each independently pulls in every Category under one hardcoded group (`two-wheeler` or `three-wheeler`), showing them as tabs. A card's `href` happens to point at the right page by convention, with nothing enforcing it. Editing a card's title does nothing to the page it links to, because that title lives in the page file, not the card.

The admin found this confusing ("Feature cards what is this?") and asked for cards to be tied to real Categories, so creating a card means picking a category, and the destination page is predictable from that pick.

## Goals

- A Feature Card is created by picking one real Category (e.g. Street, Off-Road, Scooter, Tricycle) from the same list the Categories admin manages — not by typing a title and a link.
- A card's title and image always match its category — never a second, driftable copy of the same fact.
- The number of cards is no longer capped at 2; the admin can add one per category that should be featured on the Services page.
- Each category gets a details page showing its manuals, videos and product gallery, generated from the category and its content — not from a hardcoded page file.

## Non-goals

- Not touching the Services page hero, FAQ, or the Locations & Dealers admin (office addresses) — unrelated to this.
- Not changing how manuals/videos/gallery content is authored per category (`categoryContent` in the Service Page admin) — only how a card reaches that content.
- Not building a general-purpose "pick any N categories into one bundled page" system — the admin confirmed one category per card.

## Anti-goals

- A redesign that still lets a card's displayed title/image disagree with its destination page — that's the exact bug being fixed.
- Silently breaking the two URLs currently live (`/services/locations`, `/services/parts`) with no redirect — anyone with those bookmarked or indexed by search gets a 404.

## Constraints

- Category data already carries what a card needs to display: `nameEn/Fr/Zh`, `imageUrl`, `slug` (`services/category.ts`). No backend changes needed to read it.
- `categoryContent` (manuals/videos per category) is already keyed by category id (`lib/service-page/category-content.ts`'s `contentFor`) — already 1:1 with a single category, not a bundle. No backend changes needed there either.
- `buildCategoryDataMap` and `ServiceDetailPage` currently assume a *set* of categories shown as tabs; both need to shrink to a single category, which is a simplification, not a growth, of their current responsibility.

## Approaches considered

**A. Card references one Category; title/image always derived from it (recommended).**
Add `categoryId: number` to `ServiceFeatureCard`, selected from a dropdown of live categories in the admin. Drop `titleEn/Fr/Zh`, `image`, and `href` from the card — they're derived from the chosen category. Keep `descriptionEn/Fr/Zh` and `ctaTextEn/Fr/Zh` as the card's own marketing copy, since a Category entity has no concept of "marketing blurb for this tile." Replace the two hardcoded pages with one dynamic route, `/services/[categorySlug]`, built from exactly that one category's data. This is the only approach that makes the title-mismatch bug structurally impossible: there is only one place the title and image come from.

Reference the category by its stable `id`, not its editable `slug`: `CategoryFormModalContent.tsx` lets the admin retype a category's slug on any edit, with no uniqueness/immutability guard, and `categoryContent` already keys off `id` for exactly this reason (see its own doc comment). Keying the card off `slug` instead would recreate the same dangling-reference bug class this redesign exists to remove, except triggered by any future slug edit instead of a one-time migration. The `/services/[categorySlug]` route itself still resolves by slug at request time (that's what makes it a URL), but a card's *stored reference* to its category is the id; the slug used for its link is looked up from the live category each time, so a slug rename relinks automatically instead of orphaning.

**B. Add `categorySlug` alongside the existing free-text fields, purely additive.**
Lowest effort, zero migration, but leaves the title/image free-typed and therefore still driftable from the category it links to — the actual complaint isn't fixed, only data-linking for manuals/videos is improved. Rejected: doesn't address what the admin asked for.

**C. A card can reference several categories, shown as tabs on its page (today's model, admin-controlled instead of hardcoded).**
More flexible, closer to today's behavior. The admin was asked directly and chose one category per card over this, so it's rejected — noted here for the record.

**Picked: A.**

## How it gets made

- **Data shape** (`lib/types/service-page.ts`): `ServiceFeatureCard` becomes `{ id, categoryId, descriptionEn, descriptionFr?, descriptionZh?, ctaTextEn, ctaTextFr?, ctaTextZh? }`. `titleEn/Fr/Zh`, `image`, `imageScale`, `href` are removed.
- **Admin editor** (`components/admin/service-page/FeatureCardsEditor.tsx`): the Title and Image fields become a single Category picker (a `<select>` of active categories, grouped by `parentType` for readability), fed by the same category list the Categories admin already manages. Description and button-text fields stay as free text, same as today. A card for a category that's later deactivated or deleted is flagged inline in the editor (not silently broken) — the admin reassigns or removes it. Picking a category already used by another live card shows an inline warning (not a hard block — the admin may be mid-edit, e.g. about to delete the other card) so two cards don't silently point at the same destination.
- **Public rendering** (`app/[locale]/services/page.tsx`): a card's title/image/slug are resolved from the matching live category (by `categoryId`) at render time, not stored on the card — so renaming a category anywhere immediately renames every card pointing to it, with nothing to keep in sync by hand.
- **Details route**: new `app/[locale]/services/[categorySlug]/page.tsx` replaces both `app/[locale]/services/locations/page.tsx` and `app/[locale]/services/parts/page.tsx`. It fetches one category by slug, its products, and `contentFor(config.categoryContent, category.id)` — the exact job `buildCategoryDataMap` already does per-category today, just for one instead of a filtered list.
- **`ServiceDetailPage`**: simplifies from `data: Record<slug, CategoryData>` plus a category-switching tab bar, down to `data: CategoryData` (singular) — one category, no category-switcher. `ServiceCategoryTabs` (today's category-switching component) is deleted as dead code.
- **"More tabs" on the details page**: with one category per page, there's no more use for a category-switcher, so the opening is there to turn the page's current flat scroll (Manuals section, then Videos section one after another) into content tabs instead — an "Manuals" tab and a "Videos" tab (and room for more later, e.g. a gallery or specs tab) within the one category's page. This is the builder's call on exact tab names/count, built from the same `CategoryData` already in hand (`manuals`, `videos`, `images`) — no new data needed.
- **Old URLs**: `/services/locations` and `/services/parts` get a redirect (Next.js `redirects()` in `next.config`) to their category's new `/services/[slug]` address, so existing links and search results don't 404.
- **Migration of existing config**: the two saved cards (`titleEn: "Two-Wheelers"`, `href: "/services/locations"`, etc.) don't map to any single category — each is really a `parentType` bucket label standing in for a whole group of categories (confirmed: real category names are things like "Underbone", not "Two-Wheelers"), so there's no name match to compute. Given there are only two, the migration simply drops both old-shape cards instead of guessing; the admin re-adds cards through the new category picker post-deploy, which takes under a minute. This avoids silently picking the "wrong" representative category for a bucket that was never one category to begin with.

## Scope confirmed

- The category picker (and therefore the new `/services/[categorySlug]` details route) is limited to `two-wheeler` and `three-wheeler` categories, matching the Services page's existing scope exactly. ATV and `apsonic-pro` categories are excluded — no manuals/videos content needs to be authored for them as part of this work.

## Left to the builder

- Exact category-picker UI in the admin (dropdown vs. searchable list) given how many categories typically exist.
- Exact tab names/count for the details page's "more tabs," and whether "Overview" is worth a tab of its own alongside Manuals/Videos.
- Whether the `/services/[categorySlug]` route also needs its own per-category hero image, or keeps using the category's own `imageUrl` / a shared fallback, matching today's `HERO_IMAGE` fallback behavior.
- The one-time data migration for the two existing cards, and whether it runs as a startup migration, an admin-triggered action, or a manual one-time edit given there are only two cards today.
