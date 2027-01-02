package app.limpide.mobile;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;
import android.view.Surface;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;

/** Montre l'écran du téléphone sur le PC. Vit dans une notification, pour qu'on sache toujours que c'est en cours. */
public final class Ecran extends Service {
    static final String ARRET = "app.limpide.mobile.ARRET";
    private static final String CANAL = "ecran", LOG = "Limpide";
    /** null quand rien n'est montré. */
    static volatile String etat; static volatile boolean relie; static Runnable change; static String dernier;

    private final Handler ici = new Handler(Looper.getMainLooper());
    private MediaProjection projection; private VirtualDisplay vitrine; private HandlerThread fil; private Handler video; private Pc pc;
    private volatile boolean fini; private volatile Lien lien; private MediaCodec codec; private int large, haut; private PowerManager.WakeLock eveil;
    private volatile boolean leger, son; private AudioRecord micro;

    // Ce qui attend de partir. Si le Wi-Fi ne suit pas, on jette les images en retard et on repart d'une image complète.
    private static final class Colis { final char type; final byte[] d; Colis(char t, byte[] d) { type = t; this.d = d; } }
    private final ArrayDeque<Colis> file = new ArrayDeque<>(); private int poids; private boolean attendCle;
    private static final int TROP = 1_500_000;

