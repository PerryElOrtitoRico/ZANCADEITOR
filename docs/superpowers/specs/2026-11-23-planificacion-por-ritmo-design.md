# ZANCADEITOR: planificación por ritmo y por bloques

Fecha: 2026-11-23 · Estado: borrador para aprobar

Marcas: **(Franco)** lo decidió el usuario; **(Claude)** es una decisión del diseñador que se puede cambiar.

## Por qué

El plan que arma hoy el programa es malo y Franco no lo sigue. Con un 5K de nivel 3 generó largas de 90 a 135 min, la más larga dos días antes de la carrera, dos calidades por semana sin ningún rodaje suave y una semana de taper sin salir a correr. Las causas están en el motor:

- El 5K no tiene larga propia y `GeneradorPlan.absorberExcedente` tira al domingo todos los minutos que sobran.
- Todo se prescribe por zonas de frecuencia cardíaca desde la FCU, y el reloj de Franco no es preciso.
- El ciclo exige base + pico + taper completos (mínimo 7 semanas en un 5K nivel 3) y lo cuenta solo.
- Fija días concretos (martes y viernes calidad, domingo larga) que Franco nunca sigue.

La idea nueva: **los ritmos salen de McMillan**, **el menú de salidas sale de la planilla de Franco**, **Franco arma la llegada a la carrera bloque por bloque** y **el plan dice Día 1, Día 2… en vez de fechas**.

## Objetivos

1. Leer el PDF guardado de la calculadora de McMillan y sacar de ahí todos los ritmos de entrenamiento. **(Franco)**
2. Prescribir cada salida con ritmos (rango en min/km), no con FC. **(Franco)**
3. Usar como menú los 9 tipos de la hoja *Tipos* de la planilla `Ritmos`. **(Franco)**
4. Armar la programación con bloques elegidos a mano: fase + duración. **(Franco)**
5. Calcular el volumen semanal con multiplicadores de la distancia de la carrera, por nivel y fase. **(Franco)**
6. Semanas con días numerados, sin día de la semana fijo. **(Franco)**

## Fuera de alcance

- Que el programa lea la fecha de carrera del PDF: la carga Franco en el programa. **(Franco)**
- Rampa de entrada desde el volumen actual: la primera semana arranca en el volumen de la fase; si Franco para, hace 2–3 semanas por su cuenta antes de usar la programación. **(Franco)**
- Descargar el PDF desde la web de McMillan o conectarse a su cuenta. **(Claude)**
- Corregir solo el plan según el cumplimiento. **(Claude)**

## Que sería un fracaso

- Volver a generar una larga desproporcionada o una larga en los días previos a la carrera.
- Perder salidas hechas al pasar al motor nuevo.
- Que un PDF de McMillan mal leído genere un plan con ritmos absurdos sin avisar.
- Que la FC vuelva a ser obligatoria para algo.

## 1. Ritmos desde McMillan

### Entrada
El PDF que se guarda desde el navegador en *mcmillanrunning.com → dashboard → saved* (ejemplo: `~/Documentos/McMillan Training Pace Calculator.pdf`; copiarlo a los recursos de test). Tiene capa de texto (`pdftotext` lo lee entero).

Se lee: **(Franco)**
- Marca de origen (`FROM 5 km · 29:41`) y objetivo (`GOAL 5 km · 22:00`), solo como dato.
- *Specialty Paces*: Goal, Threshold (vLT), Critical Velocity (CV), VO₂ Max.
- *Endurance Paces*: Recovery Jogs, Long Runs, Easy Runs (rango).
- *Stamina Paces*: Bakken/Norwegian, Steady-State, Tempo Runs, Tempo Intervals, Cruise Intervals (rango).
- *Speed Paces* y *Sprint Paces*, perfiles **Endurance Monster** y **Speedster**: rango de ritmo por distancia (400–1600 m y 100–600 m).
- *Race Times* (actual y objetivo), como dato.

Los ritmos de entrenamiento son los de la **marca actual**, como los calcula McMillan; el ritmo objetivo queda como dato. **(Claude)**

### Dónde se carga
Pestaña **Corredor**: botón «Cargar PDF de McMillan…». Muestra lo leído en una tabla para revisarlo y guardarlo. Cada ritmo se puede corregir a mano en esa tabla. Se guarda la fecha de carga; si tiene más de 8 semanas, el programa avisa al generar. **(Claude)**

**Para generar hace falta la tabla de ritmos completa**, salga del PDF o tipeada a mano en esa misma tabla. Sin ritmos no se genera (mensaje: «cargá el PDF de McMillan o tus ritmos en Corredor»). Los ritmos por zona de hoy (`Corredor.ritmosSegKm`, `perfil.ritmos_json`) desaparecen y se reemplazan por esta tabla. **(Claude)**

