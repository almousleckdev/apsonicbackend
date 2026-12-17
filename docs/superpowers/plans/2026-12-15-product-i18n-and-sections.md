# Product Multi-Language & Custom Sections Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give products the same French/Chinese editing and the same free-form content sections every other admin-managed page already has, plus a live preview in the product form matching the Home Page admin's.

**Architecture:** Two repositories. The backend (`apsonicbackend`, root `/Users/mac/Desktop/webdevelopment/project`) adds nullable `_fr`/`_zh` sibling columns to `products` and `product_spec_banners` (the exact pattern `categories` already uses) and one `custom_sections` jsonb column on `products` (the exact pattern `cms_pages.draft_document` already uses), validated at save time with the existing page-builder `DocumentValidator`. The frontend (`apsonicui`, this worktree) adds language tabs to the product admin form, resolves the new fields on the public product page with the same English-fallback rule used everywhere else, reuses `EmbeddedSectionsEditor`/`PageRenderer` unchanged for the new sections, and adds a `ProductPreviewModal` copied from `HomePagePreviewModal`'s pattern.

**Tech Stack:** Backend: Java 21, Spring Boot, JPA/Hibernate, PostgreSQL, Flyway, JUnit 5 + MockMvc. Frontend: Next.js App Router, TypeScript, Vitest.

**Spec:** `docs/superpowers/specs/2026-12-15-product-i18n-and-sections-design.md`

## Global Constraints

- Backend tasks commit to the `apsonicbackend` repo at `/Users/mac/Desktop/webdevelopment/project` (its root — `backend/` is a subdirectory of this same repo, not a separate one), on a new branch `feat/product-i18n-and-sections` cut from `main` before Task 1 — never commit directly to `main`. Frontend tasks commit to this worktree's existing branch, as every earlier task in this session has.
- Translated: `modelName`, story title/description, aesthetic title/subtitle, spec banner title/description — exactly the fields the design doc names, no more.
- Not translated: `ProductSpec` rows and `ProductReview` content (see the spec's Non-goals) — do not add `_fr`/`_zh` columns to `product_specs` or `product_reviews`.
- All new backend columns are nullable with no backfill; existing rows keep their English text and empty French/Chinese, exactly like a `Category` row saved before translations existed.
- The public product detail endpoint's existing `locale` parameter on `ProductController.getProductDetail` / `ProductMapper.toDetailResponse` stays unused — resolution happens frontend-side only (see the spec's "How it gets made" for why: the same raw response also feeds the admin edit form and the preview modal, which need all three languages at once).
- The admin product list (`ProductListItemResponse.model`) is not translated and needs no change.
- `custom_sections` is validated the same way `/admin/pages` validates a page's sections: wrap the array in a throwaway `{schemaVersion, meta:{}, seo:{}, sections}` envelope and call the existing `DocumentValidator.check(node, Mode.DRAFT)` — no new validation logic, no changes to `DocumentValidator` itself.

## Review Focus

- A product saved before this change (no French/Chinese text, no `custom_sections`) must load in the admin form and render on the public page exactly as it did before — the migration and the mapper's null-handling must not turn a `null` into a crash or an empty English title.
- A product's French/Chinese story or aesthetic text is present but its English counterpart is blank (shouldn't normally happen since English fields keep their `@NotBlank` requirement, but a pre-existing row could have blank English in optional fields like story title) — the public page's fallback must still produce *something* displayable, not an empty heading.
- An admin submits a `custom_sections` array containing a section type that doesn't exist in the registry (a stale client, a hand-crafted request) — this must be rejected the same way an invalid page-builder section is rejected on `/admin/pages`, not silently stored or silently stripped.
- The product preview modal is opened before any image has been uploaded (a brand-new, still-empty product form) — it must show the same "nothing here yet" empty states the real public components already show (e.g. `ProductStorySplit` already returns `null` with no variants), not crash on an empty `formData`.
- A French or Chinese spec banner title is set but the banner's `imageUrl` is empty — the banner is already dropped by `resolveProductDetail`'s existing `.filter((b) => b.imageUrl)` regardless of language, so the new title fields must not change that filter's behavior.

---

### Task 1: Backend — schema migration and entity fields

