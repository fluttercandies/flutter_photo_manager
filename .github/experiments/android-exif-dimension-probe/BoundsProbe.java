package com.fluttercandies.photo_manager.boundsprobe;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;
import androidx.exifinterface.media.ExifInterface;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Map;

public final class BoundsProbe extends Instrumentation {
    private static final int MAX_BYTES = 4 * 1024 * 1024;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
    private static int merge(int stored, int candidate) {
        return stored > 0 || candidate <= 0 ? stored : candidate;
    }
    private static void checkMerge() {
        check(merge(100, 0) == 100, "retain positive stored width");
        check(merge(100, 99) == 100, "retain positive stored width even if decoder differs");
        check(merge(0, 80) == 80, "fill missing dimension");
        check(merge(0, -1) == 0, "unsupported decoder cannot overwrite missing dimension");
    }
    private static File fixture(Context context, String asset) throws Exception {
        File f = new File(context.getCacheDir(), asset);
        try (InputStream in = context.getAssets().open(asset); FileOutputStream out = new FileOutputStream(f)) {
            byte[] buffer = new byte[8192]; int total = 0, count;
            while ((count = in.read(buffer)) != -1) {
                total += count; check(total <= MAX_BYTES, "fixture over size limit"); out.write(buffer, 0, count);
            }
        }
        return f;
    }
    private static JSONObject boundedTiff(File f) throws Exception {
        ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        long length = descriptor.getStatSize();
        if (length != f.length() || length < 0) { descriptor.close(); throw new AssertionError("not a regular descriptor"); }
        // AutoCloseInputStream owns and closes the descriptor. FileChannel uses absolute offsets.
        try (ParcelFileDescriptor.AutoCloseInputStream stream = new ParcelFileDescriptor.AutoCloseInputStream(descriptor)) {
            JSONObject row = new JSONObject(BoundedTiffProbe.probe(stream.getChannel(), length));
            check(row.getInt("bytesRequested") <= 65536 && row.getInt("readCalls") <= 8192 &&
                    row.getInt("maxSingleRead") <= 16 && row.getInt("ifdAttempts") <= 17, "parser exceeded budget " + row);
            return row;
        }
    }
    private static JSONObject probe(File f) throws Exception {
        JSONObject result = new JSONObject();
        result.put("name", f.getName()); result.put("bytes", f.length()); result.put("api", Build.VERSION.SDK_INT);
        long start = SystemClock.elapsedRealtime();
        int exifW = 0, exifH = 0, rotation = 0;
        try (FileInputStream oldInput = new FileInputStream(f)) {
            ExifInterface old = new ExifInterface(oldInput);
            exifW = old.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0);
            exifH = old.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0);
            rotation = old.getRotationDegrees();
        } catch (Exception e) { result.put("exifError", e.getClass().getSimpleName()); }
        result.put("exifWidth", exifW); result.put("exifHeight", exifH);
        result.put("exifRotation", rotation); result.put("exifMs", SystemClock.elapsedRealtime() - start);
        start = SystemClock.elapsedRealtime();
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true; options.inScaled = false;
        try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) {
            check(descriptor.getStatSize() == f.length(), "not a regular, seekable file descriptor");
            Bitmap returned = BitmapFactory.decodeFileDescriptor(descriptor.getFileDescriptor(), null, options);
            if (returned != null) { returned.recycle(); throw new AssertionError("bounds-only returned a bitmap"); }
        } catch (Exception e) { result.put("boundsError", e.getClass().getSimpleName()); }
        result.put("boundsWidth", options.outWidth); result.put("boundsHeight", options.outHeight);
        result.put("boundsMs", SystemClock.elapsedRealtime() - start);
        result.put("boundsPositive", options.outWidth > 0 && options.outHeight > 0);
        result.put("matchesOldPositive", exifW > 0 && exifH > 0 && exifW == options.outWidth && exifH == options.outHeight);
        if (f.getName().endsWith(".heic") || f.getName().endsWith(".avif")) {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)) {
                retriever.setDataSource(fd.getFileDescriptor());
                result.put("mmrImageWidth", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_IMAGE_WIDTH));
                result.put("mmrImageHeight", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_IMAGE_HEIGHT));
            } catch (Exception e) { result.put("mmrError", e.getClass().getSimpleName()); }
            finally { try { retriever.release(); } catch (Exception e) { result.put("mmrReleaseError", e.getClass().getSimpleName()); } }
        }
        String name = f.getName();
        if (name.endsWith(".jpg") || name.endsWith(".png") || name.endsWith(".webp")) {
            if (name.endsWith(".jpg")) check(exifW == 32 && exifH == 24, "EXIF JPEG control dimensions " + result);
            check(options.outWidth == 32 && options.outHeight == 24, "native control dimensions " + result);
            if (name.equals("rotated.jpg")) check(rotation == 90, "rotation metadata control " + result);
        }
        if (name.endsWith(".tiff")) check(exifW == 2 && exifH == 2, "original TIFF control " + result);
        if (name.endsWith(".tiff") || name.endsWith(".dng")) {
            JSONObject bounded = boundedTiff(f);
            result.put("boundedTiff", bounded);
            check(bounded.getString("status").equals("supported_subset"), "known TIFF/DNG subset unsupported " + bounded);
            check(exifW == bounded.getInt("selectedWidth") && exifH == bounded.getInt("selectedHeight"), "old dimension compatibility " + result);
            if (name.endsWith(".tiff")) check(bounded.getInt("bytesRequested") < 1024, "far-offset TIFF must not read the prefix " + bounded);
        }
        if (name.endsWith(".dng")) {
            result.put("declaredSensor", "64x48"); result.put("declaredCrop", "56x40"); result.put("declaredPreview", "16x12");
        }
        return result;
    }
    @Override public void onStart() {
        Bundle bundle = new Bundle(); StringBuilder report = new StringBuilder();
        try {
            Context context = getTargetContext(); checkMerge();
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            try { check(pipe[0].getStatSize() < 0, "pipe must be rejected before native descriptor decode"); }
            finally { pipe[0].close(); pipe[1].close(); }
            String[] files = context.getAssets().list(""); Arrays.sort(files); int count = 0; int boundedChecks = 0;
            for (String name : files) {
                if (name.startsWith("bounded-") && name.endsWith(".tif")) {
                    File f = fixture(context, name);
                    try {
                        JSONObject row = boundedTiff(f); row.put("name", name); row.put("bytes", f.length()); row.put("api", Build.VERSION.SDK_INT);
                        boolean expected = name.startsWith("bounded-valid-");
                        check(expected == row.getString("status").equals("supported_subset"), "bounded test unexpected " + row);
                        if (expected) check(row.getInt("selectedWidth") == 2 && row.getInt("selectedHeight") == 2 && row.getInt("bytesRequested") < 1024, "bounded valid TIFF " + row);
                        if (name.equals("bounded-valid-metadata.tif")) check(row.getInt("skippedTags") > 0, "unrelated metadata was not skipped " + row);
                        if (name.equals("bounded-many-ifds.tif")) check(row.getString("reason").contains("IFD budget"), "IFD budget not tested " + row);
                        if (name.equals("bounded-read-budget.tif")) check(row.getString("reason").contains("read budget") && row.getInt("readCalls") == 8192, "read-call budget not tested " + row);
                        report.append(row).append('\n'); Log.i("BoundsProbe", row.toString()); boundedChecks++;
                    } finally { if (!f.delete()) Log.w("BoundsProbe", "temporary fixture removal failed"); }
                    continue;
                }

                if (!(name.startsWith("control.") || name.equals("rotated.jpg") || name.endsWith(".tiff") || name.endsWith(".dng"))) continue;
                File f = fixture(context, name);
                try {
                    String row = probe(f).toString(); report.append(row).append('\n'); Log.i("BoundsProbe", row); count++;
                } finally { if (!f.delete()) Log.w("BoundsProbe", "temporary fixture removal failed"); }
            }
            check(count == 9 && boundedChecks == 8, "missing synthetic fixture");
            report.append("PROBE_COMPLETE count=").append(count + boundedChecks).append(" bounded=11").append('\n');
            bundle.putString("stream", "\n" + report); finish(Activity.RESULT_OK, bundle);
        } catch (Throwable t) {
            // Instrumentation failure reporting only; no retry after errors. No production exception handling here.
            bundle.putString("stream", "\n" + report + "PROBE_FAILED " + Log.getStackTraceString(t));
            finish(Activity.RESULT_CANCELED, bundle);
        }
    }
}
