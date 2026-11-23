# Planificación por ritmo y por bloques: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** que ZANCADEITOR arme la programación con ritmos leídos del PDF de McMillan, el menú de la hoja *Tipos*, bloques elegidos a mano, volumen por multiplicadores y días numerados.

**Architecture:** un lector de PDF (OpenPDF, ya en el proyecto) llena una tabla de ritmos del corredor. El motor (`service.calculo`) pasa de «ciclo automático + carga en minutos + días fijos» a «bloques del usuario + volumen en km + Día 1…N». El archivo de plan sube a versión 2 y el `Vinculador` (paquete `registro`, compartido con Android) asigna al primer día pendiente de la semana.

**Tech Stack:** Java 21, Maven, Swing + FlatLaf, SQLite, OpenPDF 1.4.2 (`com.lowagie.text.pdf.parser.PdfTextExtractor`), Gson, JUnit 5; app Android (Gradle) que compila `com.running.registro`.

**Spec:** `docs/superpowers/specs/2026-11-23-planificacion-por-ritmo-design.md` (leerlo entero antes de cada tarea).

## Global Constraints

- Repo: `~/Escritorio/Hobbies/programacion/Proyectos/Running`. PC: `mvn test`. App: `cd android && ./gradlew test`.
- Commits **sin** `Co-Authored-By` ni «Generated with Claude Code». No hacer `git push`.
- Textos para el usuario en español rioplatense (voseo); comentarios en español.
- Ritmos siempre en s/km enteros; rango = `(min, max)` con `min ≤ max` (min = más rápido).
- Ritmos válidos: entre 150 s/km (2:30) y 720 s/km (12:00).
- km ↔ minutos con el **punto medio** del rango del bloque.
- Distancias de carrera: 5 / 10 / 21,1 / 42,2 km.
- La FC nunca decide el plan; la FCU es opcional (0 = sin cargar).
- Ninguna operación borra `salida_hecha` ni `marca`.

## Review Focus

1. **PDF de McMillan con otro objetivo, otra distancia de origen o en inglés con otra versión de la página** → si falta una sección obligatoria, error claro sin guardar nada. Test en Task 1 (`textoSinCruiseFalla`).
2. **Rango invertido o fuera de orden (Easy más rápido que Tempo) tipeado a mano en Corredor** → no se guarda y se dice qué está mal. Test en Task 1 (`ordenIncorrectoFalla`).
3. **Carrera un miércoles dentro de un bloque Base** → la semana de carrera reemplaza la del bloque, Día 1 y Día 2 suaves, carrera con fecha, semanas siguientes cortadas con aviso. Test en Task 4 (`carreraMiercolesEnBase`).
4. **2 días por semana** → 1 calidad + larga; nunca una semana sin larga fuera de la regla de la última larga. Test en Task 5 (`dosDiasUnaCalidadYLarga`).
5. **Actividad cargada en una semana con todos los días hechos** → queda como salida extra, no pisa un día ya ocupado. Test en Task 7 (`semanaCompletaNoPropone`).

---

### Task 1: Ritmos de McMillan (modelo, lector y validación)

**Files:**
- Create: `src/main/java/com/running/model/RangoRitmo.java`, `src/main/java/com/running/model/PerfilVelocidad.java`, `src/main/java/com/running/model/RitmosMcMillan.java`
- Create: `src/main/java/com/running/service/ritmos/LectorMcMillan.java`, `src/main/java/com/running/service/ritmos/ValidadorRitmos.java`, `src/main/java/com/running/service/ritmos/McMillanInvalidoException.java`
- Create: `src/test/resources/mcmillan/ejemplo.pdf` (copia de `~/Documentos/McMillan Training Pace Calculator.pdf`)
- Test: `src/test/java/com/running/service/ritmos/LectorMcMillanTest.java`, `ValidadorRitmosTest.java`

**Interfaces:**
- Produces:
  - `record RangoRitmo(int minSegKm, int maxSegKm) { int medio(); }` (`medio` = `(min+max)/2` redondeado hacia arriba con `Math.round`).
  - `enum PerfilVelocidad { SPEEDSTER, ENDURANCE_MONSTER }`.
  - `record RitmosMcMillan(Map<String, RangoRitmo> entrenamiento, Map<PerfilVelocidad, Map<Integer, RangoRitmo>> speed, Map<PerfilVelocidad, Map<Integer, RangoRitmo>> sprint, String origen, String objetivo, LocalDate cargado)`. Claves de `entrenamiento` (constantes en `RitmosMcMillan`): `RECOVERY`, `EASY`, `LONG`, `BAKKEN`, `STEADY`, `TEMPO`, `TEMPO_INTERVALS`, `CRUISE`, `THRESHOLD`, `CV`, `VO2MAX`, `GOAL` (los cuatro últimos con min = max). `speed`/`sprint`: metros → rango.
  - `LectorMcMillan.leer(Path pdf, LocalDate hoy) : RitmosMcMillan` y `LectorMcMillan.leerTexto(String texto, LocalDate hoy) : RitmosMcMillan` (lanzan `McMillanInvalidoException` con mensaje listo para mostrar).
  - `ValidadorRitmos.errores(RitmosMcMillan r) : List<String>` (vacía = válido).

- [ ] **Step 1: Tests del lector con el PDF real**