**Files:**
- Create: `backend/src/main/resources/db/migration/V28__add_product_translations_and_custom_sections.sql`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/domain/Product.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/domain/ProductSpecBanner.java`

**Interfaces:**
- Produces: nullable columns `model_name_fr`, `model_name_zh`, `story_title_fr`, `story_title_zh`, `story_description_fr`, `story_description_zh`, `aesthetic_title_fr`, `aesthetic_title_zh`, `aesthetic_subtitle_fr`, `aesthetic_subtitle_zh`, `custom_sections` (jsonb, `NOT NULL DEFAULT '[]'::jsonb`) on `products`; `title_fr`, `title_zh`, `description_fr`, `description_zh` on `product_spec_banners`. Consumed by Task 2 (i18n fields) and Task 3 (`custom_sections`).

This is schema-and-entity only — no behavior to unit test yet; Task 2's and Task 3's integration tests are the first point these columns are exercised, which is where this task's correctness is actually proven. No separate test step here beyond a clean build.

- [ ] **Step 1: Create the branch**

```bash
cd /Users/mac/Desktop/webdevelopment/project
git checkout main && git pull
git checkout -b feat/product-i18n-and-sections
```

- [ ] **Step 2: Write the migration**

```sql
-- V28__add_product_translations_and_custom_sections.sql
ALTER TABLE products
    ADD COLUMN model_name_fr VARCHAR(200),
    ADD COLUMN model_name_zh VARCHAR(200),
    ADD COLUMN story_title_fr VARCHAR(300),
    ADD COLUMN story_title_zh VARCHAR(300),
    ADD COLUMN story_description_fr TEXT,
    ADD COLUMN story_description_zh TEXT,
    ADD COLUMN aesthetic_title_fr VARCHAR(300),
    ADD COLUMN aesthetic_title_zh VARCHAR(300),
    ADD COLUMN aesthetic_subtitle_fr VARCHAR(300),
    ADD COLUMN aesthetic_subtitle_zh VARCHAR(300),
    ADD COLUMN custom_sections JSONB NOT NULL DEFAULT '[]'::jsonb;

ALTER TABLE product_spec_banners
    ADD COLUMN title_fr VARCHAR(300),
    ADD COLUMN title_zh VARCHAR(300),
    ADD COLUMN description_fr TEXT,
    ADD COLUMN description_zh TEXT;
```

- [ ] **Step 3: Add the matching fields to `Product.java`**

Alongside the existing `modelName`/`storyTitle`/`storyDescription`/`aestheticTitle`/`aestheticSubtitle` columns, add `modelNameFr`, `modelNameZh`, `storyTitleFr`, `storyTitleZh`, `storyDescriptionFr`, `storyDescriptionZh`, `aestheticTitleFr`, `aestheticTitleZh`, `aestheticSubtitleFr`, `aestheticSubtitleZh` as plain `@Column(name = "...")` `String` fields, same style as the existing ones. Add:

```java
@JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
@Column(name = "custom_sections", columnDefinition = "jsonb", nullable = false)
@Builder.Default
private com.fasterxml.jackson.databind.JsonNode customSections = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode();
```

matching `CmsPage.draftDocument`'s annotation style.

- [ ] **Step 4: Add the matching fields to `ProductSpecBanner.java`**

`titleFr`, `titleZh`, `descriptionFr`, `descriptionZh` as plain `String` columns, same style as the existing `title`/`description`.

- [ ] **Step 5: Verify the build**

Run: `cd /Users/mac/Desktop/webdevelopment/project && ./mvnw -pl backend -am compile` (or `cd backend && ../mvnw compile` if the wrapper lives at the repo root — confirm with `ls mvnw` first) and `./mvnw test -Dtest=FlywayStrictnessIntegrationTest`
Expected: compiles clean; the Flyway strictness test (which checks the migration set is well-formed) passes.

- [ ] **Step 6: Commit**

```bash
cd /Users/mac/Desktop/webdevelopment/project
git add backend/src/main/resources/db/migration/V28__add_product_translations_and_custom_sections.sql \
        backend/src/main/java/com/apsonic/backend/modules/product/domain/Product.java \
        backend/src/main/java/com/apsonic/backend/modules/product/domain/ProductSpecBanner.java
