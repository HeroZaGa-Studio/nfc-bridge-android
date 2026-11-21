# Galería de Diseños Google Stitch

Este directorio contiene las maquetas interactivas en HTML y Tailwind CSS exportadas directamente de **Google Stitch**, organizadas para su implementación en componentes de **Jetpack Compose**.

---

## 📱 1. NFC Bridge Lite (`docs/stitch/lite/`)

Contiene el flujo completo de la aplicación ligera del puente:

| Directorio | Descripción / Estado de la Pantalla | Archivo |
| :--- | :--- | :--- |
| [`sync_sin_dispositivos/`](lite/sync_sin_dispositivos/) | Estado inicial cuando la app aún no se ha vinculado a ninguna PC. | [`code.html`](lite/sync_sin_dispositivos/code.html) |
| [`sync_conectado/`](lite/sync_conectado/) | Pantalla principal con PC enlazada, indicador LED verde y lector activo. | [`code.html`](lite/sync_conectado/code.html) |
| [`sync_vincular_computadora/`](lite/sync_vincular_computadora/) | Modal de emparejamiento con la PC mediante escaneo de código QR o PIN manual. | [`code.html`](lite/sync_vincular_computadora/code.html) |
| [`sync_mis_computadoras/`](lite/sync_mis_computadoras/) | BottomSheet con el listado de PCs emparejadas por UUID y gestión de conexiones. | [`code.html`](lite/sync_mis_computadoras/code.html) |
| [`sync_modo_reposo/`](lite/sync_modo_reposo/) | Vista activa AMOLED `#000000` con bloqueo de pantalla táctil y lector activo. | [`code.html`](lite/sync_modo_reposo/code.html) |
| [`sync_prioridad_usb/`](lite/sync_prioridad_usb/) | Modal de aviso de conmutación de tráfico al conectar el cable USB a la PC. | [`code.html`](lite/sync_prioridad_usb/code.html) |
| [`sync_nfc_desactivado/`](lite/sync_nfc_desactivado/) | Estado de advertencia con botón directo a Ajustes si el NFC del móvil está apagado. | [`code.html`](lite/sync_nfc_desactivado/code.html) |
| [`configuracion/`](lite/configuracion/) | Menú principal de ajustes de la aplicación. | [`code.html`](lite/configuracion/code.html) |
| [`configuracion_modo_reposo_y_bloqueo_tactil/`](lite/configuracion_modo_reposo_y_bloqueo_tactil/) | Opciones de activación automática por sensor de orientación/proximidad (boca abajo). | [`code.html`](lite/configuracion_modo_reposo_y_bloqueo_tactil/code.html) |
| [`configuracion_lector_nfc_y_seguridad/`](lite/configuracion_lector_nfc_y_seguridad/) | Ajustes de vibración háptica, filtrado tecnológico y token pinning. | [`code.html`](lite/configuracion_lector_nfc_y_seguridad/code.html) |
| [`configuracion_conexion_y_sistema/`](lite/configuracion_conexion_y_sistema/) | Configuración de puertos de red TCP, mDNS y reconexión automática. | [`code.html`](lite/configuracion_conexion_y_sistema/code.html) |
| [`configuracion_apariencia/`](lite/configuracion_apariencia/) | Ajustes de tema visual: Modo oscuro, Material You dinámico y acento personalizado. | [`code.html`](lite/configuracion_apariencia/code.html) |
| [`configuracion_color_personalizado/`](lite/configuracion_color_personalizado/) | Diálogo selector de color hexadecimal con vista previa en vivo. | [`code.html`](lite/configuracion_color_personalizado/code.html) |
| [`configuracion_diagnostico_y_acerca_de/`](lite/configuracion_diagnostico_y_acerca_de/) | Monitor de latencia en vivo, conteo de paquetes, versión y licencias. | [`code.html`](lite/configuracion_diagnostico_y_acerca_de/code.html) |

---

## 🛠️ 2. NFC Bridge Tools (`docs/stitch/tools/`)

Contiene las 5 pestañas de la suite completa:

### 📡 Pestaña 1: Sincronización (Sync)
- [`sync_sin_dispositivos/`](tools/sync_sin_dispositivos/): Estado inicial sin PC vinculada.
- [`sync_conectado/`](tools/sync_conectado/): Puente activo conectado con Windows.
- [`sync_vincular_computadora/`](tools/sync_vincular_computadora/): Vinculación por código QR / token.
- [`sync_mis_computadoras/`](tools/sync_mis_computadoras/): Lista de PCs emparejadas.
- [`sync_modo_reposo/`](tools/sync_modo_reposo/): Modo reposo activo en pestaña Sync.
- [`sync_prioridad_usb/`](tools/sync_prioridad_usb/): Prioridad de cable USB.
- [`sync_nfc_desactivado/`](tools/sync_nfc_desactivado/): Aviso de NFC apagado.

### 🔍 Pestaña 2: Leer (Estados del Lector)
- [`leer_principal/`](tools/leer_principal/): **Estado de Espera** — Invita al usuario a aproximar una tarjeta NFC a la parte trasera del teléfono.
- [`leer_etiqueta_detectada/`](tools/leer_etiqueta_detectada/): **Estado con Datos** — Desglose completo del chip leído (UID, fabricante NXP, modelo NTAG215, tecnologías `NfcA`/`MifareUltralight`, bloques de memoria hex, contenido NDEF).
- [`leer_nfc_desactivado/`](tools/leer_nfc_desactivado/): **Estado de Error** — Advertencia cuando el chip NFC del teléfono está deshabilitado en el sistema.

### ✍️ Pestaña 3: Escribir
- [`escribir_principal/`](tools/escribir_principal/): Cola de registros NDEF listos para ser grabados.
- [`escribir_anadir_registro/`](tools/escribir_anadir_registro/): Menú de selección de tipo de registro NDEF (Texto, URL, Wi-Fi, Contacto, Red Social).
- [`escribir_registro_de_texto/`](tools/escribir_registro_de_texto/): Formulario de creación de registro de Texto plano.
- [`escribir_red_social/`](tools/escribir_red_social/): Formulario de creación de registro para enlace de perfil social.
- [`escribir_mas_opciones/`](tools/escribir_mas_opciones/): Opciones avanzadas de escritura y bloqueo permanente.

### ⚙️ Pestaña 4: Otro
- [`otro_herramientas/`](tools/otro_herramientas/): Dumps binarios `.bin` (Amiibo/Mifare 540B), formateo, bloqueo de escritura y contraseñas.

### 🤖 Pestaña 5: Tareas
- [`tareas/`](tools/tareas/): Automatizaciones del dispositivo disparadas al detectar un tag específico.

### 🔧 Configuración General de Tools
- [`configuracion/`](tools/configuracion/) a [`configuracion_diagnostico_y_acerca_de/`](tools/configuracion_diagnostico_y_acerca_de/): Menús de ajustes avanzados, apariencia y diagnósticos.
