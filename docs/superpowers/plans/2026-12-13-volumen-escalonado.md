# Volumen escalonado — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** que el generador de planes progrese el volumen (rampa en BASE, descargas 3+1 que miran lo corrido), arme una larga
que crece también con 2–3 días, reparta las calidades por pares de semanas con 2–3 días y que el ajuste semanal corra la
rampa en vez de multiplicar.

**Architecture:** el cálculo de volumen semanal va a una clase pura nueva (`Escalon`) que el generador consume; la historia
real se resume en otra clase pura (`HistoriaVolumen`) que arma quien llama al generador. `GeneradorPlan` sigue siendo el
que elige tipo y nivel de cada salida. El tipo de semana (subida/descarga/taper) se guarda con el plan para que
`AjusteSemana` pueda correr la rampa.

**Tech Stack:** Java 21, Maven, JUnit 5, Gson, SQLite (PC). Android (Gradle, minSdk 26) solo en la Tarea 9.

**Spec:** `docs/superpowers/specs/2026-12-13-volumen-escalonado-design.md`

## Global Constraints

- Rama `feature/volumen-escalonado`; nunca `push`, ni merge a `main`.
- Commits: prefijo Conventional Commits en inglés y descripción en español, sin `Co-Authored-By` ni «Generated with».
- Sin dependencias nuevas. Comentarios y textos en español.
- Volumen en **km** (no se pasa a minutos).
- Valores de partida: arranque **0,85** del techo, descarga **0,80** de la semana anterior, **3** semanas de subida,
  paso máximo **+10 %** entre semanas de subida, umbral de descarga real **≤ 85 %** de la semana más cargada, tope de la
  larga con 2–3 días **5K 75'**, **10K 90'**, **media 135'**, **maratón 32 km**.
- Con 4 días o más: larga con su regla actual (30–35 %, `topeKm`, `topeMinutos`) y calidades por semana como hoy.
- PC: `mvn -q -o test` en verde al final de cada tarea. Android: `cd android && ./gradlew -q testDebugUnitTest` (Tarea 9).

## Review Focus

1. **Base sin historia** (ciclo nuevo, ninguna salida antes del inicio): cuenta 0, la semana 1 es subida al 85 %. → test
   en Tarea 4 (`sinSalidasCuentaCero`) y Tarea 5.
2. **Salidas extra sin ciclo** (`ciclo_id` nulo) en las semanas anteriores: cuentan para el volumen real. → Tarea 4
   (`listarEntreIncluyeExtras`).
3. **Plantilla guardada antes de este cambio** (JSON sin `escalon` ni `topeMinutosPocosDias`): carga con los valores
   originales, no con null. → Tarea 1 (`plantillaViejaTomaLosValoresOriginales`).
4. **Ciclo que arranca con la cuenta en 3**: la semana 1 es descarga sobre la última semana real, y el plan avisa. →
   Tarea 5 (`cuentaHeredadaEmpiezaConDescarga`).
5. **2 días con larga en el tope**: la otra salida nunca baja de 20' y el excedente no se pierde en silencio (la
   semana queda por debajo de la teoría, sin romper el balance). → Tarea 6 (`dosDiasLargaTopadaOtraSalidaMinima`).

---

### Task 1: Parámetros nuevos en las tablas

**Files:**
- Create: `src/main/java/com/running/service/calculo/ReglaEscalon.java`
- Modify: `src/main/java/com/running/service/calculo/Tablas.java`, `ReglaLarga.java`, `ValidadorTablas.java`
- Modify: `src/main/resources/tablas-originales.json`
- Modify: `src/main/java/com/running/service/datos/TablasRepo.java`
- Modify: `src/main/java/com/running/ui/PlantillasPanel.java` (pestaña «Escalón»; columna del tope de 2–3 días en «Larga»)
- Test: `src/test/java/com/running/service/calculo/TablasTest.java`, `ValidadorTablasTest.java`,
  `src/test/java/com/running/service/datos/TablasRepoTest.java` (crear si no existe)

**Interfaces:**
- Produces: `record ReglaEscalon(double arranque, double descarga, int semanasSubida)`;
  `Tablas.escalon()` (componente nuevo, último); `ReglaLarga.topeMinutosPocosDias()` (`Map<Distancia, Double>`,
  componente nuevo, último); `static Tablas Tablas.completar(Tablas guardada)` (rellena con los originales lo que venga null).

