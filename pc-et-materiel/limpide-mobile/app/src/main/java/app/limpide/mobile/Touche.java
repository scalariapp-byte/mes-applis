package app.limpide.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Une touche de clavier en relief, comme dans Limpide : elle s'enfonce sous le doigt. */
final class Touche extends Button {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Path coupe = new Path(); private final float d; private final boolean claire, toile;

    Touche(Context c, String t, boolean claire, boolean toile, Runnable clic) {
        super(c); d = getResources().getDisplayMetrics().density; this.claire = claire; this.toile = toile;
        setText(t); setAllCaps(false); setTextSize(TypedValue.COMPLEX_UNIT_SP, toile ? 19 : 16); setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); setTextColor(claire ? 0xFF111315 : 0xFFF2F4F6);
        setBackground(null); setStateListAnimator(null); setGravity(Gravity.CENTER); setMinHeight((int) (54 * d)); int m = (int) (16 * d); setPadding(m, (int) (8 * d), m, (int) (13 * d)); setOnClickListener(v -> clic.run());
    }
    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float l = getWidth(), h = getHeight(), coin = 13 * d, bas = isPressed() ? 2 * d : 5 * d, pose = isPressed() ? 3 * d : 0; setAlpha(isEnabled() ? 1 : .45f);
        p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(0, 0, 0, h, claire ? 0xFFB4B9C0 : 0xFF232529, claire ? 0xFF7C828A : 0xFF08090A, Shader.TileMode.CLAMP)); r.set(0, pose, l, h); c.drawRoundRect(r, coin, coin, p);
        r.set(d, pose + d, l - d, h - bas); p.setShader(new LinearGradient(0, r.top, 0, r.bottom, claire ? 0xFFFFFFFF : 0xFF3A3D43, claire ? 0xFFD9DDE2 : 0xFF232529, Shader.TileMode.CLAMP)); c.drawRoundRect(r, coin - d, coin - d, p); p.setShader(null);
        if (toile) { c.save(); coupe.reset(); coupe.addRoundRect(r, coin - d, coin - d, Path.Direction.CW); c.clipPath(coupe); toile(c, p, r.right, r.top, h * 1.5f, claire ? 0x22000000 : 0x3CFFFFFF, d); toile(c, p, r.left, r.bottom, h, claire ? 0x18000000 : 0x26FFFFFF, d); c.restore(); }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(claire ? 0x66FFFFFF : 0x2EFFFFFF); c.drawRoundRect(r, coin - d, coin - d, p); p.setStyle(Paint.Style.FILL);
        if (isFocused()) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(0xFF8AB4F8); r.inset(2 * d, 2 * d); c.drawRoundRect(r, coin, coin, p); p.setStyle(Paint.Style.FILL); }
        c.save(); c.translate(0, pose); super.onDraw(c); c.restore();
    }

    /** Une toile d'araignée qui part d'un coin. */
    static void toile(Canvas c, Paint p, float x, float y, float taille, int couleur, float d) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(couleur); int rayons = 16; Path t = new Path();
        for (int i = 0; i < rayons; i++) { double a = i * 2 * Math.PI / rayons + .1; t.moveTo(x, y); t.lineTo(x + (float) Math.cos(a) * taille, y + (float) Math.sin(a) * taille); }
        for (int k = 1; k <= 6; k++) { float q = taille * k / 6.3f; for (int i = 0; i < rayons; i++) { double a = i * 2 * Math.PI / rayons + .1, b = a + 2 * Math.PI / rayons, m = (a + b) / 2; t.moveTo(x + (float) Math.cos(a) * q, y + (float) Math.sin(a) * q); t.quadTo(x + (float) Math.cos(m) * q * .86f, y + (float) Math.sin(m) * q * .86f, x + (float) Math.cos(b) * q, y + (float) Math.sin(b) * q); } }
        c.drawPath(t, p); p.setStyle(Paint.Style.FILL);
    }

    // ---- Petites aides pour composer un écran ----
    static TextView texte(Context c, String t, int taille, int couleur, boolean gras) { TextView v = new TextView(c); v.setText(t); v.setTextSize(TypedValue.COMPLEX_UNIT_SP, taille); v.setTextColor(couleur); v.setLineSpacing(0, 1.15f); if (gras) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return v; }
    static void poser(LinearLayout l, View v, int haut) { LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, -2); q.topMargin = (int) (haut * l.getResources().getDisplayMetrics().density); l.addView(v, q); }
    static final int BLANC = Color.rgb(242, 244, 246), GRIS = Color.rgb(163, 169, 177);
}
