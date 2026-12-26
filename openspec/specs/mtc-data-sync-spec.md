# Spec: MTC Data & Remote Sync

## 1. Formato de `mtc_authorized_ranges.json`
```json
{
  "version": "2026-12-18",
  "mobile_prefixes": ["9"],
  "fixed_prefixes": ["1", "41", "42", "43", "44", "51", "52", "53", "54", "56", "61", "62", "63", "64", "65", "66", "67", "72", "73", "74", "76", "82", "83", "84"],
  "intelligent_network_prefixes": ["0800", "0801", "0802"],
  "emergency_numbers": ["105", "106", "110", "115", "116", "117", "118", "123", "911"]
}
```
> Nota sobre prefijos fijos: cuando se normaliza `+51 1 4445566`, queda `14445566` (Lima, prefijo `1`). En provincias como Arequipa (`054` -> `54`), el marcador entrante sin `0` llega como `54xxxxxx` (o `054xxxxxx`). El JSON y la normalización contemplan prefijos sin `0` inicial para fijos regionales y con `0` para `0800`/`0801`/`0802` (además de soportar `0` opcional en fijos si llega con `0`).

## 2. Estrategia de Carga (`MtcRepository`)
1. Al iniciar la app o el servicio, intentar leer `context.filesDir/mtc_authorized_ranges.json`.
2. Si no existe, está vacío o falla la validación JSON (debe contener `version` no vacía y al menos una lista de prefijos no vacía), cargar `R.raw.mtc_authorized_ranges`.
3. Poblar la caché inmutable en memoria.

## 3. Actualización Remota (`updateRangesFromUrl(url)`)
1. Validar que `url` comience con `http://` o `https://`.
2. Realizar petición HTTP GET con timeout razonable (15s).
3. Parsear y validar estructura JSON (`version`, `mobile_prefixes`, `fixed_prefixes`, `intelligent_network_prefixes`, `emergency_numbers`).
4. Si la versión es distinta (o más reciente) y válida, escribir atómicamente en `context.filesDir/mtc_authorized_ranges.json` y recargar caché en memoria.
5. Retornar `Result.success(newVersion)` o `Result.failure(exception)`.

## 4. Sincronización en Segundo Plano (`WorkManager`)
- `RangesSyncWorker` programado periódicamente (cada 24 horas, con restricción `NetworkType.CONNECTED`) usando la URL guardada en DataStore.
