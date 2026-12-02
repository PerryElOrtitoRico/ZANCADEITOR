package com.running.app.grabacion;

/**
 * Un punto del GPS. {@code ms} es la hora (epoch, ms); {@code altura} en metros (null si no la trae); {@code precision}
 * en metros; {@code fc} la FC de la banda en ese momento (null sin banda).
 */
public record PuntoGps(long ms, double lat, double lon, Double altura, float precision, Integer fc) {}