```java
@Test void leeElPdfDeEjemplo() {
    RitmosMcMillan r = LectorMcMillan.leer(recurso("mcmillan/ejemplo.pdf"), LocalDate.of(2026, 11, 23));
    assertEquals(new RangoRitmo(438, 471), r.entrenamiento().get(RitmosMcMillan.RECOVERY)); // 7:18–7:51
    assertEquals(new RangoRitmo(403, 431), r.entrenamiento().get(RitmosMcMillan.EASY));     // 6:43–7:11
    assertEquals(new RangoRitmo(404, 449), r.entrenamiento().get(RitmosMcMillan.LONG));     // 6:44–7:29
    assertEquals(new RangoRitmo(362, 374), r.entrenamiento().get(RitmosMcMillan.TEMPO));    // 6:02–6:14
    assertEquals(new RangoRitmo(352, 362), r.entrenamiento().get(RitmosMcMillan.CRUISE));   // 5:52–6:02
    assertEquals(new RangoRitmo(369, 369), r.entrenamiento().get(RitmosMcMillan.THRESHOLD));
    assertEquals(new RangoRitmo(302, 321), r.speed().get(PerfilVelocidad.SPEEDSTER).get(400));
    assertEquals(new RangoRitmo(323, 338), r.speed().get(PerfilVelocidad.SPEEDSTER).get(1000));
    assertEquals(new RangoRitmo(326, 337), r.speed().get(PerfilVelocidad.SPEEDSTER).get(1200));
    assertEquals(new RangoRitmo(309, 328), r.speed().get(PerfilVelocidad.ENDURANCE_MONSTER).get(400));
    assertEquals(new RangoRitmo(268, 308), r.sprint().get(PerfilVelocidad.ENDURANCE_MONSTER).get(300));
    assertEquals(6, r.speed().get(PerfilVelocidad.ENDURANCE_MONSTER).size()); // 400…1600, partida entre páginas
    assertEquals("5 km · 29:41", r.origen());
    assertEquals("5 km · 22:00", r.objetivo());
}
@Test void textoSinCruiseFalla() { /* texto del ejemplo sin la línea "Cruise Intervals…" → McMillanInvalidoException cuyo mensaje contiene "Cruise Intervals" */ }
@Test void pdfQueNoEsDeMcMillanFalla() { /* leerTexto("Hola") → excepción con "no parece un PDF de la calculadora de McMillan" */ }
```

- [ ] **Step 2: Correr y ver que fallan** — `mvn -q test -Dtest=LectorMcMillanTest` → no compila / FAIL.

- [ ] **Step 3: Implementar el lector.** `leer` usa `PdfTextExtractor.getTextFromPage` en todas las páginas y llama a `leerTexto` con el texto unido por `\n`. El texto real (verificado) trae las etiquetas pegadas al número (`Recovery Jogs7:18 - 7:51`), el símbolo `VO ₂ Max` con espacio y la tabla Speed Endurance Monster partida entre páginas 2 y 3 con *Race Times* intercalado. Recorrerlo línea por línea con estado:
  - Etiquetas de entrenamiento: regex `^\s*<Etiqueta>\s*(\d{1,2}:\d{2})(?:\s*-\s*(\d{1,2}:\d{2}))?` con las etiquetas exactas `Recovery Jogs`, `Easy Runs`, `Long Runs`, `Bakken/Norwegian`, `Steady-State Runs`, `Tempo Runs`, `Tempo Intervals`, `Cruise Intervals`, `Threshold (vLT)`, `Critical Velocity (CV)`, `VO ?₂ Max`, `Goal`.
  - Sección actual: `Speed Paces` → speed, `Sprint Paces` → sprint; perfil actual: `ENDURANCE MONSTER` / `SPEEDSTER`. Filas `^\s*(\d+)m\s+(\d{1,2}:\d{2})\s*-\s*(\d{1,2}:\d{2})` van a la sección y el perfil vigentes (el estado sobrevive al salto de página).
  - `GOAL`/`FROM`: la línea siguiente no vacía con `km ·`.
  - Obligatorias: `RECOVERY`, `EASY`, `LONG`, `TEMPO`, `CRUISE` y speed 400/1000/1200 de los **dos** perfiles; si falta alguna, `McMillanInvalidoException("Al PDF le falta: Cruise Intervals, …")`. Si no aparece `Training Paces`, el mensaje de «no parece un PDF…».

- [ ] **Step 4: Tests del validador**

```java
@Test void ejemploEsValido() { assertTrue(ValidadorRitmos.errores(ejemplo()).isEmpty()); }
@Test void ordenIncorrectoFalla() { /* EASY = 6:00–6:10 (más rápido que TEMPO 6:02) → un error que nombra "Easy" y "Tempo" */ }
@Test void rangoInvertidoFalla() { /* RECOVERY = 7:51–7:18 → error con "Recovery" */ }
@Test void fueraDeLimitesFalla() { /* LONG max = 12:30 → error con "entre 2:30 y 12:00" */ }
```
Orden exigido (por `medio`, de más lento a más rápido): `RECOVERY > EASY`, `RECOVERY > LONG`, `EASY > TEMPO`, `LONG > TEMPO`, `TEMPO > CRUISE`, `CRUISE > speed 1000`, `speed 1000 > speed 400` (en el perfil que se use; validar ambos si están).

- [ ] **Step 5: Implementar `ValidadorRitmos` y correr** `mvn -q test -Dtest='LectorMcMillanTest,ValidadorRitmosTest'` → PASS.

- [ ] **Step 6: Commit** — `git commit -m "feat: leer los ritmos del PDF de McMillan"`

---

### Task 2: Tablas nuevas (menú de la hoja Tipos, multiplicadores, larga, calidad, zona → ritmo)

