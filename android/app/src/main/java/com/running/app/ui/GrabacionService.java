package com.running.app.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.running.app.App;
import com.running.app.R;
import com.running.app.grabacion.AvisosVoz;
import com.running.app.grabacion.ConfigVoz;
import com.running.app.grabacion.DiarioGrabacion;
import com.running.app.grabacion.FcBluetooth;
import com.running.app.grabacion.Frases;
import com.running.app.grabacion.GuiaSesion;
import com.running.app.grabacion.PuntoGps;
import com.running.app.grabacion.Recorrido;
import com.running.registro.PlanArchivo;
import com.running.registro.SesionPlan;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * Graba la salida en primer plano (sigue con la pantalla apagada): GPS a 1 s con {@link LocationManager} (sin Google),
 * la banda de FC si hay, la guía y los avisos por voz, y cada punto al diario. Todo corre en el hilo principal salvo
 * los avisos de la banda, que solo dejan la FC en un campo. La pantalla lee el estado con {@link #actual()}.
 */
public class GrabacionService extends Service implements LocationListener {

    static final String EXTRA_CICLO = "ciclo";
    static final String EXTRA_SESION = "sesion";
    private static final String CANAL = "grabacion";
    private static final int NOTIFICACION = 1;
    /** Precisión (m) con la que se considera que el GPS ya está listo para empezar. */
    private static final float PRECISION_LISTO = 20;
    /** Una FC de la banda más vieja que esto no se usa. */
    private static final long FC_VIGENTE_MS = 5000;

    private static GrabacionService actual;

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable tic = new Runnable() {
        @Override
        public void run() {
            evaluar(System.currentTimeMillis());
            if (++tics % 5 == 0) notificar();
            reloj.postDelayed(this, 1000);
        }
    };
    private int tics;

    private LocationManager gps;
    private PowerManager.WakeLock despierto;
    private TextToSpeech voz;
    private boolean vozLista;
    private BluetoothGatt banda;
    private volatile Integer fc;
    private volatile long fcMs;
    private volatile boolean bandaConectada;

    private long cicloId = -1;
    private String idSesion;
    private boolean zapatillaElegida;
    private String idZapatilla;
    private String tituloSesion;
    private Recorrido recorrido = new Recorrido();
    private GuiaSesion guia = new GuiaSesion(null);
    private ConfigVoz config = ConfigVoz.porDefecto();
    private AvisosVoz avisos = new AvisosVoz(config);
    private DiarioGrabacion diario;
    private Float precision;
    private boolean empezada;
    private String error;

    /** La grabación en curso; null si no hay. */
    static GrabacionService actual() {
        return actual;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        actual = this;
        diario = new DiarioGrabacion(App.almacen().archivoDiario());
        config = App.almacen().configVoz();
        avisos = new AvisosVoz(config);
        voz = new TextToSpeech(this, estado -> {
            if (estado != TextToSpeech.SUCCESS || voz == null) return;
            int r = voz.setLanguage(new Locale("es", "AR"));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) voz.setLanguage(new Locale("es"));
            voz.setAudioAttributes(ATRIBUTOS_VOZ);
            // Baja la música mientras habla y la devuelve al terminar
            voz.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
                @Override
                public void onStart(String id) {
                }

                @Override
                public void onDone(String id) {
                    if (voz != null && !voz.isSpeaking()) soltarAudio();
                }

                @Override
                @SuppressWarnings("deprecation")
                public void onError(String id) {
                    soltarAudio();
                }
            });
            vozLista = true;
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra(EXTRA_CICLO) && !empezada) {
            cicloId = intent.getLongExtra(EXTRA_CICLO, -1);
            idSesion = intent.getStringExtra(EXTRA_SESION);
            SesionPlan sesion = buscarSesion(cicloId, idSesion);
            guia = new GuiaSesion(sesion);
            tituloSesion = sesion == null ? "Salida libre" : com.running.app.logica.TextosSesion.titulo(sesion);
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICACION, notificacion(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            } else {
                startForeground(NOTIFICACION, notificacion());
            }
        } catch (RuntimeException e) {
            // Sin permiso de ubicación Android no deja grabar en primer plano
            error = "Android no dejó grabar: " + e.getMessage();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (gps == null) prenderGps();
        if (banda == null) conectarBanda();
        return START_NOT_STICKY;
    }

    private static SesionPlan buscarSesion(long cicloId, String id) {
        if (id == null) return null;
        PlanArchivo plan = App.almacen().plan(cicloId);
        if (plan == null) return null;
        for (SesionPlan s : plan.sesiones()) if (s.id().equals(id)) return s;
        return null;
    }

    @SuppressLint("MissingPermission")
    private void prenderGps() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            error = "Falta el permiso de ubicación.";
            return;
        }
        gps = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (!gps.isProviderEnabled(LocationManager.GPS_PROVIDER)) error = "Prendé la ubicación del celular.";
        gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        despierto = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zancadeitor:grabacion");
        despierto.acquire(6 * 60 * 60 * 1000L); // por las dudas: nunca más de 6 h
    }

    // ---------- lo que pide la pantalla ----------

    /** {@code zapatillaElegida}: se mostró el desplegable; ahí {@code idZapatilla} null es «Sin zapatilla». */
    void empezar(boolean zapatillaElegida, String idZapatilla) {
        if (empezada) return;
        this.zapatillaElegida = zapatillaElegida;
        this.idZapatilla = idZapatilla;
        try {
            diario.empezar(cicloId, idSesion, guia.porBloques(), zapatillaElegida, idZapatilla);
        } catch (IOException e) {
            error = "No se puede escribir la grabación: " + e.getMessage();
            return;
        }
        if (guia.porBloques()) recorrido.cortarPorBloques();
        empezada = true;
        hablar("Empezamos");
        evaluar(System.currentTimeMillis());
        reloj.post(tic);
    }

    /** Sigue una grabación que quedó en el diario (la app se cerró a mitad). */
    void continuar(DiarioGrabacion.Rearmado rearmado) throws IOException {
        if (empezada) return;
        cicloId = rearmado.cicloId();
        idSesion = rearmado.idSesion();
        zapatillaElegida = rearmado.zapatillaElegida();
        idZapatilla = rearmado.idZapatilla();
        SesionPlan sesion = buscarSesion(cicloId, idSesion);
        guia = new GuiaSesion(sesion);
        tituloSesion = sesion == null ? "Salida libre" : com.running.app.logica.TextosSesion.titulo(sesion);
        recorrido = rearmado.recorrido();
        diario.continuar();
        if (!recorrido.pausado()) {
            recorrido.pausar();
            diario.pausa();
        }
        empezada = true;
        // Sin hablar los pasos que ya pasaron: la guía y los avisos se ponen al día en silencio
        guia.avanzar(0, 0);
        double seg = recorrido.segundos();
        while (guia.avanzar(seg, recorrido.metros()) != null) {
            // se ponen al día
        }
        avisos.avanzar(recorrido, seg, null);
        reloj.post(tic);
    }

    void pausar() {
        if (!empezada || recorrido.pausado()) return;
        recorrido.pausar();
        anotar(() -> diario.pausa());
        hablar("Pausa");
        notificar();
    }

    void seguir() {
        if (!empezada || !recorrido.pausado()) return;
        recorrido.seguir();
        anotar(() -> diario.seguir());
        hablar("Seguimos");
        notificar();
    }

    /** Termina y guarda el TCX; null si no se grabó ningún punto. El diario se borra solo si el TCX quedó guardado. */
    File terminar() throws IOException {
        File tcx = null;
        if (!recorrido.marcas().isEmpty()) tcx = Grabaciones.guardarTcx(recorrido);
        diario.borrar();
        apagar();
        return tcx;
    }

    void descartar() {
        diario.borrar();
        apagar();
    }

    private void apagar() {
        empezada = false;
        stopForeground(true);
        stopSelf();
    }

    boolean empezada() {
        return empezada;
    }

    boolean gpsListo() {
        return precision != null && precision <= PRECISION_LISTO;
    }

    Float precision() {
        return precision;
    }

    Recorrido recorrido() {
        return recorrido;
    }

    String estadoGuia() {
        return guia.estado(recorrido.segundos(System.currentTimeMillis()), recorrido.metros());
    }

    Integer fc() {
        return System.currentTimeMillis() - fcMs <= FC_VIGENTE_MS ? fc : null;
    }

    boolean hayBanda() {
        return App.almacen().bandaFc() != null;
    }

    boolean bandaConectada() {
        return bandaConectada;
    }

    String idSesion() {
        return idSesion;
    }

    boolean zapatillaElegida() {
        return zapatillaElegida;
    }

    String idZapatilla() {
        return idZapatilla;
    }

    String titulo() {
        return tituloSesion;
    }

    String error() {
        return error;
    }

    // ---------- GPS ----------

    @Override
    public void onLocationChanged(@NonNull Location l) {
        precision = l.hasAccuracy() ? l.getAccuracy() : null;
        if (!empezada || recorrido.pausado()) return;
        PuntoGps p = new PuntoGps(l.getTime(), l.getLatitude(), l.getLongitude(),
                l.hasAltitude() ? l.getAltitude() : null, l.hasAccuracy() ? l.getAccuracy() : 999, fc());
        if (recorrido.agregar(p)) anotar(() -> diario.punto(p));
        evaluar(System.currentTimeMillis());
    }

    @Override
    public void onProviderDisabled(@NonNull String proveedor) {
        error = "Se apagó la ubicación del celular.";
    }

    @Override
    public void onProviderEnabled(@NonNull String proveedor) {
        error = null;
    }

    @Override
    public void onStatusChanged(String proveedor, int estado, Bundle extras) {
        // obsoleto; Android viejo lo llama igual
    }

    /** La guía y los avisos de voz con lo grabado hasta {@code ahoraMs}. */
    private void evaluar(long ahoraMs) {
        if (!empezada) return;
        double seg = recorrido.segundos(ahoraMs);
        String paso = guia.avanzar(seg, recorrido.metros());
        if (paso != null && !recorrido.porKm()) {
            boolean descanso = guia.enPausa();
            recorrido.cortarVuelta(descanso);
            anotar(() -> diario.vuelta(descanso));
        }
        if (paso != null && config.cambioDeBloque()) hablar(paso);
        if (recorrido.pausado()) return;
        String aviso = avisos.avanzar(recorrido, seg, fc());
        if (aviso != null) hablar(aviso);
    }

    private static final android.media.AudioAttributes ATRIBUTOS_VOZ = new android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private android.media.AudioFocusRequest focoAudio;

    private void hablar(String texto) {
        if (!vozLista) return;
        android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        if (am != null) {
            if (focoAudio == null) {
                focoAudio = new android.media.AudioFocusRequest.Builder(
                        android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(ATRIBUTOS_VOZ).build();
            }
            am.requestAudioFocus(focoAudio);
        }
        voz.speak(texto, TextToSpeech.QUEUE_ADD, null, "z" + System.nanoTime());
    }

    private void soltarAudio() {
        android.media.AudioManager am = getSystemService(android.media.AudioManager.class);
        if (am != null && focoAudio != null) am.abandonAudioFocusRequest(focoAudio);
    }

    private interface Escritura {
        void hacer() throws IOException;
    }

    private void anotar(Escritura e) {
        try {
            e.hacer();
        } catch (IOException ex) {
            // Se sigue grabando en memoria; lo que se pierde es la recuperación si la app se cierra
            error = "No se puede escribir el respaldo de la grabación: " + ex.getMessage();
        }
    }

    // ---------- banda de FC ----------

    @SuppressLint("MissingPermission")
    private void conectarBanda() {
        String direccion = App.almacen().bandaFc();
        if (direccion == null) return;
        if (Build.VERSION.SDK_INT >= 31 && ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) return;
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        BluetoothAdapter adaptador = bm == null ? null : bm.getAdapter();
        if (adaptador == null || !adaptador.isEnabled()) return;
        try {
            BluetoothDevice d = adaptador.getRemoteDevice(direccion);
            // autoConnect: si la banda se aleja o se corta, Android vuelve a conectarla solo
            banda = d.connectGatt(this, true, alBanda);
        } catch (IllegalArgumentException e) {
            // dirección guardada inválida: sin FC
        }
    }

    private final BluetoothGattCallback alBanda = new BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int estado) {
            bandaConectada = estado == BluetoothProfile.STATE_CONNECTED;
            if (bandaConectada) g.discoverServices();
        }

        @SuppressLint("MissingPermission")
        @Override
        @SuppressWarnings("deprecation")
        public void onServicesDiscovered(BluetoothGatt g, int status) {
            BluetoothGattService s = g.getService(FcBluetooth.SERVICIO);
            BluetoothGattCharacteristic c = s == null ? null : s.getCharacteristic(FcBluetooth.MEDICION);
            if (c == null) return;
            g.setCharacteristicNotification(c, true);
            BluetoothGattDescriptor d = c.getDescriptor(FcBluetooth.CONFIGURACION);
            if (d == null) return;
            d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            g.writeDescriptor(d);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            recibir(c.getValue());
        }

        @Override
        public void onCharacteristicChanged(@NonNull BluetoothGatt g, @NonNull BluetoothGattCharacteristic c,
                                            @NonNull byte[] valor) {
            recibir(valor);
        }

        private void recibir(byte[] valor) {
            Integer v = FcBluetooth.leer(valor);
            if (v != null) {
                fc = v;
                fcMs = System.currentTimeMillis();
            }
        }
    };

    // ---------- notificación ----------

    private Notification notificacion() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CANAL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CANAL, "Grabación de salidas",
                    NotificationManager.IMPORTANCE_LOW));
        }
        PendingIntent abrir = PendingIntent.getActivity(this, 0, new Intent(this, GrabarActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String texto = !empezada ? "Buscando GPS…"
                : (recorrido.pausado() ? "En pausa · " : "") + Frases.tiempo(recorrido.segundos(System.currentTimeMillis()))
                + " · " + Frases.km(recorrido.metros());
        return new NotificationCompat.Builder(this, CANAL)
                .setSmallIcon(R.drawable.ic_sesion)
                .setContentTitle("ZANCADEITOR · grabando")
                .setContentText(texto)
                .setContentIntent(abrir)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build();
    }

    private void notificar() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        getSystemService(NotificationManager.class).notify(NOTIFICACION, notificacion());
    }

    @SuppressLint("MissingPermission")
    @Override
    public void onDestroy() {
        reloj.removeCallbacks(tic);
        if (gps != null) gps.removeUpdates(this);
        if (despierto != null && despierto.isHeld()) despierto.release();
        if (banda != null) {
            try {
                banda.close();
            } catch (SecurityException ignorada) {
                // sin permiso ya no hay nada que cerrar
            }
        }
        if (voz != null) {
            voz.shutdown();
            voz = null;
        }
        // El diario no se borra acá: si Android mató la grabación, queda para recuperarla
        diario.cerrar();
        if (actual == this) actual = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
