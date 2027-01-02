package app.limpide.mobile;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.ArrayList;

/** La petite fenêtre du menu Partager. On peut la fermer : l'envoi continue dans la notification. */
public final class Partage extends Activity {
    private TextView titre, detail; private ProgressBar barre; private Touche bouton;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); float d = getResources().getDisplayMetrics().density; int m = (int) (22 * d); LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(m, m, m, m);
        android.graphics.drawable.GradientDrawable f = new android.graphics.drawable.GradientDrawable(); f.setColor(0xFF191B1F); f.setCornerRadius(20 * d); f.setStroke((int) d, 0x24FFFFFF); l.setBackground(f);
        titre = Touche.texte(this, "", 19, Touche.BLANC, true); detail = Touche.texte(this, "", 14, Touche.GRIS, false); titre.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE); barre = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); barre.setMax(1000);
        Touche.poser(l, titre, 0); Touche.poser(l, detail, 4); Touche.poser(l, barre, 14); bouton = new Touche(this, "Annuler", false, false, () -> { if (Envoi.enCours) Envoi.annuler(); else if (Pc.garde(this) == null) startActivity(new Intent(this, Accueil.class)); finish(); }); Touche.poser(l, bouton, 16); setContentView(l);
        if (b == null) lancer(getIntent());
    }
    private void lancer(Intent i) {
        if (Pc.garde(this) == null) { Envoi.etat = "Relie d'abord ton PC"; Envoi.detail = "Ouvre Limpide mobile et scanne le code affiché sur le PC."; return; }
        if (Envoi.enCours) return;
        ArrayList<Uri> l = new ArrayList<>();
        if (Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())) { ArrayList<Uri> x = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM); if (x != null) l.addAll(x); } else { Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM); if (u != null) l.add(u); }
        // Seulement ce qu'une autre appli a le droit de nous donner : jamais un fichier désigné par son chemin, qui pourrait être à nous
        l.removeIf(u -> u == null || !"content".equals(u.getScheme()));
        String t = l.isEmpty() ? i.getStringExtra(Intent.EXTRA_TEXT) : null; if (l.isEmpty() && (t == null || t.trim().isEmpty())) { Envoi.etat = "Rien à envoyer"; Envoi.detail = ""; return; }
        Envoi.etat = "Connexion…"; Envoi.detail = ""; Envoi.part = 0; Envoi.enCours = true;
        Intent s = new Intent(this, Envoi.class).putParcelableArrayListExtra("liste", l).putExtra("texte", t != null && t.length() > 60000 ? t.substring(0, 60000) : t);
        if (!l.isEmpty()) { ClipData c = ClipData.newRawUri("", l.get(0)); for (int k = 1; k < l.size(); k++) c.addItem(new ClipData.Item(l.get(k))); s.setClipData(c); s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); }
        try { startForegroundService(s); } catch (RuntimeException e) { Envoi.enCours = false; Envoi.etat = "Envoi refusé"; Envoi.detail = "L'autre appli n'a pas donné accès à ce fichier."; }
    }
    private void montrer() { titre.setText(Envoi.etat); detail.setText(Envoi.detail); detail.setVisibility(Envoi.detail.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE); barre.setVisibility(Envoi.enCours ? android.view.View.VISIBLE : android.view.View.GONE); barre.setProgress((int) (Envoi.part * 1000)); bouton.setText(Envoi.enCours ? "Annuler" : Pc.garde(this) == null ? "Ouvrir Limpide mobile" : "Fermer"); }
    @Override protected void onStart() { super.onStart(); Envoi.change = () -> runOnUiThread(this::montrer); montrer(); }
    @Override protected void onStop() { super.onStop(); Envoi.change = null; }
}
