# Calculadora Venezuela

**Rápida. Clara. Sin conexión.**

Aplicación Android nativa (Kotlin + Jetpack Compose + Material 3) gratuita para usuarios venezolanos, diseñada para convertir precios entre **Bolívares (Bs), Dólares (USD), Euros (EUR) y Pesos Colombianos (COP)** con aritmética decimal exacta (`BigDecimal`), escanear precios de anaquel mediante **OCR 100 % local**, calcular vueltos multimoneda, administrar listas de compra con presupuesto y operar con conexiones lentas o sin internet.

---

## Características principales

- **Arranque directo en la calculadora**: sin registro obligatorio, sin pantalla de bienvenida extensa y sin permisos innecesarios.
- **Conversión exacta (`BigDecimal`)**: teclado numérico integrado para uso con una sola mano, formato venezolano por defecto (`1.234,56`) y soporte internacional (`1,234.56`), intercambio animado de monedas, monedas favoritas reordenables y compartir por WhatsApp.
- **Tasas en tres modos**:
  - **Automático**: consulta primero tu Cloudflare Worker configurable (si está definido) o APIs públicas gratuitas sin clave (`ve.dolarapi.com` + `open.er-api.com`).
  - **Manual**: permite fijar una tasa personalizada mostrando siempre la etiqueta *Tasa manual*.
  - **Sin conexión**: conserva la última tasa guardada en Room y muestra explícitamente *“Sin conexión. Usando la última tasa guardada.”*.
- **Escáner OCR local (`Escanear precio`)**: CameraX + ML Kit Text Recognition en el dispositivo + selector de fotos sin permisos (Android Photo Picker). Nunca sube imágenes a servidores. Detecta `$ 12,99`, `12.99 USD`, `US$ 8.50`, `Bs. 1.250,50`, `12,99`, múltiples precios, baja confianza e imágenes demasiado oscuras.
- **Calculadora de vuelto**: soporta pagos en la misma o distinta moneda, muestra vuelto o faltante, equivalente en bolívares y compartir limpio para WhatsApp.
- **Lista de compra local**: múltiples listas, productos con cantidad/precio/moneda, marcado de comprados, presupuesto disponible y totales simultáneos en USD y Bs.
- **Historial local**: filtros por tipo (Conversión, Escaneo, Vuelto), tasa usada, etiqueta Automática/Manual, repetir, compartir y borrar.
- **Widget Android adaptable** (pequeño y mediano con temas Crema y Azul marino) y **4 App Shortcuts** (*Escanear precio*, *Calcular vuelto*, *USD a Bs*, *Última operación*).

---

## Cómo ejecutar el proyecto Android

### Requisitos
- Android Studio Ladybug / Meerkat o superior.
- JDK 11+.
- Dispositivo o emulador con Android 8.0 (API 26) o superior (compatible desde minSdk 24).

### Ejecución rápida sin backend (datos de ejemplo y APIs públicas)
La aplicación funciona inmediatamente al compilar sin configurar ningún servidor:
1. Abre el proyecto en Android Studio o ejecuta desde la raíz:
   ```bash
   ./gradlew assembleDebug
   ```
2. Para ejecutar la suite de pruebas unitarias (conversiones, redondeos, vuelto, errores de formato y parser OCR):
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
3. Si no hay conexión a internet en el primer arranque, la app utiliza una tasa referencial guardada de ejemplo (`1 USD = 456,20 Bs`) con el indicador visible de modo sin conexión.

---

## Variables de configuración

La URL del backend opcional de Cloudflare Workers es **pública (no secreta)** y se configura sin modificar código fuente mediante cualquiera de estas dos opciones:

1. **En tiempo de compilación** (variable de entorno o propiedad Gradle):
   ```bash
   RATES_API_BASE_URL="https://calculadora-venezuela-api.TU-SUBDOMINIO.workers.dev" ./gradlew assembleRelease
   ```
   O pasando la propiedad a Gradle:
   ```bash
   ./gradlew assembleDebug -PRATES_API_BASE_URL=https://calculadora-venezuela-api.TU-SUBDOMINIO.workers.dev
   ```