- [ ] **Step 1: Tests que fallan**
  - `TablasTest.originalesTraenEscalonYTopes`: `escalon()` = (0.85, 0.80, 3); `larga().topeMinutosPocosDias()` =
    {K5: 75, K10: 90, MEDIA: 135}; `menu().get(FUNDACION)` tiene niveles 1..12 y el 12 suma 75' (Z1 5 + Z2 65 + Z1 5).
  - `TablasRepoTest.plantillaViejaTomaLosValoresOriginales`: guardar en `plantilla` un JSON de `Tablas.originales()` sin
    `escalon` ni `topeMinutosPocosDias`; `cargar()` devuelve `escalon()` = originales y topes = originales.
  - `ValidadorTablasTest`: arranque fuera de (0, 1], descarga fuera de (0, 1) o semanasSubida fuera de 1..6 dan error.
- [ ] **Step 2:** `mvn -q -o test -Dtest='TablasTest,TablasRepoTest,ValidadorTablasTest'` → FAIL (no compila).
- [ ] **Step 3: Implementar.** JSON: `"escalon": {"arranque": 0.85, "descarga": 0.8, "semanasSubida": 3}`,
  `larga.topeMinutosPocosDias`, Fundación niveles 10–12 (Z2 55, 60, 65). `TablasRepo.cargar` devuelve
  `Tablas.completar(t)`. Actualizar todos los `new Tablas(` y `new ReglaLarga(` (grep). En `PlantillasPanel`, pestaña
  «Escalón» con los tres valores (editar como las demás tablas) y columna «Tope 2–3 días (min)» en «Larga».
- [ ] **Step 4:** `mvn -q -o test` → PASS.
- [ ] **Step 5:** `git commit -m "feat: parámetros del volumen escalonado y tope de la larga con pocos días en las tablas"`

### Task 2: Tipo de semana en el plan

**Files:**
- Create: `src/main/java/com/running/model/TipoSemana.java`
- Modify: `src/main/java/com/running/model/SemanaPlan.java`, `service/calculo/EditorPlan.java`,
  `service/calculo/GeneradorPlan.java` (pasa `SUBIDA` por ahora), `service/datos/CicloRepo.java`,
  `service/datos/Database.java`
- Test: `src/test/java/com/running/service/datos/CicloRepoTest.java`

**Interfaces:**
- Produces: `enum TipoSemana { SUBIDA, DESCARGA, TAPER }`; `SemanaPlan(Semana semana, double teoriaKm,
  double planillaKm, double balanceBaja, List<SesionGenerada> sesiones, TipoSemana tipo)` (componente nuevo, último);
  columna `semana.tipo TEXT NOT NULL DEFAULT 'SUBIDA'` agregada con `agregarColumna`.

- [ ] **Step 1:** `CicloRepoTest.guardaYLeeElTipoDeSemana`: guardar un plan con semanas SUBIDA, SUBIDA, DESCARGA y
  leerlo igual; una base vieja sin la columna lee SUBIDA.
- [ ] **Step 2:** correr ese test → FAIL.
- [ ] **Step 3:** implementar (los 3 `new SemanaPlan(`; `EditorPlan` conserva el tipo).
- [ ] **Step 4:** `mvn -q -o test` → PASS.
- [ ] **Step 5:** `git commit -m "feat: el plan guarda si cada semana es de subida, descarga o taper"`

### Task 3: Escalón (volumen por semana)

**Files:**
- Create: `src/main/java/com/running/service/calculo/Escalon.java`
- Test: `src/test/java/com/running/service/calculo/EscalonTest.java`

**Interfaces:**
- Consumes: `ReglaEscalon`, `TipoSemana`, `Semana`, `Fase`.
- Produces:
  - `record Escalon.CuentaInicial(int subidasSeguidas, double kmSemanaAnterior)` con `NINGUNA = (0, 0)`.
  - `static List<TipoSemana> tipos(List<Semana> semanas, int semanasSubida, int subidasPrevias)`
  - `static double[] volumenes(List<Semana> semanas, List<TipoSemana> tipos, ToDoubleFunction<Fase> techo,
    ReglaEscalon e, double kmSemanaAnterior)`
  - `static double[] correr(List<Semana> semanas, List<TipoSemana> tipos, double[] km, int desde, double descarga)`

