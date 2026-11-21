# Galería de Diseños Google Stitch

Este directorio contiene las maquetas interactivas en HTML y Tailwind CSS exportadas directamente de **Google Stitch**, organizadas para su implementación en componentes de **Jetpack Compose**.

---

## 📱 1. NFC Bridge Lite (`docs/stitch/lite/`)

| # | Directorio | Descripción / Flujo en la App | Archivo |
| :-: | :--- | :--- | :--- |
| **01** | [`01_principal/`](lite/01_principal/) | Pantalla central: Tarjeta de estado de PC, LED de enlace, toggle de modo reposo y accesos directos. | [`code.html`](lite/01_principal/code.html) |
| **02** | [`02_vinculacion_qr/`](lite/02_vinculacion_qr/) | Modal/Pantalla de emparejamiento con la PC mediante escaneo de código QR o PIN manual. | [`code.html`](lite/02_vinculacion_qr/code.html) |
| **03** | [`03_mis_computadoras/`](lite/03_mis_computadoras/) | BottomSheet/Lista de PCs registradas con UUID, estado en vivo y opciones de desvinculación. | [`code.html`](lite/03_mis_computadoras/code.html) |
| **04** | [`04_modo_reposo/`](lite/04_modo_reposo/) | Pantalla de configuración del Modo Reposo y activación de sensores de orientación. | [`code.html`](lite/04_modo_reposo/code.html) |
| **05** | [`05_modo_reposo_bloqueo_tactil/`](lite/05_modo_reposo_bloqueo_tactil/) | Estado visual activo del Modo Reposo AMOLED (pantalla en negro `#000000` con bloqueo táctil). | [`code.html`](lite/05_modo_reposo_bloqueo_tactil/code.html) |
| **06** | [`06_prioridad_usb/`](lite/06_prioridad_usb/) | Modal informativo de conmutación automática al conectar el cable USB hacia la PC. | [`code.html`](lite/06_prioridad_usb/code.html) |
| **07** | [`07_configuracion_menu/`](lite/07_configuracion_menu/) | Menú principal de ajustes con accesos a seguridad, transportes, apariencia y diagnóstico. | [`code.html`](lite/07_configuracion_menu/code.html) |
| **08** | [`08_lector_nfc_y_seguridad/`](lite/08_lector_nfc_y_seguridad/) | Ajustes de vibración háptica, sonidos del sistema, filtrado de tecnologías y token pinning. | [`code.html`](lite/08_lector_nfc_y_seguridad/code.html) |
| **09** | [`09_conexion_y_sistema/`](lite/09_conexion_y_sistema/) | Configuración de puertos de red, timeout de heartbeat, reconexión automática y mDNS. | [`code.html`](lite/09_conexion_y_sistema/code.html) |
| **10** | [`10_apariencia/`](lite/10_apariencia/) | Ajustes de tema visual: Modo oscuro, soporte Material You dinámico y selector de acento. | [`code.html`](lite/10_apariencia/code.html) |
| **11** | [`11_color_personalizado/`](lite/11_color_personalizado/) | Diálogo selector de color hexadecimal con vista previa y paleta de favoritos. | [`code.html`](lite/11_color_personalizado/code.html) |
| **12** | [`12_diagnostico_y_acerca_de/`](lite/12_diagnostico_y_acerca_de/) | Monitor de latencia en tiempo real, conteo de paquetes, versión de app y licencias open-source. | [`code.html`](lite/12_diagnostico_y_acerca_de/code.html) |

---

## 🛠️ 2. NFC Bridge Tools (`docs/stitch/tools/`)

