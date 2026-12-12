# Miss Lia: Cuentos Cortos

Aplicación Android infantil para niños y niñas de 3 a 6 años que todavía no leen. Miss Lia acompaña al niño o niña a elegir personajes, un escenario y un final, y después narra un cuento corto de cuatro párrafos con voz bilingüe español/inglés.

El repositorio ofrece **dos variantes de compilación (`flavors`)**:

- **`offline`**: entrega principal. Funciona **100 % en el dispositivo**, no solicita el permiso `INTERNET` y está preparada para ejecutar LiteRT-LM cuando el modelo local está instalado. Sin modelo, queda operativa de inmediato con los cuentos de respaldo.
- **`colab`**: variante exclusiva de **evaluación funcional**. Añade el permiso `INTERNET` para enviar el prompt a un servidor temporal de Google Colab a través de un túnel HTTPS configurable desde el Área de Padres. No es la variante de distribución infantil.

En ambas variantes la app es local en todo lo demás: sin analítica, sin anuncios, sin cuentas y sin telemetría. La base de datos, las imágenes y la síntesis de voz viven en el dispositivo.

## Variantes de compilación

| Flavor | Motor de cuentos | Permiso `INTERNET` | Uso previsto |
| --- | --- | --- | --- |
| `offline` | LiteRT-LM en el dispositivo; respaldos JSON si no hay modelo | No | Entrega principal y uso infantil sin red |
| `colab` | `POST` HTTPS a un servidor temporal en Google Colab | Sí, solo en este flavor | Evaluación funcional del modelo LoRA |

- La variante `colab` usa el `applicationId` `continental.valdez.miss_lia_v0.colab`, por lo que puede convivir instalada con la variante `offline`.
- La URL del túnel se configura en **Área de Padres → Servidor Colab (Pruebas IA)**. También puede fijarse como valor por defecto en `local.properties` mediante `colab.api.url`; ese archivo está ignorado por Git.
- Si la URL está vacía, el servidor no responde o la respuesta no es válida, la variante `colab` cae de inmediato a los cuentos de respaldo.

## Estado de la versión 1.0 (MVP)

Este repositorio contiene el **PMV funcional v1.0**:

- Arquitectura dual `offline` / `colab` con el mismo flujo de creación, generación, validación, almacenamiento y narración.
- Creador con carruseles circulares de personajes, escenarios y finales.
- Cuentacuentos con narración TTS bilingüe, pausa/reanudación inteligente y transición de carga sin parpadeo.
- Tipografía **Nunito** global, con cuatro pesos reales empaquetados en la app.
- Control Parental con puerta de pulsación sostenida y ajustes accesibles con contraste WCAG AA.
- Base de datos local SQLite con **Jetpack Room en 3FN** (12 tablas).
- Generación local con **LiteRT-LM** cuando el modelo está instalado; si no, la app funciona de inmediato con los cuentos de respaldo.
- **Validador determinista** entre el modelo y el niño: exige cuatro párrafos narrativos, etiquetas `<en>...</en>` bien formadas, contenido limpio dentro de las etiquetas y ausencia de palabras prohibidas. Repara metadatos ausentes (`#RESUMEN#`, `#TRANSICION#`) y flexibiliza la palabra inglesa solo cuando el resto del cuento es seguro.
- Respaldo de pruebas unitarias: **119 pruebas en `offlineDebug`** y **124 en `colabDebug`**, todas en verde.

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
- **LiteRT-LM** para inferencia local en el flavor `offline`.
- **`HttpURLConnection`** + **kotlinx.serialization** para el cliente HTTP del flavor `colab`, sin dependencias de red adicionales.
- `minSdk 24`, `targetSdk 37`, Java 17.
- Un solo `Activity`.

## Requisitos

- Android Studio con soporte para AGP 9 y `compileSdk 37`.
- JDK 17 (Android Studio incluye uno compatible).
- Android SDK Platform 37 y Build Tools correspondientes.
- Dispositivo o emulador Android con API 24 o superior.
- `local.properties` con la ruta del SDK. Android Studio lo genera automáticamente; no se versiona.
- Para el flavor `colab`, una URL de túnel HTTPS activa, configurada en la app o en `local.properties`.
- Para el flavor `offline` con modelo, el archivo `model.litertlm` (ver más abajo).

## Compilación

Desde la raíz del proyecto, en PowerShell:

```powershell
# Variante offline (entrega principal)
.\gradlew.bat :app:assembleOfflineDebug --console=plain

# Variante colab (evaluación funcional)
.\gradlew.bat :app:assembleColabDebug --console=plain
```

Los APK quedan en:

```text
app/build/outputs/apk/offline/debug/app-offline-debug.apk
app/build/outputs/apk/colab/debug/app-colab-debug.apk
```

Para instalar en un dispositivo o emulador conectado:

```powershell
adb install -r app\build\outputs\apk\offline\debug\app-offline-debug.apk
adb install -r app\build\outputs\apk\colab\debug\app-colab-debug.apk
```

Ambas variantes pueden convivir instaladas porque el flavor `colab` usa el sufijo de paquete `.colab`.

