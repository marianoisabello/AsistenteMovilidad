# Arquitectura — Sistema de Asistencia a la Movilidad para Personas No Videntes

> Síntesis en Markdown de los 4 documentos fuente generados en `../invidentes/outputs/`:
> `Arquitectura_Sistema_Asistencia_No_Videntes.docx`, `Arquitectura_Datos_App_Movil.docx`,
> `Seleccion_Algoritmos_ML_App_Movil.docx` y `Stack_Tecnologico.docx` (autor: Mariano Isabello,
> julio 2026). Este archivo es la referencia rápida para agentes/desarrolladores; los `.docx`/`.pdf`
> tienen los diagramas y el detalle narrativo completo. Los `build_*.js` en esa misma carpeta son
> el código fuente (librería `docx`) que generó cada documento y sirven como fuente de verdad si
> este resumen y el `.docx` llegaran a divergir.

## Parte A — Arquitectura implementada hoy (código real en este repo)

### A.1 Qué hace la app hoy, en una frase

Una app Android **standalone** (sin bastón, sin audífono BLE, sin backend en la nube) que usa la
cámara, el micrófono/parlante y el GPS del propio teléfono para probar de punta a punta el camino
crítico "ver → avisar" de la Parte B, más un SOS por SMS y ajustes persistentes — con las 4
pantallas pensadas para poder operarse sin ver el celular (cada una se anuncia y confirma por voz).

### A.2 Módulos y dependencias (grafo real)

```
:app
 ├── :core-common
 ├── :core-audio
 ├── :feature-navigation ──┬── :core-common
 │                          ├── :core-ml
 │                          ├── :core-audio
 │                          └── :core-data
 ├── :feature-sos ──────────┬── :core-common
 │                          ├── :core-data
 │                          └── :core-audio
 └── :feature-settings ─────┬── :core-common
                             ├── :core-data
                             └── :core-audio

:core-ble    → :core-common   (sin código todavía; solo build.gradle.kts + manifest con permisos BLE)
:core-data   → :core-common
:core-ml     → :core-common
:core-audio  → :core-common
:core-common → (no depende de otros módulos del proyecto)
```

Regla que se mantuvo en todo el proyecto: `:app` no tiene lógica propia más allá de
`MainActivity` (el `NavHost`) y `HomeScreen` — toda la lógica vive en los `core-*`/`feature-*`.
Ningún `feature-*` depende de otro `feature-*`; se comunican solo a través de `:app` (navegación)
y de los `core-*` compartidos (datos y ajustes).

### A.3 Tecnologías reales por módulo

Versiones exactas en `gradle/libs.versions.toml`. Kotlin 1.9.24, AGP 8.5.2, compileSdk/targetSdk
34, minSdk 26, Compose BOM 2024.06.00 en todas las capas de UI (Jetpack Compose + Material3).

| Módulo | Qué contiene | Tecnologías |
|---|---|---|
| `:core-common` | Modelos de dominio puros (`DetectedObstacle`, `Side`) | Kotlin puro |
| `:core-ml` | Clasificador de obstáculos | TensorFlow Lite 2.16.1 (`Interpreter` crudo), modelo **YOLO26-N INT8** (Ultralytics, exportado con LiteRT-Torch) embebido en `core-ml/src/main/assets/models/` (sin red); `CocoLabels` traduce las 80 clases a español |
| `:core-audio` | Texto a voz | `android.speech.tts.TextToSpeech` (motor del sistema), es_AR con fallback a es_ES |
| `:core-data` | Persistencia | Room 2.6.1 (SQLite, WAL) + KSP para el compilador de Room, DataStore Preferences 1.1.1, WorkManager 2.9.0 (declarado, sin uso aún) |
| `:core-ble` | — (stub) | Sin código; manifest reserva `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT` |
| `:feature-navigation` | Pantalla de detección | CameraX 1.3.4 (`core`, `camera2`, `lifecycle`, `view`) + Guava 32.1.3-android (`ListenableFuture` de `ProcessCameraProvider`) |
| `:feature-settings` | Pantalla de Ajustes | Compose Material3, `collectAsStateWithLifecycle` |
| `:feature-sos` | Pantalla de SOS | `android.location.LocationManager`, `Intent.ACTION_SENDTO` (SMS) |
| `:app` | Shell / navegación | Navigation Compose 2.7.7, Activity Compose 1.9.1 |

