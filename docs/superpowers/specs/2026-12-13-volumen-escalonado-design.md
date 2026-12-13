# Volumen escalonado y calidad por pares de semanas — diseño

Fecha: 2026-12-13 · Rama: `feature/volumen-escalonado` (sale de `feature/grabar-salidas`).

## Por qué

En el ciclo 3 (5K, nivel 1, 3 días, BASE de 4 semanas) las 4 semanas son prácticamente iguales: teoría de 20 km
todas las semanas, dos Fundación de 50' idénticas y la calidad estancada en Series cortas nivel 3 desde la semana 2.
Además el balance queda en 82,7 % suave, por debajo del 83 % de la BASE, y el plan avisa todas las semanas.

La causa está en el código: `GeneradorPlan.teoria(fase)` es `multiplicador × km de la carrera`, constante en toda la
fase; con 3 días en 5K/10K no hay larga (`sinLarga`); el tope de la calidad depende de los km por día, que no cambian.
La regla 6 de *80/20 Running* (ciclos escalonados: semanas que suben y una que baja) nunca se implementó.

Objetivo de Franco para la próxima BASE: que el ritmo con el que empezó el ciclo le cueste menos al terminarla. Lo que
más mueve eso es el tiempo suave, sobre todo la larga.

## Objetivos

1. El volumen semanal progresa dentro de la BASE con descargas periódicas, para cualquier cantidad de semanas y de
   bloques.
2. Las descargas no dependen solo del ciclo que se genera: el motor mira lo que Franco **realmente corrió** antes.
3. Con 2 o 3 días por semana, las calidades se reparten por pares de semanas según el balance de la fase.
4. Todo el aumento de volumen va a una salida larga, también con 2 o 3 días.
5. Una sola variable por vez: en la BASE sube el volumen y la calidad queda fija; en el PICO sube la calidad.
6. El ajuste semanal (`AjusteSemana`) trabaja sobre la rampa en vez de multiplicar el volumen.

## No objetivos

- Pasar el volumen de km a minutos (queda en km, como hoy).
- Cambiar los multiplicadores de la tabla o el balance por fase.
- Cambiar el TAPER más allá de lo dicho abajo.
- Cambiar la app de Android (el JSON del plan no cambia de forma; ver «Compatibilidad»).

## Anti-objetivos (sería un fracaso aunque funcione)

- Más de 3 semanas de subida seguidas, aunque sea al cruzar de un bloque a otro o de un ciclo al siguiente.
- Que en una misma fase suban a la vez volumen y calidad.
- Que el ajuste semanal apile una subida sobre la rampa (saltos de más de un escalón).
- Saltos de volumen de más de ~10 % entre semanas de subida consecutivas.

## Reglas decididas por Franco

### Techo y rampa (solo BASE)

- El multiplicador de la tabla (`multiplicadores[distancia][nivel].de(fase)`) pasa a ser el **techo** de la fase. La
  progresión entre ciclos sale de subir de nivel.
- En la BASE, la primera semana de subida corre al **85 % del techo** y las semanas de subida suben en pasos iguales
  hasta el **100 %** en la última semana de subida de la fase. Con una sola semana de subida, va al techo.
- **Ningún paso sube más de 10 %** respecto de la semana de subida anterior. Si la fase tiene pocas semanas de subida,
  no llega al techo (con 2 semanas de subida: 85 → 93,5 %). Lo decidió Franco: manda el 10 %, no el techo.
- **Descarga: 80 % de la semana anterior.**
- 85 % y 80 % son editables en Plantillas.

Ejemplos (BASE 5K nivel 1, techo 20 km, sin historia previa):

| Semanas de BASE | Volumen (km); **D** = descarga |
|---|---|
| 4 | 17 · 18,5 · 20 · **16** |
| 5 | 17 · 18 · 19 · **15,2** · 20 |
| 9 | 17 · 17,5 · 18 · **14,4** · 18,5 · 19 · 19,5 · **15,6** · 20 |

### Dónde caen las descargas

- Patrón: **3 semanas de subida y 1 de descarga** (el 3 es editable en Plantillas).
- La cuenta de semanas de subida seguidas **no se corta** al cambiar de bloque ni de fase: cuando llega a 3, la
  siguiente semana es de descarga aunque sea la primera de una fase nueva. Lo que se reinicia en cada fase es el nivel
  de volumen (la rampa), no la cuenta.
- Al generar un ciclo, la cuenta arranca de **lo que realmente corrió** antes de la semana de inicio (ver abajo).

