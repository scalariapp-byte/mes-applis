package app.limpide.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.util.Log;
import android.webkit.MimeTypeMap;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/** Envoie des fichiers ou un texte au PC, même si on passe à une autre appli. */
public final class Envoi extends Service {
    static volatile String etat = "", detail = ""; static volatile double part; static volatile boolean enCours; static Runnable change;
    private static volatile boolean stop; private static volatile Lien lien;

    @Override public IBinder onBind(Intent i) { return null; }
    static void annuler() { stop = true; Lien l = lien; if (l != null) new Thread(l::close).start(); }

    @Override public int onStartCommand(Intent i, int drapeaux, int numero) {
        Notification n = notification(); if (Build.VERSION.SDK_INT >= 29) startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC); else startForeground(2, n);
        if (i == null) { stopSelf(); return START_NOT_STICKY; } stop = false; ArrayList<Uri> l = i.getParcelableArrayListExtra("liste"); String t = i.getStringExtra("texte"); new Thread(() -> travailler(l, t, numero), "envoi").start(); return START_NOT_STICKY;
    }
    /** À partir d'Android 15, un envoi de plus de six heures est arrêté par le système. */
    @Override public void onTimeout(int numero, int type) { annuler(); stopSelf(); }

    private void travailler(ArrayList<Uri> l, String texte, int numero) {
        int fait = 0; String fin, suite = ""; Pc pc = Pc.garde(this);
        try {
            if (pc == null) throw new Lien.Refus("Relie d'abord ton PC.");
            try (Lien k = Lien.ouvrir(this, pc, "envoi")) {
                lien = k; k.patienter(60000);
                if (texte != null) { k.envoyer('T', texte.getBytes(StandardCharsets.UTF_8)); reponse(k); }
                if (l != null) for (Uri u : l) { if (stop) break; fichier(k, u, fait, l.size()); fait++; }
                if (!stop) k.envoyer('S', new byte[0]);
            }
            fin = stop ? "Envoi annulé" : texte != null ? "Texte envoyé à " + pc.nom : fait == 1 ? "Envoyé à " + pc.nom : fait + " fichiers envoyés à " + pc.nom; suite = stop ? "" : texte != null ? "Il est prêt à être collé." : "Dans le dossier Téléchargements du PC.";
        } catch (IOException | RuntimeException e) {
            Log.w("Limpide", "envoi", e); fin = stop ? "Envoi annulé" : "Envoi interrompu"; suite = stop ? "" : e instanceof Lien.Refus ? e.getMessage() : e instanceof Illisible ? "Un fichier est illisible." : "Vérifie que le PC est allumé, sur le même Wi-Fi, et que la réception est activée."; if (!stop && fait > 0) suite += " " + fait + " sur " + l.size() + " déjà reçus.";
        }
        lien = null; enCours = false; dire(fin, suite, 1); stopForeground(STOP_FOREGROUND_REMOVE);
        if (change == null && !stop) getSystemService(NotificationManager.class).notify(3, base().setContentTitle(fin).setContentText(suite).setAutoCancel(true).build()); stopSelf(numero);
    }
    private static final class Illisible extends IOException { Illisible(Exception e) { super(e); } }

    private void fichier(Lien k, Uri u, int rang, int total) throws IOException {
        String nom = null; long taille = -1, date = 0;
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) { int a = c.getColumnIndex(OpenableColumns.DISPLAY_NAME), b = c.getColumnIndex(OpenableColumns.SIZE), m = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED); if (a >= 0) nom = c.getString(a); if (b >= 0 && !c.isNull(b)) taille = c.getLong(b); if (m >= 0 && !c.isNull(m)) date = c.getLong(m); }
        } catch (RuntimeException e) { /* l'appli ne dit ni le nom ni la taille : on envoie quand même */ }
        if (nom == null || nom.trim().isEmpty()) nom = "Fichier"; nom = nom.replaceAll("\\p{Cntrl}", " ");
        if (nom.indexOf('.') < 0) { String x = MimeTypeMap.getSingleton().getExtensionFromMimeType(getContentResolver().getType(u)); if (x != null) nom += "." + x; }
        InputStream f; try { f = getContentResolver().openInputStream(u); if (f == null) throw new IOException(); } catch (IOException | RuntimeException e) { throw new Illisible(e); }
        try (InputStream g = f) {
            k.envoyer('D', (nom + "\n" + taille + "\n" + date).getBytes(StandardCharsets.UTF_8)); byte[] b = new byte[1 << 17]; long va = 0, dit = 0; String t = total > 1 ? (rang + 1) + " sur " + total : "Envoi en cours";
            while (!stop) { int n; try { n = g.read(b); } catch (IOException e) { throw new Illisible(e); } if (n < 0) break; k.envoyer('d', b, n); va += n; long m = SystemClock.elapsedRealtime(); if (m - dit > 250) { dit = m; dire(t, nom, (rang + (taille > 0 ? Math.min(1, va / (double) taille) : 0)) / total); } }
            if (stop) throw new IOException("annulé"); k.envoyer('f', new byte[0]); reponse(k);
        }
    }
    private static void reponse(Lien k) throws IOException { do { if (!k.lire()) throw new IOException("coupé"); } while (k.type == 'P'); if (k.type != 'R') throw new Lien.Refus(k.type == 'N' ? k.texte() : "Réponse inconnue"); }

    private void dire(String e, String d, double p) { etat = e; detail = d; part = p; Runnable c = change; if (c != null) c.run(); if (enCours) getSystemService(NotificationManager.class).notify(2, notification()); }
    private Notification.Builder base() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("envoi", "Envoi au PC", NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(this, "envoi").setSmallIcon(R.drawable.ic_petit).setContentIntent(PendingIntent.getActivity(this, 2, new Intent(this, Accueil.class), PendingIntent.FLAG_IMMUTABLE));
    }
    private Notification notification() { return base().setContentTitle(etat).setContentText(detail).setProgress(1000, (int) (part * 1000), part <= 0).setOngoing(true).build(); }
}
