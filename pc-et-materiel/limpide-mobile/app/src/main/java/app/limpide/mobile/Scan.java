package app.limpide.mobile;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Lit le QR code du PC. L'image ne quitte pas le téléphone. */
public final class Scan extends Activity implements TextureView.SurfaceTextureListener {
    private TextureView vue; private TextView aide; private HandlerThread fil; private Handler h; private CameraDevice camera; private ImageReader images; private volatile boolean lu, ferme = true; private Size taille;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); FrameLayout f = new FrameLayout(this); vue = new TextureView(this); vue.setSurfaceTextureListener(this); f.addView(vue, new FrameLayout.LayoutParams(-1, -1)); float d = getResources().getDisplayMetrics().density;
        aide = Touche.texte(this, "Vise le code affiché sur le PC", 17, Touche.BLANC, true); aide.setGravity(Gravity.CENTER); aide.setBackgroundColor(0xB0101113); int m = (int) (18 * d); aide.setPadding(m, m, m, m + (int) (40 * d)); f.addView(aide, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); setContentView(f);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[] { Manifest.permission.CAMERA }, 1);
    }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) { if (r.length == 0) return; if (r[0] == PackageManager.PERMISSION_GRANTED) ouvrir(); else rate("Sans l'appareil photo, scanne le code avec l'appli Appareil photo du téléphone : le lien s'ouvrira ici."); }
    private void rate(String t) { runOnUiThread(() -> aide.setText(t)); }
    @Override protected void onResume() { super.onResume(); ferme = false; fil = new HandlerThread("camera"); fil.start(); h = new Handler(fil.getLooper()); ouvrir(); }
    @Override protected void onPause() { ferme = true; if (camera != null) { camera.close(); camera = null; } Handler k = h; HandlerThread g = fil; ImageReader i = images; images = null; k.post(() -> { if (i != null) i.close(); g.quitSafely(); }); super.onPause(); }

    private void ouvrir() {
        if (ferme || camera != null || !vue.isAvailable() || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return; CameraManager m = getSystemService(CameraManager.class);
        try {
            String quelle = null; for (String id : m.getCameraIdList()) { Integer face = m.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING); if (quelle == null || face != null && face == CameraCharacteristics.LENS_FACING_BACK) { quelle = id; if (face != null && face == CameraCharacteristics.LENS_FACING_BACK) break; } }
            if (quelle == null) { rate("Aucun appareil photo trouvé."); return; }
            StreamConfigurationMap c = m.getCameraCharacteristics(quelle).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP); taille = null; for (Size s : c.getOutputSizes(ImageFormat.YUV_420_888)) if (s.getWidth() <= 1280 && (taille == null || s.getWidth() * s.getHeight() > taille.getWidth() * taille.getHeight())) taille = s; if (taille == null) taille = new Size(640, 480);
            ImageReader r = images = ImageReader.newInstance(taille.getWidth(), taille.getHeight(), ImageFormat.YUV_420_888, 2); r.setOnImageAvailableListener(this::lire, h); cadrer();
            m.openCamera(quelle, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) { if (ferme) { d.close(); return; } camera = d; filmer(d, r); }
                @Override public void onDisconnected(CameraDevice d) { d.close(); } @Override public void onError(CameraDevice d, int e) { d.close(); rate("L'appareil photo ne répond pas."); }
            }, h);
        } catch (CameraAccessException | RuntimeException e) { Log.w("Limpide", e); rate("L'appareil photo ne répond pas."); }
    }
    private void filmer(CameraDevice d, ImageReader r) {
        try {
            SurfaceTexture t = vue.getSurfaceTexture(); if (t == null) return; t.setDefaultBufferSize(taille.getWidth(), taille.getHeight()); Surface s = new Surface(t); CaptureRequest.Builder q = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW); q.addTarget(s); q.addTarget(r.getSurface()); q.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            d.createCaptureSession(Arrays.asList(s, r.getSurface()), new CameraCaptureSession.StateCallback() { @Override public void onConfigured(CameraCaptureSession x) { if (ferme) return; try { x.setRepeatingRequest(q.build(), null, h); } catch (CameraAccessException | IllegalStateException e) { Log.w("Limpide", e); } } @Override public void onConfigureFailed(CameraCaptureSession x) { rate("L'appareil photo ne répond pas."); } }, h);
        } catch (CameraAccessException | RuntimeException e) { Log.w("Limpide", e); }
    }
    /** La caméra filme en paysage : on garde les proportions en portrait, en remplissant l'écran. */
    private void cadrer() { float l = vue.getWidth(), t = vue.getHeight(), cl = taille.getHeight(), ch = taille.getWidth(), e = Math.max(l / cl, t / ch); Matrix m = new Matrix(); m.setScale(cl * e / l, ch * e / t, l / 2, t / 2); runOnUiThread(() -> vue.setTransform(m)); }

    private final QRCodeReader lecteur = new QRCodeReader(); private byte[] gris;
    private void lire(ImageReader r) {
        try (Image i = r.acquireLatestImage()) {
            if (i == null || lu) return; Image.Plane p = i.getPlanes()[0]; ByteBuffer b = p.getBuffer(); int pas = p.getRowStride(), n = b.remaining(); if (gris == null || gris.length < pas * i.getHeight()) gris = new byte[pas * i.getHeight()]; b.get(gris, 0, Math.min(n, gris.length));
            String t = decoder(new PlanarYUVLuminanceSource(gris, pas, i.getHeight(), 0, 0, i.getWidth(), i.getHeight(), false)); if (t == null) return;
            if (Pc.lire(t) == null) { rate("Ce n'est pas le code de Limpide. Ouvre la page Recopie sur le PC."); return; } lu = true; runOnUiThread(() -> { setResult(RESULT_OK, new Intent().putExtra("code", t)); finish(); });
        } catch (IllegalStateException e) { /* on ferme */ }
    }
    private String decoder(com.google.zxing.LuminanceSource s) {
        Map<DecodeHintType, Object> q = new EnumMap<>(DecodeHintType.class); q.put(DecodeHintType.POSSIBLE_FORMATS, Collections.singletonList(BarcodeFormat.QR_CODE)); q.put(DecodeHintType.TRY_HARDER, true);
        // Selon le thème du PC ou l'écran, le code peut sembler inversé
        for (com.google.zxing.LuminanceSource x : new com.google.zxing.LuminanceSource[] { s, s.invert() }) try { return lecteur.decode(new BinaryBitmap(new HybridBinarizer(x)), q).getText(); } catch (ReaderException e) { /* rien dans cette image */ } finally { lecteur.reset(); } return null;
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int l, int t) { ouvrir(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int l, int t) { if (taille != null) cadrer(); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
}