Reglas (el builder no las puede deducir de las firmas):
- `tipos`: cuenta = `subidasPrevias`; por semana: TAPER → `TAPER`, cuenta 0; si cuenta == `semanasSubida` →
  `DESCARGA`, cuenta 0; si no → `SUBIDA`, cuenta+1. La cuenta no se corta entre fases.
- `volumenes`: tramos = semanas seguidas de la misma fase. BASE: con k subidas en el tramo, la j-ésima (0..k−1) va a
  `p_j = arranque + (1 − arranque)·j/(k−1)` (k = 1 → 1,0), con `p_j ≤ 1,10·p_{j−1}`; km = p·techo. PICO subida: techo.
  TAPER: techo de TAPER. DESCARGA: `descarga · km[i−1]`; en i = 0, `descarga · kmSemanaAnterior` si es > 0, si no
  `descarga · arranque · techo(fase)`.
- `correr` (para el ajuste): sea el tramo de `semanas[desde]` y s_0 < s_1 < … sus semanas SUBIDA, con s_m = desde. Si
  `desde` no es SUBIDA o m = 0 → copia sin cambios. Si no, para j ≥ m: `km'[s_j] = km[s_{j−1}]`. Después, toda DESCARGA
  con índice > desde se recalcula como `descarga · km'[i−1]`. El resto queda igual.

- [ ] **Step 1: Tests**
  - `rampaDeCuatro`: BASE 4, techo 20, sin previas → tipos S S S D; km 17 · 18,5 · 20 · 16 (±0,01).
  - `rampaDeCincoYDeNueve`: 17 · 18 · 19 · 15,2 · 20 y 17 · 17,5 · 18 · 14,4 · 18,5 · 19 · 19,5 · 15,6 · 20.
  - `dosSubidasTopanDiezPorCiento`: BASE 2 → 17 · 18,7.
  - `unaSubidaVaAlTecho`: BASE 1 → 20.
  - `cuentaCruzaFases`: BASE 5 + BASE 4 → nunca 4 SUBIDA seguidas; BASE 3 + PICO 3 con previas 0 → S S S | D S S.
  - `taperCuentaComoDescarga`: PICO 2 + TAPER 1 + PICO 2 con previas 2 → S D T S S… (la cuenta se reinicia en TAPER).
  - `descargaEnLaSemanaUno`: previas 3, kmSemanaAnterior 19 → semana 1 DESCARGA de 15,2.
  - `correrRepiteYDesplaza`: BASE 4 (17 · 18,5 · 20 · 16), desde = 1 → 17 · 17 · 18,5 · 14,8.
  - `correrSobreDescargaNoCambia`: desde = 3 → igual.
- [ ] **Step 2:** `mvn -q -o test -Dtest=EscalonTest` → FAIL.
- [ ] **Step 3:** implementar.
- [ ] **Step 4:** `mvn -q -o test -Dtest=EscalonTest` → PASS.
- [ ] **Step 5:** `git commit -m "feat: rampa de volumen con descargas 3+1 que no se cortan entre fases"`

### Task 4: Historia real de volumen

**Files:**
- Create: `src/main/java/com/running/service/analisis/HistoriaVolumen.java`
- Modify: `src/main/java/com/running/service/datos/RegistroRepo.java`
- Test: `src/test/java/com/running/service/analisis/HistoriaVolumenTest.java`, `.../datos/RegistroRepoTest.java`

**Interfaces:**
- Produces: `static Escalon.CuentaInicial HistoriaVolumen.cuenta(List<SalidaRegistro> salidas, LocalDate inicio,
  int semanasSubida)`; `List<SalidaRegistro> RegistroRepo.listarEntre(LocalDate desde, LocalDate hastaExclusivo)`
  (todas, con o sin ciclo, por `substr(inicio, 1, 10)`, mismas columnas que `listar`).

