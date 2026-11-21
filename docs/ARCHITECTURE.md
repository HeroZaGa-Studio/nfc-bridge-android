# Arquitectura de NFC Bridge Android

## 1. Visión General
**NFC Bridge Android** es un monorepo modular desarrollado en **Kotlin + Jetpack Compose + Gradle Multi-módulo**. Su propósito es transformar un smartphone Android en un lector/escritor de tarjetas y emulador de lector NFC de grado profesional y baja latencia para computadoras con Windows, comunicándose a través de 4 vías de transporte (Wi-Fi Local, Wi-Fi Direct, Bluetooth SPP y USB con cable).

El repositorio compila dos aplicaciones con personalidades e instaladores distintos a partir de una única base de código:
1. **NFC Bridge Lite (`com.nfcbridge.lite`)**: Cliente enfocado exclusivamente en actuar como puente/antena transparente hacia la PC. Máxima eficiencia de batería, peso mínimo de APK y permisos acotados.
2. **NFC Bridge Tools (`com.nfcbridge.tools`)**: Suite integral con 5 pestañas de control (Sync, Leer, Escribir, Otro, Tareas), análisis de bajo nivel de chips (NTAG215, Mifare, IsoDep), volcados `.bin`, edición NDEF completa y HCE (Host Card Emulation).

---

## 2. Mapa de Dependencias entre Módulos

```text
                  ┌──────────────┐
                  │ core-protocol│  (Kotlin puro / JVM / Tests veloces)
                  └──────┬───────┘
                         ▲
            ┌────────────┼────────────┐
            │            │            │
     ┌──────┴──────┐     │            │
     │   core-ui   │     │            │  (Componentes M3, tema, LEDs, tipografías)
     └──────┬──────┘     │            │
            │            │            │
            ▼            │            │
     ┌─────────────┐     │            │
     │ core-bridge ├─────┘            │  (NFC ReaderMode, 4 transportes, modo reposo, servicio)
     └──────┬──────┘                  │
            │                         │
      ┌─────┴──────┐                  │
      │            ▼                  │
      │     ┌─────────────┐           │
      │     │ core-tools  ├───────────┘  (NDEF, dumps .bin, HCE, automatizaciones)
      │     └──────┬──────┘
      ▼            ▼
┌──────────┐ ┌──────────┐
│ app-lite │ │app-tools │
└──────────┘ └──────────┘
```

### Reglas de Diseño del Grafo:
- **Sin dependencias circulares:** Las dependencias fluyen siempre hacia abajo/adentro.
- **`app-lite` NUNCA depende de `core-tools`:** Garantiza que el APK de Lite esté libre del overhead de librerías criptográficas, motores de scripting de tareas o generadores NDEF complejos.
- **`core-protocol` es Kotlin puro:** No incluye dependencias de `android.*`, lo que permite ejecutar pruebas unitarias instantáneas en milisegundos en la JVM sin emuladores ni Robolectric.
- **`core-ui` unifica la experiencia visual:** Tanto Lite como Tools comparten exactamente los mismos tokens visuales, tipografías personalizadas (*Wix Madefor Display*, *Instrument Sans*, *Spline Mono*) y componentes como el selector de colores y los indicadores LED de estado de conexión.

---

## 3. Detalle de Módulos

### 3.1. `core-protocol`
- **Responsabilidad:** Codificación y decodificación de tramas binarias bajo el protocolo `NFC-Bridge Protocol v1`.
- **Componentes clave:**
  - `FrameCodec`: Empaquetado `[Magic: 2B][Ver: 1B][Type: 1B][Seq: 2B][Len: 2B][Payload: NB][CRC: 2B]`.
  - `BinaryMessages`: Modelos de datos para `HELLO`, `HEARTBEAT`, `TAG_ATTACH`, `APDU_TRANSCEIVE`, `STATE_CHANGE`, `USB_CONTROL`.
  - `SecurityPinning`: Verificación de tokens de sesión y certificados efímeros TLS intercambiados vía código QR.

### 3.2. `core-ui`
- **Responsabilidad:** Sistema visual compartido basado en Material 3 y los diseños de Google Stitch.
- **Componentes clave:**
  - `theme/`: Paleta de alto contraste en modo oscuro (`#0A0D14`, `#121824`, acento electric-blue `#3B82F6`), soporte para paleta dinámica de Android 12+ (Material You) y selector de acento personalizado.
  - `typography/`: Familias tipográficas *Wix Madefor Display*, *Instrument Sans* y *Spline Mono*.
  - `components/`: Tarjeta de estado de PC, LED semafórico (Verde: Enlace activo y baja latencia, Ámbar: Enlazando o en reposo, Rojo: Desconectado o error), switches de hardware M3, badges de protocolo de transporte.
  - `dialogs/`: Modal de vinculación QR, modal de confirmación de desvinculación y selector de color hexadecimal.

