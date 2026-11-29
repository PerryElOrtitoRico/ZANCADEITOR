# Plan: conexiones de FrancOS (29/11/2026)

Cuatro mejoras pedidas por Franco. Decisiones suyas (no cambiarlas):

| Mejora | Decisión |
|---|---|
| 1. ZANCADEITOR → Panel | Llegan **ritmo medio, distancia, FC media y duración** de cada salida. Nada de vueltas ni desnivel. |
| 2. Celular ↔ PC sin archivos | **Por el Panel**: el servidor guarda la última copia de cada registro y del plan. Los botones de archivo quedan como respaldo. |
| 3. RunnerUp automático | RunnerUp guarda cada carrera en una carpeta; al abrir ZANCADEITOR **avisa «Salida nueva de RunnerUp» y abre Cargar** con el archivo leído. |
| 5. Vueltas contra el plan | Las vueltas ahora son de **1 km**. Cada vuelta muestra en qué **zona de ritmo** cayó y si esa zona es una de las que pedía la sesión. *(Supuesto de Claude: Franco no eligió el método, solo avisó que las vueltas son de 1 km.)* |

Ramas: PANEL `feature/buzon-y-running` desde `feature/area-nutricion`; ZANCADEITOR `feature/conexiones` desde `tcx-completo`. Commits sin firma (nada de `Co-Authored-By` ni «Generated with»). Sin push.

Método: Opus planificó; un subagente Sonnet por repo lleva el ciclo con qwen/Gemma según `../../qwen-aprendizajes.md` (esqueleto con firmas, subtareas de 1–2 métodos, tests ocultos del subagente, retrospectiva en `docs/llm/mejoras-qwen.md`). Una subtarea que falla 2 veces con los modelos locales la hace el subagente Sonnet. La UI de Android/Swing y el cableado los hace directamente el subagente: qwen solo hace lógica pura con tests.

---

## A. PANEL (repo `FrancOS/PANEL`)

### A1. Buzón de archivos en el servidor (mejora 2)
- `Db`: paso de migración 2 (agregar a `PASOS`, no tocar `ESQUEMA_INICIAL`):
  `CREATE TABLE IF NOT EXISTS archivos (nombre TEXT PRIMARY KEY, contenido TEXT NOT NULL, actualizado_en INTEGER NOT NULL, dispositivo TEXT NOT NULL)`.
- Clase nueva `panel.server.ArchivoRepo` (pura, testeable con Db temporal):
  - `void guardar(String nombre, String contenido, long actualizadoEn, String dispositivo)` — upsert.
  - `Optional<Archivo> leer(String nombre)`; `List<Archivo.Resumen> listar(String prefijo)` (sin contenido, ordenado por nombre).
  - `record Archivo(String nombre, String contenido, long actualizadoEn, String dispositivo)`; `record Resumen(String nombre, long actualizadoEn, String dispositivo)`.
- Clase nueva `panel.server.ArchivosRoutes.registrar(Javalin app, ArchivoRepo repo, Clock reloj)`, llamada desde `PanelApp.crear` (después del `before` de autenticación, así exigen token):
  - `PUT /api/archivos/{nombre}` cuerpo = texto (JSON del archivo). Valida `nombre` con `^[a-z0-9-]{1,64}$` y tamaño ≤ 2 MB (400 si no). Guarda con `actualizadoEn = reloj.millis()` y el dispositivo del token. Responde `{"actualizadoEn": n}`.
  - `GET /api/archivos/{nombre}` → 200 con `{"nombre","contenido","actualizadoEn","dispositivo"}` o 404.
  - `GET /api/archivos?prefijo=x` → `[{"nombre","actualizadoEn","dispositivo"}]` (prefijo validado con `^[a-z0-9-]{0,64}$`).
- Nombres que usa ZANCADEITOR: `zancadeitor-plan-<cicloId>` y `zancadeitor-registro-<cicloId>`.
- Tests (ocultos para qwen): guardar/leer/reemplazar; listar por prefijo; 401 sin token; 400 con nombre `../x`, con mayúsculas y con cuerpo de 2 MB + 1; 404 si no existe.

### A2. Cliente del buzón en `sync-core` (mejora 2, lo usa la PC)
- `PanelClient`: `boolean subirArchivo(String nombre, String contenido)`, `Optional<String> bajarArchivo(String nombre)` (contenido), `List<ArchivoRemoto> listarArchivos(String prefijo)` con `record ArchivoRemoto(String nombre, long actualizadoEn)`. Sin cola: un error de red devuelve false / vacío, no lanza.
- `ConexionPanel`: los mismos tres métodos, delegando; si está inactiva devuelven false / vacío.
- Después: `mvn -q install` de `sync-core` para que ZANCADEITOR lo vea.
- Tests con un servidor Javalin de prueba (como los existentes de `PanelClient`).

