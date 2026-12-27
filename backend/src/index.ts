export interface Env {
  DB: D1Database;
}

interface RateRow {
  base_currency: string;
  usd_to_ves: number;
  usdt_to_ves: number;
  usd_to_eur: number;
  usd_to_cop: number;
  btc_to_usd: number;
  source_name: string;
  updated_at_iso: string;
  updated_at_epoch_ms: number;
}

interface HistoryRow {
  asset: string;
  date_iso: string;
  value: number;
}

const BASE_CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, If-None-Match",
  "Content-Type": "application/json; charset=utf-8",
};

function buildCachedJsonResponse(
  request: Request,
  payload: unknown,
  etagSeed: string,
  maxAgeSeconds = 300
): Response {
  const etag = `W/"${etagSeed}"`;
  const ifNoneMatch = request.headers.get("If-None-Match");
  const headers: Record<string, string> = {
    ...BASE_CORS_HEADERS,
    ETag: etag,
    "Cache-Control": `public, max-age=${maxAgeSeconds}, stale-while-revalidate=3600`,
  };

  if (ifNoneMatch && ifNoneMatch === etag) {
    return new Response(null, { status: 304, headers });
  }

  return new Response(JSON.stringify(payload), { status: 200, headers });
}

async function syncRatesIntoD1(env: Env): Promise<void> {
  const [bcvRes, paraleloRes, openRes, btcRes, bcvHistRes, usdtHistRes, btcKlinesRes] =
    await Promise.allSettled([
      fetch("https://ve.dolarapi.com/v1/dolares/oficial"),
      fetch("https://ve.dolarapi.com/v1/dolares/paralelo"),
      fetch("https://open.er-api.com/v6/latest/USD"),
      fetch("https://api.coinbase.com/v2/prices/BTC-USD/spot"),
      fetch("https://ve.dolarapi.com/v1/historicos/dolares/oficial"),
      fetch("https://ve.dolarapi.com/v1/historicos/dolares/paralelo"),
      fetch("https://api.binance.com/api/v3/klines?symbol=BTCUSDT&interval=1d&limit=90"),
    ]);

  let ves = 0;
  let usdt = 0;
  let eur = 0.92;
  let cop = 4000.0;
  let btcUsd = 0;

  if (bcvRes.status === "fulfilled" && bcvRes.value.ok) {
    const data = (await bcvRes.value.json()) as { promedio?: number };
    if (typeof data.promedio === "number" && data.promedio > 0) ves = data.promedio;
  }

  if (paraleloRes.status === "fulfilled" && paraleloRes.value.ok) {
    const data = (await paraleloRes.value.json()) as { promedio?: number };
    if (typeof data.promedio === "number" && data.promedio > 0) usdt = data.promedio;
  }

  if (openRes.status === "fulfilled" && openRes.value.ok) {
    const data = (await openRes.value.json()) as { rates?: Record<string, number> };
    if (data.rates) {
      if (ves <= 0 && typeof data.rates.VES === "number" && data.rates.VES > 0) ves = data.rates.VES;
      if (typeof data.rates.EUR === "number" && data.rates.EUR > 0) eur = data.rates.EUR;
      if (typeof data.rates.COP === "number" && data.rates.COP > 0) cop = data.rates.COP;
    }
  }

  if (btcRes.status === "fulfilled" && btcRes.value.ok) {
    const data = (await btcRes.value.json()) as { data?: { amount?: string } };
    const parsed = Number(data.data?.amount ?? "0");
    if (Number.isFinite(parsed) && parsed > 0) btcUsd = parsed;
  }

  if (ves <= 0) return;

  const now = new Date();
  await env.DB.prepare(
    `INSERT INTO exchange_rates (
       id, base_currency, usd_to_ves, usdt_to_ves, usd_to_eur, usd_to_cop, btc_to_usd, source_name, updated_at_iso, updated_at_epoch_ms
     )
     VALUES (1, 'USD', ?, ?, ?, ?, ?, 'CDN · BCV y Mercado', ?, ?)
     ON CONFLICT(id) DO UPDATE SET
       usd_to_ves = excluded.usd_to_ves,
       usdt_to_ves = excluded.usdt_to_ves,
       usd_to_eur = excluded.usd_to_eur,
       usd_to_cop = excluded.usd_to_cop,
       btc_to_usd = excluded.btc_to_usd,
       source_name = excluded.source_name,
       updated_at_iso = excluded.updated_at_iso,
       updated_at_epoch_ms = excluded.updated_at_epoch_ms`
  )
    .bind(ves, usdt, eur, cop, btcUsd, now.toISOString(), now.getTime())
    .run();

  // Persist real 90-day history into D1
  const statements: D1PreparedStatement[] = [];
  const upsertHist = env.DB.prepare(
    `INSERT INTO rate_history (asset, date_iso, value) VALUES (?, ?, ?)
     ON CONFLICT(asset, date_iso) DO UPDATE SET value = excluded.value`
  );

  if (bcvHistRes.status === "fulfilled" && bcvHistRes.value.ok) {
    const items = ((await bcvHistRes.value.json()) as Array<{ fecha?: string; promedio?: number }>).slice(-90);
    for (const item of items) {
      if (item.fecha && typeof item.promedio === "number" && item.promedio > 0) {
        const d = item.fecha.slice(0, 10);
        statements.push(upsertHist.bind("BCV", d, Number(item.promedio.toFixed(2))));
        if (eur > 0) {
          statements.push(upsertHist.bind("EUR", d, Number((item.promedio / eur).toFixed(2))));
        }
      }
    }
  }

  if (usdtHistRes.status === "fulfilled" && usdtHistRes.value.ok) {
    const items = ((await usdtHistRes.value.json()) as Array<{ fecha?: string; promedio?: number }>).slice(-90);
    for (const item of items) {
      if (item.fecha && typeof item.promedio === "number" && item.promedio > 0) {
        statements.push(upsertHist.bind("USDT", item.fecha.slice(0, 10), Number(item.promedio.toFixed(2))));
      }
    }
  }

  if (btcKlinesRes.status === "fulfilled" && btcKlinesRes.value.ok) {
    const candles = (await btcKlinesRes.value.json()) as Array<[number, string, string, string, string]>;
    for (const c of candles) {
      const openMs = Number(c[0]);
      const closeVal = Number(c[4]);
      if (Number.isFinite(openMs) && Number.isFinite(closeVal) && closeVal > 0) {
        const d = new Date(openMs).toISOString().slice(0, 10);
        statements.push(upsertHist.bind("BTC", d, Number(closeVal.toFixed(2))));
      }
    }
  }

  if (statements.length > 0) {
    await env.DB.batch(statements);
  }
}