Regla: mira las 8 semanas (lunes a domingo) anteriores a `inicio`, de la más vieja a la más nueva, con km = Σ metros/1000.
Semana con 0 km → cuenta 0 y máximo 0. Si hay máximo y km ≤ 0,85·máximo → descarga: cuenta 0, máximo 0. Si no → cuenta+1,
máximo = max(máximo, km). Devuelve `min(cuenta, semanasSubida)` y los km de la semana inmediatamente anterior a `inicio`.

- [ ] **Step 1: Tests**
  - `sinSalidasCuentaCero` → (0, 0).
  - `tresSubidasSeguidas`: semanas −3..−1 con 18, 19, 20 km → (3, 20).
  - `descargaPorUmbral`: 20, 20, 16 (= 80 %) → (0, 16); 20, 20, 17,5 → (3, 17,5).
  - `semanaVaciaReinicia`: 20, 0, 18 → (1, 18).
  - `RegistroRepoTest.listarEntreIncluyeExtras`: una salida con ciclo, una sin ciclo y una fuera de rango → vienen las dos
    primeras.
- [ ] **Step 2:** correr → FAIL. **Step 3:** implementar. **Step 4:** `mvn -q -o test` → PASS.
- [ ] **Step 5:** `git commit -m "feat: la cuenta de semanas de subida sale de lo que corriste antes del ciclo"`

### Task 5: Generador con volumen semanal y calidad por fase

**Files:**
- Modify: `src/main/java/com/running/service/calculo/GeneradorPlan.java`
- Test: `src/test/java/com/running/service/calculo/GeneradorPlanTest.java`

**Interfaces:**
- Consumes: `Escalon.tipos/volumenes`, `Escalon.CuentaInicial`, `Tablas.escalon()`.
- Produces: `static PlanGenerado generar(long cicloId, Parametros p, Tablas t, RitmosMcMillan r, PerfilVelocidad perfil,
  Escalon.CuentaInicial cuenta)`; la firma vieja delega con `CuentaInicial.NINGUNA`. `SemanaPlan.teoriaKm` = volumen de
  esa semana; `SemanaPlan.tipo` = el de `Escalon.tipos`.

Calidad (reemplaza la progresión con tope por km/día):
- BASE: el nivel de la primera semana de subida del tramo (el de hoy: `(tope+1)/2` con los km/día de esa semana) se
  repite en todas las subidas; en DESCARGA, ese nivel − 1 (mín. 1). El ajuste de balance sigue pudiendo moverlo ±2.
- PICO: arranca igual y sube 1 en cada SUBIDA hasta el último nivel del menú; en DESCARGA, nivel actual − 1 sin avanzar.
- TAPER: como hoy.
- Si la semana 1 es DESCARGA, aviso: «Semana 1: es de descarga porque venías de N semanas subiendo.»

- [ ] **Step 1: Tests**
  - `cincoKNivel1BaseCuatroTieneRampa` (5K, nivel 1, 3 días, BASE 4): `teoriaKm` 17 · 18,5 · 20 · 16; tipos S S S D;
    nivel de la calidad igual en semanas 1–3 y menor o igual en la 4.
  - `picoSubeLaCalidadYBajaEnLaDescarga` (5K, 3, 4 días, PICO 4): niveles de la primera calidad no decrecientes en
    1–3; semana 4 DESCARGA con nivel < semana 3; teoría de 1–3 = techo.
  - `cuentaHeredadaEmpiezaConDescarga`: cuenta (3, 19) → semana 1 DESCARGA de 15,2 km y el aviso.
  - Actualizar `calidadSubeDeANivelDentroDeLaFase` (la semana 4 ahora es descarga: comparar 1 y 3) y
    `cincoKNivel3Base` (teoría 25, sigue).
- [ ] **Step 2:** `mvn -q -o test -Dtest=GeneradorPlanTest` → FAIL. **Step 3:** implementar.
- [ ] **Step 4:** `mvn -q -o test` → PASS (todos los tests del generador, incluido `balanceDentroDelRangoOAviso`).
- [ ] **Step 5:** `git commit -m "feat: el generador sigue la rampa semanal; calidad fija en la base y progresiva en el pico"`

### Task 6: Larga con 2 y 3 días

**Files:**
- Modify: `src/main/java/com/running/service/calculo/GeneradorPlan.java`
- Test: `GeneradorPlanTest.java`

**Interfaces:**
- Consumes: `ReglaLarga.topeMinutosPocosDias()`, `topeKm()`, niveles de `FUNDACION` (1–12) y `LARGA`.