### A3. Más datos de running en el detalle (mejora 1)
- El `detalleJson` de running pasa a admitir, además de `intervalos` y `comoLlegue`: `"km"` (número), `"ritmo"` (texto `m:ss`), `"fcMedia"` (entero o ausente), `"duracion"` (texto `h:mm:ss` o `m:ss`). Todos opcionales: un detalle viejo sigue valiendo.
- Android: `DetalleRunning(List<FilaIntervalo> intervalos, String km, String ritmo, String fcMedia, String duracion)` ("" si falta), `Detalles.running` los lee, `DetalleView` muestra arriba de la tabla las líneas que no estén vacías: «Distancia: 6,04 km», «Ritmo medio: 6:17 /km», «FC media: 167 ppm», «Duración: 37:56». Si `intervalos` está vacío y hay alguno de esos datos, no mostrar «Salida continua, sin intervalos.».
- Escritorio: lo mismo en `calendario/PanelDetalle` (y su modelo si es otro).
- Tests: parseo con y sin los campos nuevos; textos de las líneas.

### A4. Desplegar
- Compilar y correr todos los tests. El despliegue al servidor (`servidor-franco`, servicio `panel`) lo hace Opus al final, no el subagente.

---

## B. ZANCADEITOR (repo `FrancOS/ZANCADEITOR`)

### B1. Ritmo, distancia, FC y duración al Panel (mejora 1)
- `SalidaAPanel`: el `detalleJson` deja de ser la constante; se arma con Gson: `intervalos: []`, `km` (metros/1000 redondeado a 2 decimales), `ritmo` (el mismo texto que ya usa `resumen`), `duracion` (`h:mm:ss` si ≥ 1 h, si no `m:ss`), `fcMedia` solo si no es null, y `comoLlegue` como hoy si hay anotación.
- `resumen` agrega `· FC 167` al final cuando hay FC.
- Tests en `SalidaAPanelTest`: con y sin FC, con y sin anotación; el JSON se parsea y trae esos campos.

### B2. Registro y plan por el Panel (mejora 2)
**Contrato de nombres:** `zancadeitor-registro-<cicloId>` (lo sube el celular) y `zancadeitor-plan-<cicloId>` (lo sube la PC). El contenido es exactamente el JSON de los archivos actuales (`JsonRunning.aJson`).

Celular (`android/`):
- Lógica pura `com.running.app.logica.NombresBuzon`: `registro(long cicloId)`, `plan(long cicloId)`, `Long cicloDePlan(String nombre)` (null si no es un plan).
- `com.running.app.red.BuzonPanel` (HttpURLConnection, timeouts 10 s, header `Authorization: Bearer <token>` — revisar en `PanelApp.token(ctx)` qué header lee y usar ese): `boolean subir(String nombre, String json)`, `String bajar(String nombre)` (null si 404 o error), `List<String[]> listar(String prefijo)` (nombre, actualizadoEn).
- Ajustes del Panel en el celular (URL + token, como en CALOREITOR): en `ExportarFragment` una sección «Conexión al Panel» con dos campos, botón «Probar» (GET `/api/dia/<hoy>` = 200) y guardado en el `Almacen` (archivo de ajustes, no en el registro). El token no se muestra después de guardado.
- `com.running.app.datos.SincronizacionPanel` (corre en un hilo, nunca en el de la UI):
  - `subirPendientes()`: `Almacen.guardarRegistro` marca el ciclo como pendiente (archivo `pendientes-panel` en el Almacen); esto sube cada pendiente y lo desmarca si dio 2xx. Se llama después de cada guardado y al abrir la app.
  - `bajarPlanes()`: al abrir la app, `listar("zancadeitor-plan-")`; para cada plan cuyo `actualizadoEn` sea mayor que el último bajado de ese ciclo (guardado en el Almacen), lo baja, lo valida con `JsonRunning.planDeJson` y lo guarda con `Almacen.guardarPlan` (igual que al abrir un archivo de plan). Un plan nuevo se avisa con un Toast «Plan nuevo de la PC».
  - Sin conexión configurada no hace nada; los errores no se muestran salvo en «Probar».
