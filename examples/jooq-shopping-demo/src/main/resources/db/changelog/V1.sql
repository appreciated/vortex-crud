-- liquibase formatted sql

-- changeset store:1
CREATE TABLE product (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    category TEXT NOT NULL,
    description TEXT NOT NULL,
    color TEXT NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
    photo INTEGER NOT NULL
);
CREATE TABLE sku (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    product_id INTEGER NOT NULL REFERENCES product(id),
    variant TEXT NOT NULL,
    stock INTEGER NOT NULL CHECK (stock >= 0),
    UNIQUE(product_id, variant)
);
CREATE TABLE cart_line (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    shopper TEXT NOT NULL,
    sku_id INTEGER NOT NULL REFERENCES sku(id),
    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 99),
    UNIQUE(shopper, sku_id)
);
CREATE TABLE purchase (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    shopper TEXT NOT NULL,
    request_key TEXT NOT NULL,
    placed_at TEXT NOT NULL,
    pickup TEXT NOT NULL,
    total_cents INTEGER NOT NULL,
    UNIQUE(shopper, request_key)
);
CREATE TABLE purchase_line (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    purchase_id INTEGER NOT NULL REFERENCES purchase(id),
    sku_id INTEGER NOT NULL REFERENCES sku(id),
    name TEXT NOT NULL,
    variant TEXT NOT NULL,
    price_cents INTEGER NOT NULL,
    quantity INTEGER NOT NULL,
    UNIQUE(purchase_id, sku_id)
);

-- changeset store:2
INSERT INTO product (name, category, description, color, price_cents, photo) VALUES
('Traverse 32L', 'Packs', 'A weekend pack with a floating lid, padded hip belt and quick access side pockets. Compression straps keep a half load steady.', 'Burnt orange', 14900, 1),
('Meadow 2P Tent', 'Camp', 'A two-person dome with a sheltered vestibule for muddy boots. The mesh inner and twin vents keep air moving on warm nights.', 'Moss', 26900, 2),
('Cirrus Rain Shell', 'Apparel', 'A lightweight shell with sealed seams, an adjustable hood and two zipped pockets. Stows in its own pocket between showers.', 'Marigold', 11900, 3),
('Glacier Bottle', 'Camp', 'Double-wall stainless steel with a wide opening for ice and a loop cap for carrying between stops.', 'Chalk', 3250, 4),
('Alpine 24L', 'Packs', 'A narrow daypack with a breathable back panel, a hydration sleeve and stretch pockets for an extra layer.', 'Midnight', 9800, 5),
('Switchback Cap', 'Apparel', 'A low-profile five-panel cap with a soft brim, braided cord and adjustable back strap.', 'Fir', 2900, 6),
('Fireside Mug', 'Camp', 'A classic rolled rim and a generous handle for the first coffee of the morning. Enamel over steel.', 'Ember', 1850, 7),
('Basecamp Duffel', 'Packs', 'Waxed canvas with reinforced handles and a detachable shoulder strap. A full-length zip opens wide for packing.', 'Sand', 12900, 8),
('Summit Down Jacket', 'Apparel', 'A quilted insulated jacket with a high collar, elastic cuffs and a packable design for cold evenings.', 'Navy', 18900, 9);
INSERT INTO sku (product_id, variant, stock) VALUES
(1,'32 L',8),(2,'2 person',1),(3,'S',4),(3,'M',6),(3,'L',0),(3,'XL',3),
(4,'750 ml',15),(5,'24 L',7),(6,'Adjustable',10),(7,'350 ml',12),(8,'45 L',4),
(9,'S',3),(9,'M',5),(9,'L',2),(9,'XL',0);
