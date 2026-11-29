# Plan: el celular manda directo al Panel (29/11/2026)

Pedido de Franco: que las salidas (ZANCADEITOR) y los entrenamientos (PESEITOR) lleguen al Panel solos, sin pasar por la PC. Hoy solo CALOREITOR manda desde el celular; ZANCADEITOR y PESEITOR mandan desde la PC al importar el registro.

## Idea
- El celular manda cada salida o sesión al Panel **en el momento en que se guarda** (y reintenta al abrir la app si no había conexión), con `POST /api/registros`, como CALOREITOR.
- **La conversión es una sola, compartida entre la PC y el celular.** Así el `fuente` + `idEnFuente` es el mismo desde los dos lados y el Panel no duplica: si llega desde los dos, se queda con el más nuevo (el Panel ya hace upsert por esa clave).
- La PC sigue mandando lo mismo que hoy (no se toca su flujo): queda como respaldo.
- **Supuesto para confirmar:** las marcas (mejor ritmo por distancia en ZANCADEITOR, 1RM en PESEITOR) se siguen mandando solo desde la PC, porque se calculan con todo el historial que está en la base de la PC.

Ramas: ZANCADEITOR `feature/celular-al-panel` desde `feature/conexiones`; PESEITOR `feature/celular-al-panel` desde `main`. Commits sin firma, sin push.

---

## ZANCADEITOR

### Z1. Conversión compartida
- Nuevo `com.running.registro.RegistroPanel` (record con los mismos campos y orden que `panel.core.Registro`: `tipo, fuente, idEnFuente, area, fecha, duracionMin, resumen, detalleJson, esfuerzo, metrica, valor, dispositivo, actualizadoEn, borrado`). Se serializa con Gson tal cual al cuerpo del POST.
- Nuevo `com.running.registro.SalidaPanel.convertir(SalidaRegistro, SesionPlan, AnotacionSesion, String dispositivo, long ahoraMs)` → `RegistroPanel` o null si se omite (mismas reglas que hoy). Se mueve ahí la lógica de `SalidaAPanel.convertirSeguro`, `resumen` y `DetalleSalida` (el armado del JSON pasa al paquete `registro`). El nombre del tipo sale de `NombresTipo` (ya compartido), no de `Textos`.
- `SalidaAPanel` (PC) queda como adaptador: llama a `SalidaPanel` y pasa el `RegistroPanel` a `panel.core.Registro`. `resultadoRitmo` (marcas) sigue en la PC sin cambios.
- Tests: los de `SalidaAPanelTest` siguen pasando sin cambiar lo que esperan (mismo `idEnFuente`, resumen y detalle). Tests nuevos de `SalidaPanel` en el paquete compartido, incluida una salida borrada (`borrado=true`).

### Z2. Envío desde el celular
- `BuzonPanel` suma `boolean publicar(String json)` (POST `/api/registros`, 2xx = ok).
- `SincronizacionPanel.publicarSalidas(RegistroArchivo, PlanArchivo)`: por cada salida (borradas incluidas), arma el `RegistroPanel` con dispositivo `celu` y lo manda **si cambió desde el último envío**. Para saberlo guarda en el Almacen un mapa `id de salida → huella` (hash del JSON sin `actualizadoEn`). Solo actualiza la huella si el POST dio 2xx; lo que falla se reintenta en la próxima sincronización.
- Se llama donde hoy se llama `subirPendientes` (al guardar, borrar, anotar y al abrir la app), en el mismo hilo de fondo.
- Tests con un `Buzon` falso: manda lo nuevo, no reenvía lo igual, reenvía lo corregido (FC agregada), manda la borrada, y no guarda la huella si falla.

## PESEITOR

### P1. El plan del celular lleva los datos del Panel
- `PlanCelular` suma campos opcionales `perfilId` (Long), `macro` (Integer) y `meso` (Integer). Un plan viejo los trae en null y sigue valiendo (`VERSION` sigue en 1).
- `ArmadorPlan` (PC) los completa al exportar el plan: `perfilId` del perfil y `macro`/`meso` con `NumeracionMeso`, igual que hoy en `EnvioRegistro`.

### P2. Conversión compartida
- Igual que Z1: `com.rutina.registro.RegistroPanel` y `com.rutina.registro.SesionPanel.convertir(long perfilId, int macro, int meso, String dispositivo, PlanCelular, SesionRegistro, long ahoraMs)`. Se mueve ahí `SesionAPanel` con `FormatoSeries` (los dos usan solo cosas de `registro`). `SesionAPanel` (PC) queda como adaptador; `RmAPanel`/`HistorialRm` siguen en la PC.
- Los tests actuales de `SesionAPanelTest` siguen pasando igual.

### P3. Envío desde el celular
- La app no tiene permiso de internet: agregar `INTERNET` y la misma `network_security_config` que ZANCADEITOR.
- En `ExportarFragment`, sección «Conexión al Panel» (URL + token, «Probar»), copiada de ZANCADEITOR (mismo comportamiento: token oculto después de guardar, guardado en el Almacen).
- `PublicadorPanel` (cliente HTTP chico, como `BuzonPanel` de ZANCADEITOR) + la misma lógica de huellas: manda cada sesión guardada si cambió, al guardar y al abrir la app, en un hilo de fondo.
- Si el plan activo no trae `perfilId`/`macro`/`meso` (plan viejo), no manda nada y en Exportar dice: «Para mandar al Panel desde el celular, volvé a pasar el plan desde la PC».
- Tests: conversión con plan nuevo y plan viejo; huellas como en Z2.

---

## Lo que Franco tiene que hacer después
- ZANCADEITOR: nada más (la conexión al Panel ya la carga en Exportar).
- PESEITOR: cargar la conexión al Panel en Exportar (token `celu`) y volver a pasar el plan desde la PC una vez.

## Verificación (Opus)
Tests de PC y Android de los dos repos; prueba contra un Panel local: una salida y una sesión mandadas desde el código del celular y después desde la PC quedan como **un solo** registro cada una; instalar los dos APK.

## Ejecución
Como siempre: un subagente Sonnet por repo, en paralelo; los modelos locales hacen la lógica pura con tests ocultos (huellas, conversiones movidas), Sonnet hace HTTP, UI y cableado, y una subtarea que falla 2 veces con los modelos locales la hace Sonnet. Calculo 1–2 horas.