    private final DisplayManager.DisplayListener tourne = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int i) { } @Override public void onDisplayRemoved(int i) { }
        @Override public void onDisplayChanged(int i) { if (i == Display.DEFAULT_DISPLAY) mesurer(); }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int drapeaux, int numero) {
        if (i == null || ARRET.equals(i.getAction())) { if (projection == null) { stopSelf(); return START_NOT_STICKY; } arreter(null); return START_NOT_STICKY; }
        if (projection != null) return START_NOT_STICKY;
        pc = Pc.garde(this); Intent accord = i.getParcelableExtra("accord");
        dire("Connexion…", false); Notification n = notification("Connexion…");
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION); else startForeground(1, n);
        if (pc == null || accord == null) { arreter("Relie d'abord un PC."); return START_NOT_STICKY; }
        try { projection = getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK, accord); } catch (RuntimeException e) { Log.w(LOG, e); }
        if (projection == null) { arreter("Android a refusé de montrer l'écran."); return START_NOT_STICKY; }
        leger = Pc.option(this, "leger", false); son = Pc.option(this, "son", false);
        fil = new HandlerThread("video"); fil.start(); video = new Handler(fil.getLooper());
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() { ici.post(() -> arreter(null)); }
            @Override public void onCapturedContentResize(int l, int h) { video.post(() -> taille(l, h)); }
        }, ici);
        eveil = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "limpide:ecran"); eveil.acquire(6 * 3600_000L);
        getSystemService(DisplayManager.class).registerDisplayListener(tourne, ici);
        new Thread(this::relier, "lien").start();
        return START_NOT_STICKY;
    }

    /** Se relie, et recommence quelques fois si le Wi-Fi a sauté. */
    private void relier() {
        int rate = 0; boolean deja = false; String raison = null;
        while (!fini) {
            Thread envoi = null;
            try (Lien l = Lien.ouvrir(this, pc, "ecran")) {
                lien = l; rate = 0; synchronized (file) { file.clear(); poids = 0; attendCle = false; }
                envoi = new Thread(() -> envoyer(l), "envoi"); envoi.start();
                final boolean debut = !deja; deja = true; video.post(() -> { if (debut) premiere(); else if (large > 0) encoder(); });
                ici.post(() -> dire("Affiché sur " + pc.nom, true));
                while (l.lire()) { if (l.type == 'K') video.post(this::imageComplete); else if (l.type == 'S') { raison = null; fini = true; break; } }
                if (!fini) throw new IOException("le PC a raccroché");
            } catch (Lien.Refus e) { raison = e.getMessage(); fini = true;
            } catch (IOException | RuntimeException e) {
                if (fini) break; Log.w(LOG, "lien", e);
                raison = deja ? "La connexion avec le PC s'est coupée." : "PC introuvable. Vérifie qu'il est allumé, sur le même Wi-Fi, et que la réception est activée.";
                if (!deja || ++rate > 6) fini = true; else { ici.post(() -> dire("Reconnexion…", false)); SystemClock.sleep(1500); }
            } finally { lien = null; synchronized (file) { file.notifyAll(); } if (envoi != null) try { envoi.join(3000); } catch (InterruptedException e) { /* on continue */ } }
        }
        final String r = raison; ici.post(() -> arreter(r));
    }

    private void envoyer(Lien l) {
        try {
            long battement = 0;
            while (!fini && lien == l) {
                Colis c; synchronized (file) { if (file.isEmpty()) file.wait(500); c = file.poll(); if (c != null) poids -= c.d.length; }
                if (c != null) l.envoyer(c.type, c.d); long t = SystemClock.elapsedRealtime(); if (t - battement > 2000) { battement = t; l.envoyer('P', new byte[0]); }
            }
        } catch (IOException | InterruptedException e) { /* la lecture s'en aperçoit */ } finally { if (!fini) l.close(); }
    }
    private void poser(char type, byte[] d, boolean image, boolean cle) {
        boolean demander = false;
        synchronized (file) {
            if (lien == null) return;
            if (poids > TROP && (image || type == 'A')) { file.removeIf(c -> c.type == 'V' || c.type == 'A'); poids = 0; for (Colis c : file) poids += c.d.length; attendCle = true; demander = true; }
            if (image && attendCle && !cle) { if (!demander) return; } else { if (cle) attendCle = false; file.add(new Colis(type, d)); poids += d.length; file.notify(); }
        }
        if (demander) video.post(this::imageComplete);
    }

    // ---- Image ----
    private void premiere() {
        if (fini) return; Point p = reel(); large = p.x; haut = p.y; encoder();
        if (vitrine == null) { ici.post(() -> arreter("Ce téléphone n'arrive pas à filmer son écran.")); return; }
        if (son && Build.VERSION.SDK_INT >= 29) new Thread(this::ecouter, "son").start();
    }
    private Point reel() { Point p = new Point(); getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(p); return p; }
    /** À partir d'Android 14, c'est le système qui donne la taille : on peut n'y montrer qu'une seule appli. */
    private void mesurer() { if (Build.VERSION.SDK_INT >= 34) return; Point p = reel(); video.post(() -> taille(p.x, p.y)); }
    private void taille(int l, int h) { if (fini || l <= 0 || h <= 0 || large == 0 || l == large && h == haut) return; large = l; haut = h; if (lien != null) encoder(); }

    private void encoder() {
        if (fini) return; lacher();
        int plafond = leger ? 960 : 1600;
        for (int grand : new int[] { 1600, 1280, 960, 640 }) {
            if (grand > plafond) continue; double r = Math.min(1, grand / (double) Math.max(large, haut)); int l = Math.max(64, (int) Math.round(large * r / 16) * 16), h = Math.max(64, (int) Math.round(haut * r / 16) * 16);
            MediaCodec c = null;
            try {
                int ips = leger ? 30 : 60; MediaFormat f = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, l, h);
                f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface); f.setInteger(MediaFormat.KEY_BIT_RATE, leger ? 2_000_000 : 8_000_000); f.setInteger(MediaFormat.KEY_FRAME_RATE, ips); f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 10);
                f.setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100_000); f.setInteger(MediaFormat.KEY_PRIORITY, 0); if (Build.VERSION.SDK_INT >= 30) f.setInteger(MediaFormat.KEY_LATENCY, 1); if (Build.VERSION.SDK_INT >= 29) { f.setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0); f.setFloat("max-fps-to-encoder", ips); }
                c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC); c.setCallback(new Sortie(), video); c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
                Surface s = c.createInputSurface(); codec = c; poser('F', ByteBuffer.allocate(8).putInt(l).putInt(h).array(), false, false);
                synchronized (file) { attendCle = true; }
                c.start(); int dpi = getResources().getConfiguration().densityDpi;
                if (vitrine == null) vitrine = projection.createVirtualDisplay("Limpide", l, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, s, null, video); else { vitrine.resize(l, h, dpi); vitrine.setSurface(s); }
                surface = s; return;
            } catch (IOException | RuntimeException e) { Log.w(LOG, "taille " + l + " x " + h, e); codec = null; if (c != null) c.release(); }
        }
    }
    private Surface surface;
    private void lacher() {
        if (vitrine != null) vitrine.setSurface(null); MediaCodec c = codec; codec = null; if (c != null) { try { c.stop(); } catch (RuntimeException e) { /* déjà arrêté */ } c.release(); } if (surface != null) { surface.release(); surface = null; }
    }
    private void imageComplete() { if (codec == null) return; Bundle b = new Bundle(); b.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0); try { codec.setParameters(b); } catch (RuntimeException e) { /* en train de changer */ } }

    private final class Sortie extends MediaCodec.Callback {
        @Override public void onInputBufferAvailable(MediaCodec c, int i) { }
        @Override public void onOutputFormatChanged(MediaCodec c, MediaFormat f) { }
        @Override public void onError(MediaCodec c, MediaCodec.CodecException e) { Log.w(LOG, "encodeur", e); if (c == codec) video.postDelayed(() -> { if (c == codec) encoder(); }, 300); }
        @Override public void onOutputBufferAvailable(MediaCodec c, int i, MediaCodec.BufferInfo b) {
            if (c != codec) return;
            try {
                ByteBuffer t = c.getOutputBuffer(i); if (t != null && b.size > 0) {
                    boolean config = (b.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0, cle = (b.flags & MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0; t.position(b.offset); t.limit(b.offset + b.size);
                    if (config) { byte[] d = new byte[b.size]; t.get(d); poser('C', d, false, false); } else { byte[] d = new byte[b.size + 9]; d[0] = (byte) (cle ? 1 : 0); ByteBuffer.wrap(d, 1, 8).putLong(b.presentationTimeUs); t.get(d, 9, b.size); poser('V', d, true, cle); }
                }
                c.releaseOutputBuffer(i, false);
            } catch (IllegalStateException e) { /* l'encodeur vient de changer */ }
        }
    }

    // ---- Son ----
    private void ecouter() {
        if (Build.VERSION.SDK_INT < 29) return; AudioRecord a = null;
        try {
            AudioPlaybackCaptureConfiguration k = new AudioPlaybackCaptureConfiguration.Builder(projection).addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
            a = new AudioRecord.Builder().setAudioPlaybackCaptureConfig(k).setAudioFormat(new AudioFormat.Builder().setSampleRate(48000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()).setBufferSizeInBytes(48000).build();
            a.startRecording(); byte[] b = new byte[3840]; int muet = 0;
            while (!fini) { int n = a.read(b, 0, b.length); if (n <= 0) { if (n < 0) break; continue; } boolean rien = true; for (int i = 0; i < n; i++) if (b[i] != 0) { rien = false; break; } muet = rien ? muet + 1 : 0; if (muet < 25) poser('A', java.util.Arrays.copyOf(b, n), false, false); }
        } catch (RuntimeException e) { Log.w(LOG, "son", e); } finally { if (a != null) a.release(); }
    }

    // ---- Vie ----
    private boolean rendu;
    private void arreter(String raison) {
        if (rendu) return; rendu = true; fini = true; dernier = raison; Lien l = lien;
        new Thread(() -> { if (l != null) { try { l.envoyer('S', new byte[0]); } catch (IOException e) { /* déjà coupé */ } l.close(); } }).start();
        synchronized (file) { file.notifyAll(); }
        getSystemService(DisplayManager.class).unregisterDisplayListener(tourne);
        if (video != null) video.post(() -> { lacher(); if (vitrine != null) vitrine.release(); if (projection != null) projection.stop(); fil.quitSafely(); });
        if (eveil != null && eveil.isHeld()) eveil.release();
        dire(null, false); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf();
    }
    @Override public void onDestroy() { arreter(dernier); super.onDestroy(); }

    private void dire(String t, boolean ok) { if (rendu && t != null) return; etat = t; relie = ok; if (t != null && ok) dernier = null; if (t != null && projection != null) getSystemService(NotificationManager.class).notify(1, notification(t)); if (change != null) change.run(); }
    private Notification notification(String t) {
        NotificationChannel k = new NotificationChannel(CANAL, "Écran sur le PC", NotificationManager.IMPORTANCE_LOW); getSystemService(NotificationManager.class).createNotificationChannel(k);
        PendingIntent ouvrir = PendingIntent.getActivity(this, 0, new Intent(this, Accueil.class), PendingIntent.FLAG_IMMUTABLE), stop = PendingIntent.getService(this, 1, new Intent(this, Ecran.class).setAction(ARRET), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CANAL).setSmallIcon(R.drawable.ic_petit).setContentTitle(t).setContentText(relie ? "Ton écran est visible sur le PC." : null).setContentIntent(ouvrir).setOngoing(true).addAction(new Notification.Action.Builder(null, "Arrêter", stop).build()).build();
    }
    static void arret(Context c) { c.startService(new Intent(c, Ecran.class).setAction(ARRET)); }
}
