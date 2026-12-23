CREATE TABLE owners (
    id UUID PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE restaurants (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL UNIQUE REFERENCES owners(id) ON DELETE CASCADE,
    slug VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    logo_url VARCHAR(500),
    address TEXT,
    phone VARCHAR(30),
    opening_hours VARCHAR(255),
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    day_reset_time TIME NOT NULL DEFAULT '04:00:00',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    restaurant_id UUID NOT NULL REFERENCES restaurants(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE items (
    id UUID PRIMARY KEY,
    restaurant_id UUID NOT NULL REFERENCES restaurants(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    price_inr NUMERIC(10, 2) NOT NULL CHECK (price_inr >= 0),
    is_veg BOOLEAN NOT NULL DEFAULT TRUE,
    photo_url VARCHAR(500),
    display_order INTEGER NOT NULL DEFAULT 0,
    unavailable_on DATE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_restaurants_slug ON restaurants(slug);
CREATE INDEX idx_categories_restaurant_order ON categories(restaurant_id, display_order);
CREATE INDEX idx_items_restaurant_category_order ON items(restaurant_id, category_id, display_order);
CREATE INDEX idx_items_restaurant_unavailable ON items(restaurant_id, unavailable_on);