### A.4 Flujos implementados (con clases reales)

**Flujo 1 — Detección de obstáculos y voz**
```
HomeScreen ("Detectar obstáculos")
  → ObstacleDetectionScreen         (:feature-navigation)
      → CameraX ImageAnalysis (cámara trasera) → Bitmap por frame
      → ObstacleDetectionViewModel.onFrameAnalyzed()
          → YoloObstacleClassifier.classify()   (:core-ml — letterbox 320×320, Interpreter.run(),
                                                   decode + NMS a mano sobre la salida [1,84,2100])
          → si cambió el obstáculo principal o pasaron >3 s:
              → SystemTtsAnnouncer.announce()          (:core-audio)
              → AlertHistoryRepository.record()        (:core-data, async, por lotes)
      → respeta velocidad de voz / modo verboso leídos de UserPreferencesRepository
```

**Flujo 2 — Ajustes**
```
HomeScreen ("Ajustes") → SettingsScreen          (:feature-settings)
  → SettingsViewModel lee/escribe UserPreferencesRepository (DataStore)
  → lista "Últimas alertas" ← AlertHistoryRepository.recentEvents() (Room, Flow reactivo)
```

**Flujo 3 — SOS**
```
HomeScreen ("SOS") → SosScreen                    (:feature-sos)
  → SosViewModel lee el contacto de emergencia de UserPreferencesRepository
  → botón → LocationManager.getLastKnownLocation() + Intent.ACTION_SENDTO ("smsto:")
  → el usuario confirma el envío en su propia app de SMS (nada se manda automáticamente;
    no requiere el permiso SEND_SMS)
```

**Accesibilidad transversal**: `HomeScreen`, `SettingsScreen`, `SosScreen` y
`ObstacleDetectionScreen` instancian cada una su propio `SystemTtsAnnouncer`, anuncian su
contenido al entrar (`LaunchedEffect(Unit)`) y confirman en voz la opción elegida antes de
navegar. Los botones son de ancho completo y letra grande (Inicio: 120dp de alto; SOS: círculo de
220dp). `SystemTtsAnnouncer` encola el último texto pedido si el motor de TTS todavía no terminó
de inicializar, para que estos anuncios "apenas entré a la pantalla" no se pierdan en silencio.

### A.5 Modelo de datos implementado (vs. el diseño completo — Parte B §8)

Room, base `asistente_movilidad.db`, modo WAL, **una sola tabla** hoy:

| Tabla | Columnas | Notas |
|---|---|---|
| `eventos_alerta` | `id, timestampMs, label, confidence, side` | Versión mínima: sin `sesion_id`, `respuesta` ni `modelo_version` — no hay lazo de feedback todavía |

`AlertHistoryRepository` implementa el patrón "persistir es copiar, no esperar" de la Parte B
§8.1: un `Channel(capacity = 256)` + una sola coroutine que hace `insertAll()` en lotes de hasta
50 eventos o cada 500 ms (lo primero que ocurra) — el mismo diseño documentado, aplicado a esta
única tabla en vez del esquema completo.

DataStore (`user_settings`), claves: `speech_rate` (Float), `verbose_feedback` (Boolean),
`emergency_contact_name` / `emergency_contact_phone` (String).

Faltan del esquema completo (Parte B §8.2): `feedback_ml`, `sesiones_navegacion`, `zonas_riesgo`,
`dispositivos`, `outbox`, `modelos_ml`.

### A.6 Herramientas de build y despliegue

- **JDK**: Temurin 17 (`scoop install temurin17-jdk`).
- **Gradle**: wrapper generado apuntando a **8.7** (compatible con AGP 8.5.2; el proyecto no traía
  wrapper) — `./gradlew :app:assembleDebug` genera `app/build/outputs/apk/debug/app-debug.apk`.
