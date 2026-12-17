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
