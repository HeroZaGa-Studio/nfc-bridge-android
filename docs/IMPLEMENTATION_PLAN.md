# Plan de Implementación Maestro: Ecosistema NFC Bridge

# 0. VISIÓN GENERAL DEL ECOSISTEMA (v1: Windows + Android)

El ecosistema **NFC Bridge** convierte un celular **Android** en un lector/escritor NFC real para **Windows** y ofrece una suite avanzada completa para leer, escribir, clonar, inspeccionar y automatizar etiquetas NFC tanto en móvil como en escritorio.

*(Nota de arquitectura: la v1 se construye exclusivamente para **Windows** y **Android**, pero el protocolo binario y los backends del sistema quedan desacoplados para poder añadir Linux, macOS e iOS en versiones futuras sin reescribir el núcleo).*

### Mapa del Ecosistema

```text
MÓVIL (Android v1)                              ESCRITORIO (Windows v1)
──────────────────                              ───────────────────────
┌────────────────────────┐                      ┌────────────────────────────────────┐
│   NFC Bridge Lite      │ (Solo puente)        │         NFC Bridge Driver          │
└───────────┬────────────┘                      │   (Servicio invisible universal)   │
            │  TCP / Wi-Fi Direct /             │  • Emula lector USB (ACR122U)      │
            │  Bluetooth SPP / USB              │  • Expone API local (IPC)          │
┌───────────┴────────────┐                      └───────────┬────────────┬───────────┘
│   NFC Bridge Tools     │                                  │            │
│ (Suite Pro + pestaña   │                                  ▼            ▼
│  Sync heredada de Lite)│                  ┌──────────────────┐  ┌─────────────────────────┐
└────────────────────────┘                  │ NFC Bridge Sync  │  │    NFC Bridge Tools     │
                                            │ (Ventana ligera  │  │ (Suite Pro Windows      │
                                            │  en System Tray) │  │  + pestaña Sync         │
                                            └──────────────────┘  │  + lectores externos    │
                                                                  │    USB/PC-SC/Bluetooth) │
                                                                  └─────────────────────────┘
```

### Reglas Maestras del Ecosistema
1. **Un solo Driver Universal (Windows):** Tanto **NFC Bridge Sync** como **NFC Bridge Tools (Windows)** comparten exactamente el mismo servicio/driver interno.
   * Instalar **NFC Bridge Sync** instala: `Driver Universal` + `UI ligera en System Tray`.
   * Instalar **NFC Bridge Tools (Windows)** instala/actualiza: `Driver Universal` + `Suite Desktop Tools` (con pestaña `Sync` integrada; **no** instala la ventanita flotante aparte de Sync).
   * **Instalación/Actualización inteligente:** El instalador de Tools verifica en el Registro de Windows (`Version` e `InstalledBy`). Si falta el driver lo instala; si está desactualizado lo actualiza; si está al día lo conserva.
   * **Desinstalación en 1 paso sin residuos:** Si Tools instaló el driver desde cero (`InstalledBy = "Pro"`), desinstalar Tools elimina app + driver + servicio + firewall + registro en un solo paso. Si el driver existía previamente por Sync (`InstalledBy = "Standalone"`), ofrece una casilla marcada por defecto para eliminar todo en un clic o conservar el driver.
2. **Identidad Única (UUID) bidireccional:**
   * Cada PC Windows genera su **Nombre de equipo + UUID único + SO**.
   * Cada celular Android genera su **Nombre de dispositivo + UUID único + SO**.
   * Un celular puede guardar múltiples PCs y una PC puede guardar múltiples celulares.
3. **Semáforo de Estado Unificado (LED junto al nombre en Android y Windows):**
   * **Verde (`#22C55E`):** Conectado, sincronizado y con acceso activo al lector NFC.
   * **Amarillo / Ámbar (`#F59E0B`):** Conectado con éxito, pero **en pausa / sin acceso temporal al NFC** — ocurre cuando:
     * El usuario pausó manualmente el puente,
     * El celular tiene la **pantalla bloqueada / apagada** (la conexión de red/BT/USB sigue viva, pero Android apaga el lector NFC),
     * La aplicación móvil fue **minimizada** y no tiene acceso activo al NFC en ese momento, o
     * El chip NFC está desactivado en los ajustes de Android.
   * **Rojo (`#EF4444`):** **Error, fallo o desconexión** (pérdida de conexión, error de transporte, timeout crítico o problema con el driver).
