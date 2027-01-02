package com.fluttercandies.photo_manager.boundsprobe;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import androidx.exifinterface.media.ExifInterface;
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/** Standalone synthetic MediaStore experiment, not a plugin integration test.
 * Mirrors IDBUtils.saveImage/insertUri and Cursor.toAssetEntity at 464abb67.
 * Provider scan activity is not counted as app-side EXIF parsing. */
public final class SaveScanProbe extends Instrumentation {
    private static final String[] COLUMNS = {"_id", "width", "height", "orientation", "datetaken", "mime_type", "media_type", "is_pending", "_data"};
    private static final int MAX_BYTES = 65536;
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    private static void check(boolean condition, String why) { if (!condition) throw new AssertionError(why); }
    private static byte[] fixture(Context context, String name) throws Exception {
        try (InputStream in = context.getAssets().open(name); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) != -1) { check(out.size() + n <= MAX_BYTES, "fixture too large"); out.write(buf, 0, n); }
            return out.toByteArray();
        }
    }
    private static InputStream source(File f, byte[] bytes, boolean path) throws Exception {
        return path ? new FileInputStream(f) : new ByteArrayInputStream(bytes);
    }
    private static JSONObject query(ContentResolver cr, Uri uri, String selection, String[] args, boolean files) throws Exception {
        String[] columns = files ? COLUMNS : new String[]{"_id", "width", "height", "orientation", "datetaken", "mime_type", "is_pending", "_data"};
        try (Cursor c = cr.query(uri, columns, selection, args, null)) {
            if (c == null || !c.moveToFirst()) throw new IllegalStateException("missing provider row");
            JSONObject obj = new JSONObject();
            for (String k : columns) {
                int i = c.getColumnIndexOrThrow(k);
                if (c.isNull(i)) obj.put(k, JSONObject.NULL);
                else if (k.equals("_data") || k.equals("mime_type")) obj.put(k, c.getString(i));
                else obj.put(k, c.getLong(i));
            }
            check(!c.moveToNext(), "expected exactly one row");
            // Path is synthetic and owned by this test. Record existence, not the path.
            String path = obj.optString("_data", "");
            obj.put("pathExists", !path.isEmpty() && new File(path).exists()); obj.remove("_data");
            return obj;
        }
    }
    private static JSONObject fileRow(ContentResolver cr, long id) throws Exception {
        return query(cr, MediaStore.Files.getContentUri("external"), "_id = ?", new String[]{Long.toString(id)}, true);
    }
    private static boolean syntheticRowExists(ContentResolver cr, long id, String expectedName) throws Exception {
        try (Cursor c = cr.query(MediaStore.Files.getContentUri("external"), new String[]{"_id", "_display_name"}, "_id = ?", new String[]{Long.toString(id)}, null)) {
            if (c == null) throw new IllegalStateException("cleanup query returned null");
            if (!c.moveToFirst()) return false;
            check(c.getLong(0) == id && expectedName.equals(c.getString(1)) && !c.moveToNext(), "cleanup row identity mismatch");
            return true;
        }
    }
    private static JSONObject hydrate(ContentResolver cr, Uri imageUri, JSONObject row, boolean probeDimensions) throws Exception {
        JSONObject out = new JSONObject(row.toString());
        int w = row.optInt("width", 0), h = row.optInt("height", 0), opens = 0;
        // Existing save-return calls getAssetEntity with default checkIfExists=true.
        // Deliberately model the conversion, not the actual Kotlin plugin invocation.
        if (probeDimensions && (w == 0 || h == 0) && row.optInt("media_type", 0) == 1 && !row.optString("mime_type", "").contains("svg")) {
            opens++;
            try (InputStream in = cr.openInputStream(imageUri)) {
                if (in != null) {
                    ExifInterface exif = new ExifInterface(in);
                    String ew = exif.getAttribute(ExifInterface.TAG_IMAGE_WIDTH), eh = exif.getAttribute(ExifInterface.TAG_IMAGE_LENGTH);
                    if (ew != null) w = Integer.parseInt(ew);
                    if (eh != null) h = Integer.parseInt(eh);
                }
            } catch (Exception e) { out.put("fallbackError", e.getClass().getSimpleName()); }
        }
        out.put("width", w); out.put("height", h); out.put("fallbackOpens", opens);
        return out;
    }
    private static JSONObject run(Context context, String name, boolean path, boolean baseline, Integer explicitOrientation) throws Exception {
        JSONObject out = new JSONObject();
        out.put("api", Build.VERSION.SDK_INT); out.put("fixture", name); out.put("overload", path ? "file" : "bytes");
        out.put("profile", baseline ? "baseline" : "skip-preparse"); out.put("explicitOrientation", explicitOrientation == null ? JSONObject.NULL : explicitOrientation);
        byte[] bytes = fixture(context, name); out.put("bytes", bytes.length);
        File f = File.createTempFile("save-probe-", ".fixture", context.getCacheDir());
        Uri uri = null; ContentResolver cr = context.getContentResolver();
        String title = "pm-scan-" + UUID.randomUUID() + "-" + name;
        try {
            try (FileOutputStream os = new FileOutputStream(f)) { os.write(bytes); }
            int width = 0, height = 0, rotation = 0, preOpens = 0;
            if (baseline) {
                preOpens++;
                try (InputStream in = source(f, bytes, path)) {
                    ExifInterface exif = new ExifInterface(in);
                    width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0);
                    height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0);
                    rotation = exif.getRotationDegrees();
                }
            }
            if (explicitOrientation != null) rotation = explicitOrientation;
            out.put("preparseOpens", preOpens); out.put("insertedWidth", width); out.put("insertedHeight", height); out.put("insertedOrientation", rotation);
            ContentValues v = new ContentValues();
            v.put("media_type", 1); v.put("description", "Synthetic image save probe");
            v.put("_display_name", title); v.put("title", title);
            v.put("mime_type", name.endsWith(".jpg") ? "image/jpeg" : name.endsWith(".png") ? "image/png" : "image/tiff");
            long timestamp = System.currentTimeMillis()/1000;
            v.put("date_added", timestamp); v.put("date_modified", timestamp); v.put("datetaken", 1690000000000L);
            v.put("width", width); v.put("height", height); v.put("orientation", rotation);
            v.put("relative_path", "Pictures/PM-Synthetic-Save-Probe/"); v.put("is_pending", 1);
            uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IllegalStateException("insert returned null");
            long id = ContentUris.parseId(uri); Uri imageUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
            try (InputStream in = source(f, bytes, path); OutputStream os = cr.openOutputStream(uri)) {
                check(os != null, "missing output stream"); byte[] buffer = new byte[4096]; int n;
                while ((n = in.read(buffer)) != -1) os.write(buffer, 0, n);
            }
            out.put("beforePublish", query(cr, uri, null, null, false));
            ContentValues publish = new ContentValues(); publish.put("is_pending", 0);
            out.put("publishUpdatedRows", cr.update(uri, publish, null, null)); cr.notifyChange(uri, null);
            JSONObject raw = fileRow(cr, id); out.put("rawAfterPublish", raw);
            JSONObject returned = hydrate(cr, imageUri, raw, true); out.put("modeledSaveReturn", returned);
            out.put("totalMetadataOpensAtReturn", preOpens + returned.getInt("fallbackOpens"));
            // Negative control: override only the local row object, never mutate provider dimensions.
            if (name.equals("rotated.jpg") && explicitOrientation == null && !baseline && !path) {
                JSONObject zero = new JSONObject(raw.toString()); zero.put("width", 0); zero.put("height", 0);
                JSONObject withFallback = hydrate(cr, imageUri, zero, true), noFallback = hydrate(cr, imageUri, zero, false);
                check(withFallback.getInt("fallbackOpens") == 1 && noFallback.getInt("fallbackOpens") == 0, "negative control missed");
                out.put("zeroRowExistingFallback", withFallback); out.put("zeroRowSkipCandidate", noFallback);
            }
            Thread.sleep(250);
            JSONObject later = fileRow(cr, id); out.put("rawLater", later); out.put("modeledLaterLookup", hydrate(cr, imageUri, later, true));
            out.put("ok", true);
        } catch (Exception e) { out.put("ok", false); out.put("error", e.getClass().getSimpleName() + ": " + e.getMessage()); }
        finally {
            if (uri != null) {
                try {
                    long id = ContentUris.parseId(uri);
                    out.put("cleanupRows", cr.delete(uri, null, null));
                    // Older providers can return zero even when the row is already absent.
                    // Verify the exact owned synthetic row and retry only its primary-volume URI if necessary.
                    if (syntheticRowExists(cr, id, title)) {
                        Uri primary = ContentUris.withAppendedId(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), id);
                        out.put("cleanupPrimaryRows", cr.delete(primary, null, null));
                    }
                    out.put("cleanupVerifiedAbsent", !syntheticRowExists(cr, id, title));
                } catch (Exception e) { out.put("cleanupError", e.getClass().getSimpleName()); }
            }
            if (!f.delete()) Log.w("SaveScanProbe", "cache fixture deletion failed");
        }
        return out;
    }
    @Override public void onStart() {
        Bundle result = new Bundle(); StringBuilder report = new StringBuilder();
        try {
            Context context = getTargetContext(); check(Build.VERSION.SDK_INT >= 29, "Q+ probe only");
            int total = 0, jpegOK = 0, zeroChecks = 0, cleanupRemaining = 0;
            for (boolean path : new boolean[]{false, true}) for (boolean baseline : new boolean[]{true, false}) {
                for (int i = 0; i < 4; i++) {
                    String name = i < 2 ? "rotated.jpg" : i == 2 ? "control.png" : "near-ifd.tiff";
                    JSONObject row = run(context, name, path, baseline, i == 1 ? Integer.valueOf(180) : null);
                    String line = row.toString(); report.append(line).append('\n'); Log.i("SaveScanProbe", line); total++;
                    if (row.optBoolean("ok") && name.equals("rotated.jpg")) jpegOK++;
                    if (row.has("zeroRowExistingFallback")) zeroChecks++;
                    // Android 10 can return zero from both deletes while the verified owned row remains.
                    // Keep cleanup failure distinct from the save observation. This APK is run only
                    // on a fresh disposable emulator; at most 16 uniquely named synthetic rows remain.
                    check(!row.has("cleanupError"), "synthetic row identity or cleanup query failed");
                    if (row.has("cleanupRows") && !row.optBoolean("cleanupVerifiedAbsent")) cleanupRemaining++;
                }
            }
            check(total == 16 && jpegOK == 8 && zeroChecks == 1, "missing normal JPEG/provider or negative-control result: " + jpegOK + "/8, zero=" + zeroChecks);
            report.append("SAVE_SCAN_PROBE_COMPLETE count=16 jpeg=8 zero=1 cleanupRemaining=").append(cleanupRemaining).append('\n'); result.putString("stream", "\n" + report); finish(Activity.RESULT_OK, result);
        } catch (Throwable t) { result.putString("stream", "\n" + report + "SAVE_SCAN_PROBE_FAILED " + Log.getStackTraceString(t)); finish(Activity.RESULT_CANCELED, result); }
    }
}
