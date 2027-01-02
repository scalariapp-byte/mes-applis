package app.limpide.mobile;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;

/** L'unique écran de l'appli : relier le PC, montrer l'écran, envoyer des fichiers. */
public final class Accueil extends Activity {
    private static final int SCAN = 1, ACCORD = 2, FICHIERS = 3, MICRO = 4;
    private LinearLayout tout;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); float d = getResources().getDisplayMetrics().density; int m = (int) (22 * d);
        ScrollView s = new ScrollView(this) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) { super.onDraw(c); Touche.toile(c, p, getWidth(), 0, Math.min(getWidth(), 460 * d), 0x1CFFFFFF, d); }
        };
        s.setWillNotDraw(false); s.setFillViewport(true); tout = new LinearLayout(this); tout.setOrientation(LinearLayout.VERTICAL); tout.setPadding(m, m, m, m); LinearLayout cadre = new LinearLayout(this); cadre.setGravity(android.view.Gravity.CENTER_HORIZONTAL); cadre.addView(tout, new LinearLayout.LayoutParams((int) Math.min(getResources().getDisplayMetrics().widthPixels, 560 * d), -2)); s.addView(cadre, new ScrollView.LayoutParams(-1, -2));
        s.setOnApplyWindowInsetsListener((v, i) -> { if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets x = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); v.setPadding(x.left, x.top, x.right, x.bottom); } else v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom()); return i; });
        setContentView(s); if (b == null) lien(getIntent());
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); lien(i); }
    @Override protected void onStart() { super.onStart(); Ecran.change = () -> runOnUiThread(this::dessiner); dessiner(); }
    @Override protected void onStop() { super.onStop(); Ecran.change = null; }

    /** Un lien peut venir de n'importe où : on demande toujours avant de faire confiance à un PC. */
    private void lien(Intent i) { if (i == null || !Intent.ACTION_VIEW.equals(i.getAction()) || i.getData() == null) return; proposer(i.getDataString()); i.setData(null); i.setAction(null); }
    private void proposer(String t) {
        Pc p = Pc.lire(t); if (p == null) { mot("Ce n'est pas le code de Limpide", "Sur le PC, ouvre Limpide, page Recopie, et scanne le code affiché."); return; }
        new AlertDialog.Builder(this).setTitle("Relier à « " + p.nom + " » ?").setMessage("Accepte seulement si ce code est affiché sur ton PC. Ton écran et tes fichiers iront vers lui.").setPositiveButton("Relier", (x, n) -> { p.garder(this); Ecran.dernier = null; dessiner(); }).setNegativeButton("Annuler", null).show();
    }
    private void mot(String t, String d) { new AlertDialog.Builder(this).setTitle(t).setMessage(d).setPositiveButton("OK", null).show(); }

    private void dessiner() {
        tout.removeAllViews(); Pc pc = Pc.garde(this); String etat = Ecran.etat; boolean ici = etat != null;
        Touche.poser(tout, Touche.texte(this, "Limpide mobile", 28, Touche.BLANC, true), 18);
        TextView e = Touche.texte(this, pc == null ? "Aucun PC relié" : ici ? etat : "Relié à " + pc.nom, 16, ici && Ecran.relie ? 0xFF8FE3A6 : Touche.GRIS, false); e.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); Touche.poser(tout, e, 4);
        if (pc == null) {
            Touche.poser(tout, new Touche(this, "Scanner le code du PC", true, true, this::scanner), 34);
            Touche.poser(tout, Touche.texte(this, "1. Sur le PC, ouvre Limpide, puis Recopie.\n2. Active « Téléphone Android ».\n3. Scanne le code affiché.\n\nLe téléphone et le PC doivent être sur le même Wi-Fi.", 15, Touche.GRIS, false), 24); return;
        }
        Touche g = new Touche(this, ici ? "Arrêter" : "Afficher l'écran sur le PC", !ici, true, () -> { if (Ecran.etat != null) Ecran.arret(this); else demander(); }); g.setMinHeight((int) (92 * getResources().getDisplayMetrics().density)); Touche.poser(tout, g, 34);
        if (!ici && Ecran.dernier != null) Touche.poser(tout, Touche.texte(this, Ecran.dernier, 14, 0xFFFFB4A9, false), 12);
        Touche.poser(tout, new Touche(this, "Envoyer des fichiers", false, false, this::choisir), 14);
        if (Build.VERSION.SDK_INT >= 29) Touche.poser(tout, inter("Avec le son", "Le son des applis joue aussi sur le PC.", "son", ici), 26);
        Touche.poser(tout, inter("Image légère", "Si le Wi-Fi est lent ou le PC ancien.", "leger", ici), 14);
        Touche.poser(tout, new Touche(this, "Changer de PC", false, false, () -> new AlertDialog.Builder(this).setTitle("Oublier « " + pc.nom + " » ?").setMessage("Il faudra scanner un code pour relier un PC.").setPositiveButton("Oublier", (x, n) -> { Pc.oublier(this); dessiner(); }).setNegativeButton("Annuler", null).show()), 26); tout.getChildAt(tout.getChildCount() - 1).setEnabled(!ici);
        Touche.poser(tout, Touche.texte(this, "Depuis n'importe quelle appli : Partager, puis « Envoyer au PC ». Les vidéos protégées, comme Netflix, restent noires.", 13, Touche.GRIS, false), 20);
    }
    private View inter(String t, String d, String cle, boolean gele) {
        Switch s = new Switch(this); s.setText(t + "\n" + d); s.setTextColor(Touche.BLANC); s.setTextSize(15); s.setChecked(Pc.option(this, cle, false)); s.setEnabled(!gele);
        s.setOnCheckedChangeListener((v, oui) -> { Pc.option(this, cle, false, oui); if (oui && cle.equals("son") && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[] { Manifest.permission.RECORD_AUDIO }, MICRO); }); return s;
    }

    private void scanner() { startActivityForResult(new Intent(this, Scan.class), SCAN); }
    private void choisir() { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), FICHIERS); }
    private void demander() {
        if (Build.VERSION.SDK_INT >= 33 && !Pc.option(this, "demande", false) && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) { Pc.option(this, "demande", false, true); requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, ACCORD); return; }
        startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), ACCORD);
    }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) {
        if (q == ACCORD) demander(); else if (q == MICRO && (r.length == 0 || r[0] != PackageManager.PERMISSION_GRANTED)) { Pc.option(this, "son", false, false); dessiner(); }
    }
    @Override protected void onActivityResult(int q, int r, Intent i) {
        if (r != RESULT_OK || i == null) return;
        if (q == SCAN) proposer(i.getStringExtra("code")); else if (q == ACCORD) startForegroundService(new Intent(this, Ecran.class).putExtra("accord", i));
        else if (q == FICHIERS) { ArrayList<Uri> l = new ArrayList<>(); ClipData c = i.getClipData(); if (c != null) for (int k = 0; k < c.getItemCount(); k++) l.add(c.getItemAt(k).getUri()); else if (i.getData() != null) l.add(i.getData()); if (!l.isEmpty()) startActivity(new Intent(this, Partage.class).setAction(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, l)); }
    }
}
