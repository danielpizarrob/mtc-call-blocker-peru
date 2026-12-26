# Technical Design: MTC Call Blocker Perú

## 1. Arquitectura General
La aplicación sigue una arquitectura modular ligera orientada a rendimiento en el hilo de `CallScreeningService`:

```
app/src/main/
├── AndroidManifest.xml
├── res/raw/mtc_authorized_ranges.json
└── java/com/danielpizarro/mtccallblocker/
    ├── MtcCallBlockerApp.kt              # Inicialización de repositorio y WorkManager
    ├── data/
    │   ├── NumberNormalizer.kt           # Normalización pura de números telefónicos (PE)
    │   ├── MtcModels.kt                  # Modelos de datos (Ranges, BlockLog, Decision)
    │   ├── MtcRepository.kt              # Caché en memoria, JSON local/remoto, DataStore, logs
    │   └── RangesSyncWorker.kt           # Worker periódico de actualización (WorkManager)
    ├── service/
    │   └── MtcCallBlockerService.kt      # CallScreeningService nativo
    └── ui/
        ├── MainActivity.kt               # Entry point Compose + RoleManager
        ├── MainViewModel.kt              # Estado reactivo (StateFlow) y acciones UI
        └── theme/Theme.kt                # Material 3 Theme
```

## 2. Decisiones Clave de Diseño

### 2.1 Rendimiento en `CallScreeningService`
`onScreenCall` tiene una ventana estricta (~5 segundos máximo en Android antes de dejar pasar la llamada).
- **Caché en memoria:** `MtcRepository` mantiene en memoria (`@Volatile` / estructuras inmutables `Set<String>` y `List<String>`) los prefijos autorizados, la lista negra manual y los flags de configuración. No se realiza parsing JSON en `onScreenCall`.
- **Consulta de contactos:** Solo se ejecuta `ContactsContract.PhoneLookup` cuando el toggle `allowContacts` está activo y el permiso `READ_CONTACTS` está concedido.

### 2.2 Persistencia
- **DataStore Preferences:** Almacena `strictWhitelistEnabled` (default `true`), `allowContactsEnabled` (default `true`), `blockSerie500Enabled` (default `true`), `remoteJsonUrl` (default apuntando al raw de GitHub del repo), y `lastSyncStatus`.
- **Archivos en `context.filesDir`:**
  - `mtc_authorized_ranges.json`: copia actualizada descargada remotamente; fallback a `res/raw/mtc_authorized_ranges.json` si no existe o falla el parseo.
  - `manual_blacklist.json`: lista de números o prefijos bloqueados manualmente.
  - `blocked_calls_log.json`: historial circular (últimos 100 eventos) para inspección en UI/QA.

### 2.3 Normalización de Números (`NumberNormalizer.kt`)
- Elimina espacios, guiones, paréntesis y caracteres no numéricos excepto el `+` inicial.
- Maneja prefijo internacional de Perú `+51` o `51` sin mutilar números locales válidos (ej. un fijo de provincia de 8 dígitos o móvil de 9 dígitos que no empiece con `51` o que tenga longitud > 9 al incluir `51`).
- Preserva números cortos de emergencia (`105`, `106`, `110`, `116`, etc.) y prefijos de red inteligente (`0800...`, `0801...`, `0802...`).

### 2.4 Configuración de Respuesta al Bloquear
Para facilitar pruebas de QA en Samsung One UI (Android 13):
- `setDisallowCall(true)`
- `setRejectCall(true)`
- `setSkipNotification(true)`
- `setSkipCallLog(false)` (mantiene registro en el marcador nativo para verificación QA).
