# Especificación del Protocolo Binario: NFC-Bridge Protocol (v1)

## 1. Introducción
El protocolo binario **NFC-Bridge v1** define la estructura de mensajes y reglas de comunicación entre la aplicación móvil Android y el controlador (driver/servicio IPC) en la computadora Windows. Está diseñado para ofrecer:
1. **Ultra baja latencia (< 5 ms):** Serialización binaria directa sin sobrecarga de JSON ni XML.
2. **Independencia de transporte:** Funciona de forma idéntica sobre TCP/IP (Wi-Fi), sockets RFCOMM (Bluetooth SPP), o túneles de bytes USB (ADB reverse / AOA).
3. **Integridad de datos:** Validación de tramas mediante CRC-16 CCITT.

---

## 2. Estructura General de la Trama (Frame Format)

Cada paquete enviado o recibido sigue el formato de trama fija de 10 bytes de cabecera más carga útil variable:

```text
 0                   1                   2                   3
 0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1 2 3 4 5 6 7 8 9 0 1
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|       Magic (0x4E, 0x42)      | Version (0x01)| MsgType (1B)  |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|         Sequence ID           |        Payload Length         |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|    Payload Data ...                                           |
|    (Longitud definida en 'Payload Length', 0 a 65535 bytes)   |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
|       CRC-16 CCITT            |
+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+
```

### Campos:
| Campo | Tipo | Tamaño | Descripción |
| :--- | :--- | :--- | :--- |
| **Magic** | `uint8[2]` | 2 Bytes | Identificador constante `0x4E, 0x42` (ASCII `"NB"`). |
| **Version** | `uint8` | 1 Byte | Versión del protocolo (`0x01` para v1). |
| **MsgType** | `uint8` | 1 Byte | Código del tipo de mensaje (ver tabla de comandos). |
| **Sequence ID** | `uint16` (Big Endian) | 2 Bytes | ID incremental correlativo para emparejar peticiones y respuestas. |
| **Payload Length** | `uint16` (Big Endian) | 2 Bytes | Longitud de la carga útil ($0$ a $65535$ bytes). |
| **Payload** | `uint8[]` | $N$ Bytes | Datos específicos del mensaje. |
| **CRC-16** | `uint16` (Big Endian) | 2 Bytes | Checksum CRC-16 CCITT (Polinomio `0x1021`, Init `0xFFFF`) calculado sobre la cabecera y el payload. |

---

## 3. Catálogo de Mensajes (MsgType)

### 3.1. Gestión de Conexión y Control
| MsgType | Nombre | Emisor | Descripción |
| :--- | :--- | :--- | :--- |
| `0x01` | `HELLO_SYN` | Cliente / Servidor | Inicio del handshake, incluye UUID del dispositivo, nombre y capabilities. |
| `0x02` | `HELLO_ACK` | Receptor | Confirmación de handshake exitoso con sesión establecida. |
| `0x03` | `HEARTBEAT` | Cualquiera | Sondeo keep-alive (enviado cada 2.0 segundos si no hay tráfico). |
| `0x04` | `HEARTBEAT_ACK` | Receptor | Respuesta inmediata de latencia de enlace. |
| `0x05` | `DISCONNECT` | Cualquiera | Cierre voluntario de sesión. |

### 3.2. Eventos del Lector NFC
| MsgType | Nombre | Emisor | Descripción |
| :--- | :--- | :--- | :--- |
| `0x10` | `TAG_ATTACHED` | Android | Se ha aproximado una tarjeta al campo de la antena. |
| `0x11` | `TAG_DETACHED` | Android | La tarjeta se ha retirado del campo. |
| `0x12` | `READER_STATUS` | Android | Notifica el estado actual del lector (Activo, Pausado por el usuario, Error de hardware). |

