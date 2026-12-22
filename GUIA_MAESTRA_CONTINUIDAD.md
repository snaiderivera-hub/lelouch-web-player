# Guía Maestra de Continuidad y Recuperación — Proyecto Lelouch IPTV

> **Propósito:** Este documento sirve como punto de entrada oficial si cambias de Windows, formateas tu PC o abres el proyecto con una nueva sesión de Antigravity. Contiene la arquitectura exacta, archivos críticos que debes respaldar, pasos de instalación en un Windows nuevo, comandos de compilación/release y reglas inquebrantables del proyecto.

---

## 1. Mapa de Carpetas y Archivos Clave

| Ruta | Qué es | Versión actual | Paquete Android (`applicationId`) |
|---|---|---|---|
| `lelouch-android/` | **APK Personal (`LELOUCH`)** con sincronización en Supabase, auto-actualizador (`version.json`) y panel **🔑 Licencias Standalone** en Ajustes. | `1.0.166` (`1000166`) | `com.lelouch.player` |
| `lelouch-android-standalone/` | **APK Pública/Compartible (`Lelouch Player`)** sin Supabase para listas (cada usuario mete su M3U/Xtream manual), protegida con **código de acceso + límite de dispositivos**. | `1.0.3` (`1000003`) | `com.lelouch.player.standalone` |
| `supabase_app_licenses.sql` | Script SQL de Supabase para crear `app_licenses`, `app_license_devices` y la función RPC `verify_app_license`. | Activo en Supabase | — |
| `version.json` | Manifiesto remoto leído por el auto-actualizador de la APK personal (`lelouch-android`). | `1.0.166` | — |
| `AGENTS.md` | Reglas oficiales del proyecto (FASE 31 Guardarraíles, FASE 33 MREA, FASE 34 Zona Blindada). | Obligatorio | — |
| `CANALES_FROZEN_ZONE.md` | Especificación de la **Zona Blindada** de reproducción en vivo (PROHIBIDO modificar en `lelouch-android`). | Obligatorio | — |
| `HERRAMIENTAS/` | Utilidades locales (no se incluyen en los commits de releases Android). | Local | — |

---

## 2. CRÍTICO — Qué respaldar ANTES de cambiar o formatear Windows

GitHub guarda todo el código fuente, **PERO los archivos de firma (keystores) están excluidos en `.gitignore` por seguridad**. Si los pierdes, Android no permitirá actualizar las APKs ya instaladas sin desinstalar y perder los datos de los usuarios.

**Respalda en un USB o nube privada antes de formatear:**
1. `lelouch-android/keystore.properties` y el archivo `.jks` / `.keystore` al que apunta.
2. `lelouch-android-standalone/keystore.properties` y su archivo `.jks` / `.keystore`.
3. *(Opcional)* `lelouch-android/local.properties` y `lelouch-android-standalone/local.properties` (solo contienen `sdk.dir=...`; en un Windows nuevo se regeneran apuntando a tu nuevo Android SDK).

---

## 3. Cómo levantar el entorno en un Windows nuevo (desde cero)

1. **Instalar herramientas base:**
   - **Git for Windows** (incluye Git Credential Manager para autenticarse con GitHub).
   - **Java JDK 17** (Eclipse Temurin 17 o Android Studio embedded JBR) y configurar `JAVA_HOME`.
   - **Android Studio** (o Android SDK Command-Line Tools) instalando:
     - `Android SDK Platform 34` (`compileSdk = 34`, `targetSdk = 34`, `minSdk = 24`)
     - `Android SDK Build-Tools 34.x`
     - `Android SDK Platform-Tools` (`adb.exe`)
2. **Clonar el repositorio:**
   ```powershell
   git clone https://github.com/snaiderivera-hub/lelouch-web-player.git
   ```
3. **Restaurar archivos locales privados:**
   - Copiar tus `keystore.properties` y `.jks` respaldados dentro de `lelouch-android/` y `lelouch-android-standalone/`.
   - Crear `local.properties` en ambas carpetas con la ruta de tu Android SDK:
     ```properties
     sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
     ```
4. **Si cambiaste de proyecto Supabase en el futuro:**
   - Ejecutar `supabase_app_licenses.sql` en *Supabase → SQL Editor*.

---

## 4. Arquitectura y Diferencias Exactas entre las 2 APKs

Ambas APKs comparten el mismo motor estable de reproducción (Media3 ExoPlayer + LibVLC fallback `.m3u8 -> .ts`, EPG "Ahora y Sigue", consola naranja de descarga en TV Box, parser Xtream tolerante y buscador móvil sin pérdida de teclado).

### A. APK Personal (`lelouch-android`)
- **Uso:** Exclusiva del propietario (teléfono y TV Box).
- **Supabase:** Sincroniza tus listas IPTV (`playlists`), filtros de categorías y administra las licencias de la Standalone.
- **Panel de administración:** *Ajustes (Móvil) → 🔑 Licencias Standalone* (`MobileLicenseManagerModal.kt` + `AppLicenseAdminClient.kt`).
  - Permite crear códigos (auto o manual), límite de dispositivos (`1`, `2`, `3`, `5`), vigencia (`7d`, `15d`, `30d`, `90d`, `1 año`, `∞`), copiar código, renovar `+30d`, liberar equipos, pausar/activar y eliminar.
