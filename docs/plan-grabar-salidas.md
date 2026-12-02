# Plan: ZANCADEITOR graba las salidas y reemplaza a RunnerUp (02/12/2026)

Pedido de Franco: dejar de usar RunnerUp y que el celular de ZANCADEITOR grabe las salidas. Decisiones suyas (no cambiarlas):

| Pregunta | Decisión |
|---|---|
| Camino | **Grabador propio** en la app del celular (no mandarle la sesión a RunnerUp). |
| Imprescindible | **Voz por bloque** (guía con los bloques y ritmos del plan), **mapa del recorrido** después de correr y **banda de FC** Bluetooth. Pausa automática: no (pausa a mano). |
| Celular | Moto g24 power (Android casi puro). Banda: todavía no tiene; tiene que quedar lista para cuando la compre. |
| Mapa | **osmdroid** (dependencia nueva, Apache 2.0) con OpenStreetMap. |
| Recorrido | Los puntos GPS **quedan solo en el celular**. Al registro, la PC y el Panel va lo mismo que hoy con RunnerUp: resumen y vueltas. |
| Licencia | **Código propio**, tomando solo ideas de RunnerUp. La licencia no cambia. |
| Voz | **Nada de «vas lento/rápido».** Los avisos son configurables: **cada cuánto** y **qué datos** dice (ritmo, velocidad, tiempo, distancia, etc.). |

Rama: `feature/grabar-salidas` desde `feature/interfaz-francos` (que sale de `feature/plan-que-se-adapta`; la cadena sigue sin mergear). Commits sin firma, sin push.

## Licencia y RunnerUp

RunnerUp es GPL-3.0 o posterior (verificado en su repo, commit `4053fba`). Leído su grabador: suma `Location.distanceTo` entre puntos, filtra la velocidad con un pasa-bajos (alfa 0,4) y usa un wakelock parcial; la banda de FC usa el servicio Bluetooth estándar de FC (`0x180D`). Es poco código copiable y casi todo depende de su base y su interfaz.

Se escribe todo propio, tomando de RunnerUp solo ideas (pedir el GPS a 1 s con `LocationManager`, el pasa-bajos de la velocidad, el wakelock, avisos de voz configurables): la licencia no cambia.

## Cómo funciona (lo que ve Franco)

1. **Grabar:** en **Abrir sesión** hay un botón «Grabar esta sesión» (con guía por voz) y en Inicio «Grabar salida libre» (sin guía). La primera vez pide permisos (ubicación, notificaciones y, si hay banda, Bluetooth) y, si Android le aplica ahorro de batería a la app, ofrece abrir el ajuste para sacarla.
2. **Pantalla de grabación:** espera señal del GPS («Buscando GPS…» → «GPS listo»), después **Empezar**. Muestra tiempo, distancia, ritmo actual, ritmo de la vuelta, FC (si hay banda) y el bloque actual de la guía («Bloque 3/9 · 1 km a 4:50–5:00 · faltan 420 m»). Botones **Pausa/Seguir** y **Terminar** (pide confirmación). La notificación fija muestra tiempo y distancia y deja volver a la pantalla. Graba con la pantalla apagada.
3. **Voz** (`TextToSpeech` de Android, en español), configurable en **Exportar → Avisos de voz**:
   - **Cada cuánto:** cada N km (0,5 / 1 / 2 / 5) y/o cada N minutos (1 / 2 / 5 / 10 / 15); cualquiera de los dos se puede apagar. Por defecto: cada 1 km.
   - **Qué dice** (casillas, en este orden): tiempo total, distancia total, ritmo medio, ritmo de los últimos 30 s, ritmo de la vuelta, velocidad (km/h), FC. Por defecto: distancia, tiempo y ritmo de la vuelta. Ejemplo: «3 kilómetros. 15 minutos 40. Ritmo de la vuelta 5 12».
   - **Cambio de bloque** (casilla, prendida por defecto; *decisión de Claude, porque pediste «voz por bloque»*): al empezar cada paso dice qué toca, sin juzgar cómo vas: «Bloque 2 de 5: 1 kilómetro a 4 50 a 5 00» o «Pausa: 2 minutos». Al terminar el último: «Sesión completa»; si seguís corriendo, sigue grabando y avisando según lo configurado.
   - También al pausar y seguir: «Pausa» / «Seguimos».
