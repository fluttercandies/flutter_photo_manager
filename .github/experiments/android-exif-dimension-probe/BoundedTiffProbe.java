package com.fluttercandies.photo_manager.boundsprobe;

import com.drew.imaging.tiff.TiffProcessingException;
import com.drew.imaging.tiff.TiffReader;
import com.drew.imaging.tiff.TiffStandard;
import com.drew.lang.RandomAccessReader;
import com.drew.metadata.Directory;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifTiffHandler;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Test-only prototype. Uses released TiffReader; not a production/general RAW parser. */
public final class BoundedTiffProbe {
    static final int MAX_READ = 64 * 1024, MAX_CALLS = 8192, MAX_SINGLE = 16, MAX_IFDS = 16;
    private static final int WIDTH = 256, HEIGHT = 257, SUBFILE_TYPE = 254, PHOTO = 262,
        PIXEL_X = 40962, PIXEL_Y = 40963, DNG_VERSION = 50706, CROP_SIZE = 50720;

    /** Offset-based reads from a caller-owned regular descriptor's channel. No input buffering. */
    private static final class BudgetReader extends RandomAccessReader {
        final FileChannel channel;
        final long length;
        final ByteBuffer single = ByteBuffer.allocate(1);
        int bytes, calls, maximumSingle;
        BudgetReader(FileChannel channel, long length) { this.channel = channel; this.length = length; }
        @Override public long getLength() { return length; }
        @Override public int toUnshiftedOffset(int offset) { return offset; }
        @Override protected boolean isValidIndex(int index, int count) {
            return index >= 0 && count >= 0 && (long) index + count <= length;
        }
        @Override protected void validateIndex(int index, int count) throws IOException {
            if (!isValidIndex(index, count)) throw new EOFException("offset/count outside descriptor");
        }
        private void readFully(int offset, ByteBuffer buffer) throws IOException {
            int count = buffer.remaining();
            validateIndex(offset, count);
            if (count > MAX_SINGLE || bytes > MAX_READ - count || calls >= MAX_CALLS) throw new IOException("read budget exhausted");
            bytes += count; maximumSingle = Math.max(maximumSingle, count);
            int noProgress = 0;
            while (buffer.hasRemaining()) {
                if (calls >= MAX_CALLS) throw new IOException("read call budget exhausted");
                calls++;
                int n = channel.read(buffer, (long) offset + buffer.position());
                if (n < 0) throw new EOFException("descriptor ended early");
                if (n == 0 && ++noProgress >= 3) throw new IOException("descriptor made no progress");
            }
        }
        @Override public byte getByte(int offset) throws IOException {
            single.clear(); readFully(offset, single); return single.get(0);
        }
        @Override public byte[] getBytes(int offset, int count) throws IOException {
            // Validate before allocation, not merely before reading the bytes.
            validateIndex(offset, count);
            if (count > MAX_SINGLE) throw new IOException("single read budget exhausted");
            byte[] bytes = new byte[count]; readFully(offset, ByteBuffer.wrap(bytes)); return bytes;
        }
    }
    /** Skip all unrelated tags before TiffReader.processTag can allocate arrays. */
    private static final class DimensionsHandler extends ExifTiffHandler {
        int ifdAttempts = 1, skipped, errors, warnings;
        boolean invalidDimensionTag;
        DimensionsHandler(Metadata m) { super(m, null, 0); }
        @Override public TiffStandard processTiffMarker(int marker) throws TiffProcessingException {
            if (marker != 42) throw new TiffProcessingException("only classic TIFF/DNG subset is supported");
            return super.processTiffMarker(marker);
        }
        private void enter() { if (++ifdAttempts > MAX_IFDS) throw new IllegalStateException("IFD budget exhausted"); }
        @Override public boolean tryEnterSubIfd(int tag) {
            if (tag != 330 && tag != 34665) return false; // no GPS, maker note, proprietary pointers
            enter(); return super.tryEnterSubIfd(tag);
        }
        @Override public boolean hasFollowerIfd() { enter(); return super.hasFollowerIfd(); }
        @Override public boolean customProcessTag(int offset, Set<Integer> visited, int header,
                                                   RandomAccessReader reader, int tag, int count) {
            boolean dimension = tag == WIDTH || tag == HEIGHT || tag == PIXEL_X || tag == PIXEL_Y;
            boolean allowed = dimension || tag == SUBFILE_TYPE || tag == PHOTO || tag == DNG_VERSION || tag == CROP_SIZE;
            // The upstream method is invoked before allocation for nonpointer tags.
            if (!allowed || count <= 0 || count > MAX_SINGLE) {
                if (dimension) invalidDimensionTag = true;
                skipped++; return true;
            }
            return false; // bounded scalar or tiny array only; no superclass maker-note processing
        }
        @Override public void error(String message) { errors++; super.error(message); }
        @Override public void warn(String message) { warnings++; super.warn(message); }
    }
    private static Long scalar(Directory dir, int tag) {
        Object value = dir.getObject(tag);
        if (!(value instanceof Integer) && !(value instanceof Long) && !(value instanceof Short)) return null;
        return ((Number) value).longValue();
    }
    private static Long positive(Directory dir, int tag) {
        Long value = scalar(dir, tag); return value != null && value > 0 && value <= Integer.MAX_VALUE ? value : null;
    }
    private static Map<String,Object> select(Metadata metadata, Map<String,Object> result) {
        List<Map<String,Object>> rows = new ArrayList<>();
        List<Directory> sized = new ArrayList<>();
        boolean dng = false, incomplete = false;
        for (Directory dir : metadata.getDirectories()) {
            Map<String,Object> row = new LinkedHashMap<>();
            Long width = positive(dir, WIDTH), height = positive(dir, HEIGHT);
            Long px = positive(dir, PIXEL_X), py = positive(dir, PIXEL_Y);
            boolean version = dir.containsTag(DNG_VERSION);
            dng |= version;
            row.put("role", dir.getName()); row.put("width", width); row.put("height", height);
            row.put("subfileType", scalar(dir, SUBFILE_TYPE)); row.put("photometric", scalar(dir, PHOTO));
            row.put("crop", dir.getString(CROP_SIZE)); row.put("pixelX", px); row.put("pixelY", py); row.put("dngVersionPresent", version);
            rows.add(row);
            if (width != null && height != null) sized.add(dir);
            else incomplete = true; // conservative: partial/empty or cyclic IFD is not a supported subset
        }
        result.put("directories", rows); result.put("dng", dng);
        if (incomplete || sized.isEmpty()) throw new IllegalArgumentException("incomplete or ambiguous IFDs");
        Directory selected = null;
        if (!dng) {
            if (sized.size() != 1 || !sized.get(0).getName().equals("Exif IFD0")) throw new IllegalArgumentException("not a single-image classic TIFF subset");
            selected = sized.get(0);
            Long photometric = scalar(selected, PHOTO);
            if (photometric != null && (photometric == 32803 || photometric == 34892)) throw new IllegalArgumentException("unidentified camera RAW is outside the subset");
        } else {
            // Explicit sensor semantics for a uniquely identified raw CFA/linear-raw IFD, not a generic crop policy.
            for (Directory dir : sized) {
                Long subtype = scalar(dir, SUBFILE_TYPE), photometric = scalar(dir, PHOTO);
                boolean reduced = subtype != null && (subtype & 1) != 0;
                boolean raw = photometric != null && (photometric == 32803 || photometric == 34892);
                if (raw && !reduced) {
                    if (selected != null) throw new IllegalArgumentException("multiple raw sensor IFDs");
                    selected = dir;
                } else if (!reduced) throw new IllegalArgumentException("ambiguous non-raw image IFD");
            }
            if (selected == null) throw new IllegalArgumentException("no unique raw sensor IFD");
        }
        Long width = positive(selected, WIDTH), height = positive(selected, HEIGHT);
        for (Directory dir : sized) {
            Long px = positive(dir, PIXEL_X), py = positive(dir, PIXEL_Y);
            if ((px != null && !px.equals(width)) || (py != null && !py.equals(height)))
                throw new IllegalArgumentException("explicit pixel dimension differs from sensor/IFD size");
        }
        result.put("selectedWidth", width); result.put("selectedHeight", height);
        result.put("selection", dng ? "unique-raw-sensor-IFD" : "single-classic-TIFF-IFD0");
        result.put("status", "supported_subset"); return result;
    }
    public static Map<String,Object> probe(FileChannel channel, long length) {
        Map<String,Object> result = new LinkedHashMap<>();
        Metadata metadata = new Metadata(); DimensionsHandler handler = new DimensionsHandler(metadata);
        BudgetReader reader = new BudgetReader(channel, length);
        try {
            if (length < 14) throw new IOException("truncated TIFF header/IFD");
            byte[] h = reader.getBytes(0, 8);
            boolean little = h[0] == 'I' && h[1] == 'I'; boolean big = h[0] == 'M' && h[1] == 'M';
            if (!little && !big) throw new IOException("not a classic TIFF signature");
            reader.setMotorolaByteOrder(big);
            if (reader.getUInt16(2) != 42) throw new IOException("not classic TIFF magic");
            long first = reader.getUInt32(4);
            if (first < 8 || first > Math.min(length - 6, Integer.MAX_VALUE)) throw new IOException("first IFD offset outside descriptor");
            new TiffReader().processTiff(reader, handler, 0);
            if (handler.errors != 0 || handler.invalidDimensionTag) throw new IOException("malformed or oversized dimension metadata");
            select(metadata, result);
        } catch (Exception e) {
            result.put("status", "rejected"); result.put("reason", e.getMessage());
        } finally {
            result.put("bytesRequested", reader.bytes); result.put("readCalls", reader.calls);
            result.put("maxSingleRead", reader.maximumSingle); result.put("ifdAttempts", handler.ifdAttempts);
            result.put("skippedTags", handler.skipped); result.put("parserErrors", handler.errors); result.put("parserWarnings", handler.warnings);
        }
        return result;
    }
}