4. **Regla de Prioridad Máxima para USB (con desactivación bidireccional):**
   * Una conexión por **cable USB NO crea ni guarda un perfil permanente** en la lista de perfiles inalámbricos.
   * Al conectarse por USB con la app móvil abierta, toma **prioridad máxima automática** y bloquea el cambio a perfiles inalámbricos.
   * **Se puede pausar o desactivar desde CUALQUIERA de los dos lados:**
     * Desde **Windows** (en `NFC Bridge Sync` o en la pestaña `Sync` de `NFC Bridge Tools`), **O**
     * Desde **Android** (en `NFC Bridge Lite` o en la pestaña `Sync` de `NFC Bridge Tools`), además de al cerrar la app móvil o desconectar físicamente el cable.
   * Al desactivar el puente USB desde cualquiera de los dos lados, se libera el NFC sin necesidad de desenchufar el cable (el USB queda libre para transferencia normal de archivos MTP) y la PC puede cambiar a cualquier otro perfil inalámbrico.
5. **Puente Transparente (Sin desencriptar):** El driver y el modo puente nunca desencriptan datos propietarios (como Amiibos); transfieren bytes y comandos crudos de lectura/escritura. Toda la criptografía queda en la app final o emulador.

---

# 1. DRIVER UNIVERSAL (`NFC Bridge Driver` — Windows)

### Descripción General
Servicio silencioso de Windows en segundo plano que recibe el flujo NFC desde Android por cualquiera de los 4 transportes y lo expone a Windows como un **lector NFC USB físico estándar** (emulando un **ACS ACR122U / USB CCID**), además de brindar una API IPC local para ser controlado por **Sync** o **Tools Desktop**.

### Características Técnicas
* **Emulación de Lector USB Real en Windows:**
  * Servidor local **USB/IP** acoplado al driver firmado **`usbip-win2`**. Windows carga automáticamente su driver oficial `Microsoft Usbccid Smartcard Reader`.
  * Totalmente visible tanto por la API estándar **PC/SC (`WinSCard`)** como por acceso USB directo (**`libusb`**), lo que garantiza compatibilidad con emuladores modificados y software NFC de terceros.
* **4 Transportes unificados (capa abstracta `Transport`):**
  1. **TCP en Red Local** (Wi-Fi/Ethernet + autodescubrimiento mDNS + código QR con `IP:Puerto:Token:CertHash`).
  2. **Wi-Fi Direct (P2P)** (enlace directo sin router).
  3. **Bluetooth Clásico (RFCOMM / SPP)** (flujo continuo de baja latencia).
  4. **USB por cable** (detección automática con prioridad máxima vía túnel ADB automático y/o **AOA** *Android Open Accessory* con `libusb` sin Depuración USB).
* **Traductor de Protocolo NFC:**
  * Traduce paquetes **USB CCID** (`IccPowerOn`, `XfrBlock`, `NotifySlotChange`) y **pseudo-APDUs del ACR122U** (`FF CA` UID, `FF B0` Read, `FF D6` Write, `FF 00` comandos PN532) al protocolo binario común hacia Android (`NfcA`/NTAG215, `IsoDep`, `NfcF`, `NfcV`).
  * Genera automáticamente el **ATR estándar PC/SC** según el chip detectado por Android.
* **Gestión de Estados en Tiempo Real:** Recibe eventos del celular (`ACTIVE`, `PAUSED_MANUAL`, `PAUSED_SCREEN_LOCKED`, `PAUSED_MINIMIZED`, `NFC_DISABLED`, `ERROR`) para reflejar el LED verde/ámbar/rojo exacto en la UI de Windows.
* **Seguridad en Red Local:** Handshake `HELLO` con token de sesión y cifrado TLS (certificado auto-firmado validado por QR).
* **Canal IPC Local (Named Pipe / `localhost`):** Controlado por `Sync` o `Tools Desktop` para mostrar estado, generar QR, cambiar celular activo, pausar/desactivar USB o sincronizar perfiles y dumps `.bin` (cuando detecta Android Tools).