| # | Directorio | Descripción / Flujo en la App | Archivo |
| :-: | :--- | :--- | :--- |
| **01** | [`01_sync/`](tools/01_sync/) | Pestaña 1 (Sync): Control del puente idéntico a Lite, sincronización de colecciones con PC. | [`code.html`](tools/01_sync/code.html) |
| **02** | [`02_leer/`](tools/02_leer/) | Pestaña 2 (Leer): Vista de análisis de chip con tarjeta detectada (UID, NTAG215, memoria hex). | [`code.html`](tools/02_leer/code.html) |
| **03** | [`03_leer_espera_tag/`](tools/03_leer_espera_tag/) | Estado vacío de la pestaña Leer invitando al usuario a aproximar una tarjeta NFC. | [`code.html`](tools/03_leer_espera_tag/code.html) |
| **04** | [`04_nfc_desactivado/`](tools/04_nfc_desactivado/) | Estado de advertencia cuando el sensor NFC del dispositivo Android está apagado en Ajustes. | [`code.html`](tools/04_nfc_desactivado/code.html) |
| **05** | [`05_escribir/`](tools/05_escribir/) | Pestaña 3 (Escribir): Lista de registros NDEF en cola para escribir en un tag nuevo. | [`code.html`](tools/05_escribir/code.html) |
| **06** | [`06_anadir_registro/`](tools/06_anadir_registro/) | Menú selector de tipo de registro NDEF (Texto, URL, Wi-Fi, BT, Contacto, Red Social). | [`code.html`](tools/06_anadir_registro/code.html) |
| **07** | [`07_registro_texto/`](tools/07_registro_texto/) | Formulario de creación y validación de un registro NDEF de tipo Texto (RTD Text). | [`code.html`](tools/07_registro_texto/code.html) |
| **08** | [`08_registro_red_social/`](tools/08_registro_red_social/) | Formulario para generar registros de perfiles sociales (Twitter/X, GitHub, Instagram, etc.). | [`code.html`](tools/08_registro_red_social/code.html) |
| **09** | [`09_otro_operaciones/`](tools/09_otro_operaciones/) | Pestaña 4 (Otro): Volcado `.bin` (Amiibo/Mifare), formateo, bloqueo de escritura y contraseñas. | [`code.html`](tools/09_otro_operaciones/code.html) |
| **10** | [`10_tareas/`](tools/10_tareas/) | Pestaña 5 (Tareas): Automatizaciones y rutinas disparadas al aproximar tags específicos. | [`code.html`](tools/10_tareas/code.html) |
| **11** | [`11_mas_opciones_configuracion/`](tools/11_mas_opciones_configuracion/) | Menú lateral/ajustes avanzados de la suite Tools. | [`code.html`](tools/11_mas_opciones_configuracion/code.html) |
| **12** | [`12_modo_reposo_bloqueo_tactil/`](tools/12_modo_reposo_bloqueo_tactil/) | Modo reposo activo integrado con la barra de navegación de Tools. | [`code.html`](tools/12_modo_reposo_bloqueo_tactil/code.html) |
| **13** | [`13_prioridad_usb/`](tools/13_prioridad_usb/) | Modal de prioridad USB con slots adaptados a Tools. | [`code.html`](tools/13_prioridad_usb/code.html) |
| **14** | [`14_lector_nfc_y_seguridad/`](tools/14_lector_nfc_y_seguridad/) | Configuración de lector con opciones adicionales de emulación HCE. | [`code.html`](tools/14_lector_nfc_y_seguridad/code.html) |
| **15** | [`15_conexion_y_sistema/`](tools/15_conexion_y_sistema/) | Parámetros de red y sincronización en Tools. | [`code.html`](tools/15_conexion_y_sistema/code.html) |
| **16** | [`16_apariencia/`](tools/16_apariencia/) | Ajustes de apariencia visual en Tools. | [`code.html`](tools/16_apariencia/code.html) |
| **17** | [`17_color_personalizado/`](tools/17_color_personalizado/) | Selector de color en Tools. | [`code.html`](tools/17_color_personalizado/code.html) |
| **18** | [`18_diagnostico_y_acerca_de/`](tools/18_diagnostico_y_acerca_de/) | Diagnóstico avanzado y especificaciones del chip NFC detectado. | [`code.html`](tools/18_diagnostico_y_acerca_de/code.html) |

---

## 🎨 3. Tokens y Especificación Visual
La especificación formal de colores, radios, tipografías y reglas de contraste se encuentra documentada en:
- [`DESIGN_SYSTEM.md`](DESIGN_SYSTEM.md)
