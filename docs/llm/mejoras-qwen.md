# Retrospectiva: conexiones de FrancOS (rama `feature/conexiones`, 29/11/2026)

Plan: `docs/plan-conexiones-francos.md`, sección B. Método: `../../qwen-aprendizajes.md`. Pedidos con un `pedir.py` provisorio (no está en el repo): esqueleto con firmas y `// TODO`, tarea con pasos de código literales, archivo completo de vuelta, y tests míos (los modelos no escribieron tests).

## Subtareas

| Subtarea | Qué | Modelo | Pedidos | Tiempo | Resultado |
|---|---|---|---|---|---|
| B1a | `DetalleSalida.duracion` | Gemma | 1 | 40 s | 4 + 3 ocultos bien |
| B1b | `DetalleSalida.detalle` (JSON con Gson) | Gemma | 1 | 49 s | 4 ocultos bien |
| B4a | `VueltasContraPlan.zonaDe` + `pedida` | Gemma | 1 | 99 s | 7 ocultos bien (cambió el nombre de un parámetro de `lineas`: lo devolví a mano) |
| B4c | `VueltasContraPlan.lineas` | Gemma | 1 | 201 s | 4 ocultos bien |
| B3a | `NuevasDeRunnerUp.nuevas` | Gemma | 1 | 91 s | 5 ocultos bien |
| B2a | `NombresBuzon` (3 métodos) | Gemma | 1 | 204 s | 3 ocultos bien |
| B2c | `SincronizacionPanel.subirPendientes` | Gemma | 1 | 50 s | 4 ocultos bien |
| B2d | `SincronizacionPanel.bajarPlanes` | Gemma | 1 | 75 s | 5 ocultos bien; la respuesta vino sin la ruta en la primera línea y el extractor no la tomó: extraje el bloque a mano |

Lo hecho directamente por mí (sin modelo): `Almacen` (ajustes, vistos, pendientes), `BuzonPanel` (HTTP), pantallas Android (`ExportarFragment`, `InicioFragment`, `MainActivity`, `SyncPanel`, `RunnerUp` con SAF), manifiesto (INTERNET + tráfico sin cifrar para el Panel por http), cableado de `SalidaAPanel` y `ProgresoCiclo`, y la parte Swing de la PC (`PlanPanel`, hilo y mensajes). Ninguna subtarea de lógica falló dos veces: 8 de 8 al primer pedido (0 correcciones).

## Lo que pasó
- **Otro subagente usaba la GPU a la vez**: el servidor cambiaba entre qwen y Gemma, y el pedido a un modelo no cargado daba `HTTP 400 Failed to load model` (la carga automática de LM Studio no entra con la otra cargada). Lo resolví con un `pedir.py` que usa el modelo que esté cargado y reintenta cada 30 s; con la GPU libre, `lms load qwen/qwen3.5-9b --context-length 8192 --parallel 1 -y`. Por eso todas las subtareas terminaron en Gemma (la que estaba cargada), aunque las candidatas a qwen eran B1b, B4a y B2d.
- **Los pasos de código literales volvieron a copiarse sin errores**: `zonaDe` con empate por número menor, `subirPendientes` con el desmarcado antes de subir (para que un guardado durante la subida no se pierda), `bajarPlanes` con la comparación de `actualizadoEn`.
- **Verifiqué cada aserción contra el contrato antes de mandar la tarea** (ej. el empate 330 s/km entre Z2=360 y Z3=300): ninguna corrección se debió a un error de la tarea.
- **Un archivo por pedido y tests míos**: respuestas de 400–1060 tokens de salida, 40–204 s.

## Reglas que confirmo / agrego
- Confirmo: esqueleto con firmas + pasos literales + un archivo por pedido da 8/8 al primer pedido con Gemma en lógica pura de Java y Android (sin `android.*`).
- Nueva: **si hay otro agente usando LM Studio, no pedir un modelo por nombre**: preguntar cuál está cargado (`lms ps`) y usar ese; reintentar ante `HTTP 400`.
- Nueva: **Gemma, al devolver un único archivo, a veces omite la línea de la ruta**: el extractor tiene que aceptar un bloque único cuando se pidió un solo archivo.
- Nueva: **Gemma puede renombrar un parámetro de otro método del archivo** (`detalle` → `detail` en B4a): comparar firmas con `javap`/`git diff` fuera del método pedido.
