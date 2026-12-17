-- V30__create_product_performance_cards.sql
-- Lets the Key Features section show a grid of feature cards (image + label + highlighted stat + note),
-- as an alternative to a single banner image or a single heading/subtitle over one image.
CREATE TABLE product_performance_cards (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    image_url TEXT NOT NULL,
    label VARCHAR(100),
    label_fr VARCHAR(100),
    label_zh VARCHAR(100),
    highlight VARCHAR(100),
    highlight_fr VARCHAR(100),
    highlight_zh VARCHAR(100),
    note VARCHAR(200),
    note_fr VARCHAR(200),
    note_zh VARCHAR(200),
    display_order INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_product_performance_cards_product ON product_performance_cards(product_id);
