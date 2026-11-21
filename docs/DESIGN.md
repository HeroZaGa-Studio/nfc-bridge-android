# Tokens de Diseño y Sistema Visual: Google Stitch

## 1. Identidad y Filosofía Visual
El sistema visual de **NFC Bridge** fue concebido a través de los prototipos generados en **Google Stitch**. Adopta una estética técnica de ingeniería de alta precisión (*dark-tech / industrial cyber-terminal*) con interfaces oscuras de contraste quirúrgico, iluminación reactiva por LEDs de estado y tipografía técnica.

---

## 2. Paleta Cromática

### 2.1. Colores Primarios y Neutros (Tema Oscuro)
| Token | Hex | Mapeo Jetpack Compose | Uso |
| :--- | :--- | :--- | :--- |
| `background` | `#0A0D14` | `NfcColors.Background` | Fondo principal de la ventana y pantalla completa. |
| `surface` | `#121824` | `NfcColors.Surface` | Superficie de tarjetas principales y barras de navegación. |
| `surface-soft` | `#16243D` | `NfcColors.SurfaceSoft` | Tarjetas secundarias, contenedores de campos y elevación media. |
| `surface-border` | `#1F2B44` | `NfcColors.SurfaceBorder` | Delimitadores de tarjetas, divisores sutiles y bordes de chips. |
| `text-primary` | `#F1F5F9` | `NfcColors.TextPrimary` | Títulos principales, UIDs en grande y valores numéricos activos. |
| `text-secondary`| `#94A3B8` | `NfcColors.TextSecondary`| Etiquetas, subtítulos y descripciones técnicas. |
| `text-tertiary` | `#64748B` | `NfcColors.TextTertiary` | Metadatos secundarios, timestamps y ayudas inactivas. |

### 2.2. Acento Principal (Electric Blue)
| Token | Hex | Mapeo Jetpack Compose | Uso |
| :--- | :--- | :--- | :--- |
| `electric-blue` | `#3B82F6` | `NfcColors.ElectricBlue` | Acento primario, botones de acción, toggles y bordes focales. |
| `electric-blue-soft`| `#1D3D73`| `NfcColors.ElectricBlueSoft`| Fondos de badges activos y selecciones sutiles. |
| `on-electric-blue` | `#FFFFFF` | `NfcColors.OnElectricBlue` | Texto sobre fondos con acento azul. |

### 2.3. Señalización por LED (Estados de Enlace)
| Estado | Color Hex | Brillo de Halo (Glow) | Significado |
| :--- | :--- | :--- | :--- |
| **Enlace Activo (Verde)** | `#10B981` | `rgba(16, 185, 129, 0.45)` | Conectado con la PC, latencia < 10 ms, lector listo. |
| **Enlace Intermedio (Ámbar)** | `#F59E0B` | `rgba(245, 158, 11, 0.45)` | Enlazando, reconectando o lector pausado en modo reposo. |
| **Desconectado / Error (Rojo)** | `#EF4444` | `rgba(239, 68, 68, 0.45)` | Sin conexión con la computadora o error de socket. |

---

## 3. Tipografía

El sistema tipográfico combina tres familias seleccionadas por Google Stitch:

1. **Titulares y Nombres de Dispositivo:** *Wix Madefor Display* (Pesos: SemiBold 600, Bold 700). Claridad geométrica y elegancia contemporánea.
2. **Cuerpo de Texto y Formularios:** *Instrument Sans* (Pesos: Regular 400, Medium 500). Legibilidad óptima en interfaces de herramientas con densa información.
3. **Bytes Hexadecimales, UIDs y Direcciones IP:** *Spline Sans Mono* (Pesos: Regular 400, Medium 500). Espaciado monoespaciado quirúrgico para inspección de memoria de chips y tramas del protocolo.

---

## 4. Componentes Clave

### 4.1. Tarjeta de Estado del Puente (Bridge Card)
- Borde sutil de 1 dp en color `surface-border` (`#1F2B44`).
- Radio de curvatura de 16 dp (`RoundedCornerShape(16.dp)`).
- Indicador LED de 10 dp con animación de pulso (*glow*) cuando hay actividad de transcepción NFC.
- Resumen de transporte activo con chip de hardware (icono Wi-Fi, BT o USB).

### 4.2. Modo Reposo AMOLED (Sleep Mode Canvas)
- Cobertura completa de pantalla en negro absoluto `#000000` (`Modifier.fillMaxSize().background(Color.Black)`).
- Reduce a cero la emisión de luz en paneles OLED.
- Micro-indicador centrado con opacidad del 15% para verificar que el servicio sigue activo sin distraer.
- Interceptación táctil con `pointerInput` para evitar toques fantasmas al manipular la tarjeta NFC sobre la pantalla.

---

## 5. Referencia de Diseños Exportados de Stitch
Los archivos HTML de maqueta viva exportados de Google Stitch se encuentran almacenados y versionados en:
- `docs/stitch/lite/nfc_bridge_lite_principal.html`
- `docs/stitch/tools/nfc_bridge_tools_sync.html`
