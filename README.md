# RUNNING

Programa en Java que genera planes de running para 5K, 10K, media maratón y maratón.

Estado: en construcción (modelo de zonas de frecuencia cardíaca).

## Requisitos
- OpenJDK 21 y Maven 3.9

## Compilar y testear
```
mvn package
mvn test
```

## Datos
Se guardan en `$XDG_DATA_HOME/running/` o, si no está definida, en `~/.local/share/running/` (`running.db`).