Si el PDF no se puede leer (otro formato, falta una sección obligatoria), mensaje claro de qué falta y no se guarda nada a medias. Obligatorias: Recovery, Easy, Long, Tempo Runs, Cruise Intervals y las distancias 400, 1000 y 1200 m del perfil elegido. **(Claude)**

Validación de cordura: cada rango min ≤ max, entre 2:30 y 12:00 min/km, y en orden Recovery > Easy/Long > Tempo > Cruise > 1000 m > 400 m (más lento a más rápido); si no, aviso y no se guarda. **(Claude)**

### Perfil de velocidad
En Corredor se elige **Speedster** o **Endurance Monster**; Franco es **Speedster** (valor por defecto). **(Franco)**

### Correspondencia zona → ritmo (aprobada por Franco)
Las estructuras de la hoja *Tipos* siguen escritas en Z1–Z5; cada zona se traduce a un ritmo de McMillan:

| Zona | Ritmo McMillan | Excepción |
|---|---|---|
| Z1 | Recovery Jogs | |
| Z2 | Easy Runs | en Tirada larga y Tirada larga con final rápido: Long Runs |
| Z3 | Tempo Runs | en Intervalos de crucero: Cruise Intervals |
| Z4 | Speed (perfil elegido) 1000–1200 m | rango = unión de los dos rangos **(Claude)** |
| Z5 | Speed (perfil elegido) 400 m | |

La tabla de correspondencia es editable en Plantillas. **(Claude)**

Para pasar km ↔ minutos se usa el **punto medio** del rango. **(Claude)**

## 2. Menú de salidas: la hoja *Tipos*

Fuente: planilla `~/Documentos/Ritmos` (ODS), hoja *Tipos*. Se pasa una vez a `tablas-originales.json` (no se lee la planilla en tiempo de ejecución). **(Claude)**

Quedan 9 tipos, con los niveles y estructuras de la hoja tal cual: **(Franco)**

| Tipo en la hoja | Enum actual | Niveles | Unidad |
|---|---|---|---|
| Rodaje de recuperación | `RECUPERACION` | 9 (20–60 min) | min |
| Rodaje base | `FUNDACION` | 9 (20–60 min) | min |
| Tirada larga | `LARGA` | 15 (9,7–32,2 km) | km |
| Tirada larga con final rápido | `LARGA_FINAL_RAPIDO` | 6 (16,1–32,2 km) | km |
| Final rápido | `FINAL_RAPIDO` | 10 (25–65 min) | min |
| Tempo | `TEMPO` | 10 (35–65 min) | min |
| Intervalos de crucero | `CRUCERO` | 5 (52–92 min) | min |
| Intervalos cortos | `SERIES_CORTAS` | 8 (33–63 min) | min |
| Intervalos largos | `SERIES_LARGAS` | 10 (30–79 min) | min |

Se eliminan `FARTLEK`, `CUESTAS`, `SERIES_MIXTAS` y `LARGA_VELOCIDAD` del enum, las tablas, la UI, el PDF y la app. **(Franco)**

Las columnas BAJA/MODERADA/ALTA de la hoja no se copian: el balance se calcula desde los bloques. **(Claude)**

## 3. Programación por bloques

### Entradas (pestaña Plan)
- Distancia (5K, 10K, media, maratón), nivel (1–3), días por semana (2–7). **(Franco: siguen)**
- Fecha de la carrera, cargada a mano. **(Franco)**
- Lunes de inicio (por defecto, el próximo lunes). **(Claude)**
- Lista ordenada de bloques: cada uno es **fase (Base, Pico o Taper) + semanas (1 a 5)**. Se agregan, quitan y reordenan. Cualquier combinación vale, incluso sin pico o sin taper. **(Franco)**

Desaparece el mínimo de 7 semanas y el reparto automático de fases (`Ciclo.armar` y las semanas por fase de `planes`). **(Franco)**

Si la carrera cae fuera de la programación, aviso («la programación termina el … y la carrera es el …»), pero se genera igual. **(Claude)**

### Volumen semanal
`km de la semana = multiplicador(distancia, nivel, fase) × km de la carrera` (5 / 10 / 21,1 / 42,2). **(Franco)**