**Files:**
- Modify: `src/main/java/com/running/model/TipoSalida.java` (quitar `FARTLEK`, `CUESTAS`, `SERIES_MIXTAS`, `LARGA_VELOCIDAD`)
- Modify: `src/main/java/com/running/service/calculo/Tablas.java`, `ValidadorTablas.java`, `src/main/resources/tablas-originales.json`
- Create: `src/main/java/com/running/service/calculo/Multiplicadores.java`, `ReglaLarga.java`, `CalidadFase.java`, `RitmoZona.java`
- Create (herramienta de una vez, no se empaqueta): `herramientas/tipos_a_json.py` + entrada `herramientas/Tipos.csv` (exportada de la hoja *Tipos* de `~/Documentos/Ritmos`)
- Delete: `NivelPlan.java`, `TablaPlan.java`, `ReglaCalidad.java`, `CargaSemanal.java`, `Microciclo.java` y sus tests
- Test: `TablasTest.java`, `ValidadorTablasTest.java`

**Interfaces:**
- Produces:
  - `enum GrupoDistancia { CORTA, LARGA }` dentro de `Tablas` (K5/K10 → CORTA; MEDIA/MARATON → LARGA) con `static GrupoDistancia de(Distancia d)`.
  - `record Multiplicadores(double base, double pico, double taper) { double de(Fase f); }`
  - `record ReglaLarga(double minFraccion, double maxFraccion, Map<Distancia, Double> topeKm, Map<Distancia, Double> topeMinutos, Map<Distancia, Integer> diasMinimosAntesCarrera)`
  - `record CalidadFase(Fase fase, GrupoDistancia grupo, List<TipoSalida> tipos)`
  - `record RitmoZona(int zona, TipoSalida tipo /* null = todos */, String clave /* RitmosMcMillan.* o "SPEED:1000+1200" o "SPEED:400" */)`
  - `Tablas(Map<Distancia, Map<Integer, Multiplicadores>> multiplicadores, ReglaLarga larga, Map<Fase, Rango> balance, List<CalidadFase> calidad, List<RitmoZona> ritmoZona, Map<TipoSalida, List<NivelSalida>> menu)` + `originales()`, `equals`, `hashCode`.

- [ ] **Step 1: Generar el menú.** `herramientas/tipos_a_json.py` lee `Tipos.csv` y escribe la clave `menu` del JSON: parsea estructuras `5' Z1 · 15' Z2 · 5' Z3`, `1,6 km Z1`, `4×(5' Z3 / 3' Z1)`, `6×(1'30" Z5 / 2'30" Z1)` a `Bloque(zona, minutos|km, repeticiones, zonaPausa, minutosPausa)`. Mapeo de nombres: Rodaje de recuperación → `RECUPERACION`, Rodaje base → `FUNDACION`, Tirada larga → `LARGA`, Tirada larga con final rápido → `LARGA_FINAL_RAPIDO`, Final rápido → `FINAL_RAPIDO`, Tempo → `TEMPO`, Intervalos cruise → `CRUCERO`, Intervalos cortos → `SERIES_CORTAS`, Intervalos largos → `SERIES_LARGAS`. Los km se copian tal cual figuran en la estructura de la hoja.

- [ ] **Step 2: Escribir el resto de `tablas-originales.json`** con los valores del spec:
  - `multiplicadores`: K5 y K10 → 1: 4/3,5/3 · 2: 4,5/4/3,5 · 3: 5/4,5/4; MEDIA → 1: 1,5/2/1 · 2: 2/2,5/1,5 · 3: 2,5/3/2; MARATON → 1: 1/1,25/0,75 · 2: 1,25/1,5/1 · 3: 1,5/2/1,25.
  - `larga`: 0,30–0,35; `topeKm` MARATON 32; `topeMinutos` MEDIA 135; `diasMinimosAntesCarrera` K5 8, K10 8, MEDIA 14, MARATON 14.
  - `balance`: BASE 0,83–0,87 · PICO 0,78–0,82 · TAPER 0,73–0,77.
  - `calidad`: BASE/CORTA [FINAL_RAPIDO, SERIES_CORTAS] · PICO/CORTA [SERIES_LARGAS, SERIES_CORTAS, TEMPO] · TAPER/CORTA [SERIES_CORTAS, FINAL_RAPIDO] · BASE/LARGA [FINAL_RAPIDO, TEMPO] · PICO/LARGA [TEMPO, CRUCERO] · TAPER/LARGA [TEMPO, FINAL_RAPIDO].
  - `ritmoZona`: (1, null, RECOVERY), (2, null, EASY), (2, LARGA, LONG), (2, LARGA_FINAL_RAPIDO, LONG), (3, null, TEMPO), (3, CRUCERO, CRUISE), (4, null, "SPEED:1000+1200"), (5, null, "SPEED:400").

- [ ] **Step 3: Tests**

```java
@Test void menuTieneLosNueveTiposDeLaHoja() {
    Tablas t = Tablas.originales();
    assertEquals(Map.of(RECUPERACION, 9, FUNDACION, 9, LARGA, 15, LARGA_FINAL_RAPIDO, 6, FINAL_RAPIDO, 10,
            TEMPO, 10, CRUCERO, 5, SERIES_CORTAS, 8, SERIES_LARGAS, 10), conteos(t.menu()));
}
@Test void intervalosCortos3() { /* bloques: 5' Z1, 5' Z2, 6×(1,5' Z5 / 2,5' Z1), 5' Z1 */ }
@Test void tiradaLarga1() { /* 1,6 km Z1, 7,2 km Z2, 0,8 km Z1 */ }
@Test void multiplicadorMaraton3Pico() { assertEquals(2.0, t.multiplicadores().get(MARATON).get(3).pico()); }
@Test void originalesSonValidas() { assertTrue(ValidadorTablas.errores(Tablas.originales()).isEmpty()); }
@Test void multiplicadorNegativoEsError() { /* … */ }
@Test void calidadConTipoSinMenuEsError() { /* … */ }
@Test void zonaSinRitmoEsError() { /* falta la regla general de la zona 4 → error */ }
```