git commit -m "feat(products): add translation columns and a custom_sections jsonb column"
```

---

### Task 2: Backend — multi-language fields through the DTOs, mapper and service

**Files:**
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/dto/CreateProductRequest.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/dto/UpdateProductRequest.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/dto/ProductDetailResponse.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/dto/ProductSpecBannerDto.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/mapper/ProductMapper.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/service/impl/ProductServiceImpl.java`
- Create: `backend/src/test/java/com/apsonic/backend/modules/product/ProductTranslationIntegrationTest.java`

**Interfaces:**
- Consumes: Task 1's new `Product`/`ProductSpecBanner` columns.
- Produces: `CreateProductRequest`/`UpdateProductRequest`/`ProductDetailResponse` each gain `modelNameFr`, `modelNameZh`, `storyTitleFr`, `storyTitleZh`, `storyDescriptionFr`, `storyDescriptionZh`, `aestheticTitleFr`, `aestheticTitleZh`, `aestheticSubtitleFr`, `aestheticSubtitleZh` (plain optional `String`); `ProductSpecBannerDto` gains `titleFr`, `titleZh`, `descriptionFr`, `descriptionZh`. Consumed by Task 4 (frontend types mirror these exactly).

- [ ] **Step 1: Write the failing integration test**

```java
package com.apsonic.backend.modules.product;

import com.apsonic.backend.BaseIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A product's French/Chinese text round-trips through create and update, same as a category's does. */
class ProductTranslationIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String token() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "usernameOrEmail", BOOTSTRAP_ADMIN_USERNAME, "password", BOOTSTRAP_ADMIN_PASSWORD));
        String response = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).at("/data/accessToken").asText();
    }

    // Existing category seeded by test data / BaseIntegrationTest — replace with whatever
    // category id fixture CategoryAdminIntegrationTest already relies on.
    private Map<String, Object> product(String slug) {
        Map<String, Object> body = new HashMap<>();
        body.put("slug", slug);
        body.put("modelName", "Test " + slug);
        body.put("modelNameFr", "Essai " + slug);
        body.put("modelNameZh", "测试 " + slug);
        body.put("categoryId", 1);
        body.put("coverImageUrl", "/uploads/cover.png");
        body.put("storyTitleFr", "Titre");
        body.put("storyTitleZh", "标题");
        return body;
    }

    @Test
    void createsAndReadsBackFrenchAndChineseText() throws Exception {
        String slug = "t-" + UUID.randomUUID().toString().substring(0, 8);
        String response = mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(product(slug))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.modelNameFr").value("Essai " + slug))
                .andExpect(jsonPath("$.data.modelNameZh").value("测试 " + slug))
                .andExpect(jsonPath("$.data.storyTitleFr").value("Titre"))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(response).at("/data/id").asLong();

        mockMvc.perform(put("/api/v1/admin/products/" + id).header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("storyTitleZh", "更新的标题"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.storyTitleZh").value("更新的标题"))
                .andExpect(jsonPath("$.data.modelNameFr").value("Essai " + slug)); // untouched fields survive a partial update
    }
}
```

Adjust the category id / any fixture mismatch to whatever `CategoryAdminIntegrationTest` or `BaseIntegrationTest` already seeds — read `BaseIntegrationTest` first if the category id isn't `1`.

- [ ] **Step 2: Run the test to verify it fails**

Run: `cd /Users/mac/Desktop/webdevelopment/project && ./mvnw test -Dtest=ProductTranslationIntegrationTest`
Expected: FAIL — `modelNameFr` etc. don't exist on the request/response DTOs yet.

- [ ] **Step 3: Add the fields to the four DTOs**

Same plain-`String`, no-special-validation style as their English counterparts (English `modelName` keeps its existing `@NotBlank`; the new `Fr`/`Zh` fields get none, matching how `Category.nameFr`/`nameZh` have no `@NotBlank` either).

- [ ] **Step 4: Wire them through `ProductMapper`**

In `toDetailResponse`, `toSpecBannerDto`, `toSpecBannerEntity`: one `.modelNameFr(product.getModelNameFr())`-style line per new field, same place as its English counterpart.

- [ ] **Step 5: Wire them through `ProductServiceImpl`**

