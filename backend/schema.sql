-- Esquema Cloudflare D1 para Calculadora Venezuela
-- Privacidad: NO almacena fotos, recibos, historial ni listas personales de usuarios.

CREATE TABLE IF NOT EXISTS exchange_rates (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    base_currency TEXT NOT NULL DEFAULT 'USD',
    usd_to_ves REAL NOT NULL,
    usdt_to_ves REAL NOT NULL,
    usd_to_eur REAL NOT NULL,
    usd_to_cop REAL NOT NULL,
    btc_to_usd REAL NOT NULL,
    source_name TEXT NOT NULL,
    updated_at_iso TEXT NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS rate_history (
    asset TEXT NOT NULL,
    date_iso TEXT NOT NULL,
    value REAL NOT NULL,
    PRIMARY KEY (asset, date_iso)
);

CREATE TABLE IF NOT EXISTS app_config (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL,
    updated_at_iso TEXT NOT NULL
);

INSERT OR IGNORE INTO app_config (key, value, updated_at_iso) VALUES
    ('min_version', '1.0.0', '2026-12-26T18:00:00Z'),
    ('recommended_source', 'BCV Oficial + USDT + BTC', '2026-12-26T18:00:00Z'),
    ('refresh_interval_minutes', '15', '2026-12-26T18:00:00Z');
