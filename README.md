# ZANCADEITOR

Programa de escritorio (Java, Swing) que genera planes de running para **5K, 10K, media maratón y maratón** a partir de tus **ritmos de McMillan**. Vos elegís la fase (Base, Pico o Taper) y cuántas semanas (1 a 5): el plan son solo esas semanas, con las reglas de esa fase, y el programa arma cada semana como Día 1, Día 2… con la estructura de cada salida y el ritmo de cada bloque. Después compara lo planificado con lo que corriste de verdad, que anotás desde el celular.

## Qué tiene

La ventana usa la interfaz común de FrancOS (módulo `francos-ui` del PANEL): barra lateral con las secciones, barra de arriba con el botón verde **Traer del celular** y una píldora ámbar cuando hay registros esperando para llegar al Panel, y modo claro u oscuro según el sistema. Sin ciclos todavía, Progreso y Macrociclo explican qué muestran y llevan a Plan.

- **Corredor:** tus ritmos de McMillan (del PDF o corregidos a mano), el perfil de velocidad (Speedster o Endurance Monster), la FCU como dato opcional y tus marcas.
- **Plantillas:** las tablas del método, editables y con el botón **Restaurar valores originales**:
  - **Volumen:** km por semana = multiplicador × km de la distancia objetivo, por distancia, nivel y fase.
  - **Larga:** entre el 30 y el 35 % de la semana, con topes por distancia. Con 2 y 3 días la larga se lleva el aumento de volumen, con tope de 75' en 5K, 90' en 10K, 135' en media y 32 km en maratón (editable).
  - **Rodajes:** se llevan los km que dejan la calidad y la larga, y se achican o crecen cuando el balance cambia la calidad, para que la semana mantenga sus km.
  - **Balance:** tiempo suave por fase (Base 83-87 %, Pico 78-82 %, Taper 73-77 %).
  - **Calidad:** las salidas de calidad de cada fase (se alternan semana a semana; con 2 y 3 días se cuentan por pares de semanas).
  - **Zona → ritmo:** qué ritmo de McMillan corresponde a cada zona de las estructuras.
  - **Menú de salidas:** los 9 tipos de la hoja *Tipos* (solo lectura; se generan con `herramientas/tipos_a_json.py`).
- **Macrociclo:** el calendario de ciclos y el volumen por semana.
- **Plan:** genera la programación, deja editar cada salida, exporta el **Plan en PDF** y el **Plan al celular**, **Importar registro** y **Traer del celular** (botón verde de arriba).
- **Calzado:** tus zapatillas con los km que lleva cada una (ver más abajo).
- **Progreso:** cumplimiento en km, volumen, balance (estimado) y evolución de marcas.

## Calzado

En la sección **Calzado** de la PC cargás tus zapatillas: marca y modelo, los **usos** (tipos de salida en los que la ponés), los **km máximos** de vida y los **km previos** (lo que ya tenía antes de usarla acá). Los km se suman solos con las salidas que la tienen elegida; las del celular cuentan en la PC recién después de importar su registro (**Traer del celular** o **Importar registro**). Hasta entonces el celular las suma por su cuenta.

- **Foto:** buscá por marca y modelo (usa Bing Imágenes sin clave, así que puede dejar de andar) o usá **Pegar link…** o **Elegir archivo…**. Se guarda a 600 px como máximo en `~/.local/share/running/zapatillas/<id>.jpg` (o en `$XDG_DATA_HOME/running/zapatillas/`).
- **Jubilada:** pasa sola al llegar a los km máximos. Sigue pudiéndose elegir y sumando km, pero sin anillo ni porcentaje.
- **Orden:** las activas de más a menos gastada (km sobre máximo) y después las jubiladas.
- **Datos:** tabla `zapatilla` y columna `salida_hecha.zapatilla_id` en `running.db`.

El calzado viaja al celular con el plan (**Plan al celular** o el Panel); al guardar o borrar una zapatilla se reenvía solo al Panel, **solo si el Panel está activo** y siempre con el plan del ciclo más reciente (no el que tengas abierto en Plan). Si todavía no hay ningún plan, la barra de estado lo avisa.

En la PC, **Ver lo hecho…** de una salida del plan muestra con qué zapatilla se hizo (solo lectura: se elige en el celular).