- [ ] **Step 4: Implementar** el record, `ValidadorTablas` (multiplicadores > 0 para las 4 distancias × 3 niveles; 0 < minFraccion ≤ maxFraccion < 1; rangos de balance válidos; cada `CalidadFase` existe para las 3 fases × 2 grupos y sus tipos están en `menu`; las zonas 1–5 tienen regla general; bloques válidos como hoy) y borrar las clases viejas. Quitar de todo el código las referencias a los tipos eliminados (`NombresTipo`, textos, tests).

- [ ] **Step 5: Correr** `mvn -q test -Dtest='TablasTest,ValidadorTablasTest'` → PASS. El resto del proyecto puede no compilar hasta la Task 5; si es así, mantener los cambios en una rama de trabajo y commitear igual.

- [ ] **Step 6: Commit** — `git commit -m "feat: menú de la hoja Tipos y tablas por ritmo"`

---

### Task 3: Ritmo de cada bloque y salidas en km

**Files:**
- Create: `src/main/java/com/running/service/calculo/RitmosBloque.java`
- Modify: `src/main/java/com/running/model/Bloque.java` (sin cambios de campos), `src/main/java/com/running/model/Salida.java`, `MenuSalidas.java`
- Test: `RitmosBloqueTest.java`, `MenuSalidasTest.java`

**Interfaces:**
- Consumes: `RitmosMcMillan`, `PerfilVelocidad`, `Tablas.ritmoZona()`.
- Produces:
  - `RitmosBloque.rango(int zona, TipoSalida tipo, RitmosMcMillan r, PerfilVelocidad p, Tablas t) : RangoRitmo` — regla específica del tipo si existe, si no la general; `"SPEED:1000+1200"` = unión (`min` de los mín., `max` de los máx.).
  - `record Salida(TipoSalida tipo, int nivel, List<Bloque> bloques, List<RangoRitmo> ritmos /* uno por bloque */, double minutos, double km, double minutosBaja)`.
  - `MenuSalidas.armar(TipoSalida tipo, int nivel, Tablas t, RitmosMcMillan r, PerfilVelocidad p) : Salida`
  - `MenuSalidas.nivelMasCercanoKm(TipoSalida tipo, double km, Tablas t, RitmosMcMillan r, PerfilVelocidad p) : int`
  - `MenuSalidas.nivelHastaKm(TipoSalida tipo, double maxKm, Tablas t, RitmosMcMillan r, PerfilVelocidad p) : OptionalInt` (el nivel más largo con km ≤ maxKm).

- [ ] **Step 1: Tests**

```java
@Test void z4EsUnion1000y1200Speedster() { assertEquals(new RangoRitmo(323, 338), RitmosBloque.rango(4, SERIES_LARGAS, ejemplo(), SPEEDSTER, t)); }
@Test void z2EnLargaEsLong() { assertEquals(new RangoRitmo(404, 449), RitmosBloque.rango(2, LARGA, ejemplo(), SPEEDSTER, t)); }
@Test void z3EnCruceroEsCruise() { assertEquals(new RangoRitmo(352, 362), RitmosBloque.rango(3, CRUCERO, ejemplo(), SPEEDSTER, t)); }
@Test void rodajeBase9Km() {
    Salida s = MenuSalidas.armar(FUNDACION, 9, t, ejemplo(), SPEEDSTER);
    assertEquals(60, s.minutos(), 1e-9);
    assertEquals(8.514, s.km(), 0.005);      // 5' a 454,5 s/km + 50' a 417 s/km + 5' a 454,5 s/km
    assertEquals(60, s.minutosBaja(), 1e-9);
}
@Test void tiradaLarga1Minutos() { /* 9,6 km: 2,4 km Z1 a 454,5 + 7,2 km Z2 a 426,5 (LONG) → minutos = (2,4·454,5 + 7,2·426,5)/60 */ }
@Test void seriesCortasBajaComoHoy() { /* bloque repetido en Z5 no suma baja, ni sus pausas (regla de aporteBaja) */ }
```

- [ ] **Step 2: Correr y ver que falla.** **Step 3: Implementar** (los minutos de un bloque en km = km × medio / 60; los km de un bloque en minutos = minutos × 60 / medio; las pausas en minutos suman km con el ritmo de `zonaPausa`). **Step 4: Correr** `mvn -q test -Dtest='RitmosBloqueTest,MenuSalidasTest'` → PASS.

- [ ] **Step 5: Commit** — `git commit -m "feat: ritmo y km de cada bloque desde McMillan"`

---

### Task 4: Programación por bloques (semanas, carrera, cortes)

**Files:**
- Create: `src/main/java/com/running/model/BloquePrograma.java`, `src/main/java/com/running/service/calculo/Programa.java`
- Modify: `src/main/java/com/running/model/Parametros.java`, `src/main/java/com/running/service/calculo/Semana.java`, `ResultadoCiclo.java`
- Delete: `Ciclo.java`, `CicloTest.java`
- Test: `ProgramaTest.java`

**Interfaces:**
- Produces:
  - `record BloquePrograma(Fase fase, int semanas)` (1–5).
  - `record Parametros(Distancia distancia, LocalDate carrera, int nivel, int dias, LocalDate inicio, List<BloquePrograma> bloques)` (`inicio` siempre lunes).
  - `record Semana(int numero, LocalDate lunes, Fase fase, boolean semanaCarrera)`.
  - `Programa.armar(Parametros p) : ResultadoCiclo` (`ResultadoCiclo(List<Semana> semanas, List<String> avisos)`); lanza `ParametrosInvalidosException` si: no hay bloques, un bloque tiene < 1 o > 5 semanas, días fuera de 2–7, nivel fuera de 1–3, `inicio` no es lunes.

