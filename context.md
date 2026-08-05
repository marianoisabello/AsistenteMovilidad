# Contexto del proyecto — léeme primero

Este archivo es el punto de entrada para cualquier agente o desarrollador que retome este
repositorio. Para el diseño técnico completo, ver [`arquitectura.md`](./arquitectura.md) (mismo
directorio). Para el detalle narrativo original con diagramas, ver los `.docx`/`.pdf` en
`../invidentes/outputs/`.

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
│   ├── core-data/          ← persistencia Room/SQLite — STUB, sin código aún
│   ├── feature-navigation/ ← pantalla de detección de obstáculos (implementada)
│   ├── feature-sos/        ← botón SOS y guía remota — STUB
│   └── feature-settings/   ← ajustes de usuario — STUB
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

## Qué implementa el código hoy (2026-08, "Sprint 1" del plan de ML)

Vertical slice funcional de punta a punta, sin bastón ni nube reales:

1. `MainActivity` (`:app`) pide permiso de cámara y muestra `ObstacleDetectionScreen`.
2. `ObstacleDetectionScreen` (`:feature-navigation`) abre la **cámara del teléfono** con CameraX
   como reemplazo simulado del bastón (así lo indica el plan de puesta en marcha del doc de
   selección de ML: *"Sprint 1 — prototipo: valida el pipeline completo con hardware simulado (la
   cámara del teléfono)"*).
3. Cada frame se pasa a `ObstacleDetectionViewModel.onFrameAnalyzed`, que llama a
   `MediaPipeObstacleClassifier` (`:core-ml`) — MediaPipe Object Detector con el modelo
   **EfficientDet-Lite0**, embebido en `core-ml/src/main/assets/models/efficientdet_lite0.tflite`
   (no requiere descarga ni internet en runtime).
4. El resultado se muestra como overlay de texto sobre el preview y, si cambió el obstáculo
   principal o pasaron >3 s, se anuncia por voz vía `SystemTtsAnnouncer` (`:core-audio`, TTS del
   sistema Android en español — el fallback documentado, no Piper todavía).

Esto valida el camino crítico "captura → clasificación → decisión → voz" descripto en la
sección 7.1 de `arquitectura.md`, pero **con un solo dispositivo** (el teléfono hace de bastón y
de app a la vez) y **sin persistencia, sin BLE, sin nube**.

## Qué falta (fiel al plan de puesta en marcha del doc de ML + al resto de la arquitectura)

- **`core-ble`**: protocolo GATT real con el bastón/audífono (hoy no existe hardware ni firmware;
  cuando exista, este módulo reemplaza a la cámara del teléfono como fuente de frames/ToF/IMU).
- **`core-data`**: implementar el esquema Room/SQLite de la sección 8.2 de `arquitectura.md`
  (`eventos_alerta`, `feedback_ml`, `zonas_riesgo`, `outbox`, etc.), el writer por lotes y la
  sincronización con WorkManager. Las dependencias ya están declaradas en su `build.gradle.kts`.
- **`feature-sos`**: botón/comando de voz de emergencia, envío de ubicación al familiar.
- **`feature-settings`**: pantalla de Ajustes (velocidad de alertas, tipo de feedback, contactos
  SOS) — la 3ª pantalla del wireframe original.
- **Sprint 2 de ML**: migrar de EfficientDet-Lite0 a YOLO26-N afinado, sumar detector de
  semáforos/cruces, Depth Anything V2, SegFormer-B0 (superficie caminable) y el detector de
  caídas por IMU (hoy no hay IMU real, viene con el bastón).
- **Voz**: reemplazar el TTS del sistema por Piper (es_ES/es_MX vía sherpa-onnx) y el
  reconocimiento de comandos por Vosk (hoy no hay ASR implementado en absoluto).
- **Backend en la nube**: no existe ningún código de backend todavía (ver sección 11 de
  `arquitectura.md` para el stack propuesto: FastAPI + PostgreSQL/PostGIS + pipeline de
  reentrenamiento).
- **Fusión de sensores real** (ToF + IMU + cámara + GPS): hoy solo hay cámara.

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

**Limitación conocida**: la compilación y el empaquetado están verificados, pero el pipeline de
cámara + MediaPipe todavía no se probó corriendo en un dispositivo/emulador real — instalar el
APK y validar que la detección y el anuncio por voz funcionen en vivo es el próximo paso antes de
dar por buena la Fase 1.

## Fuente de verdad si algo no coincide

Si el código, `arquitectura.md` y los `.docx` originales dicen cosas distintas: los `.docx` (o sus
scripts `build_*.js`) reflejan las decisiones de diseño originales acordadas con el usuario; este
`arquitectura.md` es un resumen que puede quedar desactualizado si el diseño cambia sin
actualizarlo — priorizar siempre lo que dice el código real sobre lo que hoy está implementado, y
los `.docx` sobre lo que todavía es diseño/planeado.