In `createProduct`'s `Product.builder()...` chain and in `applyProductUpdates`'s `if (req.getX() != null) p.setX(...)` block: one line per new field, same place as its English counterpart. Spec banner fields go through `toSpecBannerEntity`/`toSpecBannerDto` (already covered in Step 4) since banners are fully replaced on each update (`p.clearSpecBanners(); req.getSpecBanners().forEach(...)`), not patched field-by-field.

- [ ] **Step 6: Run the test to verify it passes**

Run: `cd /Users/mac/Desktop/webdevelopment/project && ./mvnw test -Dtest=ProductTranslationIntegrationTest`
Expected: PASS

- [ ] **Step 7: Commit**

```bash
cd /Users/mac/Desktop/webdevelopment/project
git add backend/src/main/java/com/apsonic/backend/modules/product/dto/CreateProductRequest.java \
        backend/src/main/java/com/apsonic/backend/modules/product/dto/UpdateProductRequest.java \
        backend/src/main/java/com/apsonic/backend/modules/product/dto/ProductDetailResponse.java \
        backend/src/main/java/com/apsonic/backend/modules/product/dto/ProductSpecBannerDto.java \
        backend/src/main/java/com/apsonic/backend/modules/product/mapper/ProductMapper.java \
        backend/src/main/java/com/apsonic/backend/modules/product/service/impl/ProductServiceImpl.java \
        backend/src/test/java/com/apsonic/backend/modules/product/ProductTranslationIntegrationTest.java
git commit -m "feat(products): carry French and Chinese text through create, update and read"
```

---

### Task 3: Backend — `custom_sections`, validated through the page-builder's own validator

**Files:**
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/dto/CreateProductRequest.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/dto/UpdateProductRequest.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/dto/ProductDetailResponse.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/mapper/ProductMapper.java`
- Modify: `backend/src/main/java/com/apsonic/backend/modules/product/service/impl/ProductServiceImpl.java`
- Create: `backend/src/test/java/com/apsonic/backend/modules/product/ProductCustomSectionsIntegrationTest.java`

**Interfaces:**
- Consumes: Task 1's `Product.customSections` column; the existing `com.apsonic.backend.modules.page.document.DocumentValidator.check(JsonNode, Mode)` returning a `DocumentCheck(JsonNode document, List<DocumentIssue> issues, Map<String, Completeness> completeness)` record with `.hasErrors()`/`.errors()`; `com.apsonic.backend.shared.exception.ValidationFailedException(String message, List<ValidationError> errors)` (already maps to HTTP 400 — same exception `PageCommandService.publish`/`PageCommandService`'s other document-checking methods already throw, via its own private `invalid(String, List<DocumentIssue>)` helper that maps each `DocumentIssue` to a `ValidationError(issue.path(), issue.message(), null)`).
- Produces: `CreateProductRequest.customSections` / `UpdateProductRequest.customSections` / `ProductDetailResponse.customSections` as `com.fasterxml.jackson.databind.JsonNode`. Consumed by Task 6 (frontend `customSections: PageSection[]`).

- [ ] **Step 1: Write the failing integration test**

```java
package com.apsonic.backend.modules.product;