### Clasificar las semanas reales

- Volumen de una semana real: suma de `metros` de `salida_hecha` de lunes a domingo, **incluidas las extra** (sin plan).
- **Descarga**: volumen ≤ 85 % de la semana más cargada desde la última descarga (o desde el último reinicio).
- **Subida**: cualquier otra semana con salidas.
- **Semana sin correr**: descanso; reinicia la cuenta (igual que una pausa entre ciclos).
- Se mira hacia atrás desde la semana anterior al lunes de inicio hasta la última descarga, semana vacía o falta de
  datos.

### PICO y TAPER

- **PICO**: el volumen va directo al techo, sin rampa; solo baja en las descargas (que caen según la cuenta). La
  calidad sube un nivel en cada semana de subida (como hoy, sin el tope por km/día que la frena) y baja uno o dos en la
  descarga.
- **TAPER**: sin rampa ni descargas; va en su techo (ya es una baja) y la calidad como hoy. Para la cuenta, cada
  semana de TAPER cuenta como descarga.

### Calidad en la BASE

- Fija en su nivel de arranque toda la fase (el que hoy saldría para la semana 1). En las descargas baja uno o dos
  niveles, lo que deje el balance en rango.
- El tipo sigue rotando según la tabla de calidades de la fase, como hoy.

### Calidades por pares de semanas (2 o 3 días)

- Con **2 o 3 días**, la calidad, el balance y el orden duro/fácil se calculan sobre **ventanas de 2 semanas**. Con
  4 días o más, todo sigue por semana.
- En cada ventana el motor elige **1 o 2 calidades**: la cantidad que deje el balance de la ventana dentro del rango
  de la fase (o lo más cerca posible). Con 2 días casi siempre va a dar 1; con 3 días, 1 en semanas de volumen bajo
  (arranque de la rampa, descargas) y 2 en las de volumen alto y en el PICO.
- El volumen sigue siendo semanal (rampa y descargas por semana).

### Larga

- Todo el aumento de volumen va a **una** salida suave por semana, que pasa a ser la larga (rol `LARGA`), también con
  2 o 3 días (se saca `sinLarga`).
- **Al cambiar de fase la larga conserva lo que alcanzó** (hasta su tope): si el volumen de la fase nueva es menor
  (en 5K nivel 1 el techo del PICO es 17,5 km contra 20 de la BASE), lo que baja sale de las otras salidas suaves.
  Lo decidió Franco: la larga es lo último que se recorta. Si las otras salidas quedaran por debajo de 20' (el mínimo
  del menú), la larga cede lo necesario.
- Referencia: el volumen de arranque de la fase (85 % del techo en BASE). La larga = la salida suave de esa semana de
  referencia + (volumen de la semana − volumen de referencia), hasta su tope; lo que no entra se reparte entre las
  otras salidas suaves.
- Con **2 o 3 días** no se aplica la fracción máxima de la larga (35 %); el límite es un **tope en minutos por
  distancia**: **5K 75'**, 10K 90', media 135' (ya existe), maratón 32 km (ya existe). Editables en Plantillas.
- Con 4 días o más sigue la regla actual (30–35 % y topes).
- El menú necesita salidas suaves de 65', 70' y 75' totales (hoy Fundación llega a 60' y la primera Larga ya son
  9,6 km, unos 68'): agregar a Fundación los niveles 10–12 (Z2 de 55', 60' y 65').

### Ajuste semanal (`AjusteSemana`)

- Destruido o pocas salidas: la semana siguiente **repite el escalón de la semana evaluada** (mismo volumen) en vez de
  subir; si ya tocaba descarga, queda descarga. Reemplaza al ×0,85 y al piso por lo hecho.
- **Al aceptarlo, la rampa se corre**: las semanas de subida que quedan en la fase siguen subiendo de a un escalón
  desde el repetido (con el mismo paso y el tope de 10 %), aunque la fase termine sin llegar al techo. Ejemplo: 17 ·
  18,5 · 20 con la semana 1 «destruido» queda 17 · 17 · 18,5. Lo decidió Franco. Por eso la propuesta ahora cambia
  todas las semanas que quedan de la fase, no solo la siguiente; la semana repetida cuenta como subida para la cuenta
  de descargas (decisión del builder).
- Semana corta: no se propone nada (la rampa ya sube). Se va el ×1,05.
- Sigue siendo una propuesta que se acepta en la PC y solo toca rodajes y larga, nunca la calidad.