- **Android SDK**: cmdline-tools vía scoop (`android-clt`), `build-tools` 34.0.0. Ruta en
  `local.properties` → `sdk.dir` (no versionado, es local a cada máquina).
- **Export del modelo de ML**: Python 3.11 + `ultralytics` dentro de **WSL/Debian** (el export a
  TFLite de Ultralytics no corre en Windows nativo). Comando completo y formato exacto de
  entrada/salida del `.tflite` en `context.md` § "Cómo se exportó el modelo de core-ml".
- **Instalación en dispositivo**: `adb install -r app-debug.apk` +
  `adb shell am start -n com.pampai.asistentemovilidad/.MainActivity`. Probado en un Samsung
  SM-S942B por USB (requiere depuración USB + autorizar la huella RSA en el celular).
- **Sin CI todavía**: no hay GitHub Actions ni firma de release configurada; solo `assembleDebug`.
- **Repositorio**: público en GitHub, https://github.com/marianoisabello/AsistenteMovilidad
  (rama `master`). `.gitignore` excluye `build/`, `.gradle/` y `local.properties`.

### A.7 Qué falta para llegar al diseño completo de la Parte B

Ver `context.md` § "Qué falta" para la lista viva (se actualiza más seguido que este documento).
En resumen: `core-ble` real, el esquema de datos completo + sincronización con la nube, terminar
Sprint 2 de ML (YOLO26-N ya está integrado pero es el checkpoint de fábrica sobre COCO — falta el
fine-tuning con fotos reales de obstáculos/veredas, más Depth Anything V2 / SegFormer / detección
de caídas), Piper TTS + Vosk ASR, y todo el backend en la nube — ninguna de esas piezas tiene
código todavía.

---

## Parte B — Arquitectura objetivo (visión completa del sistema, según los documentos de diseño)

> A partir de acá, todo el contenido describe el **sistema completo tal como fue diseñado**
> (bastón + app + audífono + nube), no necesariamente lo que ya está construido — eso está en la
> Parte A de arriba.

## 1. Pregunta de diseño

> "¿Cómo podríamos disminuir los inconvenientes que tienen las personas no videntes al momento de
> trasladarse en la vía pública?"

Surge de investigación con usuarios (entrevistas, encuestas, mapa mental): veredas en mal estado,
obstáculos temporales no mapeados, semáforos sonoros que fallan, paradas de colectivo mal
señalizadas, dependencia de terceros para cruzar o subir al transporte.

## 2. Requisitos clave que condicionan la arquitectura

| Requisito | Descripción | Origen |
|---|---|---|
| Latencia crítica | Alerta de obstáculo en <~150 ms; una alerta tardía equivale a una caída | Insight 1 |
| Funcionar sin internet | Detección y alertas 100% offline | Encuestas |
| Oído libre | No puede tapar el oído; el usuario depende de la audición ambiente | Entrevistas |
| Manos libres | Una mano lleva el bastón; toda interacción por voz | Wireframe (Voice UI) |
| Autonomía del usuario | Reducir dependencia de terceros | Insight 2 |
| Privacidad | Cámara/ubicación son sensibles; procesar local, subir anonimizado | Buenas prácticas |
| Degradación elegante | Si falla un componente, sigue habiendo protección básica | Requisito de seguridad |

## 3. Vista general — 4 componentes

La app móvil es el **hub central**: bastón y audífono nunca se comunican entre sí directamente,
siempre a través de ella.

- **Bastón inteligente**: sensa el entorno físico, pre-procesa liviano, envía por BLE. Si pierde
  conexión, alerta solo con vibración + buzzer (modo degradado).
- **Aplicación móvil**: recibe datos del bastón, funde con GPS, corre los modelos de ML en el
  propio teléfono (edge), genera voz y tonos direccionales, navega, gestiona SOS y sincroniza con
  la nube.
- **Audífono de conducción ósea**: entrega el audio sin tapar el oído; su micrófono capta comandos
  de voz.
