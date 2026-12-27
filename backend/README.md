# Backend 100 % Gratuito para 30 Millones de Usuarios — Calculadora Venezuela

Este directorio incluye **dos opciones 100 % gratuitas** compatibles con la app Android (ambas entregan el mismo formato JSON con caché HTTP, `ETag` y CORS abierto, sin guardar fotos ni datos personales):

## Opción 1 (RECOMENDADA PARA 30M+ USUARIOS A $0/MES): Cloudflare Pages Estático + GitHub Actions

Cloudflare Pages ofrece **peticiones ilimitadas y ancho de banda ilimitado gratis**. En vez de ejecutar un servidor o cobrar por lectura de base de datos (como Firebase o Supabase), un flujo de GitHub Actions corre cada 15 minutos el script `scripts/build_static_snapshot.mjs` y publica dos archivos estáticos diminutos (`rates` y `history`, < 15 KB) en la red CDN global de Cloudflare.

1. Ejecuta localmente para probar:
   ```bash
   cd backend
   node scripts/build_static_snapshot.mjs
   ```
2. Publica `backend/public/` en **Cloudflare Pages** (o con `npx wrangler pages deploy public --project-name calculadora-vzla-rates`).
3. Coloca la URL resultante (ej. `https://calculadora-vzla-rates.pages.dev`) en **Ajustes → URL de Cloudflare** o en `RATES_API_BASE_URL` antes de compilar el AAB de Google Play.

## Opción 2: Cloudflare Workers + D1 + Edge Cache API

Incluye caché en el borde (`caches.default`) + `ETag` (`304 Not Modified`) para servir `/rates`, `/history`, `/config` y `/health` sin consultar D1 en cada petición:

```bash
cd backend
npx wrangler d1 create calculadora-venezuela-db
npx wrangler d1 execute calculadora-venezuela-db --file=./schema.sql
npx wrangler deploy
```

## Protección en el cliente Android

La app Android incluye además:
- **OkHttp HTTP Disk Cache (5 MB)** respetando `Cache-Control` y `304 Not Modified`.
- **TTL local de 15 minutos + Jitter aleatorio (0–120 s)** para evitar avalanchas simultáneas (*thundering herd*).
- **Filtro anti-valores atípicos** en series históricas y cero datos inventados (*zero dummy data*).