#### Payload de `TAG_ATTACHED` (`0x10`):
- `UID_Length` (1 Byte)
- `UID` ($4$, $7$ o $10$ Bytes)
- `Technology_Flags` (2 Bytes bitmask):
  - Bit 0: `NFC_A` (ISO 14443-3A)
  - Bit 1: `NFC_B` (ISO 14443-3B)
  - Bit 2: `ISO_DEP` (ISO 14443-4)
  - Bit 3: `NFC_F` (FeliCa / JIS X 6319-4)
  - Bit 4: `NFC_V` (ISO 15693 / Vicinity)
  - Bit 5: `MIFARE_CLASSIC`
  - Bit 6: `MIFARE_ULTRALIGHT` (NTAG213/215/216)
- `ATQA` (2 Bytes, Big Endian)
- `SAK` (1 Byte)
- `Historical_Bytes_Length` (1 Byte)
- `Historical_Bytes` ($M$ Bytes)

### 3.3. Transcepción de Datos (APDU / Raw Frames)
| MsgType | Nombre | Emisor | Descripción |
| :--- | :--- | :--- | :--- |
| `0x20` | `TRANSCEIVE_REQ` | Windows | Envío de una orden APDU o comando directo hacia la tarjeta. |
| `0x21` | `TRANSCEIVE_RESP`| Android | Respuesta retornada por la tarjeta hacia la PC. |

#### Payload de `TRANSCEIVE_REQ` (`0x20`):
- `Timeout_Ms` (2 Bytes, Big Endian) - Tiempo límite de espera antes de cancelar la orden (por defecto 1000 ms).
- `Raw_Command_Data` ($K$ Bytes) - Bytes crudos del comando (ej. `0x30, 0x03` para Read Page en NTAG).

#### Payload de `TRANSCEIVE_RESP` (`0x21`):
- `Status_Code` (1 Byte):
  - `0x00`: Éxito (`OK`)
  - `0x01`: Timeout agotado (`TIMEOUT`)
  - `0x02`: Error de transmisión NFC (`TRANSCEIVE_FAILED`)
  - `0x03`: Tarjeta desconectada a mitad del comando (`TAG_LOST`)
- `Raw_Response_Data` ($L$ Bytes) - Datos devueltos por el chip.

### 3.4. Estado del Dispositivo y Prioridad de Transporte
| MsgType | Nombre | Emisor | Descripción |
| :--- | :--- | :--- | :--- |
| `0x30` | `DEVICE_STATE` | Android | Notifica nivel de batería, estado de pantalla y activación del Modo Reposo. |
| `0x40` | `USB_PRIORITY_HINT` | Android / Windows | Notifica detección de conexión física por cable USB para conmutar el flujo de datos sin desconexión lógica. |
| `0xFF` | `ERROR_FRAME` | Cualquiera | Notificación de error genérico en trama, CRC corrupto o versión incompatible. |

---

## 4. Máquina de Estados de Conexión

```mermaid
stateDiagram-v2
    [*] --> DISCONNECTED
    DISCONNECTED --> CONNECTING : Socket Abierto / Descubrimiento mDNS
    CONNECTING --> HANDSHAKING : Enviar HELLO_SYN
    HANDSHAKING --> CONNECTED : Recibir HELLO_ACK
    HANDSHAKING --> DISCONNECTED : Timeout / Error Auth

    state CONNECTED {
        [*] --> IDLE_NO_TAG
        IDLE_NO_TAG --> TAG_PRESENT : TAG_ATTACHED
        TAG_PRESENT --> TRANSCEIVING : TRANSCEIVE_REQ
        TRANSCEIVING --> TAG_PRESENT : TRANSCEIVE_RESP
        TAG_PRESENT --> IDLE_NO_TAG : TAG_DETACHED
    }

    CONNECTED --> PAUSED : Pausar desde UI / Barra de Notificaciones
    PAUSED --> CONNECTED : Reanudar
    CONNECTED --> DISCONNECTED : Timeout Heartbeat / Socket Cerrado
```