- **Backend en la nube**: agrega eventos anonimizados de todos los usuarios, reentrena modelos,
  mantiene el mapa colectivo de zonas peligrosas, opera SOS y guía remota.

## 4. Componentes del sistema

### 4.1 Bastón inteligente

Microcontrolador que lee sensores y hace pre-procesado liviano; su única inteligencia local es el
modo degradado.

| Sensor / módulo | Función |
|---|---|
| ToF multizona (frente) | Distancia y posición de obstáculos |
| ToF inclinado (hacia el suelo) | Pozos, escalones, cordones, desniveles |
| IMU 6 ejes | Orientación, movimiento, detección de caídas |
| Cámara gran angular | Frames para clasificar el objeto (persona, auto, puerta, silla…) |
| Motor háptico + buzzer | Alerta local inmediata / modo degradado |
| BLE | Comunicación bastón ↔ teléfono |
| Batería + gestión de energía | Autonomía de jornada completa |

### 4.2 Aplicación móvil (hub central)

- **Gestor BLE**: emparejado y streaming con bastón/audífono.
- **Fusión de sensores**: combina ToF, IMU, cámara y GPS del teléfono.
- **Motor de ML (edge)**: clasificador de obstáculos, detector de semáforos/cruces, priorizador
  personalizado, detector de caídas. Corre en el teléfono → baja latencia, sin internet.
- **Motor de navegación**: rutas a pie con GPS + mapas + mapa colectivo de riesgos; guía giro a
  giro por voz.
- **Motor de audio**: TTS + tonos direccionales 3D del lado del obstáculo.
- **Interfaz de voz**: comandos hablados (destino, repetir, confirmar, pedir ayuda). 3 pantallas:
  Inicio, Navegación activa, Ajustes.
- **Módulo SOS**: alerta al familiar con ubicación + guía remota.
- **Registro de retroalimentación**: cada alerta y reacción del usuario (confirmada/descartada/
  ignorada) alimenta el lazo de ML.
- **Sincronización con la nube**: cola offline (outbox), sube eventos anonimizados, baja modelos
  y mapas actualizados.

### 4.3 Audífono de conducción ósea

Conducción ósea elegida porque deja el canal auditivo libre. Incluye micrófono, botón físico
(repetir última alerta / activar escucha), reporta batería.

### 4.4 Backend en la nube

No participa de la detección en tiempo real (100% local). Se encarga de que el sistema mejore y
de la coordinación con terceros:

- **API Gateway**: HTTPS/WebSocket, autenticación de usuarios y dispositivos.
- **Ingesta de telemetría**: eventos anonimizados de todos los usuarios.
- **Mapa colectivo de riesgos**: veredas rotas, obras, obstáculos frecuentes.
- **Pipeline de reentrenamiento**: mejora periódica de modelos, validación y publicación.
- **Registro de modelos**: distribución OTA a las apps.
- **Servicio SOS**: canal en tiempo real, push + SMS de respaldo.

## 5. Comunicación entre componentes

| Enlace | Protocolo | Qué viaja | Frecuencia |
|---|---|---|---|
| Bastón → App | BLE (GATT) | Distancias ToF, IMU, frames comprimidos, batería | Streaming continuo |
| App → Bastón | BLE (GATT) | Órdenes de vibración, configuración | Por evento |
| App → Audífono | BLE Audio | Voz TTS, tonos direccionales 3D | Por evento |
| Audífono → App | BLE Audio | Audio del micrófono (comandos) | Al activar escucha |
| App ↔ Nube | HTTPS | Telemetría anonimizada ↑ / modelos y mapas OTA ↓ | Background |
| App ↔ Nube (SOS) | WebSocket | Ubicación en vivo, estado de emergencia | Tiempo real |
| Nube → Familiar | Push + SMS | Alerta SOS, acceso a guía remota | Por emergencia |

TLS en todos los enlaces con la nube; emparejado BLE con vínculo seguro y claves persistentes
(reconexión automática).

## 6. Aprendizaje automático y lazo de retroalimentación

