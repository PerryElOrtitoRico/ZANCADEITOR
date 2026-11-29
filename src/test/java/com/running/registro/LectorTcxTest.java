package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class LectorTcxTest {

    private static final String NS = "http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2";

    /** Arma un TCX mínimo con el contenido dado dentro de la actividad. */
    private static byte[] tcx(String dentroDeActividad) {
        String xml = "<?xml version='1.0' encoding='UTF-8'?><TrainingCenterDatabase xmlns=\"" + NS + "\">"
                + "<Activities><Activity Sport=\"\">" + dentroDeActividad + "</Activity></Activities></TrainingCenterDatabase>";
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    private static String lap(String contenido) {
        return "<Lap>" + contenido + "</Lap>";
    }

    private static final String ID = "<Id>2026-10-30T08:10:16.000Z</Id>";

    @Test
    void archivoReal() throws Exception {
        byte[] contenido;
        try (InputStream in = getClass().getResourceAsStream("/tcx/mi-fitness-resumen.tcx")) {
            contenido = in.readAllBytes();
        }

        ActividadTcx a = LectorTcx.leer(contenido);

        assertEquals("2026-10-30T08:10:16.000Z", a.id());
        assertEquals("2026-10-30T08:10:16.000Z", a.id());
        assertEquals(1807, a.segundos());
        assertEquals(3934, a.metros());
        assertEquals(139, a.fcMedia());
        assertEquals(339, a.calorias());
        assertEquals(4346, a.pasos());
        assertEquals(459, a.ritmoSegKm());
        assertEquals("2026-10-30", a.fecha());
    }

    @Test
    void variasVueltas() throws Exception {
        ActividadTcx a = LectorTcx.leer(tcx(ID
                + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters><HeartRateBpm>120</HeartRateBpm><Steps>1000</Steps>")
                + lap("<TotalTimeSeconds>1200</TotalTimeSeconds><DistanceMeters>3000</DistanceMeters><HeartRateBpm>150</HeartRateBpm><Steps>2000</Steps>")));

        assertEquals(1800, a.segundos());
        assertEquals(4500, a.metros());
        assertEquals(140, a.fcMedia());
        assertEquals(3000, a.pasos());
        assertEquals(400, a.ritmoSegKm());
    }

    @Test
    void fcEstandar() throws Exception {
        ActividadTcx a = LectorTcx.leer(tcx(ID + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>"
                + "<AverageHeartRateBpm><Value>133</Value></AverageHeartRateBpm>")));

        assertEquals(133, a.fcMedia());
    }

    @Test
    void sinCalorias_usaLasDeLaVuelta() throws Exception {
        ActividadTcx a = LectorTcx.leer(tcx(ID
                + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters><Calories>100</Calories>")
                + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters><Calories>120</Calories>")));

        assertEquals(220, a.calorias());
    }

    @Test
    void caloriasDeLaActividad_ganan() throws Exception {
        ActividadTcx a = LectorTcx.leer(tcx(ID + "<Calories>339</Calories>"
                + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters><Calories>292</Calories>")));

        assertEquals(339, a.calorias());
    }

    @Test
    void sinFc_quedaNull() throws Exception {
        ActividadTcx a = LectorTcx.leer(tcx(ID + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>")));

        assertNull(a.fcMedia());
        assertNull(a.calorias());
        assertNull(a.pasos());
    }

    private static void rechaza(byte[] contenido, String fragmentoDelMensaje) {
        TcxInvalidoException e = assertThrows(TcxInvalidoException.class, () -> LectorTcx.leer(contenido));
        assertTrue(e.getMessage().contains(fragmentoDelMensaje), e.getMessage());
    }

    @Test
    void vacio() {
        rechaza(new byte[0], "vacío");
    }

    @Test
    void textoCualquiera() {
        rechaza("hola, esto no es un TCX".getBytes(StandardCharsets.UTF_8), "no es un TCX");
    }

    @Test
    void xmlSinLap() {
        rechaza(tcx(ID), "vuelta");
    }

    @Test
    void sinTiempo() {
        rechaza(tcx(ID + lap("<DistanceMeters>1500</DistanceMeters>")), "tiempo");
    }

    @Test
    void distanciaCero() {
        rechaza(tcx(ID + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>0</DistanceMeters>")), "distancia");
    }

    @Test
    void conDoctype() {
        String xml = "<?xml version='1.0'?><!DOCTYPE x [<!ENTITY e 'a'>]><TrainingCenterDatabase xmlns=\"" + NS + "\"/>";
        rechaza(xml.getBytes(StandardCharsets.UTF_8), "DOCTYPE");
    }

    @Test
    void conDoctypeUtf16() {
        String xml = "<?xml version='1.0' encoding='UTF-16'?><!DOCTYPE x [<!ENTITY e 'a'>]><TrainingCenterDatabase xmlns=\"" + NS + "\"><Activities><Activity>"
                + ID + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>")
                + "</Activity></Activities></TrainingCenterDatabase>";
        byte[] conBom = xml.getBytes(StandardCharsets.UTF_16);
        byte[] sinBom = xml.getBytes(StandardCharsets.UTF_16LE);

        assertThrows(TcxInvalidoException.class, () -> LectorTcx.leer(conBom));
        assertThrows(TcxInvalidoException.class, () -> LectorTcx.leer(sinBom));
    }

    @Test
    void tiempoNaN() {
        rechaza(tcx(ID + lap("<TotalTimeSeconds>NaN</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>")), "tiempo");
        rechaza(tcx(ID + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>Infinity</DistanceMeters>")), "distancia");
        rechaza(tcx(ID + lap("<TotalTimeSeconds>0.4</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>")), "tiempo");
    }

    @Test
    void idQueNoEmpiezaConUnaFecha() {
        String malo = "<Id>hola mundo, no es fecha</Id>";
        rechaza(tcx(malo + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>")), "Id");
        String imposible = "<Id>2026-13-45T08:10:16Z</Id>";
        rechaza(tcx(imposible + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>")), "Id");
    }

    @Test
    void laHoraUtcPasaALaHoraLocal() throws Exception {
        java.time.ZoneId ar = java.time.ZoneId.of("America/Argentina/Buenos_Aires");
        // Domingo 21:30 en Argentina es lunes 00:30 UTC: la salida tiene que quedar el domingo
        ActividadTcx a = LectorTcx.leer(tcx("<Id>2026-11-02T00:30:00.000Z</Id>"
                + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>")), ar);
        assertEquals("2026-11-01T21:30:00", a.inicio());
        assertEquals("2026-11-01", a.fecha());
        assertEquals("2026-11-02T00:30:00.000Z", a.id());
        // Sin zona horaria se toma como ya local
        assertEquals("2026-11-01T21:30:00", LectorTcx.inicioLocal("2026-11-01T21:30:00", ar));
    }

    /** Un punto del recorrido a {@code segundo} segundos de las 20:00 UTC. */
    private static String punto(int segundo, double altura, String extra) {
        return String.format(java.util.Locale.ROOT, "<Trackpoint><Time>2026-11-28T20:%02d:%02dZ</Time>"
                + "<AltitudeMeters>%.1f</AltitudeMeters>%s</Trackpoint>", segundo / 60, segundo % 60, altura, extra);
    }

    @Test
    void runnerUp_guardaVueltasDesnivelPausasYNota() throws Exception {
        StringBuilder llano = new StringBuilder();
        for (int i = 0; i < 60; i++) llano.append(punto(i, i >= 30 && i < 35 ? 0 : 100, "")); // salto falso del GPS
        StringBuilder cuesta = new StringBuilder();
        for (int i = 0; i < 90; i++) {
            cuesta.append(punto(80 + i, 100 + Math.min(i, 60) * 0.5, "<HeartRateBpm><Value>" + (150 + i % 21)
                    + "</Value></HeartRateBpm><Extensions><TPX xmlns=\"http://www.garmin.com/xmlschemas/ActivityExtension/v2\">"
                    + "<RunCadence>85</RunCadence></TPX></Extensions>"));
        }
        String xml = "<?xml version='1.0' encoding='UTF-8'?><TrainingCenterDatabase xmlns=\"" + NS + "\">"
                + "<Activities><Activity Sport=\"Running\"><Id>2026-11-28T20:00:00Z</Id>"
                + "<Lap StartTime=\"2026-11-28T20:00:00Z\"><TotalTimeSeconds>60</TotalTimeSeconds>"
                + "<DistanceMeters>200</DistanceMeters><Intensity>Resting</Intensity><Track>" + llano + "</Track></Lap>"
                + "<Lap StartTime=\"2026-11-28T20:01:20Z\"><TotalTimeSeconds>90</TotalTimeSeconds>"
                + "<DistanceMeters>300</DistanceMeters><AverageHeartRateBpm><Value>160</Value></AverageHeartRateBpm>"
                + "<Intensity>Active</Intensity><Track>" + cuesta + "</Track></Lap>"
                + "<Notes>167 LPM MEDIO</Notes><Creator><Name>RunnerUp moto</Name></Creator>"
                + "</Activity></Activities></TrainingCenterDatabase>";

        ActividadTcx a = LectorTcx.leer(xml.getBytes(StandardCharsets.UTF_8), java.time.ZoneId.of("America/Argentina/Cordoba"));
        DetalleTcx d = a.detalle();

        assertEquals(150, a.segundos());
        assertEquals("Running", d.deporte());
        assertEquals("RunnerUp moto", d.dispositivo());
        assertEquals("167 LPM MEDIO", d.notas());
        assertEquals(169, d.segundosTotales());
        assertEquals(1, d.pausas());
        assertEquals(170, d.fcMax());
        assertEquals(85, d.cadencia());
        assertEquals(2, d.vueltas().size());
        VueltaTcx llana = d.vueltas().get(0), subida = d.vueltas().get(1);
        assertEquals(new VueltaTcx("2026-11-28T17:00:00", 60, 200, "Resting", null, null, null, 0, 0), llana);
        assertEquals("2026-11-28T17:01:20", subida.inicio());
        assertEquals(160, subida.fcMedia());
        assertEquals(170, subida.fcMax());
        assertEquals(85, subida.cadencia());
        assertTrue(subida.subida() >= 27 && subida.subida() <= 30, "subida " + subida.subida());
        assertEquals(0, subida.bajada());
        assertEquals(subida.subida(), d.subida());
        assertTrue(d.texto().contains("Tiempo total: 2:49 (1 pausa)"), d.texto());
    }

    @Test
    void soloResumen_sinDetalle() throws Exception {
        assertNull(LectorTcx.leer(tcx(ID + lap("<TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>1500</DistanceMeters>"))).detalle());
    }
}
