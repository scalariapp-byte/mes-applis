package app.limpide.mobile;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/** La connexion chiffrée avec le PC. Le QR code contient l'empreinte de son certificat : personne d'autre sur le Wi-Fi ne peut se faire passer pour lui. */
final class Lien implements Closeable {
    /** Le PC a répondu non, ou ce n'est plus le même : réessayer ne sert à rien. */
    static final class Refus extends IOException { Refus(String t) { super(t); } }

    static final int MAX = 4 << 20;
    private final SSLSocket s; private final Socket brut; private final OutputStream sortie; private final DataInputStream entree;
    byte type; byte[] contenu;

    private Lien(SSLSocket s, Socket brut) throws IOException { this.s = s; this.brut = brut; sortie = s.getOutputStream(); entree = new DataInputStream(new BufferedInputStream(s.getInputStream())); }

    static Lien ouvrir(Context c, Pc pc, String quoi) throws IOException {
        IOException raison = null;
        for (String a : pc.adresses) try { return essayer(c, pc, a, pc.port, quoi); } catch (Refus e) { throw e; } catch (IOException e) { raison = e; }
        InetSocketAddress la = chercher(c, pc);
        if (la != null) { String a = la.getAddress().getHostAddress(); Lien l = essayer(c, pc, a, la.getPort(), quoi); pc.ailleurs(a, la.getPort()).garder(c); return l; }
        throw raison != null ? raison : new IOException("aucune adresse");
    }

    private static Lien essayer(Context c, Pc pc, String adresse, int port, String quoi) throws IOException {
        Socket brut = null, nu;
        try {
            Network n = wifi(c); brut = n != null ? n.getSocketFactory().createSocket() : new Socket();
            nu = brut; brut.setTcpNoDelay(true); brut.connect(new InetSocketAddress(adresse, port), 2500); brut.setSoTimeout(10000);
            final boolean[] autre = new boolean[1];
            SSLContext x = SSLContext.getInstance("TLS"); x.init(null, new TrustManager[] { new Empreinte(pc.empreinte, autre) }, null);
            SSLSocket s = (SSLSocket) x.getSocketFactory().createSocket(brut, adresse, port, true); brut = s;
            s.setEnabledProtocols(new String[] { "TLSv1.2" });
            try { s.startHandshake(); } catch (IOException e) { if (autre[0]) throw new Refus("Ce PC a changé. Scanne de nouveau son QR code."); throw e; }
            Lien l = new Lien(s, nu);
            String moi = (Build.MANUFACTURER + " " + Build.MODEL).replaceAll("\\p{Cntrl}", " ");
            l.sortie.write(new byte[] { 'L', 'I', 'M', 'P', 1 });
            l.envoyer('H', (pc.secret + "\n" + quoi + "\n" + moi).getBytes(StandardCharsets.UTF_8));
            if (!l.lire()) throw new IOException("coupé");
            if (l.type != 'O') throw new Refus(l.type == 'N' ? l.texte() : "Réponse inconnue");
            return l;
        } catch (GeneralSecurityException e) { fermer(brut); throw new IOException(e); } catch (IOException | RuntimeException e) { fermer(brut); throw e; }
    }
    private static void fermer(Socket s) { if (s != null) try { s.close(); } catch (IOException e) { /* déjà fermée */ } }

    private static final class Empreinte implements X509TrustManager {
        final byte[] voulue; final boolean[] autre; Empreinte(byte[] v, boolean[] a) { voulue = v; autre = a; }
        @Override public void checkClientTrusted(X509Certificate[] c, String t) throws CertificateException { throw new CertificateException(); }
        @Override public void checkServerTrusted(X509Certificate[] c, String t) throws CertificateException {
            try { if (c.length > 0 && MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(c[0].getEncoded()), voulue)) return; } catch (GeneralSecurityException e) { throw new CertificateException(e); }
            autre[0] = true; throw new CertificateException("pas le bon PC");
        }
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
    }

    /** Le Wi-Fi ou le câble, même sans Internet : sinon Android passerait parfois par la 4G. */
    private static Network wifi(Context c) {
        ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
        for (Network n : m.getAllNetworks()) { NetworkCapabilities k = m.getNetworkCapabilities(n); if (k != null && !k.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && (k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || k.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return n; }
        return null;
    }

    /** La box a donné une autre adresse au PC : on l'appelle sur tout le réseau. */
    private static InetSocketAddress chercher(Context c, Pc pc) {
        try (DatagramSocket d = new DatagramSocket()) {
            Network n = wifi(c); if (n != null) n.bindSocket(d); d.setBroadcast(true); d.setSoTimeout(700);
            byte[] q = ("LIMPIDE? " + pc.repere()).getBytes(StandardCharsets.US_ASCII); Set<InetAddress> ou = new LinkedHashSet<>(); ou.add(InetAddress.getByName("255.255.255.255"));
            for (NetworkInterface i : Collections.list(NetworkInterface.getNetworkInterfaces())) if (i.isUp() && !i.isLoopback()) for (InterfaceAddress a : i.getInterfaceAddresses()) if (a.getBroadcast() != null) ou.add(a.getBroadcast());
            for (int essai = 0; essai < 3; essai++) {
                for (InetAddress a : ou) try { d.send(new DatagramPacket(q, q.length, a, 8432)); } catch (IOException e) { /* ce réseau-là refuse */ }
                try {
                    DatagramPacket r = new DatagramPacket(new byte[64], 64); d.receive(r); String[] t = new String(r.getData(), 0, r.getLength(), StandardCharsets.US_ASCII).split(" ");
                    if (t.length == 3 && t[0].equals("LIMPIDE!") && t[1].equals(pc.repere()) && Pc.locale(r.getAddress().getHostAddress())) { int p = Integer.parseInt(t[2]); if (p > 0 && p < 65536) return new InetSocketAddress(r.getAddress(), p); }
                } catch (SocketTimeoutException | NumberFormatException e) { /* on redemande */ }
            }
        } catch (IOException | RuntimeException e) { /* pas trouvé */ }
        return null;
    }

    synchronized void envoyer(char type, byte[] d, int n) throws IOException {
        sortie.write(ByteBuffer.allocate(5).put((byte) type).putInt(n).array()); sortie.write(d, 0, n); sortie.flush();
    }
    void envoyer(char type, byte[] d) throws IOException { envoyer(type, d, d.length); }

    /** Faux quand le PC a raccroché. */
    boolean lire() throws IOException {
        int t = entree.read(); if (t < 0) return false; int n = entree.readInt(); if (n < 0 || n > MAX) throw new IOException("message trop long");
        type = (byte) t; contenu = new byte[n]; entree.readFully(contenu); return true;
    }
    String texte() { return new String(contenu, StandardCharsets.UTF_8); }
    void patienter(int ms) throws IOException { s.setSoTimeout(ms); }
    /** On coupe la prise elle-même : fermer poliment attendrait un envoi bloqué. */
    @Override public void close() { fermer(brut); }
}