import com.apsonic.backend.BaseIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductCustomSectionsIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String token() throws Exception { /* same as ProductTranslationIntegrationTest */ return ""; }

    private Map<String, Object> baseProduct(String slug) {
        Map<String, Object> body = new HashMap<>();
        body.put("slug", slug);
        body.put("modelName", "Test " + slug);
        body.put("categoryId", 1);
        body.put("coverImageUrl", "/uploads/cover.png");
        return body;
    }

    @Test
    void savesAValidSectionList() throws Exception {
        String slug = "t-" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> body = baseProduct(slug);
        body.put("customSections", List.of(Map.of(
                "id", "sec-1", "type", "rich-text", "hidden", false,
                "style", Map.of(), "content", Map.of("body", Map.of("en", "Hello")))));
        mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.customSections[0].type").value("rich-text"));
    }

    @Test
    void rejectsAnUnknownSectionType() throws Exception {
        String slug = "t-" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> body = baseProduct(slug);
        body.put("customSections", List.of(Map.of(
                "id", "sec-1", "type", "notARealSectionType", "hidden", false,
                "style", Map.of(), "content", Map.of())));
        mockMvc.perform(post("/api/v1/admin/products").header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }
}
```

Fill in `token()` identically to `ProductTranslationIntegrationTest`'s (or extract both to a shared test helper if one doesn't already exist — a judgment call, not a design decision). The `rich-text` type id and its localized `body` field (`SectionRegistry.java:159-160`: `register(new SectionDefinition("rich-text", ...))`, `richText("body", "Content").localized().required()`) are already confirmed against the registry — the content shape shown above (`{"body": {"en": "Hello"}}`) is correct as written.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `cd /Users/mac/Desktop/webdevelopment/project && ./mvnw test -Dtest=ProductCustomSectionsIntegrationTest`
Expected: FAIL — `customSections` doesn't exist on the request/response DTOs yet, and nothing validates or rejects it.

- [ ] **Step 3: Add `customSections` to the three DTOs**

`private com.fasterxml.jackson.databind.JsonNode customSections;` on `CreateProductRequest`, `UpdateProductRequest`, `ProductDetailResponse` — no Bean Validation annotation (validity is checked by `DocumentValidator`, not `@Valid`).

- [ ] **Step 4: Wire `ProductMapper.toDetailResponse`**

Add `.customSections(product.getCustomSections())`.

- [ ] **Step 5: Validate and store in `ProductServiceImpl`**

`ProductServiceImpl` uses `@RequiredArgsConstructor` over `private final` fields (no explicit constructor) — add `private final DocumentValidator documentValidator;` alongside its existing `productRepository`/`categoryRepository`/`productMapper`/`uploadedFileCleanupService` fields; Lombok generates the updated constructor. Add a private helper:

```java
private JsonNode normalizeCustomSections(JsonNode sections) {
    JsonNode input = sections != null ? sections : JsonNodeFactory.instance.arrayNode();
    ObjectNode envelope = JsonNodeFactory.instance.objectNode();
    envelope.set("schemaVersion", IntNode.valueOf(DocumentValidator.SCHEMA_VERSION));
    envelope.set("meta", JsonNodeFactory.instance.objectNode());
    envelope.set("seo", JsonNodeFactory.instance.objectNode());
    envelope.set("sections", input);
    DocumentCheck check = documentValidator.check(envelope, DocumentValidator.Mode.DRAFT);
    if (check.hasErrors()) {
        List<ValidationError> errors = check.errors().stream()
                .map(i -> new ValidationError(i.path(), i.message(), null))
                .toList();
        throw new ValidationFailedException("One or more sections are invalid", errors);
    }
    return check.document().get("sections");
}
```

(`ValidationError`/`ValidationFailedException` from `com.apsonic.backend.shared.exception`/`com.apsonic.backend.shared.api` — same types and the same mapping `PageCommandService`'s own `invalid(...)` helper already uses for this exact situation.) Call `normalizeCustomSections(request.getCustomSections())` in `createProduct` and (when `request.getCustomSections() != null`) in `applyProductUpdates`, setting `product.setCustomSections(...)`.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `cd /Users/mac/Desktop/webdevelopment/project && ./mvnw test -Dtest=ProductCustomSectionsIntegrationTest`
Expected: PASS (2 tests)

- [ ] **Step 7: Run the full backend suite**

Run: `cd /Users/mac/Desktop/webdevelopment/project && ./mvnw test`
Expected: PASS, no regressions in `ProductServiceTest`-adjacent or `DocumentValidatorTest` coverage.

- [ ] **Step 8: Commit**

```bash
cd /Users/mac/Desktop/webdevelopment/project
git add backend/src/main/java/com/apsonic/backend/modules/product/dto/CreateProductRequest.java \
        backend/src/main/java/com/apsonic/backend/modules/product/dto/UpdateProductRequest.java \
        backend/src/main/java/com/apsonic/backend/modules/product/dto/ProductDetailResponse.java \
        backend/src/main/java/com/apsonic/backend/modules/product/mapper/ProductMapper.java \
        backend/src/main/java/com/apsonic/backend/modules/product/service/impl/ProductServiceImpl.java \
        backend/src/test/java/com/apsonic/backend/modules/product/ProductCustomSectionsIntegrationTest.java
