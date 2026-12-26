# MTC Call Blocker Perú (MVP)

Aplicación Android nativa (**Kotlin + Jetpack Compose**) que utiliza `android.telecom.CallScreeningService` para bloquear llamadas de spam comercial y *spoofing* en Perú aplicando una estrategia de **Lista Blanca (MTC) + Lista Negra Manual / Serie 500**.

## Características principales
- **Rol nativo `ROLE_CALL_SCREENING`:** Solicita ser el identificador y bloqueador de llamadas predeterminado sin requerir permisos invasivos de lectura de historial global.
- **Orden estricto de evaluación (`onScreenCall`):**
  1. Números de emergencia (`105`, `106`, `116`, etc.) → **Permitir**
  2. Contactos del usuario (si `READ_CONTACTS` está activo) → **Permitir**
  3. Lista Negra Manual → **Bloquear**
  4. Serie 500 (9 dígitos iniciando en `500`, activo por defecto) → **Bloquear**
  5. Modo Estricto Whitelist MTC (Móvil, Fija, Red Inteligente `0800`/`0801`/`0802`) → **Bloquear si no coincide**
- **Actualización remota sin recompilar:** Descarga el JSON de rangos desde una URL configurable (por ejemplo, `raw.githubusercontent.com`) y lo guarda en `context.filesDir` con respaldo automático en `res/raw/mtc_authorized_ranges.json` y sincronización periódica vía `WorkManager`.
- **Herramientas de QA integradas:** Simulador de llamadas en pantalla, historial de eventos en orden inverso y logs detallados bajo el tag `MtcCallBlocker`.

---

## Fuentes oficiales del MTC (Perú)
Antes de ejecutar el script de conversión, descarga manualmente los archivos Excel (`.xlsx`) oficiales publicados por el Ministerio de Transportes y Comunicaciones:

- **Numeración Móvil:** https://www.gob.pe/institucion/mtc/informes-publicaciones/334400-numeracion-movil
- **Numeración Fija:** https://www.gob.pe/institucion/mtc/informes-publicaciones/343552-numeracion-fija
- **Red Inteligente (`0800` / `0801` / `0802`):** https://www.gob.pe/institucion/mtc/informes-publicaciones/340438-numeracion-para-las-facilidades-de-red-inteligente

## Generar `mtc_authorized_ranges.json` desde los Excel del MTC
Instala `openpyxl` y ejecuta `convert_mtc_excel.py`:

```bash
pip install openpyxl
python convert_mtc_excel.py \
  --movil numeracion_movil.xlsx \
  --fija numeracion_fija.xlsx \
  --red-inteligente numeracion_red_inteligente.xlsx \
  --output app/src/main/res/raw/mtc_authorized_ranges.json
```

## Alojar y actualizar el JSON desde GitHub
1. Sube el `mtc_authorized_ranges.json` actualizado a la rama `main` de este repositorio (`danielpizarrob/mtc-call-blocker-peru`).
2. La URL raw queda disponible en:
   ```
   https://raw.githubusercontent.com/danielpizarrob/mtc-call-blocker-peru/main/app/src/main/res/raw/mtc_authorized_ranges.json
   ```
3. En la app, abre la sección **Base de Datos MTC** y presiona **"Actualizar lista ahora"** para descargar la nueva versión sin recompilar el APK.

---

## Compilación automática (GitHub Actions) e instalación en Samsung S20 FE
Cada push a `main` ejecuta `.github/workflows/build-apk.yml`, corre los tests unitarios y publica `app-debug.apk` como artifact (`mtc-call-blocker-debug-apk`).

1. Ingresa a la pestaña **Actions** del repositorio en GitHub y descarga el artifact **`mtc-call-blocker-debug-apk`**.
2. Descomprime el `.zip` para obtener `app-debug.apk`.
3. Instala en tu Samsung S20 FE (Android 13 / One UI) por USB con Depuración USB activa:
   ```bash
   adb install -r app-debug.apk
   ```
   *(O transfiere el `.apk` al teléfono e instálalo mediante sideloading habilitando "Instalar aplicaciones desconocidas").*
4. Abre la app y toca **"Activar como bloqueador predeterminado"**.

## Inspección de logs en vivo (QA)
Para ver cada llamada evaluada y su motivo en tiempo real desde la PC:

```bash
adb logcat -s MtcCallBlocker
```
