# Plan: el plan se adapta a lo que pasó (01/12/2026)

Pedido de Franco: «una mejora sustancial». Eligió **el plan que se adapta**. Decisiones suyas (no cambiarlas):

| Pregunta | Decisión |
|---|---|
| Cuándo se ajusta | Cuando **se saltea salidas** (hizo menos km de lo planeado), cuando **termina destruido** y cuando **le queda corto**. |
| Qué cambia | El **volumen de la semana siguiente**: solo rodajes y larga; la calidad queda igual. |
| Cuánto | **Según lo que pasó**: si hizo poco, baja hasta lo hecho +10 % (entre el 70 % y el 100 % de lo planeado); destruido, −15 %; le quedó corto, +5 % (nunca en Taper). |
| Dónde | **En la PC, con su OK**: aviso con «Aplicar» / «Dejar igual». Al aplicar, el plan sube solo al Panel y el celular lo baja como hoy. |

Rama: `feature/plan-que-se-adapta` desde `feature/celular-al-panel`. Commits sin firma, sin push. El celular no cambia: recibe el plan ajustado por el buzón del Panel que ya existe.

## Cómo funciona (lo que ve Franco)

Al traer el registro del celular (botón o al abrir la pestaña Plan) o al importar un registro, la PC mira la **última semana terminada** del ciclo elegido. Si hay algo que ajustar en la siguiente, muestra:

> **Ajustar la semana 4**
> Semana 3: hiciste 18 de 30 km.
> Propongo bajar la semana 4 de 32 a 24 km (rodajes y larga; la calidad queda igual).
> [Aplicar] [Dejar igual]

«Aplicar» cambia las salidas pendientes de esa semana, recalcula su planilla y balance, guarda y sube el plan al Panel (si está activo). Cualquiera de los dos botones deja la semana como **decidida**: no se vuelve a proponer. Cerrar el aviso sin elegir lo vuelve a proponer la próxima vez.

## Reglas (lógica pura, `service/analisis/AjusteSemana`; en `analisis` porque usa `ProgresoCiclo`, así no queda un ciclo entre paquetes)

Entrada: el `PlanGenerado`, los `ResumenSemana` y `hechoPorSesion` de `ProgresoCiclo`, las `AnotacionSesion` del ciclo y `hoy`.

1. **Semana evaluada** `E`: la última cuyo domingo es anterior a `hoy`. **Semana objetivo** `O = E + 1`: tiene que existir. Si no hay `E` u `O`, no hay propuesta.
2. **Ajustables** de `O`: las sesiones con rol `RODAJE` o `LARGA` que todavía **no tienen salida hecha** (no están en `hechoPorSesion`). Sin ajustables, no hay propuesta.
3. Señales de `E` (sin contar semanas sin planilla):
   - **Hizo poco**: `cumplimiento < 0,8`. Factor = `clamp(hechoKm(E) × 1,1 / planillaKm(O), 0,7, 1)`.
   - **Destruido**: al menos **2** sesiones de `E` con `comoTermine ≤ 2` o `comoLlegue ≤ 2` (de la anotación de la sesión; si no hay, el `comoTermine` de la salida). Factor = `0,85`.
   - **Le quedó corto**: `cumplimiento ≥ 0,95`, al menos una sesión de `E` con `comoTermine` y **todas** las que lo tienen con `comoTermine ≥ 4`, ninguna con llegada ≤ 2, y `O` **no es Taper**. Factor = `1,05`.
   - Si «hizo poco» y «destruido» se dan juntas, gana el factor **menor**. «Le quedó corto» nunca se da con las otras dos.
4. **Km nuevos**: `objetivo = planillaKm(O) × factor`. Los km de la calidad y de lo ya hecho quedan fijos; el resto (`objetivo − fijos`, mínimo 0) se reparte entre las ajustables **en proporción a sus km actuales**. Cada una mantiene su **tipo** y pasa al nivel más cercano a sus km nuevos (`MenuSalidas.nivelMasCercanoKm`).
5. Si ninguna ajustable cambia de nivel, no hay propuesta (el ajuste sería invisible).