### Fases de Implementación (Driver Universal)
* **Fase D1 — Protocolo Binario, Estados y Seguridad:** Definir especificación del protocolo común (`HELLO`, `CAPABILITIES`, `STATE_CHANGE`, `PING/PONG`, `TAG_ATTACH`, `TAG_DETACH`, `TRANSCEIVE_REQ/RESP`, `USB_CONTROL`, `SYNC_DATA`), framing binario y TLS con pinning por QR.
* **Fase D2 — Emulador USB/IP (ACR122U / CCID en Windows):** Implementar servidor USB/IP local + integración con `usbip-win2`, descriptores USB del ACR122U, máquina de estados CCID y traductor de pseudo-APDUs hacia tramas crudas. Validar con herramientas `WinSCard`.
* **Fase D3 — Los 4 Transportes + Prioridad USB Bidireccional:** Construir módulos TCP/mDNS, Bluetooth SPP (Winsock Bluetooth), Wi-Fi Direct y USB (ADB/AOA) con gestión de prioridad máxima y desactivación/pausa bidireccional (PC $\leftrightarrow$ Móvil).
* **Fase D4 — Servicio de Windows e IPC:** Empaquetar como `Windows Service` con canal IPC local y rutinas limpias de instalación, actualización y desinstalación sin residuos.

---

# 2. `NFC BRIDGE SYNC` (Desktop Ligero — Windows)

### Descripción General
Es el "hermano menor" de escritorio: acompaña al **Driver Universal** para usuarios que solo necesitan conectar su celular Android a Windows (para emuladores o programas NFC externos) sin instalar la suite completa.

### Características
* **Residente en segundo plano:** Vive en la **bandeja del sistema de Windows (System Tray)**; puede iniciar con Windows sin llenar el escritorio de accesos directos innecesarios.
* **Menú contextual (clic derecho en icono de bandeja):**
  * Abrir ventana de Sync.
  * Nueva vinculación (abrir QR / transportes).
  * Cambiar celular activo (submenú con perfiles guardados).
  * Pausar / Reanudar puente.
  * Desactivar / Activar puente USB *(visible si hay un celular enchufado por cable)*.
  * Activar / Desactivar modo **Solo Lectura** (protección anti-sobrescritura).
  * Configuración rápida y Salir.
* **Vinculación rápida:** Al instalarse o abrirse por primera vez muestra la ventanita compacta con **Código QR**, IP/TCP, Bluetooth, Wi-Fi Direct o detección USB automática.
* **Multi-dispositivo (Perfiles de celulares):**
  * Tarjeta de celular activo con logo Android, **Nombre del celular + LED verde/ámbar/rojo**, **UUID único del celular** debajo, y flechita `>` para gestionar y cambiar entre varios celulares guardados.
  * Si hay un celular conectado por USB, aparece con indicador de **Prioridad USB** y botón para **Pausar / Desactivar enlace USB** sin desconectar el cable.

### Descripción corta de la Interfaz (`NFC Bridge Sync`)
* **Ventana flotante compacta (~360×480 px)** anclada cerca de la bandeja del sistema:
  * **Cabecera:** Nombre de esta PC + UUID corto + icono de ajustes.
  * **Tarjeta de celular activo:** Logo Android a la izquierda, Nombre + circulito LED (verde/ámbar/rojo) arriba, UUID debajo (más motivo breve si está en ámbar, ej. *"En pausa • Pantalla bloqueada"*), y flecha `>` a la derecha.
  * **Centro:** Sin conexión muestra el **Código QR** y pestañas rápidas (`QR / Red`, `Bluetooth`, `Wi-Fi Direct`, `USB`). Conectado muestra estado del lector virtual (ej. *"ACR122U Virtual • USB • 1 ms"*), estado de presencia de tag y UID.
  * **Pie:** Controles de **Pausar**, **Solo Lectura** y **Desactivar USB / Desconectar**.

### Fases de Implementación (`NFC Bridge Sync`)
* **Fase S1 — Tray App, Menú Contextual y Cliente IPC:** Crear aplicación residente en System Tray de Windows con menú contextual completo conectado al IPC del Driver Universal.
* **Fase S2 — Ventana Compacta de Vinculación y Multi-Celular:** Implementar QR, selector de 4 métodos, tarjeta de celular activo (UUID, LED 3 estados con motivo, flecha `>`) y gestión de celulares guardados.
* **Fase S3 — Control Bidireccional USB e Instalador:** Integrar pausa/desactivación de USB sincronizada con Android y crear instalador de Windows (`Driver Universal + Sync`, marcando `InstalledBy = "Standalone"`).

---

# 3. `NFC BRIDGE LITE` (Móvil — Android)

### Descripción General
Es el "hermano menor" móvil: una app Android minimalista cuya única función es conectar el chip NFC del celular con el Driver Universal de Windows (**Sync** o **Tools Desktop**).

