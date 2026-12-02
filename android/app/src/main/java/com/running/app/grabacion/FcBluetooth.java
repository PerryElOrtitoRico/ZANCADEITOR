package com.running.app.grabacion;

import java.util.UUID;

/** El servicio Bluetooth estándar de frecuencia cardíaca, el que usan las bandas de pecho. */
public final class FcBluetooth {

    public static final UUID SERVICIO = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb");
    public static final UUID MEDICION = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb");
    /** Descriptor para pedir las notificaciones de la medición. */
    public static final UUID CONFIGURACION = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private FcBluetooth() {}

    /** La FC de una medición (el bit 0 del primer byte dice si viene en 8 o 16 bits); null si es inválida o 0. */
    public static Integer leer(byte[] v) {
        if (v == null || v.length < 2) return null;
        int fc;
        if ((v[0] & 1) == 0) {
            fc = v[1] & 0xFF;
        } else {
            if (v.length < 3) return null;
            fc = (v[1] & 0xFF) | ((v[2] & 0xFF) << 8);
        }
        return fc > 0 && fc < 255 ? fc : null;
    }
}
