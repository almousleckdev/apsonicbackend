# Service Page Admin Control Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the admin fully control the public Services page (hero → FAQ), the shared Offices/Dealers list (feeding both the Services page grid and the homepage "Find Service & Dealers" widget), and the Authorized Care & Spares manuals/videos — with gallery images always read live from real Products, never duplicated.

**Architecture:** Frontend-only (`apsonicui`). No backend code changes: reuse the existing generic `SystemConfig` key→JSON store (`PublicCmsController`/`AdminCmsController`, already serving `homepage_config`) under two new keys, `service_page_config` and `service_locations_config`, with the exact `getX`/`saveX`/`resetToDefault` service pattern `homepage-service.ts` already uses. Admin editors mirror the Home Page editor's shape (shared page state, one Save button, `CompactMediaField` for uploads, `CollapsibleCard` sections). Public pages replace every static `lib/data/*` import with a fetch from these two configs plus the existing `categoryService`/`productService` calls; Authorized Care & Spares tabs come from real Categories, and each tab's gallery is that category's live, active Products — a plain read, never a copy.

**Tech Stack:** Next.js (App Router) + TypeScript, Vitest for unit tests, next-intl for site locales (en/fr/zh), the existing admin-only bilingual (en/zh) `AdminTextContext`/`T` catalog for admin UI chrome.

**Spec:** `docs/superpowers/specs/2026-12-15-service-page-admin-design.md`

## Global Constraints

- No new backend code, controllers, or database migrations — reuse `PublicCmsController`/`AdminCmsController` under config keys `service_page_config` and `service_locations_config` exactly as `homepage_config` is used today.
- Gallery images on `/services/locations` and `/services/parts` are always live reads from the Products API for that category — never a separate upload, never a static file.
- Per-category manuals/videos are keyed by the Category's stable numeric `id` (as a string JSON key), never by slug.
- A `CategoryContentEditor` block is rendered only for Categories whose `parentType` is `two-wheeler` or `three-wheeler`.
- FAQ, manual, and video text fields are English/French/Chinese triplets (`...En`/`...Fr`/`...Zh`), English required, French/Chinese optional with English fallback — matching `HomePageConfig`'s existing convention exactly.
- The homepage "Find Service & Dealers" finder shows only locations where `showOnHomepage` resolves true (default: true for `dealer`/`service` types, false for `office`); the Services page "OFFICIAL OFFICES" grid always shows the full active list, unfiltered.
- All Service Page admin section editors (Hero, Feature Cards, FAQ, Category Content) share one parent page state and one Save button — no section PUTs its own config independently.
- The lightbox backdrop fix (`components/ui/image-lightbox.tsx`) is already shipped; no task in this plan touches that file.

## Review Focus