### Características
* **Sincronización inmediata y permisos *Just-in-Time*:**
  * Al abrir sin PCs guardadas, muestra las opciones limpias de vinculación (**Escanear QR**, **Cable USB**, **Bluetooth**, **Red Local TCP**, **Wi-Fi Direct**).
  * Pide cada permiso únicamente al tocar la opción (Cámara al pulsar QR, Bluetooth al pulsar BT, Wi-Fi cercano al pulsar Wi-Fi Direct, Notificaciones al activar el puente).
* **Multi-computadora:**
  * Tarjeta rectangular superior con logo Windows (extensible a otros SO), **Nombre de la PC** + **LED verde/ámbar/rojo** justo al lado derecho del nombre, **UUID de la PC** debajo, y flecha `>` al extremo derecho para cambiar entre PCs guardadas o agregar nuevas.
* **Control Bidireccional de Cable USB:** Si está conectado por USB (prioridad máxima), permite **Pausar o Desactivar el puente USB directamente desde la app móvil** (dejando el cable libre para transferencia normal de archivos y liberando la PC para usar otro perfil inalámbrico).
* **Motor NFC Crudo:** Lectura y escritura transparente (`NfcA`/NTAG215 con `FAST_READ`/`WRITE`, `IsoDep`, `NfcF`, `NfcV`) mediante `enableReaderMode()` silencioso.
* **Segundo Plano, Estado Ámbar y Minimizado:**
  * `ForegroundService` (`connectedDevice`) con notificación fija (botones rápidos *"Pausar"*, *"Modo Reposo"*, *"Desconectar"*).
  * Si el usuario minimiza la app sin captura activa o bloquea físicamente la pantalla, la conexión sigue viva pero la app avisa a Windows cambiando automáticamente el LED a **ámbar** (*"En pausa — NFC no disponible"*).
  * Opción configurable para capturar etiquetas con la app minimizada (pantalla desbloqueada) mediante receptor invisible (`IntentFilter`).
* **Modo Reposo (Simulación de Bloqueo de Pantalla + Voltear Boca Abajo):**
  * Mantiene la antena NFC activa al 100% simulando pantalla apagada: **negro puro (`#000000`)**, brillo mínimo (`0.01f`), modo inmersivo sin barras, **bloqueo táctil total** (ignora dedos y bases de Amiibo), desbloqueo deliberado (mantener pulsado/deslizar candado) y opción de bloqueo estricto (`startLockTask`).
  * **Detección automática al poner boca abajo:** Usa **Acelerómetro/Gravedad + Sensor de Proximidad** para activar automáticamente el Modo Reposo cuando volteas el teléfono sobre la mesa (dejando la antena NFC trasera mirando hacia arriba) y desactivarlo automáticamente al levantarlo boca arriba.
* **Botón en el Centro de Notificaciones (*Quick Settings Tile*):** Activa/desactiva el puente o lanza el Modo Reposo con 1 toque desde cualquier pantalla.
* **Pantalla de Configuración:**
  * *Modo Reposo y Bloqueo:* Activar al poner boca abajo, Desactivar al voltear boca arriba, Bloqueo estricto (Fijar pantalla), Pantalla negro absoluto (OLED).
  * *Lector NFC:* Vibrar al leer/escribir (ideal boca abajo), Sonido propio sutil, Leer con app minimizada, Protección Solo Lectura.
  * *Conexión y Sistema:* Reconexión automática al abrir, Añadir Quick Settings Tile, Exclusión de optimización de batería.
  * *Aplicación:* Tema (Oscuro/Claro/Sistema), Logs de diagnóstico, Versión.

### Descripción corta de la Interfaz (`NFC Bridge Lite`)
Material Design 3 en modo oscuro minimalista, **sin barra de navegación inferior**:
* **Sin conexión:** Logo + botón principal azul **"Escanear código QR"** + lista de 4 tarjetas (`Cable USB`, `Bluetooth`, `Red Local TCP`, `Wi-Fi Direct`).
* **Conectado:**
  * *Arriba:* Título + icono de Configuración, y debajo la **tarjeta rectangular de la PC activa** (logo SO a la izquierda, Nombre + circulito LED verde/ámbar/rojo arriba, UUID abajo, flecha `>` a la derecha).
  * *Centro:* Ilustración sutil de ondas NFC + estado + píldora del método activo (`TCP Red Local • 4 ms` / `USB`).
  * *Abajo:* Botones de **Pausar**, **Modo Reposo (Candado)** y **Desconectar / Desactivar USB**.
