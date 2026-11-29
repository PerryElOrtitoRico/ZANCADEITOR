package com.running.registro;

/**
 * Un registro para el Panel, con los mismos campos y orden que {@code panel.core.Registro} (que la PC usa para
 * validarlo): se serializa tal cual como cuerpo de {@code POST /api/registros}. Los null no se escriben.
 */
public record RegistroPanel(String tipo, String fuente, String idEnFuente, String area, String fecha,
                            Integer duracionMin, String resumen, String detalleJson, Integer esfuerzo, String metrica,
                            Double valor, String dispositivo, long actualizadoEn, boolean borrado) {}
