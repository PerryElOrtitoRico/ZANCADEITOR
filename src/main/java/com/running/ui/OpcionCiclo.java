package com.running.ui;

import com.running.service.calculo.Textos;
import com.running.service.datos.CicloRepo;

/** Un ciclo en una lista desplegable; {@code id} es null en la opción «Ciclo nuevo». */
record OpcionCiclo(Long id, String texto) {

    static OpcionCiclo nuevo() {
        return new OpcionCiclo(null, "Ciclo nuevo");
    }

    static OpcionCiclo de(CicloRepo.Resumen r) {
        return new OpcionCiclo(r.id(), Textos.ciclo(r.id(), r.distancia(), r.carrera()));
    }

    @Override
    public String toString() {
        return texto;
    }
}