PC:
- `IntercambioArchivos.exportarPlan` sigue igual; `PlanPanel.planAlCelular` además sube el plan con `conexion.subirArchivo(...)` si el Panel está activo, y lo dice en el mensaje («También quedó en el Panel para el celular»).
- Al abrir la pestaña Plan (y con un botón nuevo «Traer del celular» junto a «Importar registro»): `conexion.listarArchivos("zancadeitor-registro-")`, baja cada uno, lo lee con `JsonRunning.registroDeJson` + la validación de `IntercambioArchivos.leerRegistro` (extraer la parte que valida un `RegistroArchivo` ya leído a un método `validar(RegistroArchivo)`), saltea los que `RegistroRepo.esMasViejoQueElImportado` y los importa con el mismo camino que «Importar registro» (incluido el envío al Panel). Al abrir, solo un aviso en la barra de estado; con el botón, el mismo mensaje que hoy da «Importar registro».
- Tests: `NombresBuzon`; `SincronizacionPanel` con un `BuzonPanel` falso (interfaz `Buzon` para poder probarlo): sube pendientes y los desmarca solo si sube; baja solo planes más nuevos. PC: importar desde una lista de JSON simulada saltea los viejos.

### B3. RunnerUp automático (mejora 3)
- En `ExportarFragment`, «Carpeta de RunnerUp»: botón que abre `Intent.ACTION_OPEN_DOCUMENT_TREE`, guarda el URI con `takePersistableUriPermission` (lectura) en el Almacen y muestra la carpeta elegida. Texto de ayuda: «En RunnerUp: Configuración → Cuentas → Archivo, formato TCX, y elegí esta misma carpeta».
- Lógica pura `com.running.app.logica.NuevasDeRunnerUp`: `List<String> nuevas(List<Archivo> enCarpeta, Set<String> vistos)` con `record Archivo(String nombre, long modificado)`: devuelve las claves `nombre|modificado` de los `.tcx` (sin importar mayúsculas) que no están en `vistos`, ordenadas por `modificado`.
- `InicioFragment.onResume`: si hay carpeta, en un hilo lista los hijos con `DocumentsContract.buildChildDocumentsUriUsingTree` (sin agregar dependencias), calcula las nuevas y, por cada una (de a una, la más vieja primero), lee los bytes; si `LectorTcx.leer` falla, la marca vista y sigue. Si el registro activo ya tiene `act:<Id>`, la marca vista sin avisar. Si no: diálogo «Salida nueva de RunnerUp · <fecha> · <km>» con «Cargar» (abre `CargarSalidaActivity` con `EXTRA_TCX` = bytes, igual que al compartir un archivo) e «Ignorar». En los dos casos se marca vista (en el Almacen).
- La primera vez que se elige la carpeta, los archivos que ya están se marcan vistos (no avisar de carreras viejas).
- Tests: `NuevasDeRunnerUp` (filtra extensión, vistos y orden).

### B4. Vueltas contra el plan (mejora 5)
- Lógica compartida nueva `com.running.registro.VueltasContraPlan` (paquete `registro`, así la usan el celular y la PC):
  - `static List<String> lineas(DetalleTcx detalle, SesionPlan sesion, List<ZonaPlan> zonas)`; una línea por vuelta: `"1. 1,00 km · 6:12/km · Z2 · pedido"` o `"… · Z4 · no pedido"`; si la vuelta no tiene metros > 0, se saltea.
  - Zona de una vuelta: la `ZonaPlan` con `ritmoSegKm` no nulo más cercano al ritmo de la vuelta (empate → la de número menor). Si ninguna zona tiene `ritmoSegKm`, la zona es la del primer bloque de la sesión cuyo rango `[ritmoMinSegKm, ritmoMaxSegKm]` contiene el ritmo; si no cae en ninguno, `"fuera de los ritmos"`.
  - «pedido»: la zona está entre las `zona()` (o `zonaPausa()`) de los bloques de la sesión. Sin sesión (salida extra) no se agrega «pedido/no pedido».
  - Devuelve lista vacía si el detalle no tiene vueltas.
- Celular: en «Ver detalle» de `InicioFragment`, si la salida está vinculada a una sesión del plan activo, debajo del texto actual va «Contra el plan:» y esas líneas.
- PC: en `ProgresoCiclo` se agrega lo mismo al texto del `Hecho` (necesita las zonas y la sesión: construir `SesionPlan`/`ZonaPlan` desde el plan generado con el mismo armado que `ArmadorPlan`, o pasar los datos equivalentes; elegir lo que no duplique lógica).
- Tests (ocultos): zona más cercana, empate, sin ritmos por zona → rango del bloque, fuera de rango, extra sin «pedido», vuelta de 0 m salteada.

---

## Verificación final (Opus)
1. `mvn -q -o test` en PANEL (todos los módulos) y en ZANCADEITOR; `./gradlew --offline testDebugUnitTest assembleDebug` en `PANEL/android` y `ZANCADEITOR/android`.
2. Prueba de punta a punta contra un Panel local (`localhost`, token de prueba): subir registro desde un test, traerlo en la PC, el detalle del día muestra ritmo/distancia/FC/duración.
3. Revisión del diff, desplegar el Panel en el servidor, instalar los APK si el celular está conectado.
