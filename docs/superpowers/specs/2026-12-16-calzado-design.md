# Calzado: zapatillas con vida útil en km

Fecha: 2026-12-16 · Rama: `feature/calzado`

## Para qué

Franco no sabe cuántos km le quedan a cada zapatilla. No están gastadas del todo, pero no lleva la cuenta. Quiere cargar sus zapatillas una vez y elegir en cada salida cuál usó. El programa suma los km y muestra cuánto lleva cada una contra su máximo.

## Cómo se ve (boceto de Franco)

Una tarjeta por zapatilla:

- foto de la zapatilla;
- **marca y modelo** («Adidas Falcon 5») y, al lado, **para qué la usa** («Tiradas largas»);
- **km hechos / km máximos** («391/500 km»);
- un **anillo con el porcentaje** de vida gastada (78 %).

El boceto es una idea rápida hecha en Canva: la tarjeta sigue el estilo de cada app (PC y celular) y no hace falta copiarlo al detalle.

## Objetivos

1. **Alta en la PC:** sección nueva **«Calzado»** en la barra lateral. Para cada zapatilla se cargan:
   - marca y modelo;
   - uno o **varios usos**;
   - km máximos (los elige Franco);
   - km previos (lo que ya tenía antes de empezar a contar; *mi decisión*, ver abajo).

   Las zapatillas se pueden editar.
2. **Foto automática:** al cargar marca y modelo, el programa **busca imágenes en internet** y muestra varias para que Franco elija la correcta. Si no encuentra nada o no hay internet, se puede pegar un link o elegir un archivo.
3. **Elegir la zapatilla en el celular** en dos momentos:
   - al entrar a grabar, tanto en «Grabar esta sesión» como en «Grabar salida libre»;
   - al terminar, en «Cargar salida», que también es la pantalla para corregir una salida ya anotada.
4. **Preselección por uso:** al grabar una sesión del plan, el celular deja elegida de entrada la zapatilla cuyo uso corresponde al tipo de sesión. Por ejemplo, para una larga deja la de «Tiradas largas». Franco la cambia solo si usó otra.
5. **Cuenta de km:**
   - km hechos = km previos + suma de las salidas registradas con esa zapatilla;
   - cuentan las del plan y las extra, de cualquier ciclo, y no cuentan las borradas;
   - porcentaje = km hechos / km máximos.
6. **Las tarjetas también en el celular**, con la misma información que en la PC.
7. **Jubilación automática:** cuando los km hechos llegan a los km máximos, la zapatilla pasa a jubilada.
   - **Sigue apareciendo para elegir** y sigue sumando km.
   - Su tarjeta **pierde el anillo y el porcentaje**: queda con foto, nombre, usos y «km hechos / km máximos» (por ejemplo «523/500 km»).

## No objetivos

- Que el celular dé de alta o edite zapatillas: eso se hace solo en la PC.
- Asignar zapatilla a las salidas cargadas antes de esta función: quedan sin zapatilla.
- Estadísticas por zapatilla, como ritmo medio o gráficos: solo la tarjeta.
- Mandar el calzado al Panel de FrancOS.

## Anti-objetivos (sería un fracaso aunque funcione)

- **Que la PC y el celular muestren números distintos** para la misma zapatilla después de sincronizar.
- **Que el celular tarde en reflejar una salida:** al guardar una salida con una zapatilla, su tarjeta tiene que sumar esos km al momento, sin esperar a la PC.
- **Que elegir la zapatilla agregue pasos para salir a correr:** la preselección tiene que acertar casi siempre y cambiarla tiene que ser un toque.
- **Que sin internet o con la búsqueda de fotos rota no se pueda dar de alta una zapatilla:** la foto nunca es obligatoria.

## Restricciones

- Java 21 + Swing/FlatLaf en la PC; app Android existente; JUnit 5.
- **Sin dependencias nuevas** sin preguntarle antes a Franco. Para pedir páginas alcanza `java.net.http.HttpClient`.
- Datos en la base existente (`~/.local/share/running/running.db`). Las fotos van en `~/.local/share/running/zapatillas/` (o bajo `$XDG_DATA_HOME`), nunca en el directorio actual. Guardado atómico, como el resto.
- La lógica va en `model`/`service`, con tests; la interfaz se prueba a mano.
- Compatibilidad hacia atrás:
  - Un registro viejo sin zapatilla se lee bien.
  - Un plan JSON viejo sin calzado se lee bien en el celular.
  - Un celular sin actualizar ignora los campos nuevos.