Reglas con `dias ≤ 3` (se va `sinLarga`; con 4+ días nada cambia):
- Una salida suave por semana es la larga (rol `LARGA`, último día); el resto de las suaves son rodajes de relleno.
- Referencia del tramo: V_ref = km de su primera SUBIDA; rodaje_ref = (V_ref − calidad de esa semana) / sus salidas
  suaves (la Tarea 7 cambia «calidad de esa semana» por la media de su ventana).
- SUBIDA: L = rodaje_ref + (V − V_ref). En la primera semana de un tramo, L = max(L, larga de la última SUBIDA del
  tramo anterior) (la larga conserva lo alcanzado). DESCARGA: L = larga anterior · V / V anterior.
- Tope: minutos ≤ `topeMinutosPocosDias[distancia]`; si es null (maratón), km ≤ `topeKm`.
- Los rodajes de relleno nunca bajan de 20' (Recuperación nivel 1); si no alcanza, la larga cede. Si la larga es la
  única suave de la semana (2 días con calidad), se lleva todo hasta su tope.
- Nivel: entre `FUNDACION` y `LARGA`, la salida con minutos/km dentro del tope cuyo km está más cerca de L.

- [ ] **Step 1: Tests**
  - `tresDiasLargaCreceYRodajeQuieto` (5K, 1, 3 días, BASE 4): roles CALIDAD, RODAJE, LARGA; minutos de la larga
    estrictamente crecientes en 1–3; los del rodaje dentro de ±5' entre sí; larga ≤ 75'.
  - `largaSeConservaAlPasarAPico` (5K, 1, 3 días, BASE 4 + PICO 2): km de la larga de la semana 5 ≥ los de la semana 3.
  - `dosDiasLargaTopadaOtraSalidaMinima` (5K, 3, 2 días, BASE 4): larga ≤ 75' y ninguna salida suave < 20'.
  - Actualizar `cincoKNivel3Base` (roles CALIDAD, RODAJE, LARGA) y `dosDiasUnaCalidadYLarga` si cambia.
- [ ] **Step 2:** correr → FAIL. **Step 3:** implementar. **Step 4:** `mvn -q -o test` → PASS.
- [ ] **Step 5:** `git commit -m "feat: con 2 y 3 días la larga se lleva el aumento de volumen, con tope en minutos"`

### Task 7: Calidades por pares de semanas (2 y 3 días)

**Files:**
- Modify: `src/main/java/com/running/service/calculo/GeneradorPlan.java`
- Test: `GeneradorPlanTest.java`

Reglas (con 4+ días, una ventana = una semana, como hoy):
- Ventanas de 2 semanas desde el inicio de cada tramo de fase; si sobra una, ventana de 1.
- Candidatos: 1 o 2 calidades (ventana de 1: 0 o 1). Se arman los dos y queda el de balance de la ventana (Σ minutos
  suaves / Σ minutos) más cerca del rango de la fase; empate → el más cerca del centro del rango.
- Ubicación: con 2, una por semana (día 1, como hoy); con 1, en la segunda semana de la ventana; con 0, todo suave.
- El tipo rota por cantidad de calidades ya puestas en el tramo (no por número de semana).
- Los rellenos se recalculan **por semana** (cada semana mantiene su `teoriaKm`): `teoriaSemana` pasa a ser por
  casillero/semana.
- Avisos de balance: si la ventana queda fuera de rango, el aviso de siempre («Semana N: …») para cada semana de la
  ventana, con el balance de la ventana.
- Referencia de la larga (Tarea 6): calidad de la semana de referencia = km de calidad de su ventana / semanas de la ventana.

- [ ] **Step 1: Tests**
  - `dosDiasUnaCalidadPorPar` (5K, 1, 2 días, BASE 4): cada par (1–2, 3–4) tiene exactamente 1 calidad y está en la
    segunda semana.
  - `tresDiasBalanceDeCadaParEnRango` (5K, 1, 3 días, BASE 4): balance de cada par dentro de 83–87 % (o aviso) y 1 o 2
    calidades por par.
  - `cuatroDiasSigueSemanal`: con 4 días, cada semana tiene sus calidades como antes (tests existentes en verde).