- [ ] **Step 1: Tests**

```java
@Test void unSoloBloqueBaseDeUnaSemana() { /* 1 semana, fase BASE, sin mínimo de 7 */ }
@Test void bloquesEnOrden() { /* Base 3 + Pico 2 + Taper 1 → fases B,B,B,P,P,T y lunes consecutivos */ }
@Test void carreraEnLaUltimaSemana() { /* carrera el domingo de la semana 6 → semana 6 semanaCarrera, sin avisos */ }
@Test void carreraMiercolesEnBase() { /* inicio lun 30/11/2026, Base 5; carrera mié 16/12/2026 → 3 semanas, la 3ª semanaCarrera y fase BASE; aviso "Las 2 semanas después de la carrera se cortaron." */ }
@Test void carreraDespuesDelFinal() { /* aviso "La programación termina el 03/01/2027 y la carrera es el 26/01/2027." */ }
@Test void carreraAntesDelInicioFalla() { /* ParametrosInvalidosException */ }
@Test void bloqueDeSeisSemanasFalla() { /* "Cada bloque tiene de 1 a 5 semanas." */ }
```

- [ ] **Step 2–4:** fallar, implementar, pasar: `mvn -q test -Dtest=ProgramaTest`.

- [ ] **Step 5: Commit** — `git commit -m "feat: programación armada con bloques de 1 a 5 semanas"`

---

### Task 5: Generador por ritmo (volumen, larga, calidad, días numerados)

**Files:**
- Modify (reescribir): `src/main/java/com/running/service/calculo/GeneradorPlan.java`, `DiaPlan.java`, `src/main/java/com/running/model/SemanaPlan.java`, `SesionGenerada.java`, `PlanGenerado.java`
- Test: `GeneradorPlanTest.java` (reescribir), borrar `ControlLibroTest.java` y `control-libro.json`

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces:
  - `enum RolDia { CALIDAD, RODAJE, LARGA, PREVIA_CARRERA, CARRERA }`
  - `record DiaPlan(int numero /* 1..N; 0 para la carrera */, RolDia rol, LocalDate fecha /* solo la carrera */)`
  - `record SesionGenerada(String id /* c<ciclo>-s<semana>-d<numero>, carrera: c<ciclo>-s<semana>-carrera */, DiaPlan dia, Salida salida)`
  - `record SemanaPlan(Semana semana, double teoriaKm, double planillaKm, double balanceBaja, List<SesionGenerada> sesiones)`
  - `record PlanGenerado(Parametros parametros, List<SemanaPlan> semanas, List<String> avisos)`
  - `GeneradorPlan.generar(long cicloId, Parametros p, Tablas t, RitmosMcMillan r, PerfilVelocidad perfil) : PlanGenerado`

Reglas (del spec, sección 3 y 4), en este orden para cada semana normal:
1. `teoriaKm = multiplicador(distancia, nivel, fase) × kmCarrera`.
2. **Larga:** objetivo `[0,30; 0,35] × teoriaKm`, recortado por `topeKm`/`topeMinutos`. Tipo: en PICO de grupo LARGA alterna `LARGA` / `LARGA_FINAL_RAPIDO` empezando por `LARGA` (índice dentro de las semanas de pico); si no, `LARGA`. Nivel = el más largo con km ≤ máximo (`nivelHastaKm`); si queda < mínimo y existe uno dentro del rango, ese. Si ni el nivel 1 entra en el máximo → `FUNDACION` con `nivelHastaKm`. **Última larga:** si `domingoDeLaSemana` + `diasMinimosAntesCarrera` > carrera (y la carrera es posterior), el día pasa a `RODAJE` con `FUNDACION` hasta 60 min.
3. **Calidades:** 1 con 2–3 días, 2 con ≥ 4. Tipo: rotación de `CalidadFase(fase, grupo).tipos` por semana dentro de la fase (con 2 calidades, la 2ª toma el siguiente de la lista). Nivel: tope = `nivelMasCercanoKm` a `kmRestantes / díasNoLarga`; progresión como hoy (arranca en `(tope+1)/2`, +1 por semana sin pasar el tope; sigue si el bloque anterior era misma fase y mismo tipo); en TAPER, nunca más de `max(1, tope/2)`.
4. **Rodajes:** el resto de los días (`FUNDACION`, o `RECUPERACION` si le tocan < 30 min a ritmo Easy), cada uno con `nivelMasCercanoKm` a `(teoriaKm − larga − calidades) / rodajes`.
5. **Balance:** si sale de `t.balance().get(fase)`, ajustar niveles de la calidad ±1 dentro de ±2 de su progresión (como `ajustarBalance` hoy); si con 2 calidades sigue debajo del mínimo, la 2ª pasa a rodaje; si no entra, aviso `"Semana N: el balance estimado (X % suave) queda fuera del rango de la fase (A-B %)."`
6. **Orden de días:** calidad, rodaje, calidad, rodaje…, larga última; numerar 1..N.

Semana de carrera: `min(2, dias−1)` días `PREVIA_CARRERA` con `RECUPERACION` del nivel de 20 o 25 min (Día 1 = 25, Día 2 = 20) y la sesión `CARRERA` con su fecha; `teoriaKm` = suma de esas salidas.

- [ ] **Step 1: Tests** (todos con `ejemplo()` Speedster, inicio lun 30/11/2026)