- Ningún token ni clave de API en el repo ni en los logs.

## Lo que decidió Franco

- Alta y edición en la PC, en una sección «Calzado».
- La foto se busca sola con marca y modelo.
- En el celular, la zapatilla se elige al entrar a grabar (sesión o salida libre) y al terminar.
- El celular muestra las mismas tarjetas.
- Los usos son a elección de Franco (intervalos, umbral, tirada larga, base, etc.) y una zapatilla puede tener varios. El porcentaje es la vida gastada, no un reparto entre usos.
- Los km máximos los pone él al cargarla.
- Al llegar al máximo se jubila sola. Jubilada se puede seguir eligiendo y sigue sumando, pero sin porcentaje.
- Preselección según el uso.

## Decisiones mías (Franco puede cambiarlas)

- **Km previos:** al dar de alta una zapatilla que ya venía usando, se cargan los km que tenía. Por defecto 0.
- **Lista de usos y a qué sesiones corresponden:**

  | Uso | Tipos de sesión |
  |---|---|
  | Base | Fundación, Recuperación |
  | Intervalos | Series cortas, Series largas |
  | Umbral | Tempo, Final rápido |
  | Umbral (además) | Crucero |
  | Tiradas largas | Larga, Larga con final rápido |
  | Carrera | Carrera |

  Los nombres exactos de `TipoSalida` los mapea el constructor; un tipo de sesión sin uso asignado cae en el desempate.
- **Desempate de la preselección:**
  - si varias zapatillas activas tienen el uso de la sesión, gana la última usada de ellas;
  - si ninguna lo tiene, o es salida libre, queda la última zapatilla usada;
  - las jubiladas nunca se preseleccionan, pero se pueden elegir a mano;
  - si no hay zapatillas cargadas, el selector no aparece.
- **Estado jubilada calculado, no guardado:** si Franco sube los km máximos por encima de los hechos, vuelve a activa.
- **Borrar una zapatilla:** se puede. Sus salidas quedan sin zapatilla; los km de las salidas no cambian.
- **«Sin zapatilla»** es una opción válida del selector.
- **Orden de las tarjetas:** primero las activas, de más gastada a menos; después las jubiladas.

- **La zapatilla de una salida se elige y se corrige solo en el celular.** La PC la muestra pero no la edita, así que ese dato viaja en un solo sentido y no hay conflictos.
- **Ids de zapatilla estables (UUID).** Si el celular tiene una salida con una zapatilla que la PC borró, la muestra como «sin zapatilla» y no la suma; la PC tampoco suma ids que no conoce.
- **La base que manda la PC se recalcula en cada envío.** Si Franco corrige algo en la PC, el celular puede quedar desfasado hasta la próxima sincronización, y es aceptable.
- **Los km de una salida son los `metros` registrados**, igual que en el resto del programa (0 si no tiene distancia).
- **Perfiles:** si se agregan varios perfiles (diseño aparte, en curso), cada perfil tiene sus propias zapatillas.

## Lo que queda para el constructor

- **Fuente de la búsqueda de fotos.** Sin claves de API pagas. Leer un buscador público sin su API puede ir contra sus condiciones de uso y romperse cuando cambie; preferir una fuente con acceso público permitido y avisarle a Franco cuál se eligió. Tiene que traer varias candidatas, con tiempo límite, y si falla vuelve al respaldo manual sin error feo. Hay que decir en el plan qué sitio se usa y el riesgo de que cambie.
- **Cómo viaja el calzado al celular.** La zapatilla elegida va en `SalidaRegistro` (campo nuevo opcional, compartido entre PC y celular por el paquete `com.running.registro`) y sube a la PC con el registro de siempre. La lista de zapatillas con sus fotos (achicadas) baja al celular por los caminos que ya existen: exportar el plan y el buzón del Panel. Elegir el mecanismo concreto (dentro del plan JSON o aparte) y cuándo se reenvía al cambiar una zapatilla.
- **Cómo cumplir el anti-objetivo de los números iguales.** El celular solo conoce el registro de su ciclo, así que la PC tiene que mandarle una base por zapatilla que no se cuente dos veces con lo que el celular ya tiene.
- Dónde va la columna nueva en `salida_hecha` y la tabla de zapatillas.
- Diseño visual de la tarjeta y del selector en cada app, con el estilo existente.