4. **Al terminar:** se arma un TCX con vueltas de 1 km y todos los puntos, se guarda en el celular y se abre **Cargar salida** con la sesión elegida, igual que con un TCX de RunnerUp. Todo lo que sigue (vueltas contra el plan, Panel, PC, ajuste de semana) no cambia.
5. **Mapa:** en «Ver detalle» de una salida grabada aparece **Ver recorrido**: mapa de OpenStreetMap con el trazado, la largada y la llegada. También **Compartir TCX** (el archivo completo, por si lo querés subir a otro lado).
6. **Banda de FC:** en **Exportar**, sección «Banda de FC»: **Buscar** (10 s, lista las bandas cercanas), elegís una y queda guardada. Al grabar se conecta sola; si se corta, reintenta y la salida sigue sin FC mientras tanto.
7. **Si la app se cierra a mitad** (batería, error): cada punto se escribe en un diario en disco. Al volver a abrir, Inicio ofrece «Hay una grabación sin terminar: Terminar y cargar / Descartar».

## Lógica pura (con tests, en `android/app/src/main/java/com/running/app/grabacion/`)

- `PuntoGps(long ms, double lat, double lon, Double altura, float precision, Integer fc)`.
- `Recorrido`: `agregar(PuntoGps)`, `pausar(long ms)`, `seguir(long ms)`. Descarta puntos con precisión > 30 m y saltos de más de 12 m/s. Lleva segundos en movimiento (sin pausas), metros (`distancia` con la fórmula de haversine, para no depender de Android en los tests), el ritmo de los últimos 30 s y el de la vuelta. Cierra una vuelta en el primer punto que pasa cada 1000 m. Cada vuelta guarda inicio, segundos, metros, FC media y máxima, y sus puntos.
- `EscritorTcx.escribir(Recorrido, Instant inicio)` → `byte[]` UTF-8: `Activity Sport="Running"` con `Id` en UTC, un `Lap` por vuelta (`TotalTimeSeconds`, `DistanceMeters`, `Intensity`, FC media y máxima) y sus `Trackpoint` (`Time`, `Position`, `AltitudeMeters`, `DistanceMeters`, `HeartRateBpm`). `Creator` = «ZANCADEITOR». Test de ida y vuelta con `LectorTcx`: misma distancia, tiempo, FC media y vueltas.
- `GuiaSesion(SesionPlan)`: expande los bloques en pasos (repeticiones con su pausa; la última repetición sin pausa) con duración en segundos o metros y rango de ritmo. `String avanzar(segundos, metros)` devuelve la frase del paso nuevo cuando cambia (o null); `pasoActual()` y lo que falta, para la pantalla. Sin sesión (salida libre) no hay pasos.
- `AvisosVoz(ConfigVoz)`: `ConfigVoz(Double cadaKm, Integer cadaMinutos, Set<Dato> datos, boolean cambioDeBloque)` con `enum Dato {TIEMPO, DISTANCIA, RITMO_MEDIO, RITMO_ACTUAL, RITMO_VUELTA, VELOCIDAD, FC}`. `String avanzar(estado)` devuelve el aviso cuando se cruza un múltiplo de km o de minutos (uno solo si coinciden), armado con los datos elegidos en orden; un dato que falta (FC sin banda) se saltea. `ConfigVoz` se guarda en el `Almacen` como JSON.
- `FcBluetooth.leer(byte[] medicion)`: decodifica la medición de FC estándar (flag del bit 0: 8 o 16 bits).
- `DiarioGrabacion`: una línea por punto o pausa en un archivo; `leer()` rearma el `Recorrido` (una línea cortada al final se ignora).
- `PuntosTcx.leer(byte[])`: lat/lon de los `Trackpoint` para el mapa (con el mismo cuidado de seguridad de `LectorTcx`: sin DOCTYPE).

