# Miss Lia: Cuentos Cortos

Aplicación Android infantil, **100 % offline**, para niños y niñas de 3 a 6 años que todavía no leen. Miss Lia acompaña al niño o niña a elegir personajes, un escenario y un final, y después narra un cuento corto de cuatro párrafos con voz bilingüe español/inglés.

La app no solicita el permiso `INTERNET`, no usa analítica, anuncios ni servicios en la nube. Todo el contenido, la base de datos, la síntesis de voz y el modelo local de lenguaje viven en el dispositivo.

## Estado de la versión 1.0

Este repositorio contiene el **PMV funcional v1.0**:

- Creador con carruseles circulares de personajes, escenarios y finales.
- Cuentacuentos con narración TTS bilingüe, pausa/reanudación inteligente y transición de carga sin parpadeo.
- Tipografía **Nunito** global, con cuatro pesos reales empaquetados en la app.
- Control Parental con puerta de pulsación sostenida y ajustes accesibles con contraste WCAG AA.
- Base de datos local SQLite con **Jetpack Room en 3FN** (12 tablas).
- Generación local con **LiteRT-LM** cuando el modelo está instalado; si no, la app funciona de inmediato con los cuentos de respaldo.

## Características principales

### Creador

- Selección de personaje principal, acompañante, escenario y final.
- Carruseles circulares e infinitos, con controles grandes para niños.
- Los personajes, lugares y finales se leen desde `app/src/main/assets/canon.json`; no están fijados en el código.

### Cuentacuentos

- Cuatro párrafos por cuento, con una palabra en inglés marcada entre `<en>...</en>`.
- Narración bilingüe con `TextToSpeech`: español para el relato y voz en inglés para la palabra objetivo.
- Pausa y reanudación desde la fila de audio, con reanudación unas palabras antes de la última posición hablada.
- La onda de audio se aplana suavemente cuando la narración está en pausa.
- Transición de carga con debounce de 250 ms y permanencia mínima de 1 s, para evitar parpadeos cuando el cuento se prepara rápido.
- La narración de los párrafos espera a que el cuento esté realmente visible en pantalla.
- El cuarto párrafo habilita «Terminar historia» y «Continuar la aventura».

### Control Parental

- Puerta de acceso con pulsación sostenida de 3 segundos.
- Ajustes de límite diario, velocidad de narración y nivel de inglés.
- Restablecimiento del historial local.
- Pantallas con colores y tamaños revisados para contraste WCAG AA.

### Datos locales

- SQLite con Jetpack Room en 3FN: `PERFIL`, `AJUSTES`, `SESION_USO`, `VOCABULARIO_EN`, `VOCABULARIO_VISTO`, `ESCENARIO`, `PERSONAJE`, `TONO`, `INICIO_HISTORIA`, `CUENTO_RESPALDO`, `CUENTO` y `CUENTO_PARRAFO`.
- Semillas: `story_seeds.json` (54 inicios con `{P1}` y `{P2}`).
- Respaldos: `fallback_stories.json` (27 cuentos completos).
- Vocabulario: `vocabulary_en.json`.

## Stack técnico

- **Kotlin** + **Jetpack Compose** + **Material 3**.
- **Navigation Compose**, **ViewModel** y **StateFlow**.
- **Room** con KSP y esquemas exportados en `app/schemas/`.
- **TextToSpeech** de Android para la narración bilingüe.
- **LiteRT-LM** para inferencia local opcional.
- `minSdk 24`, `targetSdk 37`, Java 17.
- Un solo `Activity`.

## Requisitos

- Android Studio con soporte para AGP 9 y `compileSdk 37`.
- JDK 17 (Android Studio incluye uno compatible).
- Android SDK Platform 37 y Build Tools correspondientes.
- Dispositivo o emulador Android con API 24 o superior.
- `local.properties` con la ruta del SDK. Android Studio lo genera automáticamente; no se versiona.

## Compilación

Desde la raíz del proyecto, en PowerShell:

```powershell
.\gradlew.bat assembleDebug --console=plain
```

El APK de depuración queda en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Para instalar en un dispositivo o emulador conectado:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Pruebas

Pruebas unitarias de JVM:

```powershell
.\gradlew.bat testDebugUnitTest --console=plain
```

