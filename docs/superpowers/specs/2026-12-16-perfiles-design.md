# Perfiles en ZANCADEITOR — diseño

## Para qué

Franco quiere programar el entrenamiento de otra persona con el mismo programa, igual que en PESEITOR: varios «usuarios», cada uno con sus datos, y él elige con cuál trabaja. No importa quién es la otra persona.

## Qué decidió Franco

- **Como en PESEITOR.** Al abrir el programa se elige el perfil. Si hay uno solo, entra directo; si no hay ninguno, pide un nombre; si hay varios, muestra la lista más «+ Nuevo perfil…».
- **Cambiar de perfil en cualquier momento**, con el programa abierto (en PESEITOR es el menú «Perfil → Cambiar de perfil…», que cierra la ventana y abre otra con el perfil elegido).
- **Solo el primer perfil usa el Panel.** Los demás no suben nada al Panel ni lo leen.
- **El plan del otro perfil va al celular a mano:** se exporta desde la PC con «Plan al celular» como archivo y se abre en el celular de esa persona.
- **Las salidas del otro perfil vuelven a mano:** esa persona manda el archivo del registro, Franco lo importa en la PC y queda guardado en su perfil.

## Objetivos

- Cada perfil tiene sus propios datos y no ve los de otro.
- Los datos que ya existen pasan, sin perder nada, a ser el primer perfil (el de Franco).
- Cambiar de perfil es rápido y siempre se sabe cuál está abierto.

## No objetivos

- Contraseñas o privacidad entre perfiles: es la PC de Franco.
- Cambios en la app del celular: cada persona usa su propio celular, con la app tal como está.
- Sincronizar perfiles que no sean el primero a través del Panel.

## Anti-objetivos (sería un fracaso aunque funcione)

- Que una salida, un ciclo o una zapatilla de un perfil aparezca o sume en otro.
- Que el perfil de otra persona suba algo al Panel o pise el plan del celular de Franco.
- Que la migración pierda o duplique datos de Franco.

## Qué es de cada perfil y qué es compartido

| De cada perfil | Compartido |
|---|---|
| Datos del corredor (FCU, ritmos de McMillan, perfil de velocidad) | Plantilla |
| Marcas | Tablas de cálculo |
| Ciclos, semanas, salidas del plan, ajustes de semana | |
| Salidas hechas, anotaciones de sesión, registros importados | |
| Calzado (zapatillas y sus fotos) | |

## Decisiones mías (el constructor puede revisarlas)

- **Nombre de la tabla.** La tabla `perfil` ya existe y guarda los datos del corredor (una sola fila, `id = 1`). La entidad nueva se llama `usuario` (id, nombre) para no chocar, aunque en la interfaz se diga «perfil» como en PESEITOR.
- **Primer perfil = id más bajo**, igual que en PESEITOR. Es el único que usa el Panel. Al migrar, se crea con el nombre «Franco» (se puede renombrar) y se le asignan todos los datos existentes.
- **Cómo se separa:** `usuario_id` en las tablas raíz (corredor, marca, ciclo, salida_hecha sin ciclo, anotación sin ciclo, zapatilla). Lo que cuelga de un ciclo hereda el perfil del ciclo. El constructor decide el detalle de cada tabla y cómo convertir las tablas de una sola fila (`perfil`, `CHECK (id = 1)`) a una fila por perfil.
- **Fotos del calzado:** se quedan en la misma carpeta, porque el nombre del archivo es el id (UUID) de la zapatilla y no puede chocar.
- **Importar un registro en el perfil equivocado:** el registro trae el id del ciclo. Si ese ciclo es de otro perfil, no se importa y se avisa con el nombre del perfil al que pertenece. Si es un ciclo que no existe, se mantiene lo que hace hoy.
- **Saber qué perfil está abierto:** el nombre del perfil va en el título de la ventana.
- **El Panel con otro perfil abierto:** todo lo que sube o baja del Panel queda apagado. El reenvío automático del calzado no hace nada, y «Plan al celular» solo exporta el archivo.
- **Copia antes de migrar:** antes de migrar la base se guarda una copia de `running.db`, como pide CLAUDE.md para no perder datos.

- **Claves.** Los ids de ciclo, salida del plan y zapatilla son únicos en toda la base. Las salidas hechas tienen id propio de cada celular, así que una misma carrera grabada por dos personas da dos ids. Por eso esas tablas conservan su clave y no hace falta reconstruirlas.
  - `marca` es la excepción: su clave es `km`, y dos perfiles pueden tener una marca en la misma distancia. Su clave pasa a ser `(usuario_id, km)`.
  - Si se intenta importar en un perfil una salida que ya existe en otro, se rechaza con aviso. Nunca se pisa.
- **Km del calzado.** Una zapatilla solo suma salidas de su mismo perfil. `kmHechos` e `idsContados` filtran por perfil.
- **Registro sin ciclo** (salidas libres): sus salidas van al perfil abierto.
- **Migración.** Es un paso más del arranque de `Database`, junto a los `agregarColumna`. Solo corre si todavía no existe la tabla `usuario`. La copia de `running.db` se hace en ese momento, una sola vez. `Migracion.VERSION` no se toca.
- **Sin borrar perfiles.** Renombrar sí, borrar no, así el primer perfil (el del Panel) nunca cambia.
- **Plantilla y tablas de cálculo** quedan intactas, de una sola fila. Solo `perfil` (los datos del corredor) pasa a tener una fila por usuario.

## Lo que queda para el constructor

- El esquema exacto y el orden de la migración.
- Cómo se pasa el perfil activo a los repos y a la interfaz: en PESEITOR hay un `Contexto` con la base, el perfil y el Panel, y conviene copiar ese patrón.
