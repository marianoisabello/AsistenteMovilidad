# Contexto del proyecto — léeme primero

Este archivo es el punto de entrada para cualquier agente o desarrollador que retome este
repositorio. Para el diseño técnico completo ver [`arquitectura.md`](./arquitectura.md) (mismo
directorio): su **Parte A** documenta la arquitectura real del código (módulos, dependencias,
flujos, herramientas de build) y su **Parte B** la visión completa del sistema (bastón + app +
audífono + nube) tal como fue diseñada. Para el detalle narrativo original con diagramas, ver los
`.docx`/`.pdf` en `../invidentes/outputs/`.

## Qué es esto

`AsistenteMovilidad` es la app Android (módulo "aplicación móvil / hub central") de un sistema de
asistencia a la movilidad para personas no videntes compuesto por 4 partes: bastón inteligente,
esta app, audífono de conducción ósea y un backend en la nube. Solo la app vive en este
repositorio; bastón, audífono y nube son otros proyectos (firmware / backend) que hoy no existen
en el filesystem — la app los simula donde hace falta (ver "Qué implementa el código hoy").

Autor / responsable del proyecto: Mariano Isabello.

## Dónde está cada cosa

```
No videntes/
├── AsistenteMovilidad/     ← este repo: la app Android (código)
│   ├── context.md          ← este archivo
│   ├── arquitectura.md     ← síntesis técnica de los 4 docs de diseño
│   ├── app/                ← módulo :app (MainActivity, manifest, tema)
│   ├── core-common/        ← modelos de dominio compartidos (DetectedObstacle, Side)
│   ├── core-ml/            ← clasificador de obstáculos (MediaPipe/TFLite)
│   ├── core-audio/         ← anuncios por voz (TTS)
│   ├── core-ble/           ← comunicación con bastón/audífono — STUB, sin código aún
│   ├── core-data/          ← Room (historial de alertas) + DataStore (ajustes de usuario)
│   ├── feature-navigation/ ← pantalla de detección de obstáculos
│   ├── feature-sos/        ← botón SOS (SMS con ubicación al contacto de emergencia)
│   └── feature-settings/   ← pantalla de Ajustes (voz, feedback, contacto SOS, historial)
└── invidentes/              ← workspace de la sesión que diseñó la arquitectura
    └── outputs/
        ├── Arquitectura_Sistema_Asistencia_No_Videntes.{docx,pdf}
        ├── Arquitectura_Datos_App_Movil.{docx,pdf}
        ├── Seleccion_Algoritmos_ML_App_Movil.{docx,pdf}
        ├── Stack_Tecnologico.{docx,pdf}
        ├── build_doc.js / build_data_doc.js / build_ml_doc.js / build_stack_doc.js
        │     ← código fuente (librería `docx`) que generó cada .docx; es la fuente de verdad
        │       más confiable si hace falta releer el texto exacto de algún documento
        └── d1_contexto.svg … d6_datos.svg  ← diagramas de arquitectura
```

## Convenciones del proyecto

- **Package base**: `com.pampai.asistentemovilidad`, con un sub-paquete por módulo
  (`...core.ml`, `...core.audio`, `...feature.navigation`, etc.). Elegido por continuidad con el
  nombre de la carpeta padre (`Pampai`); si el proyecto tiene un nombre de organización/dominio
  real, cambiarlo es un rename mecánico (namespace + applicationId + carpetas de paquete).
- **UI**: Jetpack Compose + Material3, sin XML de layouts. Los textos visibles van en español
  (es_AR/es_ES), igual que la voz.
- **Módulos**: arquitectura multi-módulo Gradle ya definida en `settings.gradle.kts` (9 módulos).
  Cada `core-*` es una capa sin UI; cada `feature-*` es una pantalla/flujo consumible desde `:app`.
  `:app` no debería tener lógica de negocio, solo cableado (tema, `MainActivity`, navegación).
- **minSdk 26 / compileSdk 34 / targetSdk 34**, Kotlin 1.9.24, AGP 8.5.2 (ver
  `gradle/libs.versions.toml` para el catálogo completo de versiones — ya estaba armado para
  encajar con el stack tecnológico documentado antes de que existiera código).

## Qué implementa el código hoy (2026-08, "Sprint 1" del plan de ML + navegación completa)

Sin bastón ni nube reales, pero con las 3 pantallas del wireframe original navegables entre sí:

