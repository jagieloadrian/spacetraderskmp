CREATE TABLE ship_bot (
    id UUID PRIMARY KEY,
    owner_sub VARCHAR(255) NOT NULL,
    ship_symbol VARCHAR(255) NOT NULL,
    task VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL,
    status VARCHAR(500) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ship_bot_owner_ship_key UNIQUE (owner_sub, ship_symbol)
);

CREATE TABLE market_price (
    id UUID PRIMARY KEY,
    system_symbol VARCHAR(255) NOT NULL,
    waypoint_symbol VARCHAR(255) NOT NULL,
    trade_symbol VARCHAR(255) NOT NULL,
    type VARCHAR(20) NOT NULL,
    supply VARCHAR(20) NOT NULL,
    activity VARCHAR(20),
    trade_volume INTEGER NOT NULL,
    purchase_price INTEGER NOT NULL,
    sell_price INTEGER NOT NULL,
    observed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT market_price_waypoint_trade_key UNIQUE (waypoint_symbol, trade_symbol)
);

CREATE INDEX market_price_system_idx ON market_price (system_symbol);

CREATE TABLE automatic_registration (
    owner_sub VARCHAR(255) PRIMARY KEY,
    symbol VARCHAR(255) NOT NULL,
    faction VARCHAR(255) NOT NULL
);