* **Bottom Sheet "Mis computadoras":** Lista de PCs guardadas con sus logos, LEDs y botón `+ Agregar PC`.
* **Modo Reposo:** Pantalla negro puro `#000000`, icono muy tenue y candado inferior *"Mantén pulsado o voltea el celular"*.

### Fases de Implementación (`NFC Bridge Lite`)
* **Fase L1 — Motor NFC Crudo + Transporte TCP:** Implementar `enableReaderMode()`, lectura/escritura `NfcA` (NTAG215 540B) e `IsoDep`, protocolo binario y reporte automático de estados (verde/ámbar/rojo).
* **Fase L2 — Los 4 Transportes + Permisos + Control USB Bidireccional:** Integrar escáner QR + mDNS, Bluetooth SPP, Wi-Fi Direct, USB (ADB/AOA con pausa/desactivación desde el móvil) y perfiles multi-PC.
* **Fase L3 — Segundo Plano, Sensores Boca Abajo, Modo Reposo y Quick Tile:** Implementar `ForegroundService`, receptor minimizado (`IntentFilter`), pantalla Modo Reposo con bloqueo táctil, detección boca abajo/arriba (Acelerómetro + Proximidad), vibración háptica y *Quick Settings Tile*.
* **Fase L4 — Configuración, UI Final y Modularización:** Implementar pantalla de Configuración, manejo de `TagLostException`/reconexiones y empaquetar todo en una librería interna reutilizable (`bridge-module`) para **NFC Bridge Tools (Android)**.

---

# 4. `NFC BRIDGE TOOLS` (Móvil Pro — Android)

### Descripción General
Es el "hermano mayor" de Lite: una **suite NFC completa** para Android basada en todas las funciones de *NFC Tools*, que integra el módulo completo de **NFC Bridge Lite** dentro de su pestaña **`Sync`** con interruptor maestro `ON / OFF`.

### Características Completas (5 Pestañas + Configuración)
1. **Pestaña `LEER`:** Detección de chip (NTAG213/215/216, MIFARE Ultralight/Classic/DESFire, ISO-DEP, FeliCa, ISO 15693), UID, tecnologías, ATQA/SAK, capacidad total/usada, estado bloqueo/contraseña, decodificador NDEF e historial de lecturas recientes.
2. **Pestaña `ESCRIBIR`:**
   * Botón principal **`Escribir / X bytes`** con validación automática de capacidad del chip.
   * **`Añadir un registro`:**
     * *Básicos y Web:* Texto, URL/URI, URL personalizada, Enlace múltiple (estilo Unit.Link), Búsqueda, Enlace de pago, Redes sociales, Video, Archivo, Aplicación.
     * *Comunicación:* E-mail, Contacto (vCard), Número de teléfono, SMS, Información de emergencia.
     * *Geolocalización:* Ubicación, Localización personalizada, Dirección, Dirección de destino (Maps), Búsqueda por proximidad, Street View.
     * *Conectividad y Técnicos:* Bluetooth (OOB), Wi-Fi network (WSC), Impresión 3D (filamento), Datos personalizados (MIME / binarios).
   * **`Más opciones`:**
     * Borrar lista, Guardar perfil, Cargar perfil, Gestión de perfiles, Exportar perfiles, Importar perfiles (JSON).
     * Importar desde un tag, **Importar desde CSV** (grabación por lotes).
     * **Sincronizar perfiles y dumps `.bin` con Desktop Tools**.
     * **Emular una etiqueta NFC (Beta — HCE):** Emulación de registros NDEF Tipo 4 desde el teléfono *(indicando la limitación de Android sin root para UIDs fijos/NTAG215)*.
3. **Pestaña `OTRO`:**
   * Copiar una etiqueta y **Copiar indefinidamente** (clonado continuo en serie).
   * Borrar etiqueta, Formatear memoria y **Bloquear etiqueta** (Lock bits permanentes con doble confirmación).
   * **Leer la memoria** (visor hexadecimal + ASCII página por página).
   * Establecer contraseña y Eliminar contraseña (`PWD`/`PACK` y llaves MIFARE).
   * **Comandos NFC avanzados** (consola hexadecimal cruda con historial).
   * **Leer y Escribir Dump (`.bin`)** completo con validación de chip y verificación post-escritura.
4. **Pestaña `TAREAS` *(Integrada nativamente sin segunda app)*:**
   * Automatizaciones locales al escanear tags: Wi-Fi, Bluetooth, volumen/No Molestar, abrir apps/URLs, webhooks HTTP, notificaciones o encender/apagar la pestaña `Sync`.