```java
@Test void cincoKNivel3Base() {
    PlanGenerado plan = generar(K5, 3, 3, List.of(new BloquePrograma(BASE, 1)), carrera(2027, 1, 26));
    SemanaPlan s = plan.semanas().get(0);
    assertEquals(25.0, s.teoriaKm(), 1e-9);
    SesionGenerada larga = ultima(s);
    assertEquals(FUNDACION, larga.salida().tipo());          // ni Tirada larga 1 (9,7 km) entra en 8,75 km
    assertEquals(9, larga.salida().nivel());                 // 8,51 km
    assertEquals(List.of(CALIDAD, RODAJE, LARGA), roles(s));
    assertEquals(List.of(1, 2, 3), numeros(s));
}
@Test void cincoKNivel3PicoLargaEsRodajeBase8() { /* 22,5 km → máx 7,875 → FUNDACION 8 (7,80 km) */ }
@Test void largaNuncaPasaDel35PorCiento() { /* para las 4 distancias × 3 niveles × 3 fases: km de la larga ≤ 0,35 × teoría + 1e-9 */ }
@Test void maratonNivel3PicoLargaTopada32() { /* teoría 84,4 → máx 29,5 → LARGA o LARGA_FINAL_RAPIDO ≤ 29,5 km y ≤ 32 */ }
@Test void mediaPicoAlternaLargas() { /* Pico 4 semanas: LARGA, LARGA_FINAL_RAPIDO, LARGA, LARGA_FINAL_RAPIDO */ }
@Test void dosDiasUnaCalidadYLarga() { /* dias 2 → roles [CALIDAD, LARGA] en todas las semanas normales */ }
@Test void cuatroDiasDosCalidades() { /* dias 4 en Pico → [CALIDAD, RODAJE, CALIDAD, LARGA] */ }
@Test void balanceDentroDelRangoOAviso() { /* cada semana: balance en rango de su fase o hay aviso con su número */ }
@Test void semanaDeCarrera() { /* carrera mar 26/01/2027, 3 días → [PREVIA_CARRERA d1 25', PREVIA_CARRERA d2 20', CARRERA fecha 26/01] */ }
@Test void ultimaLargaOchoDiasAntes5K() { /* carrera dom 24/01/2027: la semana del 11/01 (domingo 17/01, 7 días antes) no lleva larga → RODAJE */ }
@Test void ultimaLargaCatorceDiasAntesMaraton() { /* carrera dom 24/01/2027: la semana con domingo 17/01 sin larga; la del 10/01 (justo 14 días) sí */ }
@Test void taperCalidadEnNivelesBajos() { /* en Taper el nivel de la calidad ≤ max(1, tope/2) */ }
@Test void idsPorDia() { /* "c7-s1-d1", …, "c7-s3-carrera" */ }
```

- [ ] **Step 2–4:** fallar, implementar, pasar: `mvn -q test -Dtest=GeneradorPlanTest`.
- [ ] **Step 5:** adaptar `EditorPlan` (edita tipo/nivel de un Día N; recalcula `planillaKm` y balance) y su test. `mvn -q test -Dtest=EditorPlanTest` → PASS.
- [ ] **Step 6: Commit** — `git commit -m "feat: generador por ritmo con días numerados"`

---

### Task 6: Base de datos, corredor y migración

**Files:**
- Modify: `src/main/java/com/running/model/Corredor.java`, `service/datos/Database.java`, `CorredorRepo.java`, `CicloRepo.java`, `TablasRepo.java`, `service/calculo/EntradaPlan.java`, `EntradaCorredor.java`
- Create: `service/datos/Migracion.java`
- Test: `DatabaseTest.java`, `CorredorRepoTest.java`, `CicloRepoTest.java`, `MigracionTest.java`, `EntradaPlanTest.java`

**Interfaces:**
- Produces:
  - `record Corredor(int fcu, RitmosMcMillan ritmos /* null = sin cargar */, PerfilVelocidad perfil, Map<Double, Integer> marcasManual)`
  - Tablas: `perfil(id, fcu, ritmos_json, perfil)`; `ciclo(id, distancia, carrera, nivel, dias, inicio, bloques_json, avisos_json)`; `semana(ciclo_id, numero, lunes, fase, semana_carrera, teoria_km, planilla_km, balance_baja)`; `salida_plan(id, ciclo_id, semana, dia, rol, fecha /* null salvo carrera */, tipo, nivel, minutos, km, minutos_baja)`; `bloque(...)` igual que hoy. Versión de esquema en `PRAGMA user_version = 2`.
  - `Migracion.aVersion2(Path db, Connection c)`: si `user_version < 2` → copia el archivo a `running.db.antes-ritmo` (no pisa una copia existente: agrega `-1`, `-2`…), borra `ciclo`, `semana`, `salida_plan`, `bloque`, `anotacion_sesion`, `registro_importado`, `plantilla`; pone `salida_hecha.ciclo_id = NULL` e `id_plan = NULL`; recrea las tablas nuevas; conserva `salida_hecha`, `marca` y la FCU.
  - `EntradaPlan.parametros(Distancia, LocalDate carrera, int nivel, int dias, LocalDate inicio, List<BloquePrograma>, Corredor) : Parametros` — sin ritmos: `IllegalArgumentException("Cargá el PDF de McMillan o tus ritmos en la pestaña Corredor.")`; con ritmos cargados hace más de 56 días, el plan agrega el aviso `"Tus ritmos de McMillan tienen más de 8 semanas: conviene actualizarlos."`.

- [ ] **Step 1: Tests**

```java
@Test void migraConservandoSalidasHechas() { /* db v1 con 1 ciclo, 3 salida_hecha, 2 marcas → v2: 0 ciclos, 3 salidas con ciclo_id null, 2 marcas, existe running.db.antes-ritmo con el contenido viejo */ }
@Test void migrarDosVecesNoHaceNada() { /* user_version 2 → no crea otra copia */ }
@Test void copiaExistenteNoSePisa() { /* ya hay running.db.antes-ritmo → crea running.db.antes-ritmo-1 */ }
@Test void corredorGuardaRitmosYPerfil() { /* ida y vuelta con ejemplo(), SPEEDSTER */ }
@Test void cicloIdaYVuelta() { /* guardar(plan generado) y cargar(id) → equals, incluidos bloques, días y fecha de la carrera */ }
@Test void sinRitmosNoGenera() { /* mensaje exacto */ }
```