git commit -m "feat(products): accept and validate a custom_sections section list, same validator /admin/pages uses"
```

---

### Task 4: Frontend — types and language tabs in the admin product form

**Files:**
- Modify: `services/product.ts`
- Modify: `components/admin/products/ProductFormModalContent.tsx`
- Modify: `components/admin/products/SpecBannerEditor.tsx`
- Modify: `lib/i18n/admin/catalog/products.ts`

**Interfaces:**
- Consumes: Task 2's backend field names exactly (`modelNameFr`, `modelNameZh`, `storyTitleFr`, `storyTitleZh`, `storyDescriptionFr`, `storyDescriptionZh`, `aestheticTitleFr`, `aestheticTitleZh`, `aestheticSubtitleFr`, `aestheticSubtitleZh` on `ProductDetailItem`/`CreateProductPayload`; `titleFr`, `titleZh`, `descriptionFr`, `descriptionZh` on `ProductSpecBannerPayload`).
- Produces: nothing new exported — this is a leaf UI task.

No backend call to verify against yet in this repo's test suite (that's Task 2/3's job, already done); this task's own correctness is a type-level contract plus the existing manual-verification convention this session has used throughout for admin editor UI (no dedicated component test exists for `ProductFormModalContent` today, consistent with `FeatureCardsEditor`/`FaqEditor` having none either).

- [ ] **Step 1: Add the new fields to `services/product.ts`**

On `ProductDetailItem` and `CreateProductPayload`: `modelNameFr?: string; modelNameZh?: string; storyTitleFr?: string; storyTitleZh?: string; storyDescriptionFr?: string; storyDescriptionZh?: string; aestheticTitleFr?: string; aestheticTitleZh?: string; aestheticSubtitleFr?: string; aestheticSubtitleZh?: string;`. On `ProductSpecBannerPayload`: `titleFr?: string; titleZh?: string; descriptionFr?: string; descriptionZh?: string;`.

- [ ] **Step 2: Add `LanguageTabs` to `ProductFormModalContent.tsx`**

Import `LanguageTabs`, `suffixOf`, `type AdminLang` from `@/components/admin/shared/LanguageTabs` (the exact import `FeatureCardsEditor.tsx` already uses). Add `const [lang, setLang] = useState<AdminLang>('en'); const suffix = suffixOf(lang);` at the top of `ProductFormContent`. Render a `<LanguageTabs value={lang} onChange={setLang} />` once, near the tab bar (not per-tab — one language toggle controls every language-dependent field across all 4 tabs, matching how a single `LanguageTabs` instance already controls every field in, say, `FeatureCardsEditor`).

Replace the plain `modelName` input's `value`/`onChange` with the suffix-keyed pattern: `value={formData[`modelName${suffix}` as keyof CreateProductPayload] as string ?? ''}`, `onChange={(e) => setFormData({ ...formData, [`modelName${suffix}`]: e.target.value })}` — matching `FeatureCardsEditor`'s own `updateCard(card.id, key, ...)` suffix-keyed pattern. Do the same for the story title/description inputs added in the earlier story-section fix, and for `aestheticTitle`/`aestheticSubtitle` (these live in the "Technical specs" tab's image-mode section — find them, or add them as new inputs next to `aestheticBgImage`'s `SectionImageUpload` if they aren't rendered at all yet, matching the story-section fix's precedent of exposing an existing-but-unrendered backend field).

- [ ] **Step 3: Add `LanguageTabs` to `SpecBannerEditor.tsx`**

Same suffix-keyed pattern for each banner's `title`/`description` fields, with its own `LanguageTabs` (or threading the parent form's `lang`/`setLang` down as props — a judgment call; threading down keeps one single language toggle for the whole form, which is more consistent with "one toggle controls everything" above, so prefer passing `lang`/`onLangChange` as props from `ProductFormContent` if `SpecBannerEditor`'s current prop signature makes that easy).

- [ ] **Step 4: Add the catalog keys**

In `lib/i18n/admin/catalog/products.ts`, keys for the French/Chinese variants are not separately needed (the field *labels* like "Model name" stay language-agnostic — only their *values* change with `lang`), so this step is just confirming no new label text is needed, since `LanguageTabs` itself renders "EN / FR / 中文" from its own existing catalog entry.

- [ ] **Step 5: Type-check and run the suite**

Run: `npx tsc --noEmit && npx vitest run`
Expected: PASS, 0 type errors

- [ ] **Step 6: Commit**

```bash
git add services/product.ts components/admin/products/ProductFormModalContent.tsx components/admin/products/SpecBannerEditor.tsx lib/i18n/admin/catalog/products.ts
git commit -m "feat(products): edit model name, story, aesthetic and spec-banner text in English, French and Chinese"
```

---

### Task 5: Frontend — resolve the new fields on the public product page

**Files:**
- Create: `lib/products/resolve-product-text.ts`
- Modify: `app/[locale]/products/[id]/page.tsx`
- Test: `tests/unit/resolve-product-text.test.ts`

**Interfaces:**
- Consumes: Task 4's `ProductDetailItem` fields.
- Produces: `resolveProductText(byLocale: { en?: string; fr?: string; zh?: string }, locale: string): string` — the same trim-then-English-fallback rule `lib/service-page/faq.ts`'s `pick` and the Services page's own `pick()` already use, extracted here as its own small testable function since `resolveProductDetail` applies it to five separate field pairs.

- [ ] **Step 1: Write the failing test**

```ts
// tests/unit/resolve-product-text.test.ts
import { describe, expect, it } from 'vitest';
import { resolveProductText } from '@/lib/products/resolve-product-text';

