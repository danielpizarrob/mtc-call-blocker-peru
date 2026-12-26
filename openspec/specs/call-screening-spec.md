# Spec: Call Screening & Number Normalization

## 1. Normalización (`NumberNormalizer.normalize(raw: String): String`)
Dado un número entrante `raw`:
1. Remover espacios, guiones `-`, paréntesis `( )`, puntos `.` y cualquier carácter que no sea dígito ni `+`.
2. Si inicia con `+51`, remover `+51`.
3. Si inicia con `0051`, remover `0051`.
4. Si inicia con `51` y la longitud restante es >= 7 dígitos (ej. `51987654321` -> `987654321`, `5114445566` -> `14445566`, `5144223344` -> `44223344`), remover `51`. No remover `51` si el resultado tendría menos de 7 dígitos (para proteger números cortos o especiales).
5. Retornar cadena solo de dígitos (si el número era vacío o privado/oculto, retornar `""`).

## 2. Orden Estricto de Evaluación (`evaluateCall`)
Dado un `rawNumber` y la configuración actual:

| Orden | Condición | Acción | Motivo (`BlockReason`) |
|---|---|---|---|
| 1 | `normalized` está en `emergency_numbers` | **PERMITIR** | `ALLOWED_EMERGENCY` |
| 2 | `allowContactsEnabled == true` y permiso `READ_CONTACTS` concedido y número existe en Contactos | **PERMITIR** | `ALLOWED_CONTACT` |
| 3 | `normalized` coincide exactamente o inicia con algún prefijo en `manualBlacklist` | **BLOQUEAR** | `MANUAL_BLACKLIST` |
| 4 | `blockSerie500Enabled == true` y `normalized.length == 9` y `normalized.startsWith("500")` | **BLOQUEAR** | `SERIE_500` |
| 5 | `strictWhitelistEnabled == true` y `normalized` NO inicia con ningún prefijo de `mobile_prefixes`, `fixed_prefixes` o `intelligent_network_prefixes` (ni es vacío permitido) | **BLOQUEAR** | `NOT_IN_MTC_WHITELIST` |
| 6 | Cualquier otro caso | **PERMITIR** | `ALLOWED_MTC_OR_DEFAULT` |

> **Nota sobre llamadas privadas/ocultas (`normalized == ""`):** En modo estricto Whitelist MTC, un número vacío/oculto no coincide con ningún prefijo autorizado, por lo que será bloqueado con `NOT_IN_MTC_WHITELIST`.

## 3. Efecto en `CallScreeningService`
- Si la decisión es **BLOQUEAR**:
  - `CallResponse.Builder().setDisallowCall(true).setRejectCall(true).setSkipNotification(true).setSkipCallLog(false).build()`
  - Guardar evento en `blocked_calls_log` (timestamp, raw, normalized, reason).
  - Emitir `Log.i("MtcCallBlocker", "BLOCKED raw=... norm=... reason=...")`.
- Si la decisión es **PERMITIR**:
  - `CallResponse.Builder().setDisallowCall(false).build()`
  - Emitir `Log.d("MtcCallBlocker", "ALLOWED raw=... norm=... reason=...")`.