Dos niveles: **edge** (tiempo real, en el teléfono, nunca depende de internet) y **nube**
(background, aprende de la experiencia agregada). Cada alerta genera un dato de entrenamiento: si
se confirma/esquiva el modelo acertó, si se descarta/ignora fue falso positivo.

| Modelo | Qué hace | Dónde corre |
|---|---|---|
| Clasificador de obstáculos | Cámara + ToF: persona, auto, poste, silla, puerta… | Teléfono (edge) |
| Detector de semáforos y cruces | Estado del semáforo, senda peatonal | Teléfono (edge) |
| Priorizador de alertas | Qué avisar, cuándo, con qué urgencia | Teléfono (edge) |
| Detector de caídas | IMU → dispara protocolo SOS | Teléfono (edge) |
| Reentrenamiento global | Mejora modelos con datos anonimizados | Nube |
| Mapa colectivo de riesgos | Agrega reportes geolocalizados | Nube |

### 6.1 Modelos concretos recomendados (Hugging Face / Ultralytics)

| Módulo | Modelo recomendado | Alternativa | Tamaño / latencia |
|---|---|---|---|
| Clasificador de obstáculos | YOLO26-N → TFLite INT8 | MediaPipe EfficientDet-Lite0 | ~5–12 MB · 20–50 ms GPU |
| Distancia por cámara | Depth Anything V2 Small (Qualcomm AI Hub, TFLite) | CoreML (iOS) | 50–94 MB · 34–197 ms |
| Semáforos / sendas | YOLO26-N afinado (datasets LYTNet, Ampel-Pilot) | YOLOv5s crosswalk-traffic-light-detection | ~5–12 MB · 20–50 ms |
| Superficie caminable | SegFormer-B0 sidewalk (Hugging Face) | Modelo propio | ~15 MB · ~100 ms (baja frec.) |
| Detección de caídas (IMU) | CNN-LSTM propio (SisFall + KFall, TinyML) | Boosted trees | <1 MB · <5 ms |
| TTS (voz de salida, es) | Piper es_ES/es_MX vía sherpa-onnx | TTS del sistema | ~60 MB/voz · tiempo real CPU |
| ASR (comandos de voz, es) | Vosk small es (streaming, offline) | Whisper tiny/base (whisper.cpp) | ~50 MB · streaming |
| Descripción de escena (fase 2) | Qwen3-VL-2B afinado asistencia visual | Servicio en la nube | ~2 GB · 1–3 s |
| Priorizador de alertas | Reglas + gradient boosting con feedback propio | Bandit contextual | <1 MB · <5 ms |

**Presupuesto de latencia del camino crítico** (captura→voz): captura+BLE ~20 ms, detección
~30–50 ms, fusión+decisión ~10 ms, síntesis+reproducción ~40 ms → total 100–120 ms, dentro de los
~150 ms fijados por la arquitectura.

**Plan de puesta en marcha (del doc de selección de ML):**
1. *Sprint 1 — prototipo*: MediaPipe EfficientDet-Lite0 + TTS del sistema + Vosk, sin
   entrenamiento propio, valida el pipeline con la cámara del teléfono. **Esto es lo que hoy
   implementa `feature-navigation` en este repo.**
2. *Sprint 2 — modelos definitivos*: migrar a YOLO26-N afinado, integrar Piper y detección de
   caídas entrenada en SisFall/KFall.
3. *Sprint 3 — retroalimentación*: registro de feedback, priorizador personalizado, sincronización
   con la nube.

## 7. Flujos principales

- **7.1 Detección y alerta de obstáculo (camino crítico)**: captura BLE → detección → fusión →
  decisión → voz+háptica, en <~150 ms.
- **7.2 SOS y guía remota**: se dispara por botón, voz o caída (IMU). El familiar recibe ubicación
  y puede abrir guía remota en tiempo real, y opcionalmente hablarle al usuario por el audífono.
- **7.3 Navegación guiada**: destino por voz → ruta con GPS + mapas + mapa colectivo de riesgos →
  guía giro a giro; las alertas de obstáculo tienen prioridad absoluta sobre las indicaciones de
  ruta en el motor de audio.