1. `MainActivity` (`:app`) arranca en `HomeScreen` ("Inicio"), con botones a Detección, SOS y
   Ajustes — usa `NavHost` de Navigation Compose. Cada pantalla hija recibe un `onBack` y no
   depende del `NavController` directamente (queda desacoplada de `:app`).
2. `ObstacleDetectionScreen` (`:feature-navigation`) abre la **cámara del teléfono** con CameraX
   como reemplazo simulado del bastón. Cada frame va a `ObstacleDetectionViewModel.onFrameAnalyzed`
   → `YoloObstacleClassifier` (`:core-ml`, **YOLO26-N** exportado a TFLite w8a32 480×480, Sprint 2 del doc
   de selección de ML) → overlay de texto + anuncio por voz en español (`CocoLabels` traduce las
   80 clases COCO; antes se anunciaban en inglés con voz en español, un bug real que se corrigió
   de paso). Cada alerta efectivamente anunciada se registra de forma async en
   `AlertHistoryRepository` (`:core-data`) y respeta la velocidad de voz / nivel de detalle
   configurados en Ajustes.
   YOLO26-N reemplazó a EfficientDet-Lite0 (Sprint 1) el 2026-08-05: se exportó con Ultralytics
   dentro de WSL/Debian (el export a TFLite de Ultralytics no corre en Windows nativo) y se integró
   con el `Interpreter` crudo de TFLite en vez de MediaPipe Tasks, porque el export INT8 desactiva
   la cabeza NMS-free del modelo y no trae la metadata que espera el wrapper de alto nivel — el
   letterbox, el decode de `[1, 84, 2100]` y el NMS se escribieron a mano en
   `YoloObstacleClassifier.kt`. Sigue siendo el YOLO26-N "de fábrica" entrenado en COCO (80 clases
   genéricas), **no** el fine-tuning con fotos de obstáculos/veredas reales que pide Sprint 2 — eso
   sigue pendiente y es la palanca más grande para mejorar la precisión real.
3. `SettingsScreen` (`:feature-settings`): slider de velocidad de voz, switch para incluir el lado
   del obstáculo en el anuncio, formulario de contacto de emergencia, y lista de "Últimas alertas"
   leída de Room. Todo persiste vía `UserPreferencesRepository` (DataStore) y
   `AlertHistoryRepository` (Room), ambos en `:core-data`.
4. `SosScreen` (`:feature-sos`): botón grande que arma un SMS (`Intent.ACTION_SENDTO`) con la
   última ubicación conocida al contacto de emergencia configurado en Ajustes. **No es el SOS real
   de la arquitectura** (esa requiere el backend en la nube con WebSocket + push, sección 5/4.4 de
   `arquitectura.md`) — es un puente funcional que no manda nada sin que el usuario confirme en su
   app de mensajes, y no necesita el permiso `SEND_SMS`.

`:core-data` implementa el diseño de arquitectura.md §8 en miniatura: `AlertHistoryRepository`
usa un `Channel` + una sola coroutine escritora que hace batching por 500 ms / 50 eventos antes de
tocar Room (WAL) — el mismo patrón "persistir es copiar, no esperar" documentado, aplicado a una
sola tabla (`eventos_alerta`) en vez del esquema completo.

5. **Accesibilidad**: `HomeScreen`, `SettingsScreen`, `SosScreen` y `ObstacleDetectionScreen` se
   anuncian por voz solas al abrirse (qué pantalla es, qué opciones hay) y confirman en voz la
   opción elegida antes de navegar — pensado para usarse sin ver la pantalla. Los botones son de
   ancho completo y letra grande. Esto corrigió además un bug real en `SystemTtsAnnouncer`: los
   anuncios pedidos antes de que el motor de TTS terminara de inicializar se perdían en silencio
   (justo el caso de "anunciar apenas se abre la pantalla"); ahora se encola el último pedido.

Esto valida el camino crítico "captura → clasificación → decisión → voz" (arquitectura.md §7.1)
**con un solo dispositivo** (el teléfono hace de bastón y de app a la vez), más un primer circuito
de persistencia/ajustes/SOS **sin bastón, sin BLE y sin el backend en la nube real**.

## Qué falta (fiel al plan de puesta en marcha del doc de ML + al resto de la arquitectura)