export default {
  async fetch(request: Request, env: Env, ctx: ExecutionContext): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: BASE_CORS_HEADERS });
    }
    if (request.method !== "GET") {
      return new Response(JSON.stringify({ error: "Method Not Allowed" }), {
        status: 405,
        headers: BASE_CORS_HEADERS,
      });
    }

    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";

    // Edge Cache API: serves millions of concurrent readers from Cloudflare Edge RAM without hitting D1
    const cache = caches.default;
    const cacheKey = new Request(url.toString(), { method: "GET" });
    if (path === "/rates" || path === "/history" || path === "/config") {
      const cached = await cache.match(cacheKey);
      if (cached) {
        const clientEtag = request.headers.get("If-None-Match");
        const cachedEtag = cached.headers.get("ETag");
        if (clientEtag && cachedEtag && clientEtag === cachedEtag) {
          return new Response(null, { status: 304, headers: cached.headers });
        }
        return cached;
      }
    }

    try {
      if (path === "/health") {
        const check = await env.DB.prepare("SELECT 1 AS ok").first<{ ok: number }>();
        return new Response(
          JSON.stringify({
            status: check?.ok === 1 ? "ok" : "degraded",
            database: "d1",
            cache: "edge",
            timestamp: new Date().toISOString(),
          }),
          { status: 200, headers: BASE_CORS_HEADERS }
        );
      }

      if (path === "/rates") {
        const row = await env.DB.prepare(
          "SELECT base_currency, usd_to_ves, usdt_to_ves, usd_to_eur, usd_to_cop, btc_to_usd, source_name, updated_at_iso, updated_at_epoch_ms FROM exchange_rates WHERE id = 1"
        ).first<RateRow>();

        if (!row) {
          return new Response(JSON.stringify({ error: "No rates available yet" }), {
            status: 503,
            headers: BASE_CORS_HEADERS,
          });
        }

        const response = buildCachedJsonResponse(
          request,
          {
            base: row.base_currency,
            source: row.source_name,
            updated_at: row.updated_at_iso,
            updated_at_epoch_ms: row.updated_at_epoch_ms,
            rates: {
              USD: 1,
              VES: row.usd_to_ves,
              USDT: row.usdt_to_ves,
              EUR: row.usd_to_eur,
              COP: row.usd_to_cop,
              BTC_USD: row.btc_to_usd,
            },
          },
          `rates-${row.updated_at_epoch_ms}`,
          300
        );
        if (response.status === 200) ctx.waitUntil(cache.put(cacheKey, response.clone()));
        return response;
      }

      if (path === "/history") {
        const rows = await env.DB.prepare(
          "SELECT asset, date_iso, value FROM rate_history ORDER BY date_iso ASC"
        ).all<HistoryRow>();

        const series: Record<string, Array<{ d: string; v: number }>> = {
          BCV: [],
          USDT: [],
          EUR: [],
          BTC: [],
        };
        for (const r of rows.results ?? []) {
          if (!series[r.asset]) series[r.asset] = [];
          series[r.asset].push({ d: r.date_iso, v: r.value });
        }

        const latestTag = `${rows.results?.length ?? 0}-${rows.results?.at(-1)?.date_iso ?? "none"}`;
        const response = buildCachedJsonResponse(
          request,
          {
            updated_at_epoch_ms: Date.now(),
            series,
          },
          `history-${latestTag}`,
          900
        );
        if (response.status === 200) ctx.waitUntil(cache.put(cacheKey, response.clone()));
        return response;
      }

      if (path === "/config") {
        const rows = await env.DB.prepare("SELECT key, value FROM app_config").all<{
          key: string;
          value: string;
        }>();
        const map: Record<string, string> = {};
        for (const item of rows.results ?? []) map[item.key] = item.value;
        const response = buildCachedJsonResponse(
          request,
          {
            min_version: map.min_version ?? "1.0.0",
            recommended_source: map.recommended_source ?? "BCV Oficial + USDT + BTC",
            refresh_interval_minutes: Number(map.refresh_interval_minutes ?? "30"),
          },
          "config-v1",
          1800
        );
        if (response.status === 200) ctx.waitUntil(cache.put(cacheKey, response.clone()));
        return response;
      }

      return new Response(JSON.stringify({ error: "Not Found" }), {
        status: 404,
        headers: BASE_CORS_HEADERS,
      });
    } catch (err) {
      return new Response(
        JSON.stringify({ error: "Internal Server Error", detail: String(err) }),
        { status: 500, headers: BASE_CORS_HEADERS }
      );
    }
  },

  async scheduled(_controller: ScheduledController, env: Env, ctx: ExecutionContext): Promise<void> {
    ctx.waitUntil(syncRatesIntoD1(env));
  },
};
