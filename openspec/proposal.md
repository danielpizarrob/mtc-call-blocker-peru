# Proposal: MTC Call Blocker Perú (MVP)

## 1. Problema y Contexto
En el Perú, las llamadas de spam comercial y suplantación de identidad (*spoofing*) continúan afectando a los usuarios móviles. Aunque el Ministerio de Transportes y Comunicaciones (MTC) habilitó la **Serie 500** para llamadas de telemarketing, diversos centros de llamadas operan fuera de dicha serie o utilizan numeración no asignada, inválida o falsificada.

## 2. Solución Propuesta
Desarrollar una aplicación Android nativa (**Kotlin + Jetpack Compose**) que actúe como servicio predeterminado de filtrado de llamadas (`CallScreeningService`) bajo una estrategia híbrida de **Lista Blanca (Whitelist MTC) + Lista Negra (Blacklist)**:

1. **Excepciones seguras:** Permitir siempre números de emergencia y contactos guardados del usuario (si el permiso `READ_CONTACTS` está concedido y el toggle está activo).
2. **Lista Negra Manual y Serie 500:** Bloquear números agregados manualmente por el usuario y, opcionalmente (activo por defecto), numeración de 9 dígitos que inicie con `500`.
3. **Modo Estricto Whitelist MTC:** Bloquear por defecto cualquier número entrante que **no** pertenezca a los prefijos/rangos autorizados por el MTC (Móvil, Fija y Red Inteligente `0800`/`0801`/`0802`) cargados desde un JSON estructurado.

## 3. Alcance del MVP
- **Plataforma:** Android 10+ (`minSdk = 29`, `targetSdk = 34`, `compileSdk = 34`).
- **Dispositivo objetivo de QA:** Samsung Galaxy S20 FE (Android 13 / One UI).
- **Sin backend propio:** Base de datos inicial embebida en `res/raw/mtc_authorized_ranges.json` con soporte de actualización remota vía URL JSON hacia `context.filesDir` y verificación periódica opcional mediante `WorkManager`.
- **Herramientas de QA integradas:** Simulador de llamadas en UI, historial de llamadas evaluadas/bloqueadas con motivo exacto, y logging estructurado con tag `MtcCallBlocker` para `adb logcat`.
- **CI/CD:** Compilación automatizada en GitHub Actions generando `app-debug.apk` en cada push a `main`.
