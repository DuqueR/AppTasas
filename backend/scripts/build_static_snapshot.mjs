/**
 * Generador de snapshot estático 100 % GRATUITO para Cloudflare Pages (peticiones y ancho de banda ILIMITADOS).
 * Ejecútalo desde GitHub Actions cada 15 minutos y publica la carpeta `public/` en Cloudflare Pages:
 *   - GET https://tu-proyecto.pages.dev/rates    (o /rates.json)
 *   - GET https://tu-proyecto.pages.dev/history  (o /history.json)
 * Soporta 30 millones de usuarios simultáneos a $0/mes porque se sirve directo desde el CDN global de Cloudflare.
 */
import { mkdir, writeFile } from "node:fs/promises";
import { join } from "node:path";

async function fetchJson(url) {
  const res = await fetch(url, { headers: { "User-Agent": "CalculadoraVenezuela-Bot/1.0" } });
  if (!res.ok) throw new Error(`HTTP ${res.status} on ${url}`);
  return res.json();
}

async function main() {
  const [bcvRes, parRes, openRes, btcRes, bcvHistRes, usdtHistRes, btcKlinesRes] =
    await Promise.allSettled([
      fetchJson("https://ve.dolarapi.com/v1/dolares/oficial"),
      fetchJson("https://ve.dolarapi.com/v1/dolares/paralelo"),
      fetchJson("https://open.er-api.com/v6/latest/USD"),
      fetchJson("https://api.coinbase.com/v2/prices/BTC-USD/spot"),
      fetchJson("https://ve.dolarapi.com/v1/historicos/dolares/oficial"),
      fetchJson("https://ve.dolarapi.com/v1/historicos/dolares/paralelo"),
      fetchJson("https://api.binance.com/api/v3/klines?symbol=BTCUSDT&interval=1d&limit=90"),
    ]);

  const ves = bcvRes.status === "fulfilled" && bcvRes.value?.promedio > 0 ? bcvRes.value.promedio : 0;
  const usdt = parRes.status === "fulfilled" && parRes.value?.promedio > 0 ? parRes.value.promedio : 0;
  const eur = openRes.status === "fulfilled" && openRes.value?.rates?.EUR > 0 ? openRes.value.rates.EUR : 0.92;
  const cop = openRes.status === "fulfilled" && openRes.value?.rates?.COP > 0 ? openRes.value.rates.COP : 4000;
  const btcUsd =
    btcRes.status === "fulfilled" ? Number(btcRes.value?.data?.amount ?? "0") || 0 : 0;

  if (ves <= 0) {
    throw new Error("No se pudo obtener una tasa BCV real válida; se aborta la publicación.");
  }

  const now = new Date();
  const ratesPayload = {
    base: "USD",
    source: "CDN · BCV y Mercado",
    updated_at: now.toISOString(),
    updated_at_epoch_ms: now.getTime(),
    rates: {
      USD: 1,
      VES: Number(ves.toFixed(4)),
      USDT: Number(usdt.toFixed(4)),
      EUR: Number(eur.toFixed(4)),
      COP: Number(cop.toFixed(2)),
      BTC_USD: Number(btcUsd.toFixed(2)),
    },
  };

  const series = { BCV: [], USDT: [], EUR: [], BTC: [] };

  if (bcvHistRes.status === "fulfilled" && Array.isArray(bcvHistRes.value)) {
    for (const item of bcvHistRes.value.slice(-90)) {
      if (item?.fecha && item?.promedio > 0) {
        const d = String(item.fecha).slice(0, 10);
        series.BCV.push({ d, v: Number(item.promedio.toFixed(2)) });
        series.EUR.push({ d, v: Number((item.promedio / eur).toFixed(2)) });
      }
    }
  }

  if (usdtHistRes.status === "fulfilled" && Array.isArray(usdtHistRes.value)) {
    for (const item of usdtHistRes.value.slice(-90)) {
      if (item?.fecha && item?.promedio > 0) {
        series.USDT.push({ d: String(item.fecha).slice(0, 10), v: Number(item.promedio.toFixed(2)) });
      }
    }
  }

  if (btcKlinesRes.status === "fulfilled" && Array.isArray(btcKlinesRes.value)) {
    for (const candle of btcKlinesRes.value) {
      const openMs = Number(candle[0]);
      const closeVal = Number(candle[4]);
      if (Number.isFinite(openMs) && closeVal > 0) {
        series.BTC.push({ d: new Date(openMs).toISOString().slice(0, 10), v: Number(closeVal.toFixed(2)) });
      }
    }
  }

  const historyPayload = {
    updated_at_epoch_ms: now.getTime(),
    series,
  };

  const outDir = join(process.cwd(), "public");
  await mkdir(outDir, { recursive: true });
  await writeFile(join(outDir, "rates"), JSON.stringify(ratesPayload));
  await writeFile(join(outDir, "rates.json"), JSON.stringify(ratesPayload));
  await writeFile(join(outDir, "history"), JSON.stringify(historyPayload));
  await writeFile(join(outDir, "history.json"), JSON.stringify(historyPayload));
  await writeFile(
    join(outDir, "_headers"),
    `/*\n  Access-Control-Allow-Origin: *\n  Content-Type: application/json; charset=utf-8\n  Cache-Control: public, max-age=300, stale-while-revalidate=3600\n`
  );

  console.log("Snapshot generado con éxito:", ratesPayload.updated_at);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