- **`core-ble`**: protocolo GATT real con el bastón/audífono (hoy no existe hardware ni firmware;
  cuando exista, este módulo reemplaza a la cámara del teléfono como fuente de frames/ToF/IMU).
- **`core-data`**: hoy solo tiene `eventos_alerta` y `config_usuario` (DataStore). Faltan
  `feedback_ml`, `sesiones_navegacion`, `zonas_riesgo`, `dispositivos`, `outbox` y `modelos_ml`
  del esquema completo de arquitectura.md §8.2, más la sincronización real con WorkManager (hoy no
  hay nube con la que sincronizar).
- **Sprint 2 de ML — falta terminar**: ya se migró a YOLO26-N (ver arriba), pero sigue siendo el
  checkpoint de fábrica sobre COCO, no el *afinado con fotos reales de obstáculos/veredas* que
  pide el documento — es la mejora con más impacto real en precisión pendiente. También faltan el
  detector de semáforos/cruces, Depth Anything V2, SegFormer-B0 (superficie caminable) y el
  detector de caídas por IMU (no hay IMU real, viene con el bastón).
- **Voz**: reemplazar el TTS del sistema por Piper (es_ES/es_MX vía sherpa-onnx) y el
  reconocimiento de comandos por Vosk (hoy no hay ASR implementado en absoluto; la app es 100%
  táctil, no por voz como pide el wireframe original).
- **SOS real**: reemplazar el intent de SMS por el canal WebSocket + push + guía remota descripto
  en arquitectura.md §4.4/§5 — requiere que exista el backend.
- **Backend en la nube**: no existe ningún código de backend todavía (ver sección 11 de
  `arquitectura.md` para el stack propuesto: FastAPI + PostgreSQL/PostGIS + pipeline de
  reentrenamiento).
- **Fusión de sensores real** (ToF + IMU + cámara + GPS): hoy solo hay cámara.

## Cómo se exportó el modelo de `core-ml`

`core-ml/src/main/assets/models/yolo26n_w8a32_480.tflite` (2.8 MB) — YOLO26-N de fábrica (COCO),
pesos INT8 + activaciones float32 ("dynamic range quantization") a 480×480. Se generó así en
Linux (el export a TFLite de Ultralytics no corre en Windows nativo; en Windows usar WSL):

```bash
pip install --user --break-system-packages ultralytics litert-torch ai-edge-litert
python3 -c "
from ultralytics import YOLO
m = YOLO('yolo26n.pt')  # se descarga solo la primera vez
m.export(format='tflite', quantize='w8a32', imgsz=480)
"
# copiar el .tflite resultante a core-ml/src/main/assets/models/yolo26n_w8a32_480.tflite
```

Formato (confirmado inspeccionando el `.tflite` con `ai_edge_litert.interpreter.Interpreter`):
entrada `[1, 3, S, S]` float32 NCHW normalizada 0..1, salida `[1, 84, N]` float32 — 4 filas de
caja `(cx, cy, w, h)` normalizada 0..1 + 80 scores COCO con sigmoide. Para S=480, N=4725.
`YoloObstacleClassifier.kt` **lee S y N del propio modelo**, así que cambiar a otro export de
YOLO (320/480/640 o un fine-tuning con la misma forma de salida) no requiere tocar código. El
export desactiva la cabeza NMS-free, así que el NMS se hace a mano.

### Precisión de detección (2027-01-01) — por qué se cambió el export INT8 a 320

El usuario reportó que la app anunciaba una mesa y una banqueta como "auto". Diagnóstico:
el modelo anterior (`yolo26n_int8.tflite`, INT8 completo a 320×320) cuantizaba también la
salida, y sus scores quedaban **topeados en 0.499 con solo ~16 valores posibles**: no podía
distinguir una detección segura de una dudosa, y con el umbral en 0.35 anunciaba ruido.

Medición sobre COCO128 (128 imágenes), replicando en Python la lógica exacta de la app
(letterbox gris 114, decode, NMS por clase, top-1 = lo que se anuncia). Latencia = CPU x86 del
entorno de prueba, 4 hilos — en el teléfono hay que confirmarla con el overlay de debug:

| Modelo | Tamaño | mAP50-95 | Anuncios de clase equivocada | Latencia CPU p50 |
|---|---|---|---|---|
| INT8 320 (anterior) | 2.9 MB | 0.350 | 8 / 128 (umbral 0.35) | 5 ms |
| w8a32 320 | 2.8 MB | 0.389 | 5 / 128 (umbral 0.5) | 20 ms |
| **w8a32 480 (actual)** | **2.8 MB** | **0.460** | **2 / 128 (umbral 0.5)** | **35 ms** |
| w8a32 640 | 2.9 MB | 0.469 | 2 / 128 (umbral 0.5) | 50 ms |
| FP32 640 | 9.9 MB | 0.480 | 1 / 128 (umbral 0.5) | 46 ms |

Umbral de score elegido con el usuario: **0.7** (medido con el modelo actual en COCO128 —
0.5: 121 aciertos / 2 falsos / 5 callados; 0.7: 113 / 1 / 14; 0.8: 85 / 1 / 42; 0.9: 41 / 0 / 87.
Se descartó 0.9 porque calla 2 de cada 3 obstáculos reales).

Cambios aplicados junto con el modelo: umbral de score 0.35 → 0.7; el ViewModel solo anuncia un
objeto si fue el top-1 en 2 de los últimos 3 frames (filtra falsos positivos de un frame); buffers
de entrada/salida reutilizados entre frames; guarda contra `classify` después de `close`; p50/p95
de latencia de inferencia en logcat (tag `ObstacleDetection`) y en un overlay chico arriba a la
derecha de la pantalla de detección.

Esto mejora lo que COCO ya conoce (personas, autos, bicis, sillas, mesas, bancos), pero **no**
agrega pozos, cordones ni veredas rotas: para eso sigue pendiente el fine-tuning (Sprint 2).

## Cómo compilar

El proyecto no traía wrapper de Gradle (`gradlew`); se generó apuntando a **Gradle 8.7** (versión
compatible con AGP 8.5.2). Con eso:

```bash
./gradlew :app:assembleDebug
```

El SDK de Android está en `local.properties` → `sdk.dir` (cmdline-tools, sin Android Studio
instalado en esta máquina). Si compilás desde otra máquina, actualizá esa ruta o seteá
`ANDROID_HOME`.

**Verificado** (2026-08-05): `./gradlew :app:assembleDebug` corre limpio y genera
`app/build/outputs/apk/debug/app-debug.apk` (~62 MB, incluye el modelo TFLite embebido y las
librerías nativas de MediaPipe). Si al recompilar aparece
`Cannot access class 'com.google.common.util.concurrent.ListenableFuture'` en
`feature-navigation`, es porque falta la dependencia `guava` que ya está declarada en
`gradle/libs.versions.toml` — revisar que no se haya perdido en un merge.

**Probado en dispositivo real** (Samsung SM-S942B, vía `adb install` + `adb shell am start`):
- La primera versión (solo cámara + voz) se instaló y el usuario confirmó que detecta objetos y
  anuncia por voz correctamente.
- La versión con navegación completa (Inicio/SOS/Ajustes + Room/DataStore) y la de accesibilidad
  (botones grandes + menús hablados) se instalaron, y el usuario confirmó que se escuchan bien y
  los botones son cómodos de tocar sin mirar. Reportó que la **detección con EfficientDet-Lite0
  "lee mal" los obstáculos**, lo que motivó la migración a YOLO26-N.
- La versión con `YoloObstacleClassifier` (YOLO26-N INT8 320) se instaló sin errores; el logcat confirma
  que el modelo TFLite se inicializa bien (delegado XNNPACK activo) y que CameraX abre/cierra sin
  excepciones. **Todavía no hay confirmación del usuario sobre si la precisión mejoró** en el uso
  real — es de fábrica sobre COCO, no afinado con fotos de obstáculos reales, así que puede seguir
  sin ser suficientemente preciso (ver "Qué falta"). El usuario después reportó que confundía una
  mesa y una banqueta con autos → se cambió al export w8a32 480 (ver "Precisión de detección").
  **Pendiente**: compilar y probar esa versión en el teléfono (se hizo sin Android SDK disponible).

## Fuente de verdad si algo no coincide

Si el código, `arquitectura.md` y los `.docx` originales dicen cosas distintas: los `.docx` (o sus
scripts `build_*.js`) reflejan las decisiones de diseño originales acordadas con el usuario; este
`arquitectura.md` es un resumen que puede quedar desactualizado si el diseño cambia sin
actualizarlo — priorizar siempre lo que dice el código real sobre lo que hoy está implementado, y
los `.docx` sobre lo que todavía es diseño/planeado.
