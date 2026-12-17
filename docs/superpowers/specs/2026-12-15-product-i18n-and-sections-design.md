# Product Multi-Language & Custom Sections Design

## Intent and why

Every other content type admins manage here — Service Page, Home Page, Locations, Categories, News — is editable in English, French and Chinese, with the public site resolving whichever language a visitor is in (falling back to English when a translation is missing). Products are the one exception: `modelName`, the story section, the aesthetic section, and spec banner copy are all single-language fields. A French or Chinese visitor reading a product page sees the surrounding site in their language and the product description in English.

Separately, every other page (Home, Service, and any custom page under `/admin/pages`) can now have free-form content sections added to it — text and image, galleries, stats, FAQs, and so on — from one shared section library. A product's own detail page cannot: its layout is entirely fixed (hero, key features, story/colors, spec banners, tech specs), so there's no way to add, say, an extra comparison table or a customer-story block to one specific model without a code change.

This design covers both, because they're the same underlying ask: give products the same content tools every other page already has.

## Goals

- A product's `modelName`, story title/description, aesthetic title/subtitle, and each spec banner's title/description can be entered in English, French and Chinese, the same `fieldEn/Fr/Zh` shape used everywhere else in this app, with the same English-fallback rule on the public site.
- A product's detail page can have additional content sections added to it (from the exact same section library `/admin/pages` already offers), appended after its fixed sections.
- Creating or editing a product shows a live preview of the product detail page, fed by the in-progress unsaved form — the same pattern the Home Page admin already uses, not a new mechanism.

## Non-goals

- Not translating `ProductSpec` (the technical spec table: `MAX SPEED`, `95`, `KM/H`) or `ProductReview` (customer-submitted reviews). Spec rows are short technical labels, not marketing copy; reviews are the customer's own words, not the admin's to translate. Both stay as they are.
- Not changing how `/admin/pages` itself works, or building a second, different section-editing experience for products — it reuses the `EmbeddedSectionsEditor` already built for Home Page and Service Page, unchanged.
- Not adding a full draft/publish split for products (the way `/admin/pages` has for standalone pages). A product's `active` flag already serves that purpose; its new section list saves the same way the rest of the product form does.

## Anti-goals

- A product field that silently loses its French or Chinese text on the next save — the backend must actually store all three, not just English, the way a half-finished migration might.
- A new "flavor" of section editing for products that looks or behaves differently from the one just built for Home Page and Service Page — same component, same library, same editing experience.
- A preview that goes stale or requires a save first to be useful — like the Home Page preview, it must reflect exactly what's typed, unsaved.

## Constraints

- Products are a real relational entity (`products` table + `product_colors`, `product_spec_banners`, `product_specs`, `product_reviews` child tables), not a JSON blob in the generic CMS config store the way Service Page/Home Page are. Backend changes here are schema migrations, not just application code.
- The established backend pattern for a translated field, already used by `Category` (`name_en` required, `name_fr`/`name_zh` optional, same column family, same nullability shape), is the one to repeat — not a new translation-table design.
- The established backend pattern for "a free-form list of page-builder sections belongs to this entity" is `CmsPage.draftDocument`, a `jsonb` column holding the serialized document. A product's section list is simpler (no draft/publish split, see Non-goals), so it needs only the `jsonb` column and none of `CmsPage`'s revision/slug-history/preview-token machinery.
- The frontend's `EmbeddedSectionsEditor`, `PageRenderer`, and the whole section-type registry (`SECTION_REGISTRY`, `useSectionTypes`) already exist and are reused as-is; this design adds no new section types.
- `HomePagePreviewModal` is the existing, working precedent for "preview the unsaved form state directly, no saved id or backend round-trip required" — the product preview modal follows the same shape, rendering the real public detail-page components fed by the in-progress `formData`.

## Approaches

There is one sensible way to build each piece here: every one of them has a working precedent already in this exact codebase, built for exactly this kind of problem. Introducing a different pattern for products — a translation table instead of sibling columns, a product-specific section system instead of reusing the page-builder's, a server-rendered preview instead of the client-side modal pattern — would solve the same problem while being the one thing in the app that looks and works differently. The approach for each piece is: do what `Category`, `CmsPage`'s document column, and `HomePagePreviewModal` already do.

## How it gets made

