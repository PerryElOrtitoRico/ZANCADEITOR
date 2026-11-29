package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class NombresBuzonTest {

    @Test
    void nombres() {
        assertEquals("zancadeitor-registro-7", NombresBuzon.registro(7));
        assertEquals("zancadeitor-plan-12", NombresBuzon.plan(12));
    }

    @Test
    void cicloDePlan_deUnPlan() {
        assertEquals(12L, NombresBuzon.cicloDePlan("zancadeitor-plan-12"));
        assertEquals(7L, NombresBuzon.cicloDePlan(NombresBuzon.plan(7)));
    }

    @Test
    void cicloDePlan_nullSiNoEsUnPlan() {
        assertNull(NombresBuzon.cicloDePlan(null));
        assertNull(NombresBuzon.cicloDePlan(""));
        assertNull(NombresBuzon.cicloDePlan("zancadeitor-registro-7"));
        assertNull(NombresBuzon.cicloDePlan("zancadeitor-plan-"));
        assertNull(NombresBuzon.cicloDePlan("zancadeitor-plan-7a"));
        assertNull(NombresBuzon.cicloDePlan("zancadeitor-plan--3"));
        assertNull(NombresBuzon.cicloDePlan("zancadeitor-plan-+3"));
        assertNull(NombresBuzon.cicloDePlan("otra-zancadeitor-plan-3"));
    }
}
