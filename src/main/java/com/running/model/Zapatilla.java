package com.running.model;

import com.running.registro.UsoZapatilla;
import java.util.List;

/** Una zapatilla: para qué se usa, cuántos km dura y cuántos traía hechos al cargarla. */
public record Zapatilla(String id, String marca, String modelo, List<UsoZapatilla> usos, double kmMaximos,
                        double kmPrevios) {}