## 8. Arquitectura de datos (app móvil)

Diseño orientado a latencia: **el camino crítico nunca toca el disco**.

**Principios:**
- El disco es veneno para la alerta: sensor→alerta corre 100% en RAM (ring buffers BLE, modelos
  TFLite mmap, cachés precargadas). Ninguna etapa hace I/O de archivos ni SQL.
- Persistir es copiar, no esperar: eventos se duplican a un `Channel` async (fire-and-forget).
- Un solo escritor: una coroutine drena el `Channel` y escribe en Room/SQLite en lotes (modo WAL).
- Leer una vez, cachear siempre: zonas de riesgo/preferencias se precargan a RAM al iniciar la
  sesión de navegación; cero consultas durante la caminata.
- La nube nunca está en el medio: sincronización solo en background vía outbox + WorkManager.

### 8.1 Capa caliente (RAM)

| Estructura | Contenido | Acceso |
|---|---|---|
| Ring buffer BLE | Últimas ventanas ToF/IMU (2–3 s @ 50 Hz) + frame de cámara vigente | O(1) |
| SharedFlow de eventos | Detecciones/decisiones del pipeline, buffer DROP_OLDEST | push |
| Caché zonas_riesgo | HashMap por geohash (precisión 7, ~150 m) | O(1) |
| Caché config_usuario | Velocidad de alertas, feedback, contactos SOS | O(1) |
| Modelos TFLite | mmap del archivo, carga al iniciar / al actualizar OTA | mmap |

### 8.2 Esquema Room/SQLite (modo WAL)

| Tabla | Columnas principales | Índices |
|---|---|---|
| `eventos_alerta` | id, ts, tipo_obstaculo, distancia_cm, lado, urgencia, modelo_version, sesion_id, respuesta | (ts), (sesion_id) |
| `feedback_ml` | id, alerta_id FK, senal (voz/esquiva/timeout), ts | (alerta_id) |
| `sesiones_navegacion` | id, inicio_ts, fin_ts, origen, destino, distancia_m, alertas_total | (inicio_ts) |
| `zonas_riesgo` | geohash7 PK, tipo, severidad, reportes, actualizado_ts | (geohash7) PK |
| `dispositivos` | id, tipo (baston/audifono), mac, bateria_pct, firmware, ultimo_visto_ts | (tipo) |
| `outbox` | id, payload_json (anonimizado), creado_ts, intentos, estado | (estado, creado_ts) |
| `config_usuario` | clave PK, valor (respaldo de DataStore) | (clave) PK |
| `modelos_ml` | nombre PK, version, ruta_archivo, sha256, activo | (nombre) PK |

`PRAGMA journal_mode=WAL; PRAGMA synchronous=NORMAL; PRAGMA wal_autocheckpoint=1000;`

**Escritura por lotes**: el writer acumula del `Channel` y hace una transacción cada 500 ms o 50
eventos (lo primero que ocurra). Si la app muere, se pierden como máximo 500 ms de telemetría —
aceptable porque la alerta ya sonó.

**Sincronización**: outbox anonimizado (sin identidad, geohash truncado) drenado por WorkManager
cuando hay red; descarga diff del mapa colectivo y modelos OTA verificados por sha256; reintentos
con backoff exponencial.

### 8.3 Retención y privacidad

- Eventos crudos: 30 días en el dispositivo, luego se agregan y se borran.
- Frames de cámara: nunca se persisten, solo viven en el ring buffer de RAM.
- Telemetría subida: anonimizada en origen (sin user ID, geohash truncado ~150 m, timestamps
  redondeados a 5 min).
- Ubicación en vivo: solo durante SOS/guía remota, con consentimiento explícito, no se almacena
  localmente.

**Del esquema completo de arriba, hoy solo existe `eventos_alerta` (versión mínima) y
`config_usuario` (como DataStore, no como tabla) — ver Parte A §A.5 para el detalle de qué se
implementó y qué falta (`outbox`, `zonas_riesgo`, sincronización con WorkManager, etc.).**

## 9. Decisiones de arquitectura