describe('resolveProductText', () => {
  it('returns the matching language when present', () => {
    expect(resolveProductText({ en: 'Hello', fr: 'Bonjour', zh: '你好' }, 'fr')).toBe('Bonjour');
  });

  it('falls back to English when the matching language is missing or blank', () => {
    expect(resolveProductText({ en: 'Hello', zh: '你好' }, 'fr')).toBe('Hello');
    expect(resolveProductText({ en: 'Hello', fr: '   ' }, 'fr')).toBe('Hello');
  });

  it('treats an unrecognized locale as English', () => {
    expect(resolveProductText({ en: 'Hello', fr: 'Bonjour' }, 'de')).toBe('Hello');
  });
});
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `npx vitest run tests/unit/resolve-product-text.test.ts`
Expected: FAIL — module doesn't exist.

- [ ] **Step 3: Implement `resolveProductText`**

Mirror `lib/service-page/faq.ts`'s `pick` function exactly (trim, check `['en','fr','zh'].includes(locale)`, fall back to English).

- [ ] **Step 4: Run the test to verify it passes**

Run: `npx vitest run tests/unit/resolve-product-text.test.ts`
Expected: PASS (3 tests)

- [ ] **Step 5: Wire it into `resolveProductDetail`**

Replace the hardcoded `title`/`description` in the `storySplit` object (and `liveDetail.modelName` used directly in the hero's headline, and `aestheticTitle`/`aestheticSubtitle`'s `||` fallback, and each spec banner's `title`/`description`) with `resolveProductText({ en: liveDetail.modelName, fr: liveDetail.modelNameFr, zh: liveDetail.modelNameZh }, locale)`-style calls, one per field pair.

- [ ] **Step 6: Type-check and run the full suite**

Run: `npx tsc --noEmit && npx vitest run`
Expected: PASS, 0 type errors

- [ ] **Step 7: Commit**

```bash
git add lib/products/resolve-product-text.ts tests/unit/resolve-product-text.test.ts "app/[locale]/products/[id]/page.tsx"
git commit -m "feat(products): show the visitor's language on the public product page, English fallback"
```

---

### Task 6: Frontend — `custom_sections` in the admin form and on the public page

**Files:**
- Modify: `components/admin/products/ProductFormModalContent.tsx`
- Modify: `app/[locale]/products/[id]/page.tsx`

**Interfaces:**
- Consumes: Task 3's `customSections: JsonNode` (typed frontend-side as `PageSection[]`, per Task 4's `services/product.ts` addition of `customSections?: PageSection[]` to `CreateProductPayload`/`ProductDetailItem` — add this now if Task 4 didn't already, since Task 4 was written before this task's scope was locked in); `EmbeddedSectionsEditor` (unchanged, from `components/page-builder/editor/EmbeddedSectionsEditor.tsx`); `PageRenderer` (unchanged).
- Produces: nothing new exported.

- [ ] **Step 1: Add `customSections?: PageSection[]` to `CreateProductPayload`/`ProductDetailItem` in `services/product.ts`** (if not already present from Task 4 — check first)

- [ ] **Step 2: Add an "Additional sections" block to `ProductFormModalContent.tsx`**