Pruebas instrumentadas (requieren dispositivo o emulador encendido):

```powershell
.\gradlew.bat connectedDebugAndroidTest --console=plain
```

Para comprobar que el dispositivo está visible antes de las pruebas instrumentadas:

```powershell
adb devices
```

## Aprovisionamiento del modelo local (.litertlm)

El modelo de lenguaje local pesa aproximadamente **2,5 GB** (~2,4 GiB) y **no se versiona en Git**. Tampoco se empaqueta dentro del APK: la app lo lee desde su almacenamiento privado externo cuando está disponible.

> Enlace externo de descarga: **[ENLACE_EXTERNO_DEL_MODELO]**

### 1. Descargar el modelo

Descarga el archivo desde el enlace anterior (Hugging Face, Google Drive u otro servicio indicado por el autor) y guárdalo en la raíz del proyecto con el nombre exacto:

```text
model.litertlm
```

### 2. Compilar e instalar la app

```powershell
.\gradlew.bat assembleDebug --console=plain
```

Con el dispositivo o emulador conectado y la depuración USB activa:

```powershell
.\herramientas\instalar_modelo.ps1
```

Si hay varios dispositivos conectados, indica el serial:

```powershell
.\herramientas\instalar_modelo.ps1 -Serial emulator-5554
```

El script:

1. Instala `app/build/outputs/apk/debug/app-debug.apk`.
2. Copia `model.litertlm` a `/sdcard/Android/data/continental.valdez.miss_lia_v0/files/model.litertlm`.
3. Muestra el contenido del directorio en el dispositivo.

### 3. Verificar la carga del modelo

```powershell
adb shell am start -n continental.valdez.miss_lia_v0/.MainActivity --ez litertlm_selftest true
adb logcat -s CuentoInferenceManager
```

### Comportamiento sin modelo

La app **funciona de inmediato sin el modelo**. Si `model.litertlm` no está instalado o no puede cargarse, el motor local utiliza los 27 cuentos de respaldo de `app/src/main/assets/fallback_stories.json`. Esto permite probar la experiencia completa sin descargar varios gigabytes.

Al desinstalar la app se borra su almacenamiento externo privado, incluido el modelo. En ese caso hay que volver a ejecutar `herramientas/instalar_modelo.ps1`.

## Privacidad y funcionamiento offline

- **Sin permiso de `INTERNET`** en el manifiesto.
- Sin analítica, anuncios, cuentas ni telemetría.
- El texto del cuento se genera en el dispositivo con LiteRT-LM o se toma de los respaldos locales.
- La voz se sintetiza con el motor TTS instalado en el dispositivo.
- La base de datos Room y las imágenes viven localmente.
- `local.properties`, las llaves de firma, los modelos y los archivos de build están excluidos por `.gitignore`.

## Estructura del proyecto

```text
app/
  schemas/                         Esquemas exportados de Room
  src/main/
    assets/                        canon.json, semillas, respaldos, vocabulario e imágenes
    java/.../ui/                   Creador, Cuentacuentos, Control Parental y tema
    java/.../data/                 Room, canon, biblioteca, motor de cuentos y TTS
    res/font/                      Nunito Regular, Medium, SemiBold y Bold
    res/drawable/                  Íconos vectoriales de la interfaz
assets_demo/                       Imágenes fuente para preparar los recursos de la app
demo/                              Capturas y videos ligeros de evidencia
design/                            Referencias visuales y DESIGN.md
herramientas/                      Instalación del modelo y preparación de imágenes
```

## Evidencia visual

Las capturas ligeras están en `demo/`:

- `demo/creator_carruseles_infinitos.png`
- `demo/parental_settings_legible.png`
- `demo/parental_settings_scrolled.png`
- `demo/creator_un_engranaje.png`

También se incluyen videos cortos de demostración (`demo/01_cuento.mp4`, `demo/02_control_parental.mp4` y `demo/03_descanso.mp4`).

## Créditos

- Tipografía **Nunito**, distribuida bajo SIL Open Font License. La licencia está en `app/src/main/assets/licenses/nunito_ofl.txt`.
- Personajes, escenarios y recursos gráficos forman parte del proyecto Miss Lia.