En el celular se elige la zapatilla al grabar (sesión o salida libre) y en **Cargar salida**. Viene preseleccionada según el uso: Base (Fundación, Recuperación), Intervalos (Series cortas y largas), Umbral (Tempo, Final rápido, Crucero), Tiradas largas (Larga, Larga final rápido) y Carrera. En una salida libre propone la última usada; siempre queda **Sin zapatilla**. La pestaña **Calzado** muestra las mismas tarjetas.

## Ritmos de McMillan

1. En [mcmillanrunning.com](https://www.mcmillanrunning.com) calculá tus ritmos desde una marca reciente y guardalos (dashboard → saved).
2. Abrí el cálculo guardado y guardalo como PDF desde el navegador (Imprimir → Guardar como PDF).
3. En **Corredor → Cargar PDF de McMillan…** elegí ese PDF. El programa lee los ritmos, revisa que tengan sentido y los guarda.

Los ritmos de entrenamiento salen de tu marca actual; el objetivo queda como dato. Después de cada carrera conviene cargar un PDF nuevo: el plan avisa si los ritmos tienen más de 8 semanas.

## Programación

- En **Plan** elegís distancia, nivel, días por semana, el lunes de inicio, la fase y las semanas.
- Cada semana trae Día 1…N, sin día de la semana fijo: se hacen en orden, cuando puedas. Orden sugerido: calidad, rodaje, calidad (con 4 días o más)…, la larga al final.
- El plan son solo esas semanas de esa fase, desde el lunes de inicio. No agrega otras fases ni hay fecha de carrera.
- Al cargar una salida en el celular, se asigna sola al primer día pendiente de su semana.

### El plan se adapta

Al traer o importar el registro del celular (y al abrir la sección **Plan**), la PC mira la última semana terminada y, si hace falta, propone ajustar el volumen de la siguiente con **Aplicar** o **Dejar igual**:

- **Hiciste poco** (menos del 80 % de los km) o **terminaste o llegaste cansado/destruido** en 2 sesiones o más: la semana siguiente repite el escalón de la que no salió y el resto de la rampa se corre una semana (por ejemplo 17 · 18,5 · 20 pasa a 17 · 17 · 18,5); las descargas de esa fase cuya semana anterior cambió bajan en la misma proporción.
- Si la semana siguiente es de descarga o taper, o si te quedó corta, no se propone nada: la rampa ya sube sola.

Solo cambian de nivel los rodajes y la larga que todavía no hiciste; la calidad queda igual. Cada semana se propone una sola vez (cerrar el aviso sin elegir la vuelve a proponer). Al aplicar, si el Panel está activo, el plan nuevo queda en el buzón y el celular lo baja solo.

### Cómo progresa el volumen

El volumen sube en escalones (reglas editables en Plantillas, pestaña «Escalón»):

- **Rampa 3+1**: 3 semanas que suben y una de descarga. La primera semana del ciclo arranca al **85 %** del volumen de la tabla; cada semana sube como mucho un **10 %** sobre la anterior hasta llegar al 100 % (también al pasar al PICO); la descarga baja al **80 %** de la semana anterior y no sube la calidad.
- **La cuenta sale de lo que corriste**: al generar, el plan mira las 8 semanas anteriores al lunes de inicio (lo registrado). Eso decide dónde cae la descarga (si ya venías de 3 semanas subiendo, la semana 1 es de descarga) y desde qué km baja; la rampa igual arranca al 85 %.
- **Con 2 y 3 días** las calidades se reparten por **pares de semanas** según el balance, y el aumento de volumen se lo lleva la **larga** (con los topes de la pestaña Larga). Si con esos topes una semana queda más de un 10 % debajo de la teoría, el plan avisa.
- **El ajuste semanal** (sección anterior) repite el escalón y corre la rampa en vez de multiplicar el volumen.

```mermaid
flowchart LR
    H[Salidas de las 8 semanas previas] --> C[Cuenta inicial]
    C --> R[Rampa 3+1: 85 % ... descarga 80 %]
    R --> P[Plan: larga y pares de semanas con 2-3 días]
```

## Perfiles

Si corren varias personas con la misma PC, cada una tiene su perfil. Al abrir el programa: con un solo perfil entra directo; con varios aparece la lista y **+ Nuevo perfil…** (el nuevo arranca sin datos ni plan). El menú **Perfil → Cambiar de perfil…** vuelve a la lista y **Renombrar perfil…** cambia el nombre. El título de la ventana dice «ZANCADEITOR — <nombre>». Como con un solo perfil el programa abre directo, el segundo se crea desde **Perfil → Cambiar de perfil… → + Nuevo perfil…**; una base nueva arranca con el perfil «Franco».

- **Es de cada perfil:** los datos del corredor, las marcas, los ciclos y planes, las salidas hechas, las anotaciones y el calzado.
- **Es compartido:** la plantilla y sus tablas.
- **Panel:** solo lo usa el primer perfil. Los demás exportan **Plan al celular** como archivo e importan el registro del celular desde un archivo (**Traer del celular** lo avisa).
- **Registros cruzados:** un registro de otro perfil no se importa y el aviso dice de qué perfil es. Las salidas que ya están en otro perfil no se pisan.
- **Primera vez:** los datos que ya tenías pasan a ser el perfil «Franco», y antes se guarda una copia `running.db.antes-de-perfiles-<fecha>` al lado de `running.db`.
- Los perfiles se pueden renombrar, no borrar.

## Requisitos

- OpenJDK 21 y Maven 3.9.
- La librería `panel:sync-core:1.0.0-SNAPSHOT` en el Maven local (`~/.m2`): no está en ningún repositorio público, así que sin instalarla `mvn compile` falla con un error de `panel:sync-core` sin resolver. Vive en el repo `Panel` (`~/Escritorio/Hobbies/programacion/Proyectos/FrancOS/PANEL`, rama `main`); desde esa carpeta:

  ```bash
  mvn -q -pl sync-core -am install -DskipTests
  ```
- También `panel:francos-ui:1.0.0-SNAPSHOT` (el tema común de FrancOS; trae FlatLaf y la letra Inter). Mientras no esté en `main`, vive en la rama `feature/interfaz-francos` del PANEL; desde esa carpeta y esa rama: `mvn -q -pl francos-ui -am install -DskipTests`.
- Para la app del celular: el SDK de Android y un celular con depuración USB (ver más abajo).

## Compilar, ejecutar y testear

```bash
mvn package               # compila, corre los tests y arma target/running.jar
java -jar target/running.jar
mvn test                  # solo los tests
```

## Dónde guarda los datos

En `$XDG_DATA_HOME/running/` o, si no está definida, en `~/.local/share/running/`. La base es `running.db`, con los datos de todos los perfiles (ver [Perfiles](#perfiles)).

Al abrir por primera vez una base del motor viejo (zonas de FC y ciclo automático), el programa la copia a `running.db.antes-ritmo` y después borra los ciclos viejos y las plantillas editadas. Las salidas hechas y las marcas se conservan.

## Circuito con el celular

La app del celular (código en [`android/`](android/)) es una app nativa de Android (`com.running.app`). Se instala desde la PC por cable: no usa Play Store, servicios de Google ni internet.

```mermaid
flowchart LR
    A[PC: Plan al celular] -->|running-plan.json| B[Celular: Planes, Cargar plan]
    C[Mi Fitness: exporta .tcx] --> D[Celular: Sesión, Cargar archivo TCX]
    B --> D
    D --> E[Celular: Exportar, Compartir registro]
    E -->|.json| F[PC: Plan, Importar registro]
    F --> G[PC: Progreso]
    F -.->|opcional| H[Panel]
```

1. En la PC, sección **Plan → Plan al celular**: guarda un `.json` (`running-plan-c<ciclo>.json`). Pasalo al celular.
2. En el celular, cargá el plan con **Planes → Cargar plan**, o abrí el archivo desde **Compartir** o **Abrir con**.
3. Salí a correr y exportá la actividad de **Mi Fitness** como `.tcx`. En la app, sección **Sesión** (barra de abajo): tocá **Cargar archivo (TCX)** (no hace falta abrir antes la sesión) y elegí el archivo; la app propone el primer día pendiente de esa semana. También podés cargar la salida con **Cargar a mano**. **Abrir sesión** sirve para ver los bloques de un día antes de salir. Un `.tcx` que llega por **Compartir** o **Abrir con** también lo reconoce la app.
   Si una salida quedó mal, tocala en la tabla **Sesiones anotadas**: podés **corregirla** (se actualiza la misma salida, no se crea otra) o **borrarla**. Una salida borrada deja de verse en la app pero viaja en el registro marcada como borrada, y la PC la elimina al importar (y avisa al panel, si está activo).
4. En la sección **Exportar**: **Compartir registro** o **Guardar en Descargas** (`running-registro-AAAA-MM-DD.json`). Pasá ese archivo a la PC.
5. En la PC, **Plan → Importar registro**, y mirá **Progreso**. Importar el mismo registro dos veces no duplica nada. Si el archivo se exportó antes que el último que importaste de ese ciclo, la PC pregunta antes de importarlo: un registro viejo volvería atrás las correcciones y haría reaparecer las salidas borradas después.

La fecha de cada salida cargada desde un TCX está en la hora local de la PC o del celular: el `Id` del TCX viene en UTC y se convierte al leerlo.

### Grabar la salida con el celular

La app graba la salida sola, sin RunnerUp ni Mi Fitness: GPS del celular (sin servicios de Google), con la pantalla apagada.

- **Abrir sesión → Grabar esta sesión**: graba con la guía de esa sesión. **Inicio → Grabar salida libre**: sin guía.
- La primera vez pide la ubicación precisa, las notificaciones y (si hay banda) el Bluetooth, y ofrece sacar la app del ahorro de batería: conviene hacerlo, si no Android puede cortar la grabación.
- Esperá «GPS listo» y tocá **Empezar**. La pantalla muestra tiempo, distancia, ritmo actual (últimos 30 s), de la vuelta y medio, la FC y el bloque que toca. **Pausa/Seguir** a mano y **Terminar**, que abre **Cargar salida** con la sesión elegida, igual que un TCX.
- Las vueltas: si la sesión tiene bloques (intervalos, tempo, incrementos), una por cada repetición y cada pausa de la guía (las pausas quedan como descanso); en la larga, las salidas de un solo bloque y las libres, una por km. El TCX completo (con el recorrido) queda **solo en el celular**; a la PC y al Panel va lo de siempre: resumen y vueltas.
- **Avisos de voz** (Exportar → Avisos de voz al grabar): cada cuántos km y/o minutos, qué datos dice (tiempo, distancia, ritmos, velocidad, FC) y si dice cada bloque de la sesión. Mientras habla baja la música.
- **Ver detalle** de una salida grabada: **Ver recorrido** (mapa de OpenStreetMap, necesita internet la primera vez que se ve cada zona) y **Compartir TCX**.
- **Banda de FC** (Exportar → Banda de FC): cualquier banda de pecho Bluetooth con el estándar de FC. Se busca una vez y al grabar se conecta sola.
- Si Android cierra la app a mitad, lo grabado no se pierde: al volver a Inicio ofrece **Seguir grabando**, **Terminar y cargar** o **Descartar**.

La carpeta de RunnerUp y su aviso siguen funcionando, por si querés usar las dos un tiempo.

### El balance real es estimado

El TCX que exporta Mi Fitness trae solo el **resumen** de la actividad (una vuelta con tiempo, distancia, frecuencia cardíaca media, calorías y pasos), no el detalle punto a punto. Por eso el reparto real entre tiempo suave e intenso no se puede medir: el programa lo **estima** con el balance planificado del día vinculado, y en pantalla aparece siempre como «estimado».

### Instalar la app

Hace falta tener el SDK de Android, un archivo `android/local.properties` con la línea `sdk.dir=<ruta del SDK>` y el celular conectado con depuración USB activada:

```bash
cd android && ./gradlew test installDebug
```

## Panel (opcional)

Desde el menú **Panel → Conexión con el panel…** se configuran la dirección del panel, el token y el dispositivo (casilla **Enviar al panel**; botón **Probar conexión**). La configuración queda en `panel-cliente.properties`, dentro de la carpeta de datos. Con la conexión activa, **Importar registro** manda cada salida al panel como una sesión de running (esfuerzo, minutos y resumen con tipo, distancia y ritmo) y las mejores marcas como resultados de ritmo. Si no lo configurás, el programa funciona igual y no usa la red.
