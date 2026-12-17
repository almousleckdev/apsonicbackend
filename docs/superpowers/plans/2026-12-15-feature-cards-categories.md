# Feature Cards → Categories Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the Service Page's free-typed Feature Cards (title/image/href) with cards that reference a real Category, so a card's title/image can never drift from the page it links to, and replace the two hardcoded `/services/locations` and `/services/parts` pages with one dynamic `/services/[categorySlug]` route built from the card's chosen category.

**Architecture:** `ServiceFeatureCard` stores a `categoryId` instead of title/image/href; everything else about the card (title, image, link) is resolved from the live category at render time, both in the admin editor and on the public Services page. The two hardcoded detail pages are replaced by one dynamic route that fetches one category by slug and reuses the existing `buildCategoryDataMap` builder with a single-element category array. `ServiceDetailPage` drops its category-switching tab bar (no longer needed with one category per page) and gains content tabs (Manuals / Videos) instead.

**Tech Stack:** Next.js App Router, TypeScript, Vitest, existing `categoryService`/`servicePageService` service layer.

**Spec:** `docs/superpowers/specs/2026-12-15-feature-cards-categories-design.md`

## Global Constraints

- A card references its category by stable numeric `id`, never by `slug` — `CategoryFormModalContent.tsx` lets the admin retype a slug with no uniqueness/immutability guard, and keying off it would recreate a dangling-reference bug.
- The category picker (admin editor and public resolution) is limited to categories whose `parentType` is `'two-wheeler'` or `'three-wheeler'` — matches today's Services page scope exactly; ATV and `apsonic-pro` are out of scope.
- `categoryContent` (manuals/videos per category) is already keyed by category `id` (`lib/service-page/category-content.ts`'s `contentFor`) — no backend or storage-shape change needed there.
- Old-shape stored cards (the two seeded ones, with `titleEn`/`image`/`href`, no `categoryId`) are dropped on read, not migrated — they were bucket labels standing in for a whole group of categories, not single categories, so there is no correct single category to map them to. The admin re-adds equivalent cards through the new picker after this ships.
- `/services/locations` and `/services/parts` redirect (HTTP 308, permanent) to `/services` so existing links/bookmarks/search results never 404, across all three locales (`en` unprefixed, `fr`/`zh` prefixed, per `proxy.ts`'s `localePrefix: 'as-needed'`).

## Review Focus

- A card whose category was later deactivated or deleted must not crash the public Services page or link to a dead destination — it's silently dropped from the rendered list (Task 4).
- Old-shape stored config (no `categoryId` on a card) must not crash the config loader or render a broken card — it's filtered out on read (Task 2).
- A category with no manuals and no videos configured yet (freshly created, nothing authored) must still render a calm details page, not an error or two empty tab panels (Task 5).
- A card's title must resolve to the visitor's locale (en/fr/zh) from the category's `nameEn/Fr/Zh`, with the same English-fallback rule every other admin-edited field in this app already uses (Task 4).
- Two cards pointing at the same category is flagged to the admin inline, not silently allowed to produce two tiles linking to the same page (Task 1, Task 3).

---

### Task 1: Feature Card data shape and pure list helpers

**Files:**
- Modify: `lib/types/service-page.ts`
- Create: `lib/service-page/feature-cards.ts`
- Test: `tests/unit/feature-cards.test.ts`

**Interfaces:**
- Produces: `ServiceFeatureCard { id: string; categoryId: number; descriptionEn: string; descriptionFr?: string; descriptionZh?: string; ctaTextEn: string; ctaTextFr?: string; ctaTextZh?: string }` (replaces the old shape — `titleEn/Fr/Zh`, `image`, `imageScale`, `href` are removed).
- Produces: `createEmptyCard(categoryId: number): ServiceFeatureCard`, `addCard(cards: ServiceFeatureCard[], card?: ServiceFeatureCard): ServiceFeatureCard[]`, `removeCard(cards: ServiceFeatureCard[], id: string): ServiceFeatureCard[]`, `moveCard(cards: ServiceFeatureCard[], id: string, direction: 'up' | 'down'): ServiceFeatureCard[]`, `duplicateCategoryIds(cards: ServiceFeatureCard[]): Set<number>` (ids used by more than one card).
- Consumed by: Task 3 (admin editor), Task 4 (public resolution needs the new field names).

- [ ] **Step 1: Write the failing tests**

```ts
// tests/unit/feature-cards.test.ts
import { describe, expect, it } from 'vitest';
import { addCard, createEmptyCard, duplicateCategoryIds, moveCard, removeCard } from '@/lib/service-page/feature-cards';

describe('createEmptyCard', () => {
  it('seeds the given category id with empty copy fields', () => {
    const card = createEmptyCard(7);
    expect(card.categoryId).toBe(7);
    expect(card.descriptionEn).toBe('');
    expect(card.ctaTextEn).toBe('');
    expect(card.id).toBeTruthy();
  });
});

describe('addCard / removeCard / moveCard', () => {
  it('appends, removes by id, and swaps adjacent cards', () => {
    const a = createEmptyCard(1);
    const b = createEmptyCard(2);
    const added = addCard([a], b);
    expect(added).toEqual([a, b]);
    expect(removeCard(added, a.id)).toEqual([b]);
    expect(moveCard(added, b.id, 'up').map((c) => c.id)).toEqual([b.id, a.id]);
    expect(moveCard(added, a.id, 'up')).toBe(added); // already first: no-op, same reference
  });
});

describe('duplicateCategoryIds', () => {
  it('reports ids used by more than one card, and nothing when all are unique', () => {
    const cards = [createEmptyCard(1), createEmptyCard(2), createEmptyCard(1)];
    expect(duplicateCategoryIds(cards)).toEqual(new Set([1]));
    expect(duplicateCategoryIds([createEmptyCard(1), createEmptyCard(2)])).toEqual(new Set());
  });
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npx vitest run tests/unit/feature-cards.test.ts`
Expected: FAIL — `Cannot find module '@/lib/service-page/feature-cards'`

- [ ] **Step 3: Update `ServiceFeatureCard` and `DEFAULT_SERVICE_PAGE_CONFIG` in `lib/types/service-page.ts`**

Replace the `ServiceFeatureCard` interface with the shape in Interfaces above. Set `DEFAULT_SERVICE_PAGE_CONFIG.featureCards` to `[]` — a default card can't safely reference a `categoryId` that may not exist in a given backend's data, so the clean default is no cards; the admin adds them once real categories exist.

- [ ] **Step 4: Implement `lib/service-page/feature-cards.ts`**

Mirror `lib/service-location/location.ts`'s shape exactly (same `newId()` helper, same style). `moveCard` returns the same array reference when the swap is a no-op (first card moving up, last moving down), matching `moveLocation`'s existing behavior.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `npx vitest run tests/unit/feature-cards.test.ts`
Expected: PASS (3 tests)

- [ ] **Step 6: Commit**

```bash
git add lib/types/service-page.ts lib/service-page/feature-cards.ts tests/unit/feature-cards.test.ts
git commit -m "feat(service-page): give Feature Cards a category-id shape with pure list helpers"
```

---

### Task 2: Drop old-shape cards when reading stored config

**Files:**
- Modify: `services/service-page-service.ts`
- Test: `tests/unit/service-page-service-feature-cards-migration.test.ts`

**Interfaces:**
- Consumes: Task 1's `ServiceFeatureCard` shape (a valid card has `typeof categoryId === 'number'`).
- Produces: nothing new exported — `getServicePageConfig`/`getServicePageConfigStrict` silently drop any `featureCards` entry without a numeric `categoryId`, so old seeded data (and any other malformed entry) never reaches a renderer expecting the new shape.

- [ ] **Step 1: Write the failing tests**

```ts
// tests/unit/service-page-service-feature-cards-migration.test.ts
// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

function stubFetch(configValue: unknown) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (url: string) => {
      if (url.includes('/cms/config/')) {
        return new Response(JSON.stringify({ success: true, data: { configValue: JSON.stringify(configValue) } }), { status: 200 });
      }
      return new Response(JSON.stringify({ message: 'not found' }), { status: 404 });
    }),
  );
}

async function loadService() {
  vi.resetModules();
  return import('@/services/service-page-service');
}

describe('servicePageService.getServicePageConfig — feature card migration', () => {
  beforeEach(() => {
    vi.spyOn(console, 'error').mockImplementation(() => {});
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('drops old-shape cards that have no categoryId', async () => {
    stubFetch({ featureCards: [{ id: 'old', titleEn: 'Two-Wheelers', image: '/x.png', href: '/services/locations' }] });
    const { servicePageService } = await loadService();
    const config = await servicePageService.getServicePageConfig();
    expect(config.featureCards).toEqual([]);
  });

  it('keeps cards that already have a numeric categoryId', async () => {
    const card = { id: 'new', categoryId: 7, descriptionEn: 'd', ctaTextEn: 'View' };
    stubFetch({ featureCards: [card] });
    const { servicePageService } = await loadService();
    const config = await servicePageService.getServicePageConfig();
    expect(config.featureCards).toEqual([card]);
  });
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npx vitest run tests/unit/service-page-service-feature-cards-migration.test.ts`
Expected: FAIL — the first test gets back the old-shape card unchanged (nothing filters it yet).

- [ ] **Step 3: Filter `featureCards` in both getters**

In `getServicePageConfig` and `getServicePageConfigStrict`, after building the merged config object, replace its `featureCards` with `merged.featureCards.filter((c) => typeof c.categoryId === 'number')`. Keep this as one small shared step (e.g. a local `dropInvalidCards` helper in the same file) rather than duplicating the filter inline twice.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `npx vitest run tests/unit/service-page-service-feature-cards-migration.test.ts`
Expected: PASS (2 tests)

- [ ] **Step 5: Commit**

```bash
git add services/service-page-service.ts tests/unit/service-page-service-feature-cards-migration.test.ts
git commit -m "fix(service-page): drop old-shape feature cards instead of surfacing broken data"
```

---

### Task 3: Admin Feature Cards editor — category picker

**Files:**
- Modify: `components/admin/service-page/FeatureCardsEditor.tsx`
- Modify: `lib/i18n/admin/catalog/service-page.ts` (new/changed catalog keys for the picker and warnings)

**Interfaces:**
- Consumes: Task 1's `createEmptyCard`, `addCard`, `removeCard`, `moveCard`, `duplicateCategoryIds`; `categoryService.getAdminCategories()` (`services/category.ts`, already exists — returns active and inactive categories, needed so a card pointing at a now-inactive category can still show *which* category it is instead of a blank picker).
- Produces: nothing new exported — this is a leaf UI component, already covered by Task 1's helper tests for its list logic.

- [ ] **Step 1: Fetch categories and build the picker**

On mount, call `categoryService.getAdminCategories()`, filter to `c.parentType === 'two-wheeler' || c.parentType === 'three-wheeler'`, and keep the full list (including inactive) so a stale reference can still be identified by name. Build a `<select>` per card, grouped with `<optgroup>` by `parentType`, labelled by the category's name in the admin's current display language (reuse the same locale-pick pattern `FeatureCardsEditor` already uses for its own text fields).

- [ ] **Step 2: Replace the Title/Image fields with the picker; keep Description/CTA fields**

Remove the `title` entry from `TEXT_FIELDS` and the `CompactMediaField` for `image`. Add the category `<select>` in their place, wired to `updateCard(card.id, 'categoryId', Number(e.target.value))`. `description` and `ctaText` keep their existing localized text-field treatment unchanged.

- [ ] **Step 3: Add Add/Remove/Move controls using Task 1's helpers**

Mirror the Locations admin's pattern (`ArrowUp`/`ArrowDown`/`Trash2`/`Plus` buttons calling `moveCard`/`removeCard`/`addCard`). `addCard` needs a `categoryId` to seed — default to the first category in the filtered list not already used by another card (via `duplicateCategoryIds`/a simple "first unused" scan), or the first category overall if all are already used.

- [ ] **Step 4: Inline warnings**

- If a card's `categoryId` doesn't match any category in the fetched list (deleted) or matches one with `active: false`, show an inline warning line under that card (new catalog key, e.g. `servicePage.cards.categoryMissing`) — the admin reassigns or removes it.
- If `duplicateCategoryIds(cards)` contains a card's `categoryId`, show a second inline warning (new catalog key, e.g. `servicePage.cards.categoryDuplicate`) — not a hard block, just a flag.

- [ ] **Step 5: Add the new catalog keys**

In `lib/i18n/admin/catalog/service-page.ts`, under `servicePage.cards`: add `category: [...]` (picker label), `categoryMissing: [...]`, `categoryDuplicate: [...]`. Remove the now-unused `href`, `titleEn/Fr/Zh` entries (`image` entry, if present under `cards`, is also unused now — check before removing, since `CompactMediaField`'s own label may have come from a different key).

- [ ] **Step 6: Run the full suite and type-check**

Run: `npx vitest run && npx tsc --noEmit`
Expected: PASS, 0 type errors — Task 1's tests (already covering the list logic this component calls) stay green, nothing else references the removed catalog keys or card fields (verify with `grep -rn "servicePage.cards.href\|servicePage.cards.titleEn" --include="*.tsx" --include="*.ts" .` returning nothing outside this file before removing).

- [ ] **Step 7: Commit**

```bash
git add components/admin/service-page/FeatureCardsEditor.tsx lib/i18n/admin/catalog/service-page.ts
git commit -m "feat(admin): replace Feature Card title/image fields with a category picker"
```

---

### Task 4: Resolve Feature Cards from live categories on the public Services page

**Files:**
- Modify: `app/[locale]/services/page.tsx`
- Modify: `lib/service-page/feature-cards.ts` (adds the pure resolver, same file as Task 1)
- Test: `tests/unit/feature-cards.test.ts` (extends Task 1's file)

**Interfaces:**
- Consumes: `CategoryItem` (`services/category.ts`), Task 1's `ServiceFeatureCard`.
- Produces: `resolveFeatureCards(cards: ServiceFeatureCard[], categories: CategoryItem[], locale: string): { id: string; title: string; description: string; ctaText: string; image: string; href: string }[]` — drops any card whose `categoryId` has no matching **active** category in the list; title resolves via the same English-fallback `pick()` rule `app/[locale]/services/page.tsx` already uses for every other field, reading `category.nameEn/Fr/Zh`.

- [ ] **Step 1: Write the failing test (appended to `tests/unit/feature-cards.test.ts`)**

```ts
import { resolveFeatureCards } from '@/lib/service-page/feature-cards';
import type { CategoryItem } from '@/services/category';

describe('resolveFeatureCards', () => {
  const categories: CategoryItem[] = [
    { id: 7, slug: 'underbone', nameEn: 'Underbone', nameZh: '弯梁车', imageUrl: '/u.png', parentType: 'two-wheeler', brand: 'apsonic', displayOrder: 0, active: true },
    { id: 9, slug: 'retired', nameEn: 'Retired', parentType: 'two-wheeler', brand: 'apsonic', displayOrder: 1, active: false },
  ];

  it('resolves title/image/href from the matching category, in the visitor locale', () => {
    const card = { id: 'c1', categoryId: 7, descriptionEn: 'd', ctaTextEn: 'View' } as const;
    const [resolved] = resolveFeatureCards([card as never], categories, 'zh');
    expect(resolved).toEqual({ id: 'c1', title: '弯梁车', description: 'd', ctaText: 'View', image: '/u.png', href: '/services/underbone' });
  });

  it('drops a card whose category is missing or inactive', () => {
    const missing = { id: 'c2', categoryId: 999, descriptionEn: 'd', ctaTextEn: 'View' } as const;
    const inactive = { id: 'c3', categoryId: 9, descriptionEn: 'd', ctaTextEn: 'View' } as const;
    expect(resolveFeatureCards([missing, inactive] as never, categories, 'en')).toEqual([]);
  });
});
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `npx vitest run tests/unit/feature-cards.test.ts`
Expected: FAIL — `resolveFeatureCards` is not exported.

- [ ] **Step 3: Implement `resolveFeatureCards`**

Build a `Map<number, CategoryItem>` from `categories.filter((c) => c.active)`, then map `cards`, dropping any whose `categoryId` isn't in the map. Reuse the same `pick()` English-fallback logic that already exists inline in `app/[locale]/services/page.tsx` (move it into this shared file if that keeps both call sites honest, or duplicate the three-line function — match whichever this codebase already does for `lib/service-page/faq.ts` vs. the page's own `pick()`; check before choosing).

- [ ] **Step 4: Run the test to verify it passes**

Run: `npx vitest run tests/unit/feature-cards.test.ts`
Expected: PASS (5 tests total in the file)

- [ ] **Step 5: Wire it into the page**

In `app/[locale]/services/page.tsx`, fetch `categoryService.getPublicCategories()` alongside the existing `Promise.all`, and replace the inline `cards = config.featureCards.map(...)` block with `resolveFeatureCards(config.featureCards, categories, locale)`.

- [ ] **Step 6: Run the full suite and type-check**

Run: `npx vitest run && npx tsc --noEmit`
Expected: PASS, 0 type errors

- [ ] **Step 7: Commit**

```bash
git add app/\[locale\]/services/page.tsx lib/service-page/feature-cards.ts tests/unit/feature-cards.test.ts
git commit -m "feat(services): resolve Feature Cards' title, image and link from the live category"
```

---

### Task 5: Simplify ServiceDetailPage to one category, with content tabs

**Files:**
- Modify: `components/service/ServiceDetailPage.tsx`
- Delete: `components/service/ServiceCategoryTabs.tsx`
- Modify (rewrite): `tests/unit/service-detail-page-ssr.test.ts`

**Interfaces:**
- Consumes: `CategoryData` (`lib/service/build-category-data.ts`, unchanged).
- Produces: `ServiceDetailPageProps { title: string; data: CategoryData | null; heroImage: string; heroColor?: string; accentColor?: string }` (was `data: Record<string, CategoryData>`) — consumed by Task 6's new route.

- [ ] **Step 1: Write the failing tests (rewrite `tests/unit/service-detail-page-ssr.test.ts`)**

```ts
// Keep the existing file's imports, mocks and messages object as they are; replace the render helper and specs below.
const render = (data: import('@/lib/service/build-category-data').CategoryData | null) =>
  renderToString(
    React.createElement(
      Provider,
      { locale: 'en', messages },
      React.createElement(ServiceDetailPage, { title: 'Underbone', data, heroImage: '/fallback.png' }),
    ),
  );

describe('ServiceDetailPage on the server', () => {
  it('renders an empty state instead of throwing when there is no category data', () => {
    expect(() => render(null)).not.toThrow();
    expect(render(null)).toContain('No categories are available');
  });

  it('renders a calm page (no crash) when the category has neither manuals nor videos', () => {
    const data = { title: 'Underbone', manuals: [], videos: [], images: [] };
    expect(() => render(data)).not.toThrow();
  });

  it('shows manual cards on the Manuals tab by default when manuals exist', () => {
    const data = {
      title: 'Underbone',
      manuals: [{ id: 'm1', title: 'Underbone Manual', description: '', pdfUrl: '/a.pdf', imageUrl: '/p1.png', size: '', updated: '' }],
      videos: [],
      images: ['/p1.png'],
    };
    expect(render(data)).toContain('Underbone Manual');
  });

  it('shows the Videos tab content by default when there are videos but no manuals', () => {
    const data = {
      title: 'Underbone',
      manuals: [],
      videos: [{ id: 'v1', title: 'Install Guide', description: '', thumbnail: '/t.png', youtubeId: 'abc123' }],
      images: [],
    };
    expect(render(data)).toContain('Install Guide');
  });
});
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `npx vitest run tests/unit/service-detail-page-ssr.test.ts`
Expected: FAIL — current props require `data: Record<string, CategoryData>`, not `CategoryData | null`.

- [ ] **Step 3: Rewrite `ServiceDetailPage`**

- Change the props type as in Interfaces. Drop `categories`/`selectedCategory` state and the `ServiceCategoryTabs` import/usage entirely.
- `data === null` (or has no manuals and no videos — treat both the same) renders the existing `noCategories` empty state unchanged.
- Add local `const [tab, setTab] = useState<'manuals' | 'videos'>(data?.manuals.length ? 'manuals' : 'videos')`. Render a small content-type tab bar (reuse `ServiceCategoryTabs`'s visual style inline here, or keep it as a generic two-item tab bar — builder's call) with "Manuals" / "Videos" entries, each only shown if that section has content; if only one of the two has content, skip the tab bar entirely and just show that section (matches today's behavior of only rendering a section when it has items).
- The rest of the hero/manuals-grid/videos-grid JSX stays as it is today, just reading `data` directly instead of `data[selectedCategory]`.

- [ ] **Step 4: Delete `components/service/ServiceCategoryTabs.tsx`**

Confirmed single consumer (this file) earlier; deleting is safe.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `npx vitest run tests/unit/service-detail-page-ssr.test.ts`
Expected: PASS (4 tests)

- [ ] **Step 6: Run the full suite and type-check**

Run: `npx vitest run && npx tsc --noEmit`
Expected: PASS, 0 type errors (confirms no other file still imports `ServiceCategoryTabs` or the old `data` shape)

- [ ] **Step 7: Commit**

```bash
git add components/service/ServiceDetailPage.tsx tests/unit/service-detail-page-ssr.test.ts
git rm components/service/ServiceCategoryTabs.tsx
git commit -m "refactor(services): simplify ServiceDetailPage to one category with Manuals/Videos tabs"
```

---

### Task 6: New `/services/[categorySlug]` route, redirects, remove old pages

**Files:**
- Create: `app/[locale]/services/[categorySlug]/page.tsx`
- Delete: `app/[locale]/services/locations/page.tsx`
- Delete: `app/[locale]/services/parts/page.tsx`
- Modify: `next.config.ts`
- Test: `tests/unit/feature-cards.test.ts` (one more case, for the scope guard)

**Interfaces:**
- Consumes: Task 5's `ServiceDetailPage` (singular `data` prop), `buildCategoryDataMap` (unchanged, called with a one-element array), `categoryService.getCategory`, `productService.getProducts`, `servicePageService.getServicePageConfig`.
- Produces: `isServiceCategory(category: Pick<CategoryItem, 'active' | 'parentType'>): boolean` in `lib/service-page/feature-cards.ts` — true only for an active category whose `parentType` is `'two-wheeler'` or `'three-wheeler'`; the route calls `notFound()` when this is false.

- [ ] **Step 1: Write the failing test (appended to `tests/unit/feature-cards.test.ts`)**

```ts
import { isServiceCategory } from '@/lib/service-page/feature-cards';

describe('isServiceCategory', () => {
  it('accepts an active two-wheeler or three-wheeler category, rejects everything else', () => {
    expect(isServiceCategory({ active: true, parentType: 'two-wheeler' })).toBe(true);
    expect(isServiceCategory({ active: true, parentType: 'three-wheeler' })).toBe(true);
    expect(isServiceCategory({ active: false, parentType: 'two-wheeler' })).toBe(false);
    expect(isServiceCategory({ active: true, parentType: 'atv' })).toBe(false);
    expect(isServiceCategory({ active: true, parentType: undefined })).toBe(false);
  });
});
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `npx vitest run tests/unit/feature-cards.test.ts`
Expected: FAIL — `isServiceCategory` is not exported.

- [ ] **Step 3: Implement `isServiceCategory` and run the test to verify it passes**

Run: `npx vitest run tests/unit/feature-cards.test.ts`
Expected: PASS (6 tests total in the file)

- [ ] **Step 4: Write `app/[locale]/services/[categorySlug]/page.tsx`**

Pattern after `app/[locale]/news/[id]/page.tsx` for `notFound()` use and after `app/[locale]/services/parts/page.tsx` (being deleted) for the data-fetching shape:

```tsx
interface Props { params: Promise<{ locale: string; categorySlug: string }> }

export default async function ServiceCategoryPage({ params }: Props) {
  const { locale, categorySlug } = await params;
  const category = await categoryService.getCategory(categorySlug).catch(() => null);
  if (!category || !isServiceCategory(category)) notFound();

  const [config, products] = await Promise.all([
    servicePageService.getServicePageConfig(),
    productService.getProducts({ category: category.slug, size: 50 }),
  ]);

  const fallbackImage = category.imageUrl || HERO_IMAGE; // same constant `parts/page.tsx` used today
  const map = buildCategoryDataMap([category], config.categoryContent, { [category.slug]: products }, locale, fallbackImage);
  const data = map[category.slug] ?? null;

  return (
    <ServiceDetailPage
      title={data?.title ?? category.nameEn ?? category.slug}
      data={data}
      heroImage={fallbackImage}
      heroColor="#09090b"
      accentColor="#1fa84f"
    />
  );
}
```

Add `generateMetadata` matching the pattern in the deleted pages (title from the category's resolved name instead of a hardcoded string).

- [ ] **Step 5: Add redirects to `next.config.ts`**

```ts
async redirects() {
  return [
    { source: '/services/locations', destination: '/services', permanent: true },
    { source: '/:locale(fr|zh)/services/locations', destination: '/:locale/services', permanent: true },
    { source: '/services/parts', destination: '/services', permanent: true },
    { source: '/:locale(fr|zh)/services/parts', destination: '/:locale/services', permanent: true },
  ];
},
```

- [ ] **Step 6: Delete the two old page files**

`app/[locale]/services/locations/page.tsx`, `app/[locale]/services/parts/page.tsx`.

- [ ] **Step 7: Run the full suite and type-check**

Run: `npx vitest run && npx tsc --noEmit`
Expected: PASS, 0 type errors

- [ ] **Step 8: Manual verification (dev server)**

No existing test harness renders a full Next.js server route in this repo (the deleted pages were never unit tested either — same category of risk). Start the dev server, and check by hand:
- `/services/locations` and `/services/parts` redirect to `/services` (and the `fr`/`zh`-prefixed equivalents).
- In the admin, add a Feature Card pointing at a real category; save; confirm the Services page card shows that category's name/image and links to `/services/<that-slug>`.
- Visit `/services/<that-slug>` directly: hero, Manuals/Videos tabs (or single section) render; an unknown slug 404s.

- [ ] **Step 9: Commit**

```bash
git add app/\[locale\]/services/\[categorySlug\]/page.tsx next.config.ts lib/service-page/feature-cards.ts tests/unit/feature-cards.test.ts
git rm app/\[locale\]/services/locations/page.tsx app/\[locale\]/services/parts/page.tsx
git commit -m "feat(services): serve category detail pages from one dynamic route, redirect the old URLs"
```
