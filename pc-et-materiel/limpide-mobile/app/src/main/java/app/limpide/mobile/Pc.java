package app.limpide.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;
import java.util.ArrayList;
import java.util.List;

/** Le PC relié : où le trouver, et de quoi être sûr que c'est bien lui. */
final class Pc {
    final String nom, secret; final byte[] empreinte; final int port; final List<String> adresses;

    private Pc(String nom, String secret, byte[] empreinte, int port, List<String> adresses) { this.nom = nom; this.secret = secret; this.empreinte = empreinte; this.port = port; this.adresses = adresses; }

    /** Lit le QR code du PC ; null si ce n'en est pas un. */
    static Pc lire(String texte) {
        try {
            Uri u = Uri.parse(texte);
            if (!"limpide".equals(u.getScheme()) || !"pc".equals(u.getHost())) return null;
            String s = u.getQueryParameter("s"), n = u.getQueryParameter("n"); int p = Integer.parseInt(u.getQueryParameter("p"));
            byte[] e = Base64.decode(u.getQueryParameter("e"), Base64.URL_SAFE);
            List<String> l = new ArrayList<>();
            for (String a : u.getQueryParameter("a").split(",")) if (locale(a)) l.add(a);
            if (s == null || s.length() < 16 || s.length() > 64 || e.length != 32 || p < 1 || p > 65535 || l.isEmpty() || l.size() > 8) return null;
            if (n == null || n.trim().isEmpty()) n = "PC"; n = n.replaceAll("\\p{Cntrl}", " ").trim(); if (n.length() > 40) n = n.substring(0, 40);
            return new Pc(n, s, e, p, l);
        } catch (RuntimeException x) { return null; }
    }

    /** Une adresse du réseau de la maison : on ne se relie jamais à un PC sur Internet. */
    static boolean locale(String a) {
        String[] m = a.split("\\."); if (m.length != 4) return false; int[] b = new int[4];
        try { for (int i = 0; i < 4; i++) { b[i] = Integer.parseInt(m[i]); if (b[i] < 0 || b[i] > 255) return false; } } catch (NumberFormatException e) { return false; }
        return b[0] == 10 || b[0] == 192 && b[1] == 168 || b[0] == 172 && b[1] >= 16 && b[1] < 32 || b[0] == 169 && b[1] == 254;
    }

    Pc ailleurs(String adresse, int port) { List<String> l = new ArrayList<>(adresses); l.remove(adresse); l.add(0, adresse); while (l.size() > 8) l.remove(8); return new Pc(nom, secret, empreinte, port, l); }

    /** Ce que le téléphone dit tout haut pour retrouver le PC quand son adresse a changé. Ça ne révèle rien. */
    String repere() { StringBuilder b = new StringBuilder(); for (int i = 0; i < 8; i++) b.append(String.format("%02x", empreinte[i])); return b.toString(); }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("pc", Context.MODE_PRIVATE); }
    static Pc garde(Context c) { String t = prefs(c).getString("pc", null); return t == null ? null : lire(t); }
    void garder(Context c) {
        prefs(c).edit().putString("pc", new Uri.Builder().scheme("limpide").authority("pc").appendQueryParameter("n", nom).appendQueryParameter("a", String.join(",", adresses)).appendQueryParameter("p", "" + port)
            .appendQueryParameter("e", Base64.encodeToString(empreinte, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING)).appendQueryParameter("s", secret).build().toString()).apply();
    }
    static void oublier(Context c) { prefs(c).edit().remove("pc").apply(); }
    static boolean option(Context c, String n, boolean defaut) { return prefs(c).getBoolean(n, defaut); }
    static void option(Context c, String n, boolean defaut, boolean v) { prefs(c).edit().putBoolean(n, v).apply(); }
}