5. **Pestaña `SYNC` *(Módulo Lite integrado)*:**
   * Toda la funcionalidad exacta de **NFC Bridge Lite** (tarjeta de PC con UUID/LED verde-ámbar-rojo/flecha `>`, 4 métodos + QR, prioridad USB con desactivación desde móvil o PC, Modo Reposo manual o al poner boca abajo, `ForegroundService`, captura minimizada y Quick Settings Tile).
   * **Interruptor Maestro (`ON / OFF`):**
     * **`OFF`:** La app funciona 100% de forma autónoma en Android.
     * **`ON`:** Modo puente exclusivo idéntico a Lite (pausa funciones locales para evitar conflictos con el chip NFC).
6. **Configuración Pro:** Todas las opciones de Configuración de Lite + preferencias de historial, bóveda de contraseñas NFC, confirmaciones de seguridad y backups de perfiles/`.bin`.

### Descripción corta de la Interfaz (`NFC Bridge Tools` Android)
* **Barra de navegación inferior fija** con **iconos y subtítulos debajo**: `Leer` | `Escribir` | `Otro` | `Tareas` | `Sync`.
* **Cabecera limpia:** Título de sección, icono de historial e icono de Configuración.
* **Banner superior condicional:** Cuando `Sync` está en `ON`, muestra una barra compacta con LED de estado (*"Puente PC activo — Master PC Race"*) y atajos para **Modo Reposo**, **Pausar** o **Apagar**.

### Fases de Implementación (`NFC Bridge Tools` Android)
* **Fase TM1 — Núcleo Compartido (`nfc-core`):** Codificador/decodificador NDEF completo (todas las categorías), operaciones de bajo nivel de chips (memoria hex, dumps `.bin`, contraseñas, lock bits) y formatos JSON/CSV.
* **Fase TM2 — Barra Inferior + Integración del Módulo `Sync` (Lite):** Construir las 5 pestañas e incrustar el `bridge-module` con el interruptor maestro `ON/OFF` y arbitraje exclusivo del chip NFC.
* **Fase TM3 — Suite Local (`Leer`, `Escribir`, `Otro`):** Implementar el inspector de lectura, todos los registros de `Añadir un registro`, `Más opciones` (perfiles, tag, CSV, HCE Beta) y todas las utilidades de `Otro`.
* **Fase TM4 — Tareas Locales y Sincronización Pro $\leftrightarrow$ Pro:** Construir el motor integrado de `Tareas` y la sincronización de perfiles/`.bin` con Windows Tools.

---

# 5. `NFC BRIDGE TOOLS` (Desktop Pro — Windows)

### Descripción General
Es el "hermano mayor" de escritorio: una suite NFC completa para **Windows** con paridad total respecto a Android Tools, que integra el **Driver Universal** y la pestaña **`Sync`**, pero **también funciona directamente con cualquier otro lector NFC externo** (lectores USB físicos PC/SC, lectores integrados en laptops o lectores NFC Bluetooth/seriales compatibles), sin depender obligatoriamente de Sync.

### Características Completas (5 Pestañas + Bandeja del Sistema + Configuración)
1. **Selector Universal de Lector Activo (Compatible con TODO):**
   * Permite elegir en un clic entre:
     * **Celular vinculado vía pestaña `Sync`** (usando Android Lite o Android Tools), **O**
     * **Cualquier lector NFC físico externo** conectado por USB u otro medio compatible en Windows (detectado automáticamente vía `WinSCard` PC/SC, como ACR122U, ACR1252U, Identiv, lectores integrados, etc.), sin usar ni activar Sync.
2. **Pestaña `LEER`:** Ficha completa del chip, UID, ATQA/SAK, capacidad, decodificador NDEF, historial reciente y exportación rápida.
3. **Pestaña `ESCRIBIR`:**
   * Botón **`Escribir / X bytes`** con indicador visual de capacidad.
   * **`Añadir un registro`:** Todos los mismos tipos NDEF de Android Tools (Básicos y Web, Comunicación, Geolocalización, Conectividad y Técnicos).
   * **`Más opciones`:** Borrar lista, Gestión completa de perfiles (Guardar, Cargar, Administrar, Exportar, Importar JSON), Importar desde un tag, **Importar desde CSV** (edición cómoda desde Excel y grabación masiva) y **Sincronizar perfiles/dumps con Android Tools**. *(Sin HCE al ser escritorio).*