| Decisión | Alternativa descartada | Justificación |
|---|---|---|
| ML en el teléfono (edge) | Inferencia en la nube | <150 ms y sin señal; la nube es para aprender, no reaccionar |
| App como hub central | Bastón conectado directo al audífono | Concentra lógica donde hay cómputo, simplifica hardware |
| BLE / BLE Audio | Wi-Fi o Bluetooth clásico | Consumo mínimo, batería de jornada completa |
| Audífono de conducción ósea | Auricular convencional | No ocluye el oído: audición ambiente = sentido de orientación |
| Nube como 4º componente | Sistema aislado sin backend | Sin nube no hay reentrenamiento, mapa colectivo ni SOS remoto |
| Modo degradado en el bastón | Depender siempre del teléfono | Si se corta BLE, sigue alertando con ToF+vibración+buzzer |
| Datos anonimizados | Subir datos crudos identificables | Cámara y ubicación son sensibles |

## 10. Atributos de calidad

- **Latencia**: camino sensor→alerta local, acotado a ~150 ms; alertas de seguridad interrumpen
  cualquier otro audio.
- **Disponibilidad**: 3 niveles — completo, sin internet (detección/alertas intactas), degradado
  (bastón solo con buzzer+vibración).
- **Accesibilidad**: 100% por voz y gestos simples, compatible con TalkBack/VoiceOver.
- **Seguridad y privacidad**: TLS a la nube, emparejado BLE seguro, telemetría anonimizada,
  consentimiento explícito para guía remota.
- **Escalabilidad**: backend independiente del número de usuarios (servicios sin estado + colas).
- **Autonomía**: batería de jornada completa en bastón y audífono, avisos de nivel por voz.

## 11. Stack tecnológico

| Capa | Tecnología | Por qué |
|---|---|---|
| Microcontrolador (bastón) | MCU BLE (nRF52 / ESP32-S3) | Bajo consumo, BLE nativo |
| Sensores (bastón) | 2× ToF + IMU 6 ejes + cámara gran angular | Obstáculos, desniveles, caídas, visión |
| Firmware (bastón) | C/C++ (Zephyr RTOS o ESP-IDF) | Estándar de la industria, tiempo real |
| Plataforma (app) | Android nativo — Kotlin + Jetpack Compose | Control total de BLE, audio, accesibilidad |
| IA en el teléfono | LiteRT (TFLite) + MediaPipe, GPU/NPU | <150 ms, sin internet |
| Visión | YOLO26-N · Depth Anything V2 · SegFormer-B0 | Liviano, open source, afinable |
| Voz (app) | Piper TTS (es) + Vosk ASR offline | Natural y sin conexión |
| Caídas (app) | Red propia TinyML sobre IMU | <1 MB, >97% sensibilidad |
| Datos locales (app) | Room/SQLite (WAL) + DataStore + WorkManager | Disco nunca frena una alerta |
| API (nube) | Python + FastAPI, REST + WebSocket | Mismo lenguaje que el ML |
| Base de datos (nube) | PostgreSQL + PostGIS | Mapa colectivo geoespacial |
| Datos de entrenamiento (nube) | Object storage S3-compatible + Parquet | Barato y escalable |
| Reentrenamiento (nube) | PyTorch + Ultralytics | Mejora continua |
| Distribución de modelos | Registro + OTA firmado (sha256) | Última versión validada por teléfono |
| SOS / guía remota (nube) | WebSocket + FCM push + SMS de respaldo | El familiar recibe la alerta sí o sí |
| Infraestructura | Docker + cloud (AWS/GCP indistinto) | Portable |

Todo el stack es **open source, sin licencias de terceros**.

## 12. Trabajo futuro (según el documento de arquitectura de sistema)

- Integración con transporte público (aviso de llegada del colectivo y parada correcta).
- Numeración braille + balizas BLE en edificios para localización de direcciones exactas.
- Aprendizaje federado (entrenar sobre los teléfonos sin subir datos).
- Comunidad de voluntarios para guía remota cuando el familiar no está disponible.