- [ ] **Step 2–4:** fallar, implementar, pasar: `mvn -q test -Dtest='DatabaseTest,CorredorRepoTest,CicloRepoTest,MigracionTest,EntradaPlanTest'`.
- [ ] **Step 5: Commit** — `git commit -m "feat: guardar ritmos y programación nueva; migrar la base"`

---

### Task 7: Archivo de plan v2 y vinculación al primer día pendiente

**Files:**
- Modify: `src/main/java/com/running/registro/PlanArchivo.java`, `SesionPlan.java`, `BloquePlan.java`, `Vinculador.java`, `JsonRunning.java` (si valida versión), `service/calculo/ArmadorPlan.java`, `service/datos/IntercambioArchivos.java`
- Test: `VinculadorTest.java`, `ArmadorPlanTest.java`, `JsonRunningTest.java`, `IntercambioArchivosTest.java`

**Interfaces:**
- Produces:
  - `PlanArchivo.VERSION = 2`; `record PlanArchivo(String formato, int version, long cicloId, String titulo, List<SemanaArchivo> semanas, List<ZonaPlan> zonasFc /* vacía sin FCU */, List<SesionPlan> sesiones)` con `record SemanaArchivo(int numero, String lunes, String fase)` (nuevo archivo en `registro`).
  - `record SesionPlan(String id, int semana, int dia, String rol, String fecha /* null salvo carrera */, String tipo, int nivel, double minutos, double km, List<BloquePlan> bloques)`
  - `record BloquePlan(int zona, Double minutos, Double km, int repeticiones, Integer zonaPausa, Double minutosPausa, int ritmoMinSegKm, int ritmoMaxSegKm, Integer pausaRitmoMinSegKm, Integer pausaRitmoMaxSegKm)`
  - `Vinculador.proponer(ActividadTcx a, PlanArchivo plan, RegistroArchivo registro) : Optional<SesionPlan>` — semana = la de `plan.semanas()` cuyo lunes ≤ fecha < lunes+7; si la fecha es la de la carrera, la carrera; si no, el día de menor `dia` de esa semana (sin la carrera) no ocupado por otra salida no borrada.
  - `Vinculador.semanaDe(PlanArchivo plan, LocalDate fecha) : OptionalInt`
  - `JsonRunning` rechaza un `running-plan` de versión ≠ 2 con «Este plan es de una versión vieja de ZANCADEITOR: generalo de nuevo en la PC.»

- [ ] **Step 1: Tests**

```java
@Test void proponePrimerDiaPendiente() { /* semana 2 con d1 hecho → propone d2 aunque la actividad sea el lunes */ }
@Test void semanaCompletaNoPropone() { /* todos los días de la semana ocupados → Optional.empty() */ }
@Test void diaDeCarreraProponeCarrera() { }
@Test void fueraDelPlanNoPropone() { }
@Test void borradaNoOcupa() { /* conservar el caso de hoy */ }
@Test void armadorLlevaRitmosPorBloque() { /* FUNDACION 9 → bloques con 438–471, 403–431, 438–471 */ }
@Test void planVersion1SeRechaza() { }
```

- [ ] **Step 2–4:** fallar, implementar, pasar: `mvn -q test -Dtest='VinculadorTest,ArmadorPlanTest,JsonRunningTest,IntercambioArchivosTest'`.
- [ ] **Step 5: Commit** — `git commit -m "feat: plan v2 con ritmos y vinculación al primer día pendiente"`

---

### Task 8: Progreso, calendario y análisis en km

**Files:**
- Modify: `service/analisis/ProgresoCiclo.java`, `AnalisisPlan.java`, `ResumenSemana.java`, `Marcas.java` (si usa `SesionGenerada.dia().fecha()`), `service/calculo/CalendarioAnual.java`, `panel/SalidaAPanel.java` (si lee campos que cambiaron)
- Test: los tests existentes de esos archivos, adaptados

**Interfaces:**
- Produces: `ResumenSemana(int semana, double planillaKm, double hechoKm, double cumplimiento, …)` — cumplimiento = `hechoKm / planillaKm`; lo hecho de una semana = salidas vinculadas a sesiones de esa semana + extras con fecha dentro de la semana. `ProgresoCiclo.calcular(long cicloId, PlanGenerado plan, List<SalidaRegistro> todas)` (sin zonas). `CalendarioAnual.PuntoCarga(…, double teoriaKm, double planillaKm)`. El balance real del `.tcx` por FC desaparece; `AnalisisPlan` estima el balance de lo hecho con el balance planificado de la sesión vinculada.

- [ ] **Step 1:** adaptar tests: un caso con 2 de 3 días hechos (km del `.tcx`) → cumplimiento = km hechos / planilla km; una salida extra cuenta para su semana; el calendario muestra km.
- [ ] **Step 2–4:** fallar, implementar, pasar: `mvn -q test -Dtest='ProgresoCicloTest,AnalisisPlanTest,MarcasTest,CalendarioAnualTest,SalidaAPanelTest,EnvioRegistroTest'`.
- [ ] **Step 5: Commit** — `git commit -m "feat: progreso y calendario en km"`

---

### Task 9: Interfaz de la PC y PDF del plan