| Distancia | Nivel | Base | Pico | Taper |
|---|---|---|---|---|
| 5K y 10K | 1 | ×4 | ×3,5 | ×3 |
| 5K y 10K | 2 | ×4,5 | ×4 | ×3,5 |
| 5K y 10K | 3 | ×5 | ×4,5 | ×4 |
| Media | 1 | ×1,5 | ×2 | ×1 |
| Media | 2 | ×2 | ×2,5 | ×1,5 |
| Media | 3 | ×2,5 | ×3 | ×2 |
| Maratón | 1 | ×1 | ×1,25 | ×0,75 |
| Maratón | 2 | ×1,25 | ×1,5 | ×1 |
| Maratón | 3 | ×1,5 | ×2 | ×1,25 |

En 5K y 10K el pico tiene menos volumen que la base (sube la intensidad); en media y maratón más (largas más largas). Las dos cosas son intencionales. **(Franco)**

Los multiplicadores son editables en Plantillas. El volumen es el mismo todas las semanas de un bloque; lo que progresa dentro del bloque es el nivel de la calidad (sube de a uno por semana, como hoy). **(Claude)**

No hay semanas de recuperación automáticas: los bloques son cortos y Franco elige su secuencia. **(Claude)**

### La larga
- **30–35 % del volumen semanal** (en km). **(Franco)**
- Topes: media 2 h 15 min, maratón 32 km. **(Claude)**
- Se elige el nivel de `LARGA` (o `LARGA_FINAL_RAPIDO` cuando la fase lo pide) que cae dentro del 30–35 %; si ninguno cae, el más cercano por debajo del 35 %.
- Si ni el nivel 1 de `LARGA` (9,7 km) entra en el 35 % —pasa en 5K: 25 km → 8,75 km—, la larga es el `FUNDACION` más largo que entre (60 min ≈ 8,5 km). **(Claude)**
- La larga nunca recibe minutos sobrantes de otros días. **(Claude)**

### Calidad por fase (aprobada por Franco)

| Fase | 5K y 10K | Media y maratón |
|---|---|---|
| Base | Final rápido, Intervalos cortos | Final rápido, Tempo |
| Pico | Intervalos largos, Intervalos cortos, Tempo | Tempo, Crucero, Larga con final rápido (como larga) |
| Taper | Intervalos cortos (niveles bajos), Final rápido | Tempo (niveles bajos), Final rápido |

Con más de un tipo posible, se alternan semana a semana en el orden de la tabla. **(Claude)**

En el pico de media y maratón, la *Larga con final rápido* **es la larga, no una calidad**: la larga alterna semana a semana `LARGA` / `LARGA_FINAL_RAPIDO` (empieza por `LARGA`), y las calidades alternan Tempo / Crucero. **(Claude)**

**Nivel de la calidad:** manda la progresión. El tope es el nivel más cercano a los km que le tocan a ese día; cada bloque arranca a la mitad del tope y sube uno por semana sin pasarlo. Si el bloque anterior era de la misma fase y el mismo tipo, sigue desde donde quedó. En el taper, el nivel nunca pasa de la mitad del tope («niveles bajos»). La diferencia de km entre el nivel elegido y lo que le tocaba al día la absorben los **rodajes**, nunca la larga. **(Claude)**

Cuántas calidades por semana: 1 con 2–3 días; 2 con 4 o más días, salvo que el balance de la fase no lo permita (en ese caso 1). **(Claude)**

### Balance suave/intenso
Por tiempo; suave = Z1–Z2, intenso = Z3–Z5 (misma regla de bloques repetidos que hoy, `MenuSalidas.aporteBaja`). **(Franco: rangos)**

| Fase | Objetivo | Rango aceptado |
|---|---|---|
| Base | 85/15 | 83–87 % suave |
| Pico | 80/20 | 78–82 % suave |
| Taper | 75/25 | 73–77 % suave |

Si una semana sale del rango, se ajustan los niveles de la calidad (como `ajustarBalance` hoy) y, si no alcanza, aviso. Editable en Plantillas.

### Reparto de la semana
Volumen − larga = km para los demás días, repartidos entre calidad(es) y rodajes (`FUNDACION`; `RECUPERACION` si un día queda por debajo de 30 min). Se elige el nivel más cercano de cada tipo. «Teoría» es el volumen de la regla y «Planilla» la suma real de los niveles elegidos, ambos en **km**. **Teoría, Planilla y Hecho pasan a km en todo el programa**: tabla del plan, Progreso, calendario anual, PDF y app (lo hecho sale de los metros del `.tcx`). Los minutos quedan como dato estimado de cada sesión. **(Claude)**

## 4. Días numerados