2. **En tiempo de ejecución dentro de la app**: abre **Ajustes → Tasas de cambio → Endpoint Cloudflare Workers**, pega la URL de tu Worker y pulsa **Guardar y probar conexión (`/health`)**.

---

## Cómo conectar el backend gratuito (Cloudflare Workers + D1)

La carpeta `/backend` contiene un backend completo y gratuito diseñado para la capa Free de Cloudflare. **No guarda fotos, recibos, historial ni listas de compra de los usuarios**; solo almacena tasas referenciales y configuración pública.

### Endpoints incluidos
- `GET /rates` — Devuelve tasas base USD (`VES`, `EUR`, `COP`), fuente y fecha de actualización.
- `GET /config` — Devuelve versión mínima recomendada e intervalo de actualización.
- `GET /health` — Verifica conectividad con D1 (`{ "status": "ok", "database": "d1" }`).

### Pasos de despliegue con Wrangler
```bash
cd backend

# 1. Inicia sesión en Cloudflare
npx wrangler login

# 2. Crea la base de datos gratuita D1
npx wrangler d1 create calculadora_venezuela_db
# Copia el database_id resultante y colócalo en backend/wrangler.toml

# 3. Crea las tablas e inserta datos de ejemplo iniciales
npx wrangler d1 execute calculadora_venezuela_db --remote --file=./schema.sql

# 4. Despliega el Worker (incluye cron automático cada 30 minutos)
npx wrangler deploy
```

Tras desplegar, copia la URL `https://calculadora-venezuela-api.<tu-cuenta>.workers.dev` y configúrala mediante `RATES_API_BASE_URL` o en **Ajustes** de la app. Si el Worker deja de responder, la aplicación continúa operando con respaldo automático y modo sin conexión.

---

## Textos base para Google Play Store

### Título de la aplicación (21 / 30 caracteres)
`Calculadora Venezuela`

### Descripción breve (76 / 80 caracteres)
`Convierte Bs, USD, EUR y COP al instante, escanea precios y calcula vueltos.`

### Descripción completa sugerida
```text
Calculadora Venezuela — Rápida. Clara. Sin conexión.

Convierte precios en segundos entre Bolívares (Bs), Dólares (USD), Euros (EUR) y Pesos Colombianos (COP) con cálculos decimales exactos y una interfaz clara pensada para usar con una sola mano.

¿Qué puedes hacer con Calculadora Venezuela?

• Conversor instantáneo multimoneda: escribe el monto con el teclado integrado, intercambia monedas en un toque y comparte resultados listos para WhatsApp.
• Tasas claras y transparentes: modo automático con actualización en segundo plano, modo manual personalizado y funcionamiento sin conexión usando tu última tasa guardada con aviso visible.
• Escáner de precios 100 % local (OCR): enfoca una etiqueta del supermercado o elige una imagen de tu galería para detectar el precio y ver su equivalente en Bs, USD, EUR y COP. Las imágenes se procesan únicamente en tu teléfono y nunca se suben a servidores.
• Calculadora de vuelto: verifica el vuelto o el monto faltante incluso cuando pagas en una moneda diferente, con conversión directa a bolívares.
• Lista de compra con presupuesto: agrega productos, controla tu gasto estimado en USD y Bs, marca lo que ya compraste y comparte la lista fácilmente.
• Historial y accesos rápidos: repite operaciones recientes, usa el widget en tu pantalla de inicio o mantén presionado el icono para abrir el escáner o el vuelto al instante.

Privacidad ante todo:
• Sin cuentas ni registro obligatorio.
• Sin subida de fotos ni recibos.
• Tus listas e historial permanecen únicamente en tu dispositivo y puedes borrarlos en cualquier momento.
• Permisos mínimos: la cámara solo se solicita cuando decides escanear un precio.

Aviso: Las tasas de cambio son referenciales y pueden variar según comercios o entidades.
```