Para fijar una URL por defecto en el flavor `colab`, añade a `local.properties` (archivo ignorado por Git):

```properties
colab.api.url=https://<tu-tunel-https>
```

Si no se define, la URL se puede introducir manualmente desde el Área de Padres.

## Pruebas

Pruebas unitarias de JVM para cada flavor:

```powershell
.\gradlew.bat :app:testOfflineDebugUnitTest --console=plain
.\gradlew.bat :app:testColabDebugUnitTest --console=plain
```

Para ejecutar ambas de una vez:

```powershell
.\gradlew.bat :app:testOfflineDebugUnitTest :app:testColabDebugUnitTest --console=plain
```

Pruebas instrumentadas (requieren dispositivo o emulador encendido):

```powershell
.\gradlew.bat :app:connectedOfflineDebugAndroidTest --console=plain
.\gradlew.bat :app:connectedColabDebugAndroidTest --console=plain
```

Para comprobar que el dispositivo está visible antes de las pruebas instrumentadas:

```powershell
adb devices
```

## Aprovisionamiento del modelo local (.litertlm)

El modelo de lenguaje local pesa aproximadamente **3,6 GB** y **no se versiona en Git ni se empaqueta dentro del APK**. La app lo lee desde su almacenamiento privado externo cuando está disponible.

### Estado actual del modelo

El checkpoint LoRA actual es un **modelo experimental de fase MVP**, entrenado con **418 ejemplos**. Por eso:

- No se sube a GitHub ni se publica todavía en Hugging Face.
- La ejecución completamente offline en un teléfono comercial requiere optimizaciones de cuantización, memoria y empaquetado que quedan fuera de esta entrega.
- El proyecto puede probarse de inmediato **sin el binario** gracias a los 27 cuentos de `fallback_stories.json`, o evaluarse con el flavor `colab` contra el servidor temporal.

La sección siguiente describe cómo aprovisionarlo cuando se disponga del archivo exportado.

### 1. Obtener el modelo

Solicita el archivo al equipo del proyecto. Debe ser el FlatBuffer exportado de LiteRT-LM, no el adaptador LoRA ni un `.task`, y debe llamarse exactamente:

```text
model.litertlm
```

Colócalo en la raíz del proyecto.

### 2. Compilar e instalar la variante offline

```powershell
.\gradlew.bat :app:assembleOfflineDebug --console=plain
adb install -r app\build\outputs\apk\offline\debug\app-offline-debug.apk
```

### 3. Copiar el modelo al dispositivo

```powershell
adb shell mkdir -p /sdcard/Android/data/continental.valdez.miss_lia_v0/files
adb push model.litertlm /sdcard/Android/data/continental.valdez.miss_lia_v0/files/model.litertlm
```

El paquete es `continental.valdez.miss_lia_v0` (sin sufijo, porque es el flavor `offline`). La app busca el archivo primero en su almacenamiento interno privado y después en el externo privado.

### 4. Verificar la carga del modelo

```powershell
adb shell am start -n continental.valdez.miss_lia_v0/.MainActivity --ez litertlm_selftest true
adb logcat -s CuentoInferenceManager
```

En ARM64 la app intenta primero el backend GPU y cae automáticamente a CPU si no está disponible.

### Comportamiento sin modelo

La app **funciona de inmediato sin el modelo**. Si `model.litertlm` no está instalado o no puede cargarse, el motor local utiliza los 27 cuentos de respaldo de `app/src/main/assets/fallback_stories.json`. Esto permite probar la experiencia completa sin descargar varios gigabytes.

Al desinstalar la app se borra su almacenamiento externo privado, incluido el modelo. En ese caso hay que volver a copiarlo con `adb push`.

## Privacidad y funcionamiento offline

- El flavor `offline` **no incluye el permiso `INTERNET`** en el manifiesto.
- El flavor `colab` añade `INTERNET` únicamente para la evaluación funcional y envía el prompt del cuento al servidor configurado. No envía identidad del usuario, analítica ni telemetría.
- Sin analítica, anuncios, cuentas ni servicios de terceros en ninguna variante.
- El texto del cuento se genera en el dispositivo con LiteRT-LM, se toma de los respaldos locales o, solo en `colab`, llega desde el servidor temporal.
- La voz se sintetiza con el motor TTS instalado en el dispositivo.
- La base de datos Room y las imágenes viven localmente.
- `local.properties`, las llaves de firma, los modelos, los documentos académicos y los archivos de build están excluidos por `.gitignore`.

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
  src/offline/java/.../data/story/ Factory y stubs sin red; motor LiteRT-LM local
  src/colab/java/.../data/story/   Cliente HTTP y configuración del túnel Colab
  src/test/java/...                Pruebas unitarias comunes
  src/testColab/java/...           Pruebas unitarias del cliente Colab
  src/androidTest/java/...         Pruebas instrumentadas de Room y repositorio
assets_demo/                       Imágenes fuente para preparar los recursos de la app
demo/                              Capturas y videos ligeros de evidencia
design/                            Referencias visuales y DESIGN.md
herramientas/                      Preparación de imágenes y utilidades del proyecto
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
