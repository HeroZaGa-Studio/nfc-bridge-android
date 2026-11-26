# NFC Bridge Android (Monorepo)

Monorepo oficial en **Kotlin + Jetpack Compose** para las aplicaciones móviles de **NFC Bridge**:
1. **NFC Bridge Lite** (`com.nfcbridge.lite`): Cliente ligero enfocado exclusivamente en actuar como puente NFC transparente de ultra baja latencia hacia Windows.
2. **NFC Bridge Tools** (`com.nfcbridge.tools`): Suite completa con análisis de chips (NTAG215, Mifare), volcado `.bin`, editor NDEF, HCE (emulación) y pestaña de sincronización hacia Windows.

Ambas aplicaciones se compilan de forma independiente a partir de una arquitectura multi-módulo que comparte el 100% del motor de puente, sistema visual y protocolo de red.

---

## 📁 Estructura del Proyecto

```text
nfc-bridge-android/
├── docs/
│   ├── ARCHITECTURE.md          # Especificación detallada de arquitectura y módulos
│   ├── PROTOCOL.md              # Especificación del protocolo binario v1 (trama, opcodes, CRC)
│   ├── DESIGN.md                # Tokens de diseño y componentes de Google Stitch
│   └── stitch/                  # Prototipos interactivos exportados de Google Stitch
│       ├── lite/                # Prototipos HTML de NFC Bridge Lite
│       └── tools/               # Prototipos HTML de NFC Bridge Tools
│
├── gradle/
│   └── libs.versions.toml       # Catálogo centralizado de versiones y librerías
├── settings.gradle.kts          # Inclusión de los 6 módulos del monorepo
├── build.gradle.kts             # Configuración raíz de plugins de Gradle
│
├── core-protocol/               # [Kotlin JVM Puro] Codecs de tramas binarias, modelos y CRC-16
├── core-ui/                     # [Android Library] Tokens de diseño, fuentes, LEDs y temas
├── core-bridge/                 # [Android Library] ReaderMode NFC, 4 transportes, modo reposo y servicio
├── core-tools/                  # [Android Library] NDEF, dumps de chips, emulación HCE y tareas
├── app-lite/                    # [App Android] Ensamblado de NFC Bridge Lite (APK ligero)
└── app-tools/                   # [App Android] Ensamblado de NFC Bridge Tools (Suite 5 pestañas)
```

---

## 🛠️ Compilación y Empaquetado

### Compilar solo NFC Bridge Lite:
```bash
./gradlew :app-lite:assembleRelease
```

### Compilar solo NFC Bridge Tools:
```bash
./gradlew :app-tools:assembleRelease
```

### Compilar ambos APKs simultáneamente:
```bash
./gradlew :app-lite:assembleRelease :app-tools:assembleRelease
```

Los APKs resultantes se generan en:
- `app-lite/build/outputs/apk/release/app-lite-release.apk`
- `app-tools/build/outputs/apk/release/app-tools-release.apk`

---

## 🌐 Transportes Soportados
1. **Wi-Fi / Red Local:** Socket TCP con `TCP_NODELAY`, descubrimiento mDNS y emparejamiento instantáneo por código QR.
2. **Wi-Fi Direct:** Conexión P2P directa sin necesidad de punto de acceso o router.
3. **Bluetooth SPP:** Canal RFCOMM estándar para conexión inalámbrica directa.
4. **USB con cable:** Detección de prioridad USB con cambio transparente vía Android Open Accessory (AOA) o ADB Reverse (`adb reverse tcp:45362 tcp:45362`).

---

## 📄 Documentación Adicional
- [Arquitectura Detallada](docs/ARCHITECTURE.md)
- [Protocolo Binario v1](docs/PROTOCOL.md)
- [Sistema de Diseño Google Stitch](docs/DESIGN.md)

---

## 📄 Licencia

Distribuido bajo la licencia **GNU General Public License v3.0 (`GPL-3.0-only`)**.  
Copyright (c) 2026 Hector Zarate (`@HectorZaGa`). Consulta el archivo [LICENSE](LICENSE) para más detalles.
