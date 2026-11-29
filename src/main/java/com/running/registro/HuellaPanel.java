package com.running.registro;

import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** La huella de un registro del Panel: sirve para saber si cambió desde el último envío. */
public final class HuellaPanel {

    private HuellaPanel() {}

    /**
     * SHA-256 en hexadecimal (64 caracteres en minúscula) del JSON de Gson del registro con {@code actualizadoEn}
     * en 0: dos registros iguales salvo la hora tienen la misma huella.
     */
    public static String huella(RegistroPanel r) {
        RegistroPanel sin = new RegistroPanel(r.tipo(), r.fuente(), r.idEnFuente(), r.area(), r.fecha(), r.duracionMin(), r.resumen(), r.detalleJson(), r.esfuerzo(), r.metrica(), r.valor(), r.dispositivo(), 0L, r.borrado());
        String json = new Gson().toJson(sin);
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        byte[] hash = md.digest(json.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }
}
