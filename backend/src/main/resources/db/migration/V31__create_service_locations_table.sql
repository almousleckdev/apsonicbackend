-- V31__create_service_locations_table.sql
-- Service locations (offices, dealers, service points) move from one JSON blob in system_configs
-- to their own soft-deletable rows, so an individual location can go to Trash like products/news/categories do.

CREATE TABLE service_locations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    type VARCHAR(20) NOT NULL DEFAULT 'dealer',
    country VARCHAR(200),
    city VARCHAR(200),
    address VARCHAR(500),
    phone VARCHAR(100),
    email VARCHAR(200),
    working_hours VARCHAR(300),
    map_embed_url TEXT,
    lat DOUBLE PRECISION,
    lng DOUBLE PRECISION,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    show_on_homepage BOOLEAN,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP,
    deleted_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_service_locations_active ON service_locations(active);
CREATE INDEX idx_service_locations_deleted ON service_locations(deleted);
CREATE INDEX idx_service_locations_display_order ON service_locations(display_order);

-- One-time carry-over of whatever is currently saved in the old JSON config, so nothing an admin
-- already entered is lost. The config row itself is left in place but no longer read or written.
INSERT INTO service_locations (
    name, type, country, city, address, phone, email, working_hours, map_embed_url,
    lat, lng, active, show_on_homepage, display_order, created_at, updated_at
)
SELECT
    item->>'name',
    COALESCE(item->>'type', 'dealer'),
    item->>'country',
    item->>'city',
    item->>'address',
    item->>'phone',
    item->>'email',
    item->>'workingHours',
    item->>'mapEmbedUrl',
    (item->>'lat')::double precision,
    (item->>'lng')::double precision,
    COALESCE((item->>'active')::boolean, true),
    (item->>'showOnHomepage')::boolean,
    COALESCE((item->>'displayOrder')::int, 0),
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM system_configs,
     LATERAL jsonb_array_elements(config_value::jsonb) AS item
WHERE config_key = 'service_locations_config'
  AND config_value IS NOT NULL
  AND config_value <> '';
