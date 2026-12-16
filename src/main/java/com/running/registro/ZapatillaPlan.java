package com.running.registro;

import java.util.List;

/**
 * Una zapatilla tal como viaja en el plan hacia el celular. {@code kmBase} son los km previos más todo lo que la PC ya
 * contó; {@code fotoJpegBase64} puede ser null.
 */
public record ZapatillaPlan(String id, String marca, String modelo, List<UsoZapatilla> usos, double kmMaximos,
                            double kmBase, String fotoJpegBase64) {
}
