-- V29__add_product_performance_text.sql
-- Lets the admin pair the Key Features banner with a real heading/subtitle and a separate image,
-- instead of only one baked-text graphic.
ALTER TABLE products
    ADD COLUMN performance_title VARCHAR(300),
    ADD COLUMN performance_title_fr VARCHAR(300),
    ADD COLUMN performance_title_zh VARCHAR(300),
    ADD COLUMN performance_subtitle VARCHAR(300),
    ADD COLUMN performance_subtitle_fr VARCHAR(300),
    ADD COLUMN performance_subtitle_zh VARCHAR(300);