**Files:**
- Modify: `ui/CorredorPanel.java`, `ui/PlanPanel.java`, `ui/SemanaTabla.java`, `ui/PlantillasPanel.java`, `ui/ProgresoPanel.java`, `ui/MacrocicloPanel.java`, `ui/EditorSalidaDialog.java`, `ui/OpcionCiclo.java`, `ui/TextosProgreso.java`, `service/calculo/Textos.java`, `pdf/PlanPdf.java`
- Test: `PlanPdfTest.java`, `TextosTest.java`

Qué tiene que quedar (el diseño visual es libre, siguiendo el estilo actual de `Estilo`/`TablaEditable`):
- **Corredor:** botón «Cargar PDF de McMillan…» (`JFileChooser` filtrado a `.pdf`) → `LectorMcMillan.leer` → tabla con Recovery, Easy, Long, Tempo, Cruise, Z4 y Z5 (del perfil elegido) y el resto de los ritmos leídos, editable con `m:ss - m:ss`; `ValidadorRitmos` antes de guardar; errores en `Avisos`. Selector de perfil (Speedster por defecto). Origen, objetivo y fecha de carga como texto. FCU opcional con su tabla de zonas de FC solo si está cargada. Marcas como hoy.
- **Plan:** distancia, nivel, días, fecha de carrera, lunes de inicio (próximo lunes por defecto) y lista de bloques (agregar, quitar, subir, bajar; fase en combo, semanas 1–5 en spinner). Tabla de la semana con columnas Día, Salida, Estructura con ritmos, km, min, Hecho. Teoría/Planilla/Hecho en km. Consejo fijo bajo la tabla: «Dejá al menos un día entre la calidad y la larga.» En la semana de carrera: «El día anterior: 20 min suaves o nada.»
- **Plantillas:** tablas editables para menú (como hoy), multiplicadores (distancia × nivel × fase), regla de larga, balance, calidad por fase y zona → ritmo; «Restaurar valores originales».
- **Textos de estructura:** `Textos.bloque(Bloque b, RangoRitmo r)` → `5' a 7:18–7:51`, `1,6 km a 6:44–7:29`, `6 × (1' a 5:02–5:21 / 2' a 7:18–7:51)`; en repeticiones por distancia, el parcial (`1000 m en 5:23–5:38`).
- **PDF:** cabecera con distancia, carrera, nivel, días, bloques y ritmos de McMillan (tabla de ritmos en lugar de zonas; zonas de FC solo si hay FCU). Cada semana: «Semana N · Fase · lunes dd/MM» y filas Día 1…N.

- [ ] **Step 1:** tests de `Textos.bloque` con los tres ejemplos de arriba (valores exactos) y `PlanPdfTest` (el PDF generado contiene «Día 1», «7:18–7:51» y no contiene «Lunes»).
- [ ] **Step 2–4:** fallar, implementar, pasar: `mvn -q test`.
- [ ] **Step 5: Probar con clics** (`mvn -q package` y abrir el jar): cargar `~/Documentos/McMillan Training Pace Calculator.pdf`, generar 5K nivel 3, 3 días, carrera 26/01/2027, bloques Base 4 + Pico 4 + Taper 1, y verificar en pantalla: larga ≈ 8,5 km en base, ninguna larga en las semanas de los 18/01 y 25/01, días numerados, ritmos visibles; exportar PDF y plan al celular.
- [ ] **Step 6: Commit** — `git commit -m "feat: pestañas Corredor, Plan y Plantillas por ritmo"`

---

### Task 10: App de Android

**Files:**
- Modify: `android/app/src/main/java/com/running/app/logica/TextosSesion.java`, `Sesiones.java`, `OpcionesSalida.java`, `ui/SesionActivity.java`, `ui/CargarSalidaActivity.java`, `ui/InicioFragment.java`, `ui/PlanesFragment.java`
- Test: `TextosSesionTest.java`, `SesionesTest.java`, `OpcionesSalidaTest.java`, `CompartidoTest.java`

**Interfaces:**
- Consumes: Task 7 (`PlanArchivo` v2, `Vinculador.proponer`, `Vinculador.semanaDe`).
- Produces: `TextosSesion.titulo(SesionPlan s)` → `"Semana 3 · Día 2 · Rodaje base 5 · 40 min"` (carrera: `"Carrera · mar 26/01"`); `TextosSesion.bloque(BloquePlan b)` → mismo formato que `Textos.bloque` de la PC; `Sesiones.deSemana(PlanArchivo, int semana)` ordenadas por `dia` (carrera al final).

- [ ] **Step 1:** tests de `titulo`, `bloque`, orden de `deSemana`, y que `OpcionesSalida` ofrezca los días pendientes de la semana con el primero elegido.
- [ ] **Step 2–4:** fallar, implementar, pasar: `cd android && ./gradlew test`.
- [ ] **Step 5:** `./gradlew assembleDebug` compila sin errores (instalar en el moto g24 lo hace Franco).
- [ ] **Step 6: Commit** — `git commit -m "feat(app): días numerados y ritmos en la sesión"`

---

### Task 11: Cierre

- [ ] **Step 1:** `mvn -q test` y `cd android && ./gradlew test` → todo verde; `grep -rn "FARTLEK\|CUESTAS\|SERIES_MIXTAS\|LARGA_VELOCIDAD\|ritmoZ2" src android/app/src` → sin resultados.
- [ ] **Step 2:** README: sección «Ritmos de McMillan» (cómo guardar el PDF desde el navegador y cargarlo) y «Programación por bloques».
- [ ] **Step 3:** vault: actualizar `~/Documentos/Notas/Trabajo/Proyectos/Running/RUNNING.md` (estado y próximo paso: probar en el celular) y marcar como implementadas las preguntas de `Planificación por ritmo.md`.
- [ ] **Step 4: Commit** — `git commit -m "docs: ritmos de McMillan y programación por bloques"`