4. **Pestaña `OTRO`:** Copiar, Copiar indefinidamente, Borrar, Bloquear (doble confirmación), Visor de memoria Hex + ASCII exportable, Formatear, Establecer/Eliminar contraseña, Consola de Comandos NFC avanzados, Leer/Escribir Dump `.bin` con verificación y **Comparador visual (Diff) de dumps `.bin`**.
5. **Pestaña `TAREAS` *(Automatizaciones para Windows)*:**
   * Al detectar un tag en el lector activo (celular o lector USB físico), Windows ejecuta: abrir programas/emuladores, lanzar scripts (PowerShell, `.bat`, Python), **Modo Teclado / Atajos** (escribir UID o NDEF donde esté el cursor o disparar combinaciones de teclas), abrir URLs o enviar webhooks HTTP (OBS Studio, domótica).
6. **Pestaña `SYNC` *(Integra completamente a NFC Bridge Sync)*:**
   * Código QR, TCP Red Local, Wi-Fi Direct, Bluetooth SPP y **USB con prioridad máxima** (con botón de **Pausar / Desactivar puente USB** sincronizado con el celular).
   * Multi-celular con tarjeta de dispositivo (logo Android, nombre + LED verde/ámbar/rojo con motivo de pausa, UUID, flecha `>`).
   * Switch de **Protección Solo Lectura**.
7. **Icono y Menú Contextual en la Bandeja del Sistema (System Tray):**
   * Al minimizarse queda residente en la bandeja manteniendo activo tanto el Driver Universal como el motor de `Tareas` de Windows.
   * **Menú contextual (clic derecho):**
     * Abrir NFC Bridge Tools.
     * Ir directo a: `Leer` / `Escribir` / `Otro` / `Tareas` / `Sync`.
     * Cambiar lector activo (celulares guardados o lectores NFC físicos detectados).
     * Pausar / Reanudar puente Sync.
     * Desactivar / Activar puente USB *(cuando haya cable conectado)*.
     * Pausar / Reanudar motor de `Tareas` en segundo plano.
     * Activar / Desactivar **Solo Lectura**.
     * Salir.
8. **Instalador Inteligente Unificado (Windows):** Revisa, instala o actualiza el Driver Universal automáticamente (sin instalar la ventanita flotante aparte de Sync) y desinstala todo en 1 paso sin residuos.

### Descripción corta de la Interfaz (`NFC Bridge Tools` Windows)
* **Barra lateral izquierda fija** con iconos y subtítulos: `Leer`, `Escribir`, `Otro`, `Tareas`, `Sync`, y abajo `Configuración`.
* **Barra superior fija de Lector Activo:** Muestra una tarjeta compacta con el lector seleccionado actualmente — ya sea *"Android: Galaxy S24 • LED Verde • USB"* o *"Lector USB físico: ACS ACR122U • LED Verde"* — con un desplegable rápido para cambiar de lector (móvil o físico) sin siquiera salir de la pestaña actual, más botón de sincronizar perfiles cuando detecta Android Tools.
* **Área de trabajo de escritorio:** Diseño espacioso en 2 columnas donde aporta valor (en `Escribir`: constructor a la izquierda y lista/vista previa a la derecha; en `Leer memoria`: tabla hexadecimal completa).