Tests: `Recorrido` (vueltas de 1 km, pausa que no suma tiempo, punto impreciso y salto descartados, ritmo de 30 s), `EscritorTcx` (ida y vuelta), `GuiaSesion` (expansión de repeticiones y pausas, frase al cambiar de paso, sesión completa), `AvisosVoz` (cada km, cada minutos, los dos a la vez sin repetir, orden de los datos, FC faltante), `FcBluetooth` (8 y 16 bits), `DiarioGrabacion` (rearmar, línea cortada), `PuntosTcx`.

## Android (se prueba a mano)

- **Manifest:** `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `WAKE_LOCK`, `BLUETOOTH_SCAN` (`neverForLocation`) y `BLUETOOTH_CONNECT` (Android 12+), y `BLUETOOTH`/`BLUETOOTH_ADMIN` hasta API 30. Servicio `GrabacionService` con `foregroundServiceType="location"`.
- `GrabacionService`: GPS a 1 s con `LocationManager` (sin Google), wakelock parcial, `TextToSpeech`, cliente de la banda (`BluetoothGatt`, notificaciones de `0x2A37`), escribe el diario y publica el estado a la pantalla (un listener en el mismo proceso; nada de broadcasts).
- `GrabarActivity`: la pantalla de grabación. Al terminar: TCX a `files/grabaciones/<Id>.tcx` y abre `CargarSalidaActivity` con un extra nuevo `EXTRA_TCX_ARCHIVO` (la ruta): una salida de 1 h con un punto por segundo pasa el límite de 1 MB de un `Intent`, así que no se mandan los bytes.
- `RecorridoActivity`: `MapView` de osmdroid con el trazado (`Polyline`), marcadores de largada y llegada, zoom al recorrido. User-Agent `com.running.app` (lo pide la política de uso de los mapas de OpenStreetMap). Caché de mapas en la carpeta de la app.
- `SesionActivity` (botón «Grabar esta sesión»), `InicioFragment` («Grabar salida libre», aviso de grabación sin terminar, «Ver recorrido» y «Compartir TCX» en el detalle si existe el archivo), `ExportarFragment` (secciones «Avisos de voz» y «Banda de FC»), `Almacen` (configuración de voz y dirección de la banda).
- Dependencia nueva: `org.osmdroid:osmdroid-android:6.1.20`.
- RunnerUp: la carpeta de RunnerUp y su aviso **quedan** como están (por si alguna vez la usás). No se borra nada.

## Lo que no se hace (a propósito)

- Pausa automática, mapa en vivo mientras corrés, y mapa en la PC (los puntos no salen del celular).
- Altura corregida con barómetro: la altura del GPS se guarda tal cual (el lector ya la suaviza para el desnivel).
- Cadencia (no hay sensor de pasos que valga sin otra app).
- Elegir otra voz o idioma: usa la voz en español que tenga el celular.

## Riesgos

- La precisión real del GPS del Moto g24 y la guía por voz solo se validan corriendo. Conviene grabar 2 o 3 salidas comparando contra RunnerUp antes de dejarlo.
- La banda de FC no se puede probar hasta que la compres: la lógica de la medición tiene test, la conexión no.

## Verificación
`mvn -q test` (PC, por si se toca algo compartido) y `cd android && ./gradlew testDebugUnitTest assembleDebug` (la primera vez necesita internet para bajar osmdroid). Instalación en el celular con `./gradlew installDebug` y prueba a mano (ver README).

## Ejecución
Lo hago yo directamente (Opus), en partes con un commit cada una: lógica pura con tests → servicio y pantalla de grabación → voz → mapa → banda de FC → README. Calculo 3–4 horas de trabajo.