## Decisiones del builder (Claude), marcadas para revisar

- **Bloques seguidos de la misma fase** (BASE 5 + BASE 4) forman una sola fase para la rampa: una rampa de 85 a 100 %
  a lo largo de las 9 semanas. La cuenta de descargas tampoco se corta.
- **Ventanas de 2 semanas**: se cuentan desde la primera semana de la fase. Si la fase tiene un número impar de
  semanas, la última es una ventana de una semana que elige 0 o 1 calidad según el balance.
- **Dónde va la calidad cuando hay 1 en la ventana**: en la segunda semana, último día de rol duro posible, sin quedar
  pegada a la larga (duro/fácil).
- **Semana anterior de una descarga**: la semana anterior del plan, aunque sea de otra fase; si la descarga es la
  semana 1 del ciclo, la última semana real antes del inicio (la que cerró la cuenta).
- **Dos calidades en una ventana**: una en cada semana, nunca en días seguidos ni pegada a la larga.
- **Techo de la calidad en el PICO**: sube un nivel por semana de subida mientras exista en el menú y el balance de la
  ventana quede en rango; si no, se queda. En la descarga baja los niveles (uno o dos) que dejen el balance en rango.
- **Referencia de la larga con ventanas**: la «salida suave» de referencia es el volumen suave medio de la semana de
  referencia (volumen − calidades de la ventana / 2) dividido entre sus salidas suaves; así la larga no depende de si
  la semana tiene calidad o no.
- **Grabación en el celular**: hoy `GuiaSesion.porBloques` graba por bloque toda sesión con más de un paso que no sea
  `LARGA`, y Fundación tiene 3 bloques (Z1 5' + Z2 + Z1 5'). Se cambia para que las salidas suaves (`RECUPERACION`,
  `FUNDACION`, `LARGA`) se graben por km y solo las de calidad por bloque, que es lo que Franco pidió.
- **Descarga de la larga y los rodajes**: en una descarga, la larga y los rodajes bajan en la misma proporción desde la
  semana anterior; la larga sigue siendo la salida suave más larga.
- **Topes de 10K y maratón/media** para 2–3 días: valores de partida, sin consultar.
- **Unidades**: todo en km, como hoy; la larga se busca por km con el tope en minutos chequeado con los ritmos.

## Lo que queda al builder

- Cómo reorganizar `GeneradorPlan` (hoy arma semana por semana; las ventanas de 2 semanas obligan a armar de a pares).
- Dónde guardar los parámetros nuevos (`Tablas`: arranque, descarga, semanas de subida, topes de larga por días) y su
  edición en `PlantillasPanel`; las plantillas ya guardadas en la base sin esos campos toman los valores originales.
- Cómo pasarle la historia real al generador (hoy `GeneradorPlan.generar` no lee la base): un parámetro con la cuenta
  inicial calculada por quien llama, en el paquete `service`.
- Mantener las demás reglas del balance (`ajustarBalance`, `cambiarTipoDeCalidad`, `probarRodajesVecinos`) mientras no
  contradigan lo de arriba.

## Compatibilidad

- `SemanaPlan.teoria` pasa a ser la teoría de esa semana (antes, la de la fase). PDF, Panel y análisis ya leen el
  valor por semana.
- El JSON del plan para el celular no cambia de forma; aparecen sesiones con rol `LARGA` y tipo `FUNDACION` o `LARGA`
  también con 2–3 días. La app del celular cambia solo en la regla de grabación (ver decisiones del builder).
- Los ciclos ya generados no cambian hasta regenerarlos.

## Cómo se prueba

- Tests de `GeneradorPlan` / clases nuevas: rampa con 1, 2, 4, 5 y 9 semanas; cuenta que cruza bloques y fases (BASE 5
  + BASE 4 nunca da 4 subidas seguidas); cuenta inicial desde historia real (semana vacía reinicia; descarga detectada
  por el 85 %); PICO al techo con calidad subiendo; TAPER sin rampa.
- 2 y 3 días: calidades por ventana dentro del rango de balance; con 3 días y volumen alto salen 2.
- Larga: crece solo con el aumento, respeta 75' en 5K, el excedente va a las otras salidas.
- `AjusteSemana`: destruido → repite el escalón; corta → sin propuesta.
- Caso real: regenerar el ciclo 3 (5K, nivel 1, 3 días, BASE 4) y ver 17 · 18,5 · 20 · 16 km, una larga que crece
  y sin avisos de balance.
