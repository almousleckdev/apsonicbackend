-- V32__create_service_faqs_and_feature_cards_tables.sql
-- The Service page's FAQ list and feature-card list move out of the service_page_config JSON blob
-- into their own soft-deletable rows, so an individual FAQ or card can go to Trash like locations do.

CREATE TABLE service_faqs (
    id BIGSERIAL PRIMARY KEY,
    question_en VARCHAR(500) NOT NULL,
    question_fr VARCHAR(500),
    question_zh VARCHAR(500),
    answer_en TEXT NOT NULL,
    answer_fr TEXT,
    answer_zh TEXT,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP,
    deleted_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_service_faqs_deleted ON service_faqs(deleted);
CREATE INDEX idx_service_faqs_display_order ON service_faqs(display_order);

CREATE TABLE service_feature_cards (
    id BIGSERIAL PRIMARY KEY,
    category_id BIGINT NOT NULL,
    description_en TEXT,
    description_fr TEXT,
    description_zh TEXT,
    cta_text_en VARCHAR(200),
    cta_text_fr VARCHAR(200),
    cta_text_zh VARCHAR(200),
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP,
    deleted_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_service_feature_cards_deleted ON service_feature_cards(deleted);
CREATE INDEX idx_service_feature_cards_display_order ON service_feature_cards(display_order);

-- One-time carry-over of whatever is currently saved in the service_page_config blob's nested
-- faqs/featureCards arrays, so nothing an admin already entered is lost. The config row itself is
-- left in place (hero/customSections/categoryContent/sectionOrder still read it) but these two
-- arrays inside it are no longer read or written.
INSERT INTO service_faqs (question_en, question_fr, question_zh, answer_en, answer_fr, answer_zh, display_order, created_at, updated_at)
SELECT
    COALESCE(item->>'questionEn', ''),
    item->>'questionFr',
    item->>'questionZh',
    COALESCE(item->>'answerEn', ''),
    item->>'answerFr',
    item->>'answerZh',
    (ordinality - 1)::int,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM system_configs,
     LATERAL jsonb_array_elements(config_value::jsonb -> 'faqs') WITH ORDINALITY AS t(item, ordinality)
WHERE config_key = 'service_page_config'
  AND config_value IS NOT NULL
  AND config_value <> ''
  AND jsonb_typeof(config_value::jsonb -> 'faqs') = 'array';

INSERT INTO service_feature_cards (category_id, description_en, description_fr, description_zh, cta_text_en, cta_text_fr, cta_text_zh, display_order, created_at, updated_at)
SELECT
    (item->>'categoryId')::bigint,
    item->>'descriptionEn',
    item->>'descriptionFr',
    item->>'descriptionZh',
    item->>'ctaTextEn',
    item->>'ctaTextFr',
    item->>'ctaTextZh',
    (ordinality - 1)::int,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM system_configs,
     LATERAL jsonb_array_elements(config_value::jsonb -> 'featureCards') WITH ORDINALITY AS t(item, ordinality)
WHERE config_key = 'service_page_config'
  AND config_value IS NOT NULL
  AND config_value <> ''
  AND jsonb_typeof(config_value::jsonb -> 'featureCards') = 'array'
  AND item->>'categoryId' IS NOT NULL;
