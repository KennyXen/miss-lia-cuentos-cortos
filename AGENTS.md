\# Miss IA: Cuentos cortos (app Android)

Proyecto universitario. App infantil para niños de 3 a 6 años que no leen. Esta fase construye las dos pantallas del niño, el importador de imágenes, el motor local LiteRT-LM (`CuentoInferenceManager`), la base de datos local SQLite con Jetpack Room en 3FN (12 tablas) y la lógica de armado y validación de cuentos. La pantalla del cuentacuentos reproduce los 4 párrafos guardados en `StorytellerUiState` con voz bilingüe (`StoryNarrator`/`AndroidStoryNarrator` sobre `TextToSpeech`): un saludo introductorio cubre la latencia de inferencia, la narración avanza sola del párrafo 1 al 4, la onda sigue `isSpeaking`, la palabra `<en>` destella y se resalta mientras suena en inglés, y tocar a Miss repite el párrafo. El marco y los puntos cambian de párrafo y «Continuar la aventura» encadena `cuento_padre_id` con el escenario `transicion_destino`. Los párrafos no se imprimen en la pantalla principal; solo en DEBUG, con pulsación larga en Miss, se abre un diálogo de inspección. CERO permiso de internet y sin red.



\## Stack y reglas

\- Kotlin, Jetpack Compose, Material 3, un solo Activity, Navigation Compose, ViewModel + StateFlow. minSdk 24.

\- Sin permiso de internet. Sin analítica ni anuncios. Dependencias mínimas (Coil permitido).

\- Textos de la UI en español; identificadores de código en inglés.

\- Personajes, lugares y finales viven en app/src/main/assets/canon.json, nunca fijos en el código.

\- Base de datos: SQLite con Jetpack Room en 3FN. Las 12 tablas usan exactamente los nombres en español del diagrama: PERFIL, AJUSTES, SESION_USO, VOCABULARIO_EN, VOCABULARIO_VISTO, ESCENARIO, PERSONAJE, TONO, INICIO_HISTORIA, CUENTO_RESPALDO, CUENTO y CUENTO_PARRAFO. Clases, métodos y propiedades en inglés; @Entity(tableName = ...) y @ColumnInfo(name = ...) en español.

\- El DatabaseSeeder lee CanonRepository: ESCENARIO, PERSONAJE y TONO (los endings) salen de canon.json, sin listas hardcodeadas en Kotlin.

\- Semillas y respaldos en assets: story_seeds.json (INICIO_HISTORIA, 54 semillas con {P1} y {P2}), fallback_stories.json (CUENTO_RESPALDO, 27 cuentos cuyo cuarto párrafo incluye `<en>{EN}</en>`) y vocabulary_en.json (VOCABULARIO_EN). Esos archivos tampoco fijan personajes.

\- Usa SOLO los íconos de design/icons/ (cópialos a res/drawable-nodpi). No inventes íconos ni ilustraciones.

\- Colores, tamaños y estilo: design/DESIGN.md y las capturas de design/screens/. No uses otros valores sin avisar.

\- Controles del niño de al menos 72 dp; la pantalla del niño no debe necesitar leer.

\- Trabaja por fases: antes de cada fase escribe un plan breve; al terminar compila, prueba y haz commit. Ante una duda de diseño, pregunta; no inventes.