Salida: `Optional<Propuesta>` con `record Propuesta(int semanaEvaluada, int semanaObjetivo, String motivo, double kmAntes, double kmDespues, List<SesionGenerada> cambios)`. `motivo` es la línea de texto («Semana 3: hiciste 18 de 30 km.» / «…terminaste cansado o destruido 2 veces.» / «…cumpliste todo y terminaste bien.»). `kmDespues` es la planilla recalculada con los cambios (con `EditorPlan.recalcular`), no el objetivo teórico.

Los cambios se arman con `EditorPlan.editar` (mismo id y día, otro nivel), así no se duplica la lógica del editor manual.

## Persistencia

- `Database.ESQUEMA` suma: `CREATE TABLE IF NOT EXISTS ajuste_semana (ciclo_id INTEGER NOT NULL, semana INTEGER NOT NULL, aplicado INTEGER NOT NULL, PRIMARY KEY (ciclo_id, semana))` (semana = la objetivo). Bases viejas la crean al abrir; no hace falta migración.
- `CicloRepo`: `boolean ajusteDecidido(long cicloId, int semana)` y `void guardarAjuste(long cicloId, int semana, boolean aplicado, List<SesionGenerada> cambios)`: en **una transacción** guarda cada cambio (lo mismo que `guardarEdicion`) y la decisión. `borrar(cicloId)` también borra sus filas de `ajuste_semana`.
- `guardarEdicion` se parte en un método privado que recibe la `Connection`, para reusarlo dentro de la transacción de `guardarAjuste`.

## Interfaz (PC, `PlanPanel`)

- Método `proponerAjuste()`: si hay plan y progreso, calcula la propuesta; si existe y no está decidida, muestra el aviso (un `JOptionPane` con las dos opciones). «Aplicar» → `guardarAjuste(..., true, cambios)`, reemplaza en `plan` con `EditorPlan.reemplazar`, refresca la tabla y llama a `subirPlanAlPanel`; el resultado va a la barra de estado. «Dejar igual» → `guardarAjuste(..., false, List.of())`.
- Se llama al final de `importarTraidos` (cuando importó algo), de `importarRegistro` y de `recargar` al abrir la pestaña (después de `analizar`).
- Una semana ajustada se nota en la tabla de semanas: la columna «Planilla (km)» ya muestra los km nuevos; no se agrega nada más.

## Tests (JUnit 5)

`AjusteSemanaTest` con un plan generado con las tablas originales (como `GeneradorPlanTest`) y salidas/anotaciones armadas a mano:
- sin semana terminada → vacío; última semana del plan terminada → vacío.
- hizo 60 % → baja; el factor respeta el piso de 0,7 y el techo de 1; la calidad y lo ya hecho no cambian.
- 2 sesiones destruidas → −15 %; hizo poco + destruido → el menor.
- cumplió y terminó bien → +5 %; lo mismo con `O` en Taper → vacío; una sola sesión anotada cansada → no sube.
- sin ajustables pendientes → vacío; cambios que no mueven ningún nivel → vacío.
`CicloRepoTest`: `guardarAjuste` aplica los cambios y deja decidida la semana; con `aplicado=false` no cambia salidas; `borrar` limpia los ajustes.

## Lo que no se hace (a propósito)

- Nada en el celular más allá de recibir el plan nuevo por el Panel.
- No se encadenan ajustes hacia semanas más adelante: solo la siguiente a la terminada.
- No se deshace un ajuste aplicado con un botón: se edita a mano como cualquier salida.
- No se usan FC ni vueltas para decidir (Franco no eligió «ritmos que no cierran»).

## Verificación
`mvn -q test` y `cd android && ./gradlew --offline testDebugUnitTest assembleDebug` (Android no cambia, pero comparte `com.running.registro`). Prueba a mano en la PC (ver README).