### Fases de Implementación (`NFC Bridge Tools` Windows)
* **Fase TD1 — Base UI + Motor Multi-Lector (`WinSCard` + IPC):** Construir la app Windows (Rust + Tauri o C#/.NET + Avalonia UI), implementar el gestor universal de lectores (detectando tanto el Driver Universal como cualquier lector NFC físico en Windows) y el icono en System Tray con su menú contextual completo.
* **Fase TD2 — Pestaña `Sync` Integrada:** Incrustar toda la experiencia de vinculación (QR, 4 transportes, multi-celular con UUID y LED de 3 estados, prioridad USB con pausa/desactivación bidireccional).
* **Fase TD3 — Suite Completa (`Leer`, `Escribir`, `Otro`):** Reutilizar `nfc-core` para todas las pantallas de lectura, constructor de registros NDEF, perfiles/CSV, visor hexadecimal, contraseñas, comandos avanzados, dumps `.bin` y comparador Diff.
* **Fase TD4 — Motor de Tareas Windows y Sincronización Pro:** Implementar automatizaciones de Windows (programas, scripts, `SendInput` teclado, webhooks) residentes en System Tray y sincronización directa de perfiles/`.bin` con Android Tools.
* **Fase TD5 — Instalador Unificado y Matriz de Pruebas:** Empaquetador inteligente con actualización/limpieza en 1 paso y pruebas cruzadas completas:
  * `Android Lite` + `Sync` + `Emuladores/Terceros`
  * `Android Lite` + `Desktop Tools`
  * `Android Tools` + `Sync`
  * `Android Tools` + `Desktop Tools` (con sync de perfiles y desactivación USB bidireccional)
  * `Lector NFC físico USB` + `Desktop Tools` (sin usar Sync)

---

# 6. IDEAS ADICIONALES INTERESANTES PARA ENRIQUECER EL PROYECTO

Además de lo que ya incluimos, estas **6 ideas nuevas** encajan perfecto con tu diseño Windows + Android y pueden diferenciar muchísimo tu suite frente a cualquier otra app existente:

1. **Verificación Automática Post-Escritura (*Verify-after-Write*):**
   * Cada vez que escribes un perfil, un lote CSV o un dump `.bin`, la app vuelve a leer las páginas escritas en milisegundos y compara un checksum byte por byte. Si el usuario levantó el Amiibo o tarjeta un instante antes de tiempo, avisa de inmediato *"Escritura incompleta — vuelve a apoyar para reparar"* en lugar de dejar la etiqueta corrupta.
2. **Comparador Visual de Dumps `.bin` (Hex Diff en Tools):**
   * Permite seleccionar dos archivos `.bin` (por ejemplo, el respaldo de un Amiibo antes y después de subirlo de nivel en un juego, o dos tarjetas distintas) y resalta en color únicamente las páginas/bytes modificados.
3. **Carpeta Vigía (*Watch Folder*) para Emuladores y Automatización en Windows Tools:**
   * Una carpeta configurable en Windows con dos modos opcionales:
     * *Auto-Dump:* Cada etiqueta que apoyes se guarda automáticamente como `.bin` con fecha y UID en esa carpeta (ideal para respaldar colecciones grandes rápido).
     * *Auto-Write:* Sueltas un `.bin` en la carpeta y la siguiente etiqueta en blanco que acerques se graba automáticamente.
4. **Asistente de "Punto Dulce" de la Antena NFC (1ª vez en Android):**
   * Cada modelo de celular tiene la antena NFC en un sitio distinto (arriba cerca de la cámara, en el centro o abajo). Un mini asistente de 10 segundos en la configuración inicial te pide deslizar una tarjeta por detrás hasta vibrar, marcando visualmente dónde está la antena de tu teléfono para evitar errores de lectura cuando lo uses boca abajo.
5. **Bóveda Cifrada de Contraseñas NFC (en Tools Android y Windows):**
   * Cuando el usuario protege una etiqueta con *Establecer contraseña*, Tools ofrece guardar automáticamente `UID + Etiqueta + Contraseña` en una bóveda local cifrada (y sincronizable entre PC y Android Tools). Al volver a acercar esa tarjeta protegida, la app ofrece desbloquearla automáticamente sin tener que recordar códigos hexadecimales.
6. **Sonido / Notificación en Windows al detectar Etiqueta (cuando el celular está boca abajo):**
   * Cuando el celular está boca abajo en Modo Reposo (y quizás en modo silencio o sobre un mousepad que amortigua la vibración), que **Windows** reproduzca opcionalmente un sonido sutil tipo *"click/beep"* o muestre un pequeño aviso en esquina cuando se lee o termina de escribir una etiqueta. Así sabes por tus audífonos de PC el momento exacto en que puedes retirar la figura o tarjeta.

---

### Orden Recomendado de Desarrollo (v1 Windows + Android)
1. **Driver Universal (`D1`–`D4`)** + **NFC Bridge Lite (`L1`–`L4`)** $\rightarrow$ Puente funcional completo en Windows + Android.
2. **NFC Bridge Sync (`S1`–`S3`)** $\rightarrow$ Ecosistema Lite cerrado y listo para emuladores/terceros.
3. **Núcleo `nfc-core` (`TM1`)** + **NFC Bridge Tools Windows (`TD1`–`TD5`)** $\rightarrow$ Suite Pro de escritorio operativa con Android Lite y lectores físicos USB.
4. **NFC Bridge Tools Android (`TM2`–`TM4`)** $\rightarrow$ Ecosistema Pro completo con sincronización bidireccional PC $\leftrightarrow$ Móvil.