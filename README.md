# ZANCADEITOR

Programa de escritorio (Java, Swing) que genera planes de running para **5K, 10K, media maratón y maratón**. A partir de tu nivel, tus zonas de frecuencia cardíaca, los días por semana (de 2 a 7) y la duración del ciclo (hasta 24 semanas), arma semana por semana las salidas con sus bloques y el balance de intensidad. Después compara lo planificado con lo que corriste de verdad, que anotás desde el celular.

## Qué tiene

- **Corredor:** tus zonas de frecuencia cardíaca y tus marcas.
- **Plantillas:** las tablas del método (planes, factor de días, descansos, reparto, balance, recuperación y taper, calidad y menú de salidas). Son editables y tienen el botón **Restaurar valores originales**.
  - En **planes**, las columnas **Larga inicial** y **Larga máxima** son el nivel de la salida LARGA del domingo al empezar y en su máximo: la larga sube pareja entre los dos, baja dos niveles en las semanas de recuperación y los demás días se reparten el resto de la carga, también con pocos días por semana. Con los dos en 0 (5K y 10K nivel 1, como en el libro) el domingo recibe su parte de la carga.
  - La calidad del martes y del viernes sube de a un nivel por semana dentro de cada fase (el nivel que corresponde a los minutos del día es el tope) y baja uno en recuperación; el ajuste de balance la mueve como mucho dos niveles.
- **Macrociclo:** el calendario de ciclos.
- **Plan:** genera el ciclo, deja editar cada salida, exporta el **Plan en PDF** y el **Plan al celular**, e **Importar registro**.
- **Progreso:** cumplimiento, carga, balance (estimado) y evolución de marcas.

## Requisitos

- OpenJDK 21 y Maven 3.9.
- La librería `panel:sync-core:1.0.0-SNAPSHOT` en el Maven local (`~/.m2`): no está en ningún repositorio público, así que sin instalarla `mvn compile` falla con un error de `panel:sync-core` sin resolver. Vive en el repo `Panel` (`~/Escritorio/Hobbies/programacion/Proyectos/Panel`, rama `main`); desde esa carpeta:

  ```bash
  mvn -q -pl sync-core -am install -DskipTests
  ```
- Para la app del celular: el SDK de Android y un celular con depuración USB (ver más abajo).

## Compilar, ejecutar y testear

```bash
mvn package               # compila, corre los tests y arma target/running.jar
java -jar target/running.jar
mvn test                  # solo los tests
```

## Dónde guarda los datos

En `$XDG_DATA_HOME/running/` o, si no está definida, en `~/.local/share/running/`. La base es `running.db`.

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

1. En la PC, pestaña **Plan → Plan al celular**: guarda un `.json` (`running-plan-c<ciclo>.json`). Pasalo al celular.
2. En el celular, cargá el plan con **Planes → Cargar plan**, o abrí el archivo desde **Compartir** o **Abrir con**.
3. Salí a correr y exportá la actividad de **Mi Fitness** como `.tcx`. En la app, pestaña **Sesión**: tocá **Cargar archivo (TCX)** (no hace falta abrir antes la sesión) y elegí el archivo; la app propone la sesión del plan que corresponde. También podés cargar la salida con **Cargar a mano**. **Abrir sesión** sirve para ver los bloques de un día antes de salir. Un `.tcx` que llega por **Compartir** o **Abrir con** también lo reconoce la app.
   Si una salida quedó mal, tocala en la tabla **Sesiones anotadas**: podés **corregirla** (se actualiza la misma salida, no se crea otra) o **borrarla**. Una salida borrada deja de verse en la app pero viaja en el registro marcada como borrada, y la PC la elimina al importar (y avisa al panel, si está activo).
4. En la pestaña **Exportar**: **Compartir registro** o **Guardar en Descargas** (`running-registro-AAAA-MM-DD.json`). Pasá ese archivo a la PC.
5. En la PC, **Plan → Importar registro**, y mirá **Progreso**. Importar el mismo registro dos veces no duplica nada. Si el archivo se exportó antes que el último que importaste de ese ciclo, la PC pregunta antes de importarlo: un registro viejo volvería atrás las correcciones y haría reaparecer las salidas borradas después.

La fecha de cada salida cargada desde un TCX está en la hora local de la PC o del celular: el `Id` del TCX viene en UTC y se convierte al leerlo.

### El balance real es estimado

El TCX que exporta Mi Fitness trae solo el **resumen** de la actividad (una vuelta con tiempo, distancia, frecuencia cardíaca media, calorías y pasos), no el detalle punto a punto. Por eso el reparto real entre baja y alta intensidad no se puede medir: el programa lo **estima**, y en pantalla aparece siempre como «estimado».

### Instalar la app

Hace falta tener el SDK de Android, un archivo `android/local.properties` con la línea `sdk.dir=<ruta del SDK>` y el celular conectado con depuración USB activada:

```bash
cd android && ./gradlew test installDebug
```

## Panel (opcional)

Desde el menú **Panel → Conexión con el panel…** se configuran la dirección del panel, el token y el dispositivo (casilla **Enviar al panel**; botón **Probar conexión**). La configuración queda en `panel-cliente.properties`, dentro de la carpeta de datos. Con la conexión activa, **Importar registro** manda cada salida al panel como una sesión de running (esfuerzo, minutos y resumen con tipo, distancia y ritmo) y las mejores marcas como resultados de ritmo. Si no lo configurás, el programa funciona igual y no usa la red.
