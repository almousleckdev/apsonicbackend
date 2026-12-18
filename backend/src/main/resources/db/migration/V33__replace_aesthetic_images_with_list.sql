-- V33__replace_aesthetic_images_with_list.sql
ALTER TABLE products
    ADD COLUMN aesthetic_images JSONB NOT NULL DEFAULT '[]'::jsonb;

UPDATE products
SET aesthetic_images = (
    SELECT COALESCE(jsonb_agg(v), '[]'::jsonb)
    FROM unnest(ARRAY[aesthetic_image_1, aesthetic_image_2]) AS v
    WHERE v IS NOT NULL AND v <> ''
);

ALTER TABLE products
    DROP COLUMN aesthetic_image_1,
    DROP COLUMN aesthetic_image_2;