In a new tab (`sections` → rename or add a 5th tab; a judgment call on exact placement, consistent with the plan's own "left to the builder" note), render:

```tsx
<EmbeddedSectionsEditor
  sections={formData.customSections ?? []}
  onChange={(customSections) => setFormData({ ...formData, customSections })}
/>
```

- [ ] **Step 3: Render `customSections` on the public product page**

In `app/[locale]/products/[id]/page.tsx`'s `return`, after `<ProductTechSpecs>`:

```tsx
{content.customSections && content.customSections.length > 0 && (
  <PageRenderer document={{ schemaVersion: 1, meta: {}, seo: {}, sections: content.customSections }} locale={locale as Locale} />
)}
```

Add `customSections: liveDetail.customSections ?? []` to the object `resolveProductDetail` returns, and to `ProductDetailData` (the local interface in `lib/data/product-detail.ts`) with a `[]` default in `getProductDetailContent`'s fallback return.

- [ ] **Step 4: Type-check and run the full suite**

Run: `npx tsc --noEmit && npx vitest run`
Expected: PASS, 0 type errors

- [ ] **Step 5: Commit**

```bash
git add services/product.ts components/admin/products/ProductFormModalContent.tsx "app/[locale]/products/[id]/page.tsx" lib/data/product-detail.ts
git commit -m "feat(products): add page-builder sections to the product detail page"
```

---

### Task 7: Frontend — live preview matching the Home Page admin's

**Files:**
- Create: `components/admin/products/ProductPreviewModal.tsx`
- Modify: `app/[locale]/admin/(portal)/products/new/page.tsx`
- Modify: `app/[locale]/admin/(portal)/products/[id]/edit/page.tsx`

**Interfaces:**
- Consumes: `CreateProductPayload` (the in-progress unsaved form state); `ProductHero`, `ProductKeyFeatures`, `ProductStorySplit`, `ProductSpecBanner`, `ProductTechSpecs` (`components/products/detail/*`, unchanged); `PageRenderer`; `resolveProductText` (Task 5).
- Produces: `ProductPreviewModal({ isOpen, onClose, formData }: { isOpen: boolean; onClose: () => void; formData: CreateProductPayload })` — a client component with no new exports consumed elsewhere.

- [ ] **Step 1: Write `ProductPreviewModal.tsx`**

Modeled line-for-line on `HomePagePreviewModal.tsx`'s modal chrome (the `fixed inset-0`/`AnimatePresence`/close-on-backdrop-click wrapper). Inside, build the same shape `resolveProductDetail` builds from a live API response, but from `formData` directly (no API call): hero (`headlineLines` from `resolveProductText` over `modelName*`, `rider: formData.heroImageUrl`), key features (`performanceImageUrl`), story split (`resolveProductText` over `storyTitle*`/`storyDescription*`, `background: formData.storyBackgroundImage`, `variants` from `formData.colors`), spec banners (map `formData.specBanners`, same `.filter((b) => b.imageUrl)` as the public page), tech specs (`formData.specs`), and `customSections` via `PageRenderer`.

- [ ] **Step 2: Wire the trigger into the new/edit product pages**

Add a "Preview" button (same `Eye` icon + label pattern as `HomePagePreviewModal`'s trigger) to both `app/[locale]/admin/(portal)/products/new/page.tsx` and `.../products/[id]/edit/page.tsx`, each with its own `showPreview` state and `<ProductPreviewModal isOpen={showPreview} onClose={() => setShowPreview(false)} formData={formData} />`.

- [ ] **Step 3: Type-check and run the full suite**

Run: `npx tsc --noEmit && npx vitest run`
Expected: PASS, 0 type errors

- [ ] **Step 4: Manual verification (dev server)**

No existing test harness renders this modal (same convention as `HomePagePreviewModal`, which also has no dedicated test). Start the dev server: open "Add product," fill in a model name and a cover image, open Preview, confirm the hero renders with that text and no crash with every other field still empty (the Review Focus item above).

- [ ] **Step 5: Commit**

```bash
git add components/admin/products/ProductPreviewModal.tsx "app/[locale]/admin/(portal)/products/new/page.tsx" "app/[locale]/admin/(portal)/products/[id]/edit/page.tsx"
git commit -m "feat(products): add a live preview to the product admin form, matching Home Page's"
```