- [ ] **Step 2:** correr → FAIL. **Step 3:** implementar. **Step 4:** `mvn -q -o test` → PASS.
- [ ] **Step 5:** `git commit -m "feat: con 2 y 3 días las calidades se reparten por pares de semanas según el balance"`

### Task 8: El ajuste semanal corre la rampa

**Files:**
- Modify: `src/main/java/com/running/service/analisis/AjusteSemana.java`
- Test: `src/test/java/com/running/service/analisis/AjusteSemanaTest.java`

**Interfaces:**
- Consumes: `Escalon.correr`, `SemanaPlan.tipo()`, `Tablas.escalon().descarga()`.
- Produces: misma firma de `proponer` y mismo `record Propuesta`; `cambios` puede traer sesiones de varias semanas;
  `kmAntes`/`kmDespues` son los de la semana objetivo.

Reglas: poco (< 0,8) o destruido (≥ 2) → `Escalon.correr(semanas, tipos, planillas, objetivo, descarga)`; cada semana
con km nuevo se escala como hoy (solo rodajes y larga no hechos). Semana corta → `Optional.empty()`. Objetivo DESCARGA o
TAPER → `Optional.empty()`. Se borran `FACTOR_DESTRUIDO`, `FACTOR_CORTO`, `PISO` y `MARGEN_POCO`.
Texto: «Propongo repetir en la semana Y el volumen de la semana X (Z km en vez de W) y correr la rampa: las semanas que
quedan de la fase suben desde ahí.»

- [ ] **Step 1: Tests**
  - `destruidoRepiteYCorre`: plan 5K, 1, 3 días, BASE 4 con dos anotaciones ≤ 2 en la semana 1 → planilla de la semana 2
    ≈ la de la 1 (±1 km), semana 3 ≈ la vieja 2, semana 4 ≈ 0,8 · nueva 3.
  - `cortaNoPropone`: todo hecho y terminado bien → vacío.
  - `objetivoDescargaNoPropone`: evaluada la 3 → vacío.
  - Actualizar o borrar los tests del ×0,85/×1,05.
- [ ] **Step 2:** correr → FAIL. **Step 3:** implementar. **Step 4:** `mvn -q -o test` → PASS.
- [ ] **Step 5:** `git commit -m "feat: el ajuste semanal repite el escalón y corre la rampa en vez de multiplicar"`

### Task 9: Conexión, celular y documentación

**Files:**
- Modify: `src/main/java/com/running/ui/PlanPanel.java` (`generar()`)
- Modify: `android/app/src/main/java/com/running/app/grabacion/GuiaSesion.java`
- Test: `android/app/src/test/java/com/running/app/grabacion/GuiaYAvisosTest.java`
- Modify: `README.md`

- [ ] **Step 1:** `GuiaYAvisosTest.lasSuavesSeGrabanPorKm`: una sesión `FUNDACION` de 3 bloques y una `RECUPERACION` →
  `porBloques()` false; una `SERIES_CORTAS` → true.
- [ ] **Step 2:** `cd android && ./gradlew -q testDebugUnitTest` → FAIL.
- [ ] **Step 3:** `GuiaSesion`: `porBloques = pasos.size() > 1 && !Set.of("RECUPERACION", "FUNDACION", "LARGA").contains(tipo)`.
  `PlanPanel.generar`: `HistoriaVolumen.cuenta(registroRepo.listarEntre(inicio.minusWeeks(8), inicio), inicio,
  tablas.escalon().semanasSubida())` y pasarla a `GeneradorPlan.generar`. README: sección corta «Cómo progresa el
  volumen» (rampa, descargas, larga, pares de semanas, ajuste).
- [ ] **Step 4:** `mvn -q -o test` y `cd android && ./gradlew -q testDebugUnitTest assembleDebug` → PASS.
- [ ] **Step 5:** `git commit -m "feat: el plan usa lo corrido antes del ciclo; el celular graba las salidas suaves por km"`
- [ ] **Step 6 (a mano, Franco):** en Plan, generar un ciclo de prueba 5K nivel 1, 3 días, BASE 4 y mirar teoría por
  semana, la larga creciendo, la descarga y que no aparezcan avisos de balance; en Plantillas, la pestaña «Escalón».
