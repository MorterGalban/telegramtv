<p align="center">
  <img src="app/src/main/res/drawable-nodpi/logo_splash.png" width="150" alt="JonaGram TV Logo" />
</p>

<h1 align="center">JonaGram TV</h1>

<p align="center">
  <strong>Tu Telegram convertido en un catálogo de streaming 720p para Android TV de bajos recursos</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-API%2023%E2%80%9334-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android API" />
  <img src="https://img.shields.io/badge/ABI-armeabi--v7a%20(32--bit)-0284C7?style=for-the-badge" alt="ABI" />
  <img src="https://img.shields.io/badge/Kotlin-Native%20XML-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Motor-TDLib%20%2B%20Media3-38BDF8?style=for-the-badge" alt="TDLib + Media3" />
</p>

<p align="center">
  <img src="docs/tv_banner.png" width="320" alt="JonaGram Android TV Banner" />
</p>

---

## 🎯 ¿Para qué sirve JonaGram TV?

Las apps normales de Telegram son lentas e incómodas en un televisor porque están hechas para chatear con pantalla táctil y cargan miles de mensajes de texto, stickers, audios y fotos en memoria.

**JonaGram TV** resuelve eso por completo:
- **Solo muestra videos:** Filtra automáticamente cada canal, grupo o chat guardado y **descarta por completo** textos, fotos, stickers, notas de voz y documentos que no sean video.
- **Pensado para hardware modesto:** Optimizado específicamente para placas TV AOSP de **32 bits (`armeabi-v7a`)**, **96 MB de heap VM**, **GPU Mali-450 MP (OpenGL ES 2.0)** y pantalla **1280×720** sin efectos pesados ni Google Play Services.
- **Control 100% con el mando de la TV:** Navegación por **D-Pad** (flechas, OK, Back) con foco celeste de alto contraste en cada tarjeta.

---

## 📸 Vista previa de la interfaz

### Pantalla principal estilo TeleV (filas horizontales y progreso guardado)
<p align="center">
  <img src="docs/preview_home.png" width="820" alt="Interfaz principal JonaGram TV" />
</p>

### Pantalla de carga inteligente (video en bucle + precarga real)
<p align="center">
  <img src="docs/preview_splash.png" width="600" alt="Pantalla de carga JonaGram TV" />
</p>

---

## 🚀 Funciones principales

| Función | Qué hace |
| :--- | :--- |
| **Login por QR persistente** | Escanea el código QR desde *Telegram → Ajustes → Dispositivos* sin escribir nada en la TV. La sesión queda guardada de forma permanente (y puedes cerrar sesión desde Cuenta). |
| **Fijados primero (📌)** | Respeta el orden de tus chats fijados en Telegram y oculta automáticamente los chats que no tienen ningún video. |
| **Carga inteligente** | Precarga los primeros **6 chats** y **30 videos** de cada fila durante la pantalla de carga; al pulsar **`Ver todos`** carga la totalidad completa del chat mediante paginación. |
| **Streaming por rangos** | Reproduce videos de Telegram al instante con `TdlibDataSource` (pre-fetch de bloques de 4 MB) sin descargar el archivo completo en la TV. |
| **Reanudación automática** | Guarda tu progreso cada **3 segundos**. Si sales de la app o se va la electricidad, al volver a abrir el video continúa exactamente donde quedaste. |
| **Auto-reproducción continua** | Al terminar un video, pasa automáticamente al siguiente del mismo chat (o repite inmediatamente si es el último, sin pantalla en negro). |
| **Memoria protegida** | Miniaturas Coil limitadas a **8 MB en RAM** (`RGB_565`) y auto-limpieza de caché TDLib en disco al superar **180 MB**. |
| **Actualizaciones OTA** | Comprueba nuevas versiones en GitHub Releases al iniciar y permite actualizar directamente desde la TV. |

---

## 🎮 Controles del mando (D-Pad)

| Botón | Acción en el reproductor |
| :--- | :--- |
| **OK / Enter** | Pausar o reanudar el video |
| **Izquierda / Derecha** | Retroceder `-10s` / Adelantar `+10s` |
| **Back (Atrás)** | Guardar progreso exacto, liberar memoria y volver |

---

## 📥 Descarga directa

Descarga la última versión compilada para Android TV (`armeabi-v7a`):

👉 **[Descargar última versión (jonagram.apk)](https://github.com/MorterGalban/telegramtv/releases/latest)**

---

## 🛠️ Arquitectura del proyecto

```text
app/src/main/java/com/jonagram/tv/
├── JonaGramApp.kt                  # Configuración Coil (8 MB RAM) y auto-limpieza de caché (180 MB)
├── data/
│   ├── TelegramModels.kt           # Modelos de dominio y filtrado estricto
│   ├── PlaybackProgressStore.kt    # Persistencia de progreso para reanudación
│   ├── PlaybackPlaylist.kt         # Cola de reproducción continua por chat
│   └── tdlib/
│       ├── TdlibTelegramRepository.kt  # Cliente TDLib, QR Auth, fijados y paginación
│       └── TdlibDataSource.kt          # DataSource Media3 por rangos con pre-fetch
├── update/
│   └── AppUpdater.kt               # Auto-actualizador OTA vía GitHub Releases
└── ui/
    ├── SplashActivity.kt           # Video en bucle + precarga inicial de 6 chats x 30 videos
    ├── MainActivity.kt             # Home horizontal estilo TeleV + buscador + diálogo OTA
    ├── ChatVideosActivity.kt       # Vista completa paginada de videos del chat
    ├── QrLoginActivity.kt          # Login QR, 2FA y cierre de sesión
    └── PlayerActivity.kt           # Reproductor Media3 720p con controles D-Pad
```

---

## ⚙️ Compilación y CI/CD automático

Cada `push` a `main` dispara [`.github/workflows/auto-release.yml`](.github/workflows/auto-release.yml), que incrementa `versionCode`, compila `app-armeabi-v7a-debug.apk` y publica `jonagram.apk` + `version.json` en el Release `latest`.

Para compilar localmente en Windows:
```powershell
.\gradlew.bat assembleDebug
```
El APK generado se guarda en `app\build\outputs\apk\debug\app-armeabi-v7a-debug.apk`.