- A Category with no manuals/videos configured yet (every category, on day one) must render the detail page with those sections simply omitted, not throw on `.map` over `undefined` or show an empty broken block. → Task 6 test.
- A Category with zero active Products must still render its hero/manual thumbnails using a safe fallback image, not a broken `<Image>` src. → Task 6 test.
- A migrated `ServiceLocation` with no `lat`/`lng` (today's office-only entries) must never reach the homepage map/"nearby" flow, where a missing coordinate would crash distance sorting or plot at `(0,0)`. → Task 5 test.
- A blank or missing French/Chinese FAQ, manual, or video field must fall back to the English text on the public page, never render blank. → Task 3 and Task 4 tests.
- A `ServiceLocation` migrated from old data with `showOnHomepage` left unset must resolve to the correct default by its `type` (dealer/service → shown, office → hidden), not silently fall out as `undefined`/falsy. → Task 5 test.

---

## Task 1: Service Page config types & defaults

**Files:**
- Create: `lib/types/service-page.ts`
- Test: `tests/unit/service-page-config.test.ts`

**Interfaces:**
- Produces: `ServiceHeroConfig`, `ServiceFeatureCard`, `ServiceFaqItem`, `ServiceManualItem`, `ServiceVideoItem`, `ServiceCategoryContent { manuals: ServiceManualItem[]; videos: ServiceVideoItem[] }`, `ServiceCategoryContentMap = Record<string, ServiceCategoryContent>`, `ServicePageConfig { hero: ServiceHeroConfig; featureCards: ServiceFeatureCard[]; faqs: ServiceFaqItem[]; categoryContent: ServiceCategoryContentMap }`, and `DEFAULT_SERVICE_PAGE_CONFIG: ServicePageConfig`.

- [ ] **Step 1: Write the failing test**

```ts
import { describe, expect, it } from 'vitest';
import { DEFAULT_SERVICE_PAGE_CONFIG } from '@/lib/types/service-page';

describe('DEFAULT_SERVICE_PAGE_CONFIG', () => {
  it('has a hero, exactly two feature cards, at least one FAQ, and starts with no category content', () => {
    expect(DEFAULT_SERVICE_PAGE_CONFIG.hero.titleEn).toBeTruthy();
    expect(DEFAULT_SERVICE_PAGE_CONFIG.featureCards).toHaveLength(2);
    expect(DEFAULT_SERVICE_PAGE_CONFIG.faqs.length).toBeGreaterThan(0);
    expect(DEFAULT_SERVICE_PAGE_CONFIG.categoryContent).toEqual({});
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `npx vitest run tests/unit/service-page-config.test.ts`
Expected: FAIL with "Cannot find module '@/lib/types/service-page'"

- [ ] **Step 3: Implement the types and `DEFAULT_SERVICE_PAGE_CONFIG` in `lib/types/service-page.ts`**

Every `...En` field is required; `...Fr`/`...Zh` are optional. Fill `hero`, `featureCards`, and `faqs` with today's real copy, carried over verbatim as the EN text (and FR/ZH where the source already has it):
- `hero`: title/subtitle/highlight from `messages/en.json` → `services.heroTitle`/`heroSubtitle`/`heroHighlight` (and the `fr.json`/`zh.json` equivalents), `backgroundImage: "/images/development-history.jpg"`.
- `featureCards`: the two cards from `lib/data/service-page.ts`'s `getFeatureCards` (ids `locations-manuals`/`parts-tricycles`, same images/hrefs, English text as given there, French/Chinese left blank for the admin to fill in since the source only ever had English literals).
- `faqs`: the 7 items from `lib/data/faq.ts`'s `getLocalizedFaqs`, each split into its own `questionEn/Fr/Zh`/`answerEn/Fr/Zh`.
- `categoryContent: {}` — deliberately empty. The old per-category manuals/videos (`lib/data/service/two-wheeler-manuals.ts`, `tricycle-manuals.ts`) are placeholder test data (a dummy PDF, a YouTube ID that is a Rickroll) with no real value to migrate, and their category keys can't be known statically anyway now that keys are real Category ids. The admin fills these in fresh through the new editor (Task 11/12).

- [ ] **Step 4: Run test to verify it passes**

Run: `npx vitest run tests/unit/service-page-config.test.ts`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add lib/types/service-page.ts tests/unit/service-page-config.test.ts
git commit -m "feat(service-page): add ServicePageConfig types and defaults"
```

---

## Task 2: Service Location types & defaults

**Files:**
- Create: `lib/types/service-location.ts`
- Test: `tests/unit/service-location-config.test.ts`

**Interfaces:**
- Produces: `ServiceLocationType = 'office' | 'dealer' | 'service'`, `ServiceLocation { id: string; name: string; type: ServiceLocationType; country: string; city?: string; address: string; phone?: string; email?: string; mapEmbedUrl?: string; lat?: number; lng?: number; workingHours?: string; active: boolean; showOnHomepage?: boolean; displayOrder: number }`, and `DEFAULT_SERVICE_LOCATIONS: ServiceLocation[]`.
- Note: `showOnHomepage` is optional (`undefined` means "use the type default") so Task 5's resolver has something real to test.

- [ ] **Step 1: Write the failing test**

```ts
import { describe, expect, it } from 'vitest';
import { DEFAULT_SERVICE_LOCATIONS } from '@/lib/types/service-location';

describe('DEFAULT_SERVICE_LOCATIONS', () => {
  it('merges today\'s offices and stores with no duplicate ids and every entry addressed', () => {
    const ids = DEFAULT_SERVICE_LOCATIONS.map((l) => l.id);
    expect(new Set(ids).size).toBe(ids.length);
    expect(DEFAULT_SERVICE_LOCATIONS.length).toBeGreaterThanOrEqual(8);
    for (const loc of DEFAULT_SERVICE_LOCATIONS) {
      expect(loc.name).toBeTruthy();
      expect(loc.address).toBeTruthy();
    }
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `npx vitest run tests/unit/service-location-config.test.ts`
Expected: FAIL with "Cannot find module '@/lib/types/service-location'"

- [ ] **Step 3: Implement the types and `DEFAULT_SERVICE_LOCATIONS` in `lib/types/service-location.ts`**

Hand-author the merged list from today's two hardcoded sources:
- The 8 entries in `lib/data/contact-page.ts`'s `offices[]` → `type: 'office'`, `name` derived from `city` (e.g. `"Lomé Office"`) since `Office` has no `name` field, `lat`/`lng` left `undefined` (no coordinates exist for these today), `mapEmbedUrl` carried over, `showOnHomepage: false`.
- The entries in `lib/data/stores.ts`'s `STORES[]` → `type` carried over as-is (`'dealer'` or `'service'`), `lat`/`lng` from `coordinates`, no `mapEmbedUrl`, `showOnHomepage: true`.
- `active: true`, ascending `displayOrder` by the order each is listed above, stable string `id`s (e.g. `"office-togo-lome"`, `"store-1"`).

- [ ] **Step 4: Run test to verify it passes**

Run: `npx vitest run tests/unit/service-location-config.test.ts`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add lib/types/service-location.ts tests/unit/service-location-config.test.ts
git commit -m "feat(service-page): add ServiceLocation types and merged defaults"
```

---

## Task 3: FAQ pure logic helpers

**Files:**
- Create: `lib/service-page/faq.ts`
- Test: `tests/unit/service-page-faq.test.ts`

**Interfaces:**
- Consumes: `ServiceFaqItem` (Task 1).
- Produces: `createEmptyFaq(): ServiceFaqItem`, `addFaq(faqs: ServiceFaqItem[], faq?: ServiceFaqItem): ServiceFaqItem[]`, `removeFaq(faqs: ServiceFaqItem[], id: string): ServiceFaqItem[]`, `moveFaq(faqs: ServiceFaqItem[], id: string, direction: 'up' | 'down'): ServiceFaqItem[]`, `resolveFaq(faq: ServiceFaqItem, locale: string): { question: string; answer: string }`.

- [ ] **Step 1: Write the failing test**

```ts
import { describe, expect, it } from 'vitest';
import { addFaq, createEmptyFaq, moveFaq, removeFaq, resolveFaq } from '@/lib/service-page/faq';
import type { ServiceFaqItem } from '@/lib/types/service-page';

const full: ServiceFaqItem = {
  id: 'a', questionEn: 'EN Q', questionFr: 'FR Q', questionZh: 'ZH Q',
  answerEn: 'EN A', answerFr: 'FR A', answerZh: 'ZH A',
};

describe('resolveFaq', () => {
  it('shows the visitor locale', () => {
    expect(resolveFaq(full, 'fr')).toEqual({ question: 'FR Q', answer: 'FR A' });
  });
  it('falls back to English when a translation is blank or missing', () => {
    const partial = { ...full, questionFr: '  ', answerFr: undefined };
    expect(resolveFaq(partial, 'fr')).toEqual({ question: 'EN Q', answer: 'EN A' });
  });
});

describe('list edits', () => {
  it('adds, removes, and reorders by id', () => {
    const one = addFaq([], createEmptyFaq());
    expect(one).toHaveLength(1);
    const two = addFaq(one, { ...full, id: 'b' });
    expect(moveFaq(two, 'b', 'up').map((f) => f.id)).toEqual(['b', one[0].id]);
    expect(removeFaq(two, 'b').map((f) => f.id)).toEqual([one[0].id]);
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `npx vitest run tests/unit/service-page-faq.test.ts`
Expected: FAIL with "Cannot find module '@/lib/service-page/faq'"

- [ ] **Step 3: Implement `lib/service-page/faq.ts`**

Mirror `lib/homepage/testimonials.ts`'s `resolveTestimonial`/`addTestimonial`/`removeTestimonial`/`moveTestimonial` shape and fallback behavior exactly, for the FAQ fields instead of role/quote.

- [ ] **Step 4: Run test to verify it passes**

Run: `npx vitest run tests/unit/service-page-faq.test.ts`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add lib/service-page/faq.ts tests/unit/service-page-faq.test.ts
git commit -m "feat(service-page): add FAQ list and locale-resolve helpers"
```

---

## Task 4: Category content pure logic helpers

**Files:**
- Create: `lib/service-page/category-content.ts`
- Test: `tests/unit/service-page-category-content.test.ts`

**Interfaces:**
- Consumes: `ServiceCategoryContent`, `ServiceCategoryContentMap`, `ServiceManualItem`, `ServiceVideoItem` (Task 1).
- Produces: `createEmptyManual(): ServiceManualItem`, `createEmptyVideo(): ServiceVideoItem`, `addManual(content: ServiceCategoryContent, manual?: ServiceManualItem): ServiceCategoryContent`, `removeManual(content: ServiceCategoryContent, id: string): ServiceCategoryContent`, `addVideo(content: ServiceCategoryContent, video?: ServiceVideoItem): ServiceCategoryContent`, `removeVideo(content: ServiceCategoryContent, id: string): ServiceCategoryContent`, `resolveManual(manual: ServiceManualItem, locale: string): { title: string; description: string }`, `resolveVideo(video: ServiceVideoItem, locale: string): { title: string; description: string }`, `contentFor(map: ServiceCategoryContentMap, categoryId: number): ServiceCategoryContent` (returns `{ manuals: [], videos: [] }` when absent), `setContentFor(map: ServiceCategoryContentMap, categoryId: number, content: ServiceCategoryContent): ServiceCategoryContentMap`.

- [ ] **Step 1: Write the failing test**

```ts
import { describe, expect, it } from 'vitest';
import { addManual, contentFor, removeManual, resolveManual, setContentFor } from '@/lib/service-page/category-content';
import type { ServiceCategoryContentMap, ServiceManualItem } from '@/lib/types/service-page';

describe('contentFor / setContentFor', () => {
  it('returns empty content for a category with no entry, and keys writes by numeric id as a string', () => {
    const empty: ServiceCategoryContentMap = {};
    expect(contentFor(empty, 42)).toEqual({ manuals: [], videos: [] });
    const updated = setContentFor(empty, 42, { manuals: [], videos: [] });
    expect(Object.keys(updated)).toEqual(['42']);
  });
});

describe('manual edits', () => {
  it('adds and removes by id', () => {
    const withOne = addManual({ manuals: [], videos: [] });
    expect(withOne.manuals).toHaveLength(1);
    expect(removeManual(withOne, withOne.manuals[0].id).manuals).toHaveLength(0);
  });
});

describe('resolveManual', () => {
  it('falls back to English when Chinese is blank', () => {
    const manual: ServiceManualItem = { id: 'm1', titleEn: 'EN', titleZh: '  ', pdfUrl: '/uploads/x.pdf' };
    expect(resolveManual(manual, 'zh')).toEqual({ title: 'EN', description: '' });
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `npx vitest run tests/unit/service-page-category-content.test.ts`
Expected: FAIL with "Cannot find module '@/lib/service-page/category-content'"

- [ ] **Step 3: Implement `lib/service-page/category-content.ts`**

Same fallback-to-English resolve pattern as Task 3. `contentFor`/`setContentFor` key by `String(categoryId)`.

- [ ] **Step 4: Run test to verify it passes**

Run: `npx vitest run tests/unit/service-page-category-content.test.ts`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add lib/service-page/category-content.ts tests/unit/service-page-category-content.test.ts
git commit -m "feat(service-page): add per-category manual/video list helpers"
```

---

## Task 5: Service location pure logic helpers

**Files:**
- Create: `lib/service-location/location.ts`
- Test: `tests/unit/service-location.test.ts`

**Interfaces:**
- Consumes: `ServiceLocation` (Task 2), `Store` (`lib/types/store.ts`, existing).
- Produces: `createEmptyLocation(): ServiceLocation`, `addLocation(locations: ServiceLocation[], location?: ServiceLocation): ServiceLocation[]`, `removeLocation(locations: ServiceLocation[], id: string): ServiceLocation[]`, `moveLocation(locations: ServiceLocation[], id: string, direction: 'up' | 'down'): ServiceLocation[]`, `resolvedShowOnHomepage(location: Pick<ServiceLocation, 'type' | 'showOnHomepage'>): boolean`, `hasCoordinates(location: ServiceLocation): location is ServiceLocation & { lat: number; lng: number }`, `locationsForHomepage(locations: ServiceLocation[]): ServiceLocation[]`, `toStore(location: ServiceLocation & { lat: number; lng: number }): Store`.

- [ ] **Step 1: Write the failing test**

```ts
import { describe, expect, it } from 'vitest';
import { hasCoordinates, locationsForHomepage, resolvedShowOnHomepage, toStore } from '@/lib/service-location/location';
import type { ServiceLocation } from '@/lib/types/service-location';

const base: ServiceLocation = {
  id: '1', name: 'Accra Dealer', type: 'dealer', country: 'Ghana', address: 'Spintex Rd',
  active: true, displayOrder: 0,
};

describe('resolvedShowOnHomepage', () => {
  it('defaults dealer/service to shown and office to hidden when unset', () => {
    expect(resolvedShowOnHomepage({ type: 'dealer', showOnHomepage: undefined })).toBe(true);
    expect(resolvedShowOnHomepage({ type: 'service', showOnHomepage: undefined })).toBe(true);
    expect(resolvedShowOnHomepage({ type: 'office', showOnHomepage: undefined })).toBe(false);
  });
  it('an explicit value always wins over the type default', () => {
    expect(resolvedShowOnHomepage({ type: 'dealer', showOnHomepage: false })).toBe(false);
    expect(resolvedShowOnHomepage({ type: 'office', showOnHomepage: true })).toBe(true);
  });
});

describe('locationsForHomepage', () => {
  it('excludes locations with no coordinates even when flagged for the homepage', () => {
    const noCoords = { ...base, showOnHomepage: true };
    const withCoords = { ...base, id: '2', lat: 5.6, lng: -0.2, showOnHomepage: true };
    expect(locationsForHomepage([noCoords, withCoords]).map((l) => l.id)).toEqual(['2']);
  });
  it('excludes inactive and homepage-hidden locations', () => {
    const inactive = { ...base, id: '3', lat: 1, lng: 1, active: false, showOnHomepage: true };
    const hidden = { ...base, id: '4', lat: 1, lng: 1, showOnHomepage: false };
    expect(locationsForHomepage([inactive, hidden])).toEqual([]);
  });
});

describe('hasCoordinates / toStore', () => {
  it('maps a located ServiceLocation into the Store shape the map/list widgets expect', () => {
    const withCoords = { ...base, lat: 5.6, lng: -0.2 };
    expect(hasCoordinates(withCoords)).toBe(true);
    expect(toStore(withCoords)).toMatchObject({ id: '1', name: 'Accra Dealer', type: 'dealer', coordinates: { lat: 5.6, lng: -0.2 } });
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `npx vitest run tests/unit/service-location.test.ts`
Expected: FAIL with "Cannot find module '@/lib/service-location/location'"

- [ ] **Step 3: Implement `lib/service-location/location.ts`**

`toStore` maps `type: 'office'` to `'service'` (the closest fit in `Store['type']`, which only has `'dealer' | 'service'`). `locationsForHomepage` composes `active && resolvedShowOnHomepage(l) && hasCoordinates(l)`.

- [ ] **Step 4: Run test to verify it passes**

Run: `npx vitest run tests/unit/service-location.test.ts`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add lib/service-location/location.ts tests/unit/service-location.test.ts
git commit -m "feat(service-page): add ServiceLocation list, homepage-filter and Store-mapping helpers"
```

---

## Task 6: Category gallery/content assembly helper

**Files:**
- Create: `lib/service/build-category-data.ts`
- Test: `tests/unit/build-category-data.test.ts`

**Interfaces:**
- Consumes: `CategoryItem` (`services/category.ts`, existing: `{ id, slug, nameEn, nameFr?, nameZh?, parentType, ... }`), `ServiceCategoryContentMap`, `contentFor`/`resolveManual`/`resolveVideo` (Task 4), `ProductListItem` (`services/product.ts`, existing: has `.image`), `CategoryData`/`ManualItem`/`VideoItem` (`lib/data/service-detail-data.ts`, existing: `ManualItem { id; title; description; pdfUrl; imageUrl; size; updated }`, `VideoItem { id; title; description; thumbnail; youtubeId }`, `CategoryData { title; manuals: ManualItem[]; videos: VideoItem[]; images: string[] }`).
- Produces: `buildCategoryDataMap(categories: CategoryItem[], content: ServiceCategoryContentMap, productsByCategorySlug: Record<string, ProductListItem[]>, locale: string, fallbackImage: string): Record<string, CategoryData>`.

- [ ] **Step 1: Write the failing test**

```ts
import { describe, expect, it } from 'vitest';
import { buildCategoryDataMap } from '@/lib/service/build-category-data';
import type { CategoryItem } from '@/services/category';
import type { ServiceCategoryContentMap } from '@/lib/types/service-page';

const categories: CategoryItem[] = [
  { id: 7, slug: 'underbone', nameEn: 'Underbone', nameZh: '弯梁车', parentType: 'two-wheeler', brand: 'apsonic', displayOrder: 0, active: true },
];

describe('buildCategoryDataMap', () => {
  it('keys the result by category slug and resolves the title to the visitor locale', () => {
    const map = buildCategoryDataMap(categories, {}, { underbone: [{ image: '/uploads/a.jpg' } as never] }, 'zh', '/fallback.jpg');
    expect(map.underbone.title).toBe('弯梁车');
    expect(map.underbone.images).toEqual(['/uploads/a.jpg']);
    expect(map.underbone.manuals).toEqual([]);
    expect(map.underbone.videos).toEqual([]);
  });

  it('falls back to the given image when the category has no products, and never divides by zero for manual thumbnails', () => {
    const content: ServiceCategoryContentMap = { '7': { manuals: [{ id: 'm1', titleEn: 'Manual', pdfUrl: '/x.pdf' }], videos: [] } };
    const map = buildCategoryDataMap(categories, content, { underbone: [] }, 'en', '/fallback.jpg');
    expect(map.underbone.images).toEqual([]);
    expect(map.underbone.manuals[0].imageUrl).toBe('/fallback.jpg');
  });

  it('cycles gallery images across manual thumbnails by index when products exist', () => {
    const content: ServiceCategoryContentMap = {
      '7': { manuals: [{ id: 'm1', titleEn: 'A', pdfUrl: '/a.pdf' }, { id: 'm2', titleEn: 'B', pdfUrl: '/b.pdf' }], videos: [] },
    };
    const products = { underbone: [{ image: '/one.jpg' }, { image: '/two.jpg' }] as never };
    const map = buildCategoryDataMap(categories, content, products, 'en', '/fallback.jpg');
    expect(map.underbone.manuals.map((m) => m.imageUrl)).toEqual(['/one.jpg', '/two.jpg']);
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `npx vitest run tests/unit/build-category-data.test.ts`
Expected: FAIL with "Cannot find module '@/lib/service/build-category-data'"

- [ ] **Step 3: Implement `lib/service/build-category-data.ts`**

For each category: `images = (productsByCategorySlug[category.slug] ?? []).map(p => p.image)`; title resolved from `nameEn`/`nameFr`/`nameZh` with the same locale-fallback-to-English rule as Task 3/4; `content = contentFor(categoryContent, category.id)`; `manuals = content.manuals.map((m, idx) => ({ id: m.id, ...resolveManual(m, locale), pdfUrl: m.pdfUrl, imageUrl: images.length ? images[idx % images.length] : fallbackImage, size: m.size ?? '', updated: m.updated ?? '' }))`; `videos = content.videos.map(v => ({ id: v.id, ...resolveVideo(v, locale), thumbnail: v.thumbnail, youtubeId: v.youtubeId }))`.

- [ ] **Step 4: Run test to verify it passes**

Run: `npx vitest run tests/unit/build-category-data.test.ts`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add lib/service/build-category-data.ts tests/unit/build-category-data.test.ts
git commit -m "feat(service-page): assemble per-category detail data from live categories and products"
```

---

## Task 7: Config API service layer

**Files:**
- Create: `services/service-page-service.ts`
- Create: `services/service-location-service.ts`

**Interfaces:**
- Consumes: `apiClient` (`services/api-client.ts`, existing), `ServicePageConfig`/`DEFAULT_SERVICE_PAGE_CONFIG` (Task 1), `ServiceLocation`/`DEFAULT_SERVICE_LOCATIONS` (Task 2).
- Produces: `servicePageService.getServicePageConfig(): Promise<ServicePageConfig>`, `servicePageService.saveServicePageConfig(config: ServicePageConfig): Promise<ServicePageConfig>`, `servicePageService.resetToDefault(): Promise<ServicePageConfig>`; `serviceLocationService.getServiceLocations(): Promise<ServiceLocation[]>`, `serviceLocationService.saveServiceLocations(locations: ServiceLocation[]): Promise<ServiceLocation[]>`, `serviceLocationService.resetToDefault(): Promise<ServiceLocation[]>`.

- [ ] **Step 1: Implement both files**

Copy `services/homepage-service.ts` verbatim, twice: once with `CONFIG_KEY = 'service_page_config'`, `DEFAULT_SERVICE_PAGE_CONFIG`, event `'service-page-config-updated'`; once with `CONFIG_KEY = 'service_locations_config'`, `DEFAULT_SERVICE_LOCATIONS`, event `'service-locations-updated'`. Keep the same `next: { revalidate: 120 }` GET and authenticated PUT shape — no on-demand revalidation call, matching the existing pattern exactly.

- [ ] **Step 2: Verify the project still type-checks**

Run: `npx tsc --noEmit`
Expected: no new errors

- [ ] **Step 3: Commit**

```bash
git add services/service-page-service.ts services/service-location-service.ts
git commit -m "feat(service-page): add config service layer for the two new CMS keys"
```

---

## Task 8: Admin i18n catalog entries & nav wiring

**Files:**
- Create: `lib/i18n/admin/catalog/service-page.ts`
- Modify: `lib/i18n/admin/catalog/index.ts`
- Modify: `lib/i18n/admin/catalog/shell.ts` (the `nav` object)
- Modify: `components/admin/Sidebar.tsx:73-81` (the `menuItems` array)

**Interfaces:**
- Produces: a `servicePage` catalog object (en/zh pairs for every `T id`/`t()` key the next three tasks use: `servicePage.title`, `.subtitle`, `.loading`, `.saved`, `.save`, `.reset`, `.resetTitle`, `.resetText`, `.resetConfirm`, `.saveFailed`, `.resetFailed`, `.hero.*`, `.cards.*`, `.faq.*`, `.categoryContent.*`, `.manuals.*`, `.videos.*`) plus a `serviceLocations` catalog object (`.title`, `.subtitle`, `.add`, `.remove`, `.save`, `.saved`, `.saveFailed`, field labels for every `ServiceLocation` property, `.showOnHomepage`). Both exported and spread into `adminCatalog` in `index.ts`, following `home.ts`'s exact structure (every leaf is a 2-tuple `[English, Chinese]`).
- `shell.nav` gains `servicePage: ['Service Page', '服务页面管理']` and `locations: ['Locations & Dealers', '网点与经销商管理']`.
- `Sidebar.tsx`'s `menuItems` gains `{ href: '/admin/service-page', icon: Wrench, label: 'nav.servicePage' }` and `{ href: '/admin/locations', icon: MapPin, label: 'nav.locations' }` (import `Wrench` and `MapPin` from `lucide-react`), placed after the `home-page` entry.

- [ ] **Step 1: Implement the catalog file and the three edits**

No test: this is a static dictionary plus two array insertions, checked by the type system (any key used by `T`/`t` that is missing here fails the build in later tasks).

- [ ] **Step 2: Verify the project still type-checks**

Run: `npx tsc --noEmit`
Expected: no new errors (the new catalog keys exist even though nothing consumes them yet)

- [ ] **Step 3: Commit**

```bash
git add lib/i18n/admin/catalog/service-page.ts lib/i18n/admin/catalog/index.ts lib/i18n/admin/catalog/shell.ts components/admin/Sidebar.tsx
git commit -m "feat(admin): add Service Page and Locations nav entries and admin-text catalog"
```

---

## Task 9: Admin editors — Hero & Feature Cards

**Files:**
- Create: `components/admin/service-page/HeroSectionEditor.tsx`
- Create: `components/admin/service-page/FeatureCardsEditor.tsx`

**Interfaces:**
- Consumes: `ServiceHeroConfig`, `ServiceFeatureCard` (Task 1), `CompactMediaField` (`components/admin/shared/CompactMediaField.tsx`, existing), `CollapsibleCard` (`components/admin/shared/CollapsibleCard.tsx`, existing), `T`/`useAdminText` (Task 8's new keys).
- Produces: `HeroSectionEditor({ hero: ServiceHeroConfig; onChange: (hero: ServiceHeroConfig) => void })`, `FeatureCardsEditor({ cards: ServiceFeatureCard[]; onChange: (cards: ServiceFeatureCard[]) => void })`.

- [ ] **Step 1: Implement both components**

Mirror `components/admin/homepage/HeroSectionEditor.tsx`'s structure (language-tabbed text inputs, `CompactMediaField` for the background image) for `HeroSectionEditor`, and `components/admin/homepage/FeaturedModelsEditor.tsx`'s list-row structure (fixed two-item list here, no add/remove) for `FeatureCardsEditor`: each card is title/description/CTA text in En/Fr/Zh plus a `CompactMediaField` for its image and a plain `href` input.

- [ ] **Step 2: Verify the project still type-checks**

Run: `npx tsc --noEmit`
Expected: no new errors

- [ ] **Step 3: Commit**

```bash
git add components/admin/service-page/HeroSectionEditor.tsx components/admin/service-page/FeatureCardsEditor.tsx
git commit -m "feat(admin): add Service Page hero and feature card editors"
```

---

## Task 10: Admin editor — FAQ

**Files:**
- Create: `components/admin/service-page/FaqEditor.tsx`

**Interfaces:**
- Consumes: `ServiceFaqItem` (Task 1), `addFaq`/`removeFaq`/`moveFaq`/`createEmptyFaq` (Task 3), `CollapsibleCard` (existing).
- Produces: `FaqEditor({ faqs: ServiceFaqItem[]; onChange: (faqs: ServiceFaqItem[]) => void })`.

- [ ] **Step 1: Implement the component**

Mirror `components/admin/homepage/FeaturedModelsEditor.tsx`'s add/remove list-row pattern, calling Task 3's helpers for every edit instead of inlining `onChange(models.map(...))` logic.

- [ ] **Step 2: Verify the project still type-checks**

Run: `npx tsc --noEmit`
Expected: no new errors

- [ ] **Step 3: Commit**

```bash
git add components/admin/service-page/FaqEditor.tsx
git commit -m "feat(admin): add Service Page FAQ editor"
```

---

## Task 11: Admin editor — Category Content (manuals & videos)

**Files:**
- Create: `components/admin/service-page/CategoryContentEditor.tsx`
- Create: `components/admin/service-page/ManualListEditor.tsx`
- Create: `components/admin/service-page/VideoListEditor.tsx`
- Modify: `lib/i18n/admin/catalog/service-page.ts` (only if an empty-state key is needed — see Step 1)

**Interfaces:**
- Consumes: `ServiceCategoryContentMap` (Task 1), `contentFor`/`setContentFor`/`addManual`/`removeManual`/`addVideo`/`removeVideo` (Task 4), `categoryService.getAdminCategories()` (`services/category.ts`, existing), `CompactMediaField`/`CollapsibleCard` (existing).
- Produces: `CategoryContentEditor({ categoryContent: ServiceCategoryContentMap; onChange: (map: ServiceCategoryContentMap) => void })` — on mount, calls `getAdminCategories()`, filters to `parentType === 'two-wheeler' || parentType === 'three-wheeler'`, and renders one `CollapsibleCard` per category (titled with its `nameEn`), each containing a `ManualListEditor` and a `VideoListEditor` wired to `contentFor(categoryContent, category.id)` / `setContentFor`. `ManualListEditor({ manuals: ServiceManualItem[]; onChange: (manuals: ServiceManualItem[]) => void })` — a `CompactMediaField` (`accept="application/pdf"`) for `pdfUrl`, plus title/description (En/Fr/Zh) and plain `size`/`updated` text inputs per row. `VideoListEditor({ videos: ServiceVideoItem[]; onChange: (videos: ServiceVideoItem[]) => void })` — title/description (En/Fr/Zh), a plain `youtubeId` text input, and a `CompactMediaField` for `thumbnail`.

- [ ] **Step 1: Implement all three components**

Loading state while categories fetch: reuse the `T id="servicePage.loading"` pattern from Task 8/9. If `getAdminCategories()` fails or returns none matching, show `T id="servicePage.categoryContent.none"` (add this key to Task 8's catalog if not already present — a fast follow-up edit to `lib/i18n/admin/catalog/service-page.ts` is fine here since both files are still in this task's own commit).

- [ ] **Step 2: Verify the project still type-checks**

Run: `npx tsc --noEmit`
Expected: no new errors

- [ ] **Step 3: Commit**

```bash
git add components/admin/service-page/CategoryContentEditor.tsx components/admin/service-page/ManualListEditor.tsx components/admin/service-page/VideoListEditor.tsx lib/i18n/admin/catalog/service-page.ts
git commit -m "feat(admin): add per-category manuals/videos editor"
```

---

## Task 12: Admin page — Service Page

**Files:**
- Create: `app/[locale]/admin/(portal)/service-page/page.tsx`

**Interfaces:**
- Consumes: `servicePageService` (Task 7), `DEFAULT_SERVICE_PAGE_CONFIG`/`ServicePageConfig` (Task 1), `HeroSectionEditor`/`FeatureCardsEditor` (Task 9), `FaqEditor` (Task 10), `CategoryContentEditor` (Task 11), `useToast` (existing).

- [ ] **Step 1: Implement the page**

Copy `app/[locale]/admin/(portal)/home-page/page.tsx`'s structure exactly: one `useState<ServicePageConfig>(DEFAULT_SERVICE_PAGE_CONFIG)`, fetch-on-mount via `servicePageService.getServicePageConfig()`, one `<form onSubmit={handleSave}>` wrapping all four editors in order (Hero, Feature Cards, FAQ, Category Content), one Save button calling `saveServicePageConfig(config)`, a Reset button behind the same `ActionModal` confirmation pattern calling `resetToDefault()`. Drop the "Preview" button and modal — there's no equivalent preview component for this page and it isn't requested.

- [ ] **Step 2: Manual verification**

Run: `npm run dev`, open `/admin/service-page` as an admin, edit the hero title, add an FAQ, add a manual to one category, click Save, reload the page, and confirm every edit persisted.

- [ ] **Step 3: Commit**

```bash
git add "app/[locale]/admin/(portal)/service-page/page.tsx"
git commit -m "feat(admin): add the Service Page admin screen"
```

---

## Task 13: Admin page — Locations & Dealers

**Files:**
- Create: `app/[locale]/admin/(portal)/locations/page.tsx`

**Interfaces:**
- Consumes: `serviceLocationService` (Task 7), `DEFAULT_SERVICE_LOCATIONS`/`ServiceLocation` (Task 2), `createEmptyLocation`/`addLocation`/`removeLocation`/`moveLocation` (Task 5), `CompactMediaField` is not needed here (no images on a location); `useToast` (existing).

- [ ] **Step 1: Implement the page**

Same fetch-on-mount / shared-state / one-Save-button shape as Task 12, but the body is a single table/list (not `CollapsibleCard` sections): one row per `ServiceLocation` with inputs for `name`, `type` (a `<select>` of office/dealer/service), `country`, `city`, `address`, `phone`, `email`, `mapEmbedUrl`, `lat`, `lng`, `workingHours`, and two checkboxes, `active` and `showOnHomepage` (tri-state note next to it: "leave unchecked to use the default for this type" — rendered via Task 8's `serviceLocations.showOnHomepageHint` key — since `showOnHomepage` is optional/`undefined`-by-default per Task 2/5). An "Add location" button (`createEmptyLocation`) and a per-row delete button (`removeLocation`).

- [ ] **Step 2: Manual verification**

Run: `npm run dev`, open `/admin/locations`, add a new dealer with coordinates, save, reload, and confirm it persisted and that `showOnHomepage` defaulted as expected for its type.

- [ ] **Step 3: Commit**

```bash
git add "app/[locale]/admin/(portal)/locations/page.tsx"
git commit -m "feat(admin): add the Locations & Dealers admin screen"
```

---

## Task 14: Public Services page

**Files:**
- Modify: `app/[locale]/services/page.tsx`
- Modify/Remove: `lib/data/service-page.ts`, `lib/data/contact-page.ts`, `lib/data/faq.ts` (remove once nothing imports them — see Task 17)

**Interfaces:**
- Consumes: `servicePageService.getServicePageConfig()` (Task 7), `serviceLocationService.getServiceLocations()` (Task 7), `ServicePageConfig`/`ServiceLocation` (Tasks 1–2).

- [ ] **Step 1: Rewrite the page's data loading**

Replace `getFeatureCards(t)` / `offices` / `getLocalizedFaqs(locale)` with `const [config, locations] = await Promise.all([servicePageService.getServicePageConfig(), serviceLocationService.getServiceLocations()])`. Hero section reads `config.hero.title{En,Fr,Zh}` etc. resolved to `locale` (English fallback, same rule as Task 3). Feature cards render `config.featureCards` directly (already resolved per-locale the same way). The "OFFICIAL OFFICES" grid renders every `locations.filter(l => l.active)` entry (full list, unfiltered by `showOnHomepage`, per the Global Constraints). FAQ renders `config.faqs.map(f => resolveFaq(f, locale))`.

- [ ] **Step 2: Manual verification**

Run: `npm run dev`, visit `/services` in all three locales, confirm hero/cards/offices/FAQ render from the admin-edited content saved in Task 12/13 (not the old static files).

- [ ] **Step 3: Commit**

```bash
git add "app/[locale]/services/page.tsx"
git commit -m "feat(services): serve the Services page hero, cards, offices and FAQ from the admin config"
```

---

## Task 15: Public Authorized Care & Spares detail pages

**Files:**
- Modify: `app/[locale]/services/locations/page.tsx`
- Modify: `app/[locale]/services/parts/page.tsx`
- Remove (once unused — see Task 17): `lib/data/service-detail-data.ts`, `lib/data/service/two-wheeler-manuals.ts`, `lib/data/service/tricycle-manuals.ts`

**Interfaces:**
- Consumes: `categoryService.getPublicCategories()` (existing), `productService.getProducts({ category, size: 50 })` (existing), `servicePageService.getServicePageConfig()` (Task 7), `buildCategoryDataMap` (Task 6).

- [ ] **Step 1: Rewrite both pages' data loading**

For `locations/page.tsx`: fetch `getPublicCategories()`, filter to `parentType === 'two-wheeler'`; for `parts/page.tsx`: filter to `parentType === 'three-wheeler'`. For each matching category, fetch `productService.getProducts({ category: category.slug, size: 50 })` (in parallel via `Promise.all`), fetch `servicePageService.getServicePageConfig()` once, then call `buildCategoryDataMap(categories, config.categoryContent, productsByCategorySlug, locale, heroImage)` (the same `heroImage` constant each page already hardcodes) and pass the result as `data` to the existing `<ServiceDetailPage>` — its props (`title`, `data`, `heroImage`, `heroColor`, `accentColor`) and the `ServiceCategoryTabs`/`ServiceDetailPage` components themselves are unchanged.

- [ ] **Step 2: Guard the now-possibly-empty sections**

In `components/service/ServiceDetailPage.tsx`, wrap the existing PDF Manuals block in the same `{currentData.manuals && currentData.manuals.length > 0 && (...)}` guard the Video Tutorials block already uses, so a category with no manuals configured yet renders cleanly instead of an empty heading with no cards.

- [ ] **Step 3: Manual verification**

Run: `npm run dev`, visit `/services/locations` and `/services/parts`, confirm tabs match the real Categories admin, and that a category with no manuals/videos configured shows no broken section (Review Focus item 1), and that its gallery/hero still render using live product images (or the fallback, for a category with no products — Review Focus item 2).

- [ ] **Step 4: Commit**

```bash
git add "app/[locale]/services/locations/page.tsx" "app/[locale]/services/parts/page.tsx" components/service/ServiceDetailPage.tsx
git commit -m "feat(services): drive Authorized Care & Spares tabs from real categories, manuals, and live product images"
```

---

## Task 16: Homepage "Find Service & Dealers" widget

**Files:**
- Modify: `hooks/useServiceSupport.ts`
- Modify: `components/features/service-support.tsx`
- Modify: `app/[locale]/page.tsx`

**Interfaces:**
- Consumes: `serviceLocationService.getServiceLocations()` (Task 7), `locationsForHomepage`/`toStore`/`hasCoordinates` (Task 5), `Store` (existing).
- Produces: `useServiceSupport(stores: Store[])` (was `useServiceSupport()` with a static import) — same return shape as today. `ServiceSupport({ className?: string; initialLocations: ServiceLocation[] })` (was `{ className? }`).

- [ ] **Step 1: Update `useServiceSupport.ts`**

Change the signature to `useServiceSupport(stores: Store[])`, remove `import { STORES, filterStores } from '@/lib/data/stores'` in favor of `filterStores` only (still from `lib/data/stores.ts`'s exported pure function — keep that export; only the `STORES` constant becomes dead) and replace every reference to the module-level `STORES` (in the `filteredStores` memo and in `handleSearchChange`'s store lookup) with the `stores` parameter.

- [ ] **Step 2: Update `service-support.tsx`**

Add `initialLocations: ServiceLocation[]` to `ServiceSupportProps`; compute `const stores = useMemo(() => locationsForHomepage(initialLocations).map(toStore), [initialLocations])` and pass `stores` into `useServiceSupport(stores)`.

- [ ] **Step 3: Update `app/[locale]/page.tsx`**

Add `serviceLocationService.getServiceLocations()` to the existing `Promise.all([...])` alongside `newsService.getNews(...)` and `homepageService.getHomepageConfig()`; pass the result as `<ServiceSupport initialLocations={locations} />`.

- [ ] **Step 4: Manual verification**

Run: `npm run dev`, visit `/`, confirm the "Find Service & Dealers" widget lists the same locations managed at `/admin/locations` that have `showOnHomepage` resolving true and have coordinates, and that a location added there with no coordinates does not appear on the map or crash the "nearby" search.

- [ ] **Step 5: Commit**

```bash
git add hooks/useServiceSupport.ts components/features/service-support.tsx "app/[locale]/page.tsx"
git commit -m "feat(homepage): drive Find Service & Dealers from the shared admin-managed locations list"
```

---

## Task 17: Remove dead static data and verify the full build

**Files:**
- Remove: `lib/data/service-page.ts`, `lib/data/contact-page.ts`, `lib/data/faq.ts`, `lib/data/service-detail-data.ts`, `lib/data/service/two-wheeler-manuals.ts`, `lib/data/service/tricycle-manuals.ts`, `lib/data/stores.ts`'s `STORES` export (keep `filterStores`/`getCountries` if still imported anywhere; otherwise remove the whole file)
- Modify: `lib/types/store.ts` (only if nothing besides the removed files used it; otherwise leave as-is since `Store` is still Task 5/16's output type)

**Interfaces:**
- None — this task only deletes now-unreferenced code and confirms nothing else referenced it.

- [ ] **Step 1: Confirm nothing else imports the files slated for removal**

Run: `grep -rn "lib/data/service-page\|lib/data/contact-page\|lib/data/faq\|lib/data/service-detail-data\|lib/data/service/two-wheeler-manuals\|lib/data/service/tricycle-manuals" app components lib services hooks --include="*.ts" --include="*.tsx"`
Expected: no results outside the files already rewritten in Tasks 14–16 (which should show zero occurrences after those tasks)

- [ ] **Step 2: Delete the confirmed-unreferenced files**

- [ ] **Step 3: Run the full verification suite**

Run: `npx tsc --noEmit && npx vitest run && npm run build`
Expected: all pass, confirming no dangling import and no runtime build error

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "chore(services): remove the static service/office/FAQ data files replaced by the admin config"
```