- Cada semana conserva su lunes (para carrera, calendario, panel y progreso) pero sus sesiones son **Día 1, Día 2 … Día N** (N = días por semana), sin día de la semana. **(Franco)**
- Orden sugerido: calidad, rodaje, calidad (si hay), rodaje…, **larga al final**. Consejo fijo en el plan: «dejá al menos un día entre la calidad y la larga». **(Claude)**
- **Semana de la carrera:** la semana que contiene la fecha de la carrera **reemplaza** a la semana del bloque que caía ahí: no usa el multiplicador. La carrera conserva su fecha. Antes van como mucho `min(2, días por semana − 1)` días cortos y suaves (`RECUPERACION` 20–25 min, con 4–6 aceleraciones como nota), numerados Día 1 y Día 2, nunca una larga ni calidad dura; después de la carrera, nada. Se marca «el día anterior: 20 min suaves o nada». **(Claude)**
- Si la carrera cae a mitad de la programación, las semanas posteriores **se cortan** con aviso. **(Claude)**
- **Última larga:** se cuenta en el peor caso, la larga hecha el domingo de su semana. Una semana cuyo domingo queda a menos de 8 días de la carrera (5K, 10K) o a menos de 14 (media, maratón) no lleva larga: su larga pasa a rodaje (`FUNDACION` del mismo tiempo, tope 60 min). **(Claude)**

## 5. Salidas hechas y la app

- **Vincular:** al cargar un `.tcx`, se asigna solo al **primer día pendiente** de la semana de la fecha de la actividad; se puede cambiar a otro día de esa semana o marcar como salida extra. Reemplaza el criterio actual por fecha en `Vinculador` (PC y app). **(Franco)**
- **Archivo de plan** (`running-plan`): pasa a versión 2. Cada sesión lleva semana, número de día, tipo, nivel, km y minutos estimados, y cada bloque su rango de ritmo (s/km mín. y máx.) y, en repeticiones por distancia, el parcial. La carrera lleva su fecha. Las zonas de FC van solo si hay FCU. La app solo necesita leer la versión 2. **(Claude)**
- La app muestra «Semana 3 · Día 2 · Rodaje base 5 · 40 min» y los ritmos de cada bloque.

## 6. Frecuencia cardíaca

Opcional: la FCU deja de ser obligatoria para generar. Si está cargada, se muestran las zonas de FC como dato (pestaña Corredor, PDF, análisis del `.tcx`), pero nunca deciden el plan. **(Franco)**

## 7. Datos existentes

Franco empieza de cero con el motor nuevo. **(Franco)**
- Antes de migrar, copiar `running.db` a `running.db.antes-ritmo` en la misma carpeta. **(Claude)**
- Se borran los ciclos viejos y sus semanas, salidas planificadas, bloques y anotaciones de sesión. **(Claude)**
- Las salidas hechas (`salida_hecha`) y las marcas se **conservan** con `ciclo_id` nulo: alimentan las marcas de ritmo y el panel. **(Claude)**
- Las plantillas editadas se descartan (cambian de forma); quedan las nuevas originales. **(Claude)**

## 8. Lo que queda igual

Teoría / Planilla / Hecho, Progreso, calendario anual, PDF del plan (adaptado a ritmos y días), conexión con el panel (`sync-core`), envío al celular por archivo, lector de `.tcx`, escala «cómo terminé» 1–5.

## 9. Plantillas (editables, con «Restaurar originales»)

Menú de 9 tipos · correspondencia zona → ritmo · multiplicadores por distancia, nivel y fase · % y topes de la larga · rangos de balance · calidad por fase. `ValidadorTablas` valida todo eso. Desaparecen `planes` (semanas por fase y cargas), `factorDias`, `descansos`, `repartoDias`, `factorRecuperacion`, `taper1`, `taper2`.

## 10. Para el constructor

- Biblioteca para leer el PDF: OpenPDF ya está en el proyecto (`PdfTextExtractor`); si no lee bien el PDF de ejemplo, Apache PDFBox. Se decide con un test sobre el PDF real.
- Detalle del reparto de km entre días y del ajuste de balance.
- Diseño de la UI de bloques en la pestaña Plan.
- Migración del esquema SQLite.
- Tests: lector de McMillan con el PDF real; regla de volumen y larga para las 4 distancias; balance por fase; semana de carrera; última larga; vinculación al primer día pendiente; validación de ritmos.

## Datos de referencia (PDF de ejemplo, Speedster)

Recovery 7:18–7:51 · Easy 6:43–7:11 · Long 6:44–7:29 · Tempo 6:02–6:14 · Cruise 5:52–6:02 · 400 m 5:02–5:21 · 1000 m 5:23–5:38 · 1200 m 5:26–5:37 → Z4 5:23–5:38.

La hoja *Rtimos* de la planilla tiene dos errores de tipeo frente al PDF (Easy 6:44 en vez de 6:43 y `5_08` en sprint de 300 m); la fuente es el PDF.