**Backend — multi-language fields:**
- `Product` entity: `model_name_fr`/`model_name_zh` (optional, alongside the existing required `model_name`), `story_title_fr`/`story_title_zh`, `story_description_fr`/`story_description_zh`, `aesthetic_title_fr`/`aesthetic_title_zh`, `aesthetic_subtitle_fr`/`aesthetic_subtitle_zh`.
- `ProductSpecBanner` entity: `title_fr`/`title_zh`, `description_fr`/`description_zh`.
- A Flyway/Liquibase migration (whichever this project uses) adding the new nullable columns — purely additive, no backfill needed, existing rows keep their English text with the new columns empty, exactly like a `Category` row saved before French/Chinese names were added.
- `CreateProductRequest`, `UpdateProductRequest`, `ProductDetailResponse` and the corresponding DTOs for spec banners gain the matching fields; `ProductMapper` wires them through unresolved (raw `Fr`/`Zh` alongside the English value) — **not** resolved server-side the way `CategoryMapper.resolveName` resolves a category name for the public category list. `ProductController.getProductDetail` already accepts a `locale` parameter that `ProductMapper.toDetailResponse` never reads; that stays exactly as unused as it is today. Resolution happens once, frontend-side, in `resolveProductDetail`'s `pick()` call (see below) — the same `ProductDetailResponse`/`toDetailResponse` path is also what `AdminProductController.getProduct` returns to populate the edit form and the preview modal, both of which need the raw triplet to let the admin edit all three languages at once, not just whichever one a locale parameter would have resolved to.
- `ProductListItemResponse` (the admin product list / public catalogue list) keeps showing `model` as the single English string it already is — admin list tables elsewhere in this app (Categories, Pages) also show one canonical identifier rather than resolving per-row, and the public catalogue grid links through to the detail page rather than needing translated names itself. No change to `ProductMapper.toListItemResponse` or its DTO.

**Backend — custom sections:**
- `Product` entity: one new column, `custom_sections`, `jsonb`, nullable, holding a JSON array in the same shape `PageSection[]` already has on the frontend (and the same shape `CmsPage.draftDocument.sections` already has on the backend).
- `CreateProductRequest`/`UpdateProductRequest`/`ProductDetailResponse` carry it as a raw `JsonNode` (or `List<JsonNode>`), the same way `CmsPage` does — no new Java types needed to model a page section, since the backend already has `SectionDefinition`/`FieldDef` et al. for `/admin/pages` and can reuse the same `DocumentValidator`/`SectionRegistry` to validate a product's section list on save, so an invalid section can't be stored for a product any more than it can for a page.

**Frontend — admin form:**
- `ProductFormModalContent.tsx`'s "Basic info" and "Sections" tabs gain `LanguageTabs` (the same `en`/`fr`/`zh` toggle `FeatureCardsEditor`/`FaqEditor`/every other admin editor already uses) around `modelName`, the new story fields from the previous fix, and the aesthetic title/subtitle; `SpecBannerEditor` gains the same toggle around its title/description fields.
- `CreateProductPayload`/`ProductDetailItem` (`services/product.ts`) gain the `Fr`/`Zh` sibling fields and a `customSections: PageSection[]` field, matching the backend DTOs exactly.
- A new "Additional sections" block is added to the product form (a new tab, or appended to the existing "Detail section pictures" tab — left to the builder), using `EmbeddedSectionsEditor` exactly as already wired into Home Page and Service Page: `sections={formData.customSections ?? []}`, `onChange={(customSections) => setFormData({ ...formData, customSections })}`.
- A new `ProductPreviewModal`, modeled line-for-line on `HomePagePreviewModal`: renders `ProductHero`, `ProductKeyFeatures`, `ProductStorySplit`, `ProductSpecBanner` (mapped over `specBanners`), `ProductTechSpecs`, and the new custom sections via `PageRenderer`, all fed directly from the in-progress `formData` — no save, no backend call, no iframe.

**Frontend — public site:**
- `app/[locale]/products/[id]/page.tsx`'s `resolveProductDetail` resolves `modelName`/story/aesthetic/spec-banner text through the same English-fallback `pick()` pattern already used on the Services page and FAQ, instead of always reading the English field.
- The product detail page renders `customSections` via `PageRenderer` after the existing fixed sections, the same way Home Page and Service Page do it now.

## Scope confirmed

- Translated: `modelName`, story title/description, aesthetic title/subtitle, spec banner title/description.
- Not translated: spec table rows, customer reviews (see Non-goals).
- "Create new sections" and "same preview as other" both mean: reuse the exact existing components (`EmbeddedSectionsEditor`, `HomePagePreviewModal`'s pattern) — no new editing or preview mechanism.

## Left to the builder

- Exact tab placement for the new language toggle and the "Additional sections" block within `ProductFormModalContent.tsx`'s existing 4 tabs (or a 5th tab).
- Whether the migration backfills `model_name_fr`/`model_name_zh` with the English value or leaves them empty (existing `Category` rows were left empty when French/Chinese names were added after the fact — matching that is the default call unless the builder finds a reason not to).
- Exact validation reuse for a product's `custom_sections` column (calling the existing `DocumentValidator` directly vs. a thin wrapper) — an implementation detail, not a design decision.