### 3.3. `core-bridge`
- **Responsabilidad:** Motor de captura NFC en tiempo real, gestión de los 4 medios de transporte físico y ciclo de vida de fondo.
- **Componentes clave:**
  - `nfc/`: Gestión exclusiva de `NfcAdapter.enableReaderMode` con banderas `FLAG_READER_NFC_A`, `FLAG_READER_NFC_B`, `FLAG_READER_NFC_F`, `FLAG_READER_NFC_V`, `FLAG_READER_NO_PLATFORM_SOUNDS` y `FLAG_READER_SKIP_NDEF_CHECK` para garantizar latencia determinista inferior a 5 ms.
  - `transport/`:
    - `TcpTransport`: Socket cliente/servidor TCP optimizado con `TCP_NODELAY` y descubrimiento mDNS (Bonjour/ZeroConf).
    - `WifiDirectTransport`: Enlace punto a punto Wi-Fi Direct para casos donde no existe router local.
    - `BluetoothTransport`: Canal RFCOMM / Bluetooth Serial Port Profile (SPP).
    - `UsbTransport`: Detección de cable USB con prioridad de canal automática (mediante `AOA` - Android Open Accessory o `ADB Reverse Port Forwarding` con `127.0.0.1:45362`).
  - `sleep/`: **Modo Reposo Inteligente**. Dibuja un canvas negro absoluto (`#000000`) en pantallas OLED para reducir el consumo a menos del 2% por hora. Integra escuchadores de `Sensor.TYPE_ACCELEROMETER` y `Sensor.TYPE_PROXIMITY` para detectar cuando el teléfono reposa boca abajo en la mesa y bloquear toques accidentales mientras la antena NFC permanece al 100% activa.
  - `service/`: `BridgeForegroundService` con notificación persistente de baja intrusión, botón de pausa rápida y `QuickSettingsTileService` para encender/apagar el puente desde el panel rápido de Android.

### 3.4. `core-tools`
- **Responsabilidad:** Funcionalidades de análisis profundo y operaciones avanzadas con etiquetas NFC.
- **Componentes clave:**
  - `ndef/`: Parseador y generador de registros NDEF (Text, URI, vCard, MIME, Wi-Fi Setup, Bluetooth Pairing, App Launcher).
  - `chip/`:
    - Volcado completo de memoria a archivos planos `.bin` (compatible con volcados de Amiibo de 540 bytes para NTAG215).
    - Verificación y análisis de cabeceras OTP, bits de bloqueo (Lock bytes) y configuración de contraseñas PACK/PWD (NXP Mifare Ultralight EV1 / NTAG213/215/216).
  - `hce/`: Servicio de emulación de tarjeta `HostApduService` (ISO/IEC 7816-4 Tipo 4).
  - `profiles/`: Gestión de perfiles de emuladores y sincronización de colecciones con la app de escritorio.

### 3.5. `app-lite`
- **Responsabilidad:** Ensamblado de `NFC Bridge Lite`. Contiene únicamente la pantalla de control del puente con ranuras compactas, configuración básica y permisos esenciales (`NFC`, `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`).

### 3.6. `app-tools`
- **Responsabilidad:** Ensamblado de `NFC Bridge Tools`. Incorpora la barra de navegación inferior de 5 destinos (Sync, Leer, Escribir, Otro, Tareas), pantallas de volcado hexadecimal, editor de registros y permisos adicionales de conveniencia si se requieren automatizaciones de tareas.

---

## 4. Patrón de Presentación y Estado
- **Paradigma:** Unidirectional Data Flow (UDF) / MVI.
- **Manejo de Estado:** Cada pantalla expone un único `StateFlow<UiState>` inmutable emitido por su respectivo `ViewModel`.
- **Efectos Secundarios:** Los eventos únicos (vibración háptica de lectura, avisos SnackBar, apertura de cámara para QR) se gestionan a través de `SharedFlow` o canales (`Channel<UiEffect>`).
- **Inyección de Dependencias:** Diseñado para integración directa con Koin o manual constructor injection con ServiceLocators ligeros para acelerar tiempos de compilación.