- **Auto-actualizador:** Lee `version.json` en `main` y descarga `app-release.apk` desde GitHub Releases (`ver.X.Y.Z`).

### B. APK Standalone (`lelouch-android-standalone`)
- **Uso:** Para compartir con terceros (amigos/clientes) en teléfono o Android TV.
- **Aislamiento total de listas:** `ClientSecretVault.supabaseBaseUrl()` y `supabaseKey()` devuelven `""`; `AuthRepositoryImpl` y `CategoryFilterSyncManager` operan 100% en local (DataStore/Room). Cada usuario agrega/elimina sus propias listas M3U o Xtream Codes.
- **Puerta de activación por código:** `LicenseGateScreen.kt` + `StandaloneLicenseVerifier.kt`.
  - Al abrir la app, valida el código + `Settings.Secure.ANDROID_ID` + modelo del dispositivo llamando únicamente al RPC `verify_app_license` en Supabase (con margen offline de 24h si ya estaba activada).
- **Resiliencia extra en Standalone:**
  - `LelouchPlayerEngine.kt` incluye `TlsFallbackInterceptor()` para que URLs `https://...:8080` sin SSL caigan automáticamente a `http://` sin quedarse en pantalla negra.
  - En Ajustes móvil siempre está visible el botón de eliminar lista incluso con 1 sola lista.
  - `AppUpdateManager.checkForUpdates()` desactivado para no sobreescribir la standalone con la APK personal.

---

## 5. Comandos Diarios (Windows PowerShell)

### Compilar APK Personal (`lelouch-android`)
```powershell
Set-Location .\lelouch-android
.\gradlew.bat :app:assembleRelease
# Salida: lelouch-android\app\build\outputs\apk\release\app-release.apk
```

### Compilar APK Standalone (`lelouch-android-standalone`)
```powershell
Set-Location .\lelouch-android-standalone
.\gradlew.bat :app:assembleRelease
# Salida: lelouch-android-standalone\app\build\outputs\apk\release\app-release.apk
```

### Instalar por ADB
- **Teléfono por USB:**
  ```powershell
  adb devices -l
  adb -s <SERIAL> install -r .\lelouch-android\app\build\outputs\apk\release\app-release.apk
  adb -s <SERIAL> install -r .\lelouch-android-standalone\app\build\outputs\apk\release\app-release.apk
  ```
- **TV Box por Wi-Fi (ej. `192.168.18.17:5555`):**
  ```powershell
  adb connect 192.168.18.17:5555
  adb -s 192.168.18.17:5555 install -r .\lelouch-android\app\build\outputs\apk\release\app-release.apk
  ```

### Incremento de versión obligatorio antes de cada Release
- Fórmula `versionCode`: `major * 1000000 + minor * 1000 + patch` (ej. `1.0.167` → `1000167`).
- En **`lelouch-android`**: actualizar `lelouch-android/app/build.gradle.kts` **y** `version.json` en la raíz, hacer `git commit` + `git push origin main`, y crear GitHub Release con tag `ver.1.0.167` subiendo **solo** `app-release.apk` (para que el auto-actualizador funcione correctamente).
- En **`lelouch-android-standalone`**: actualizar `lelouch-android-standalone/app/build.gradle.kts` (`1.0.3` → `1.0.4`, `1000004`) manteniendo siempre el mismo `applicationId` y el mismo keystore.

---

## 6. Instrucciones para una Nueva Sesión de Antigravity

Si abres este proyecto en un Windows nuevo o conversación nueva, pega esto al agente:

> *"Lee `AGENTS.md`, `CANALES_FROZEN_ZONE.md` y `GUIA_MAESTRA_CONTINUIDAD.md` antes de hacer cambios. Respeta FASE 33 (MREA: evidencia primero y pedir aprobación antes de editar) y FASE 34 (Zona Blindada de canales en vivo en `lelouch-android`). Cuando te pida una mejora general, aplícala tanto en `lelouch-android` como en `lelouch-android-standalone` manteniendo aislada la configuración de cada una."*

### Checklist rápido de reglas inquebrantables
- **NO tocar** `lelouch-android/core/player/src/main/java/com/lelouch/core/player/LelouchPlayerEngine.kt` (motor en vivo), `PlayerConfig.kt` ni la sintonía numérica/D-Pad de `TvHomeScreen.kt` (FASE 34).
- **NO subir** `keystore.properties`, `*.jks`, `local.properties` ni archivos `.apk` a Git.
- **NO exponer** credenciales, contraseñas IPTV ni `SUPABASE_SERVICE_ROLE_KEY` en logs o respuestas.
- **NO incluir** scripts utilitarios de `HERRAMIENTAS/` en los commits de releases Android.
