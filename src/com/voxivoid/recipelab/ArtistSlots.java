// Added for RecipeLab Plus (2026-12), GPL-3.0: finds and writes the Photographer / Write Copyright Info slots per camera body.
// Not part of the original voxivoid/recipe-lab-sony-pmca.
package com.voxivoid.recipelab;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * RecipeLab Plus: where a body keeps the Photographer text of its Copyright Info menu, found on the camera itself, so
 * {@link ArtistTag} can work on any body rather than only on the one whose ids were found by hand.
 *
 * Finding them only ever reads the settings store. Three ways, lightest first:
 * <ol>
 *   <li><b>automatic</b>: first a quick read of the Copyright Info ids known from other bodies, then (when that finds
 *       nothing) one scan of the known groups, looking for the shape seen on the ILCE-6500 — a 47-byte text field
 *       (printable ASCII up to a NUL, possibly empty, whatever is left after the NUL), a 1-byte switch (1 or 2) right
 *       after it, a 46-byte text field (the copy) nearby. When a recent photo on the card carries an EXIF Artist, the
 *       slots holding that exact text narrow it down;</li>
 *   <li><b>one toggle</b>: a scan, the person switches Write Copyright Info once in the camera menu, a second scan; the
 *       1-byte slot that changed is the switch, and the text slots next to it are the Photographer and its copy;</li>
 *   <li><b>marker</b> (last resort): the person types {@link #MARKER} as the Photographer; the slot holding it, in any
 *       of the encodings below, is the one.</li>
 * </ol>
 * Whatever is found is shown and saved only once the person confirms it, per model, in {@link #FILE}.
 * No android.* import may appear in this class (tools/test.sh).
 */
final class ArtistSlots {
    private ArtistSlots() {}

    /** the text the marker way asks the person to type as the Photographer */
    static final String MARKER = "ZZRECIPE";

    /** the per-model file, on the card next to the logs (app data is a ramdisk) */
    static final String FILE = "ARTIST.TXT";
    /** the newest format this build writes; a reader reads every one (see CLAUDE.md, "Files the app writes") */
    static final int FORMAT = 1;

    /** the slot sizes seen on the ILCE-6500: Photographer, its copy, the switch */
    static final int PHOTOGRAPHER_SIZE = 47, COPY_SIZE = 46;
    /** the switch's values seen on the ILCE-6500 */
    static final int SWITCH_OFF = 1, SWITCH_ON = 2;
    /** how far from a slot its neighbours (switch, copy) are looked for */
    static final int NEAR = 0x20;

    /**
     * Settings-store groups seen on the A6000 (Recipe Lab's ids.txt) and the last id scanned in each (its highest known
     * id + 0x100), the same ranges sony-tether/slot-finder scanned. The ILCE-6500's Photographer is in group 0x107.
     */
    static final int[] GROUP = {0x2, 0x3, 0x5, 0x6, 0xd, 0xe, 0xf, 0x15, 0x26, 0x28, 0x29, 0x2a, 0x2b, 0x2c, 0x2d, 0x35, 0x36, 0x3c, 0x3e, 0x4b, 0x51, 0x52, 0x53, 0x54, 0x55, 0x56, 0x57, 0x58, 0x59, 0x5c, 0x5d, 0x5e, 0x5f, 0x60, 0x63, 0x64, 0x65, 0x66, 0x68, 0x69, 0x6b, 0x6c, 0x72, 0x7a, 0x7b, 0x7c, 0x80, 0x81, 0x87, 0x90, 0x92, 0x93, 0x94, 0x9a, 0x9b, 0x9c, 0x9e, 0xa1, 0xa2, 0xa3, 0xa4, 0xa5, 0xb7, 0xb8, 0xb9, 0xba, 0xbb, 0xbf, 0xc0, 0xc8, 0xca, 0xcb, 0xce, 0xcf, 0xd1, 0xd5, 0xd9, 0xda, 0xdf, 0xe0, 0xe4, 0xe6, 0xe7, 0xe9, 0xf9, 0xfa, 0xfd, 0x101, 0x102, 0x105, 0x106, 0x107, 0x108, 0x109, 0x10a, 0x10c, 0x10d, 0x10e, 0x111, 0x115, 0x117, 0x118, 0x119, 0x11b, 0x121, 0x122, 0x123, 0x124, 0x125, 0x12f, 0x131, 0x133, 0x134, 0x136, 0x13c, 0x13e, 0x141, 0x142, 0x143, 0x146, 0x147, 0x148, 0x14a, 0x14d, 0x155, 0x160, 0x164, 0x166, 0x167, 0x169, 0x16a, 0x16c, 0x16d, 0x16e, 0x170, 0x171, 0x172, 0x181, 0x182, 0x186, 0x18a, 0x190, 0x191};
    static final int[] END = {0x107, 0x231, 0x3fc, 0x10e, 0x14c, 0x108, 0x100, 0x106, 0x106, 0x111, 0x193, 0x159, 0x14d, 0x102, 0x104, 0x146, 0x103, 0x552, 0x11c, 0x101, 0x137, 0x100, 0x109, 0x101, 0x10a, 0x107, 0x118, 0x179, 0x12e, 0x11f, 0x12e, 0x37e, 0x66f, 0x4e0, 0x107, 0x100, 0x102, 0x5e4, 0x10f, 0x432, 0x101, 0x101, 0x106, 0x10b, 0x136, 0x113, 0x110, 0x101, 0x118, 0x110, 0x152, 0x109, 0x106, 0x108, 0x106, 0x102, 0x12d, 0x119, 0x171, 0x128, 0x100, 0x105, 0x100, 0x101, 0x100, 0x100, 0x101, 0x120, 0x103, 0x100, 0x106, 0x102, 0x116, 0x50b, 0x13f, 0x193, 0x1d3, 0x10e, 0x101, 0x100, 0x106, 0x100, 0x135, 0x105, 0x639, 0x236, 0x10d, 0x121, 0x101, 0x102, 0x115, 0xe0e, 0x152, 0x100, 0x101, 0x25d, 0x27c, 0x100, 0x109, 0x16b, 0x106, 0x193, 0x102, 0x102, 0x102, 0x101, 0x10a, 0x10f, 0x108, 0x121, 0x100, 0x13e, 0x100, 0x12f, 0x104, 0x11b, 0x10a, 0x101, 0x102, 0x102, 0x108, 0x121, 0x100, 0x100, 0x101, 0x101, 0x101, 0x13b, 0x10c, 0x101, 0x101, 0x10f, 0x12c, 0x101, 0x102, 0x104, 0x104, 0x101, 0x105, 0x102, 0x104, 0x100, 0x101};

    // ------------------------------------------------------------ what was found, and the table of known bodies
    /** how a set of slots was found, for the confirm page */
    static final int HOW_KNOWN = 0, HOW_PATTERN = 1, HOW_ARTIST = 2, HOW_TOGGLE = 3, HOW_MARKER = 4, HOW_SAVED = 5;

    /** one body's Photographer slots: the text, its copy ({@code copy == 0}: this body has none), the switch and its On value */
    static final class Slots {
        final String model;
        final int photographer, photographerSize, copy, copySize, sw, on;
        int how = HOW_SAVED;
        /** the Photographer text when it was found (for the confirm page); null when not read */
        String text;

        Slots(String model, int photographer, int photographerSize, int copy, int copySize, int sw, int on) {
            this.model = model; this.photographer = photographer; this.photographerSize = photographerSize;
            this.copy = copy; this.copySize = copy == 0 ? 0 : copySize; this.sw = sw; this.on = on;
        }

        boolean hasCopy() { return copy != 0; }

        Slots withHow(int how, String text) { this.how = how; this.text = text; return this; }

        Slots forModel(String m) { Slots s = new Slots(m, photographer, photographerSize, copy, copySize, sw, on); s.how = how; s.text = text; return s; }

        boolean sameIds(Slots o) {
            return o != null && photographer == o.photographer && photographerSize == o.photographerSize && copy == o.copy
                && copySize == o.copySize && sw == o.sw && on == o.on;
        }

        @Override public String toString() { return line(this); }
    }

    /** bodies whose slots are known from a real camera; ids users find and share can join this table */
    static final Slots[] BUILT_IN = {
        new Slots("ILCE-6500", 0x010713e2, 47, 0x010713ee, 46, 0x010713e3, SWITCH_ON),
    };

    /**
     * The slots {@link ArtistTag} uses on {@code model}: the ones saved on this camera, else the built-in table's,
     * else null (the body is left alone). Saved wins: the person confirmed them on this very body.
     */
    static Slots lookup(String model, Collection<Slots> saved) {
        if (model == null || model.length() == 0) return null;
        if (saved != null) for (Slots s : saved) if (model.equals(s.model)) return s;
        for (Slots s : BUILT_IN) if (model.equals(s.model)) { Slots k = s.forModel(model); k.how = HOW_KNOWN; return k; }
        return null;
    }

    // ------------------------------------------------------------ the tag ArtistTag writes
    /** "Recipe Lab: Classic Chrome", ASCII only (the camera's Photographer field takes nothing else), at most 46 chars */
    static String tagText(String recipeName, boolean edited) {
        String s = "Recipe Lab: " + recipeName + (edited ? " (edited)" : "");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < 46; i++) {
            char c = s.charAt(i);
            if (c >= 32 && c < 127) b.append(c);
        }
        return b.toString().trim();
    }

    /** {@code t} in a slot of {@code size} bytes: NUL-terminated, the rest NULs, cut to fit */
    static byte[] padded(String t, int size) {
        byte[] out = new byte[size];
        byte[] s = t.getBytes();
        System.arraycopy(s, 0, out, 0, Math.min(s.length, size - 1));
        return out;
    }

    // ------------------------------------------------------------ the per-model file
    /** the saved file as read: its entries, and whether it was written by a newer build (then it is never rewritten) */
    static final class Saved {
        final List<Slots> entries = new ArrayList<Slots>();
        int format = FORMAT;
        boolean newer() { return format > FORMAT; }
    }

    /**
     * Reads the per-model file. Format 1, one body per line:
     * <pre>
     * format: 1
     * model=ILCE-6500; photographer=010713e2/47; copy=010713ee/46; switch=010713e3; on=2
     * </pre>
     * {@code copy=-} for a body with no copy. Unknown keys are passed over; a line missing a needed key is dropped. A
     * file with no format line is format 1; a higher one is newer, and its lines are not read.
     */
    static Saved parse(String text) {
        Saved out = new Saved();
        if (text == null) return out;
        for (String raw : text.split("\r?\n")) {
            String line = raw.trim();
            if (line.length() == 0 || line.startsWith("#")) continue;
            if (line.startsWith("format:")) {
                try { out.format = Integer.parseInt(line.substring(7).trim()); } catch (NumberFormatException e) { out.format = Integer.MAX_VALUE; }
                if (out.newer()) { out.entries.clear(); return out; }
                continue;
            }
            Slots s = parseLine(line);
            if (s != null) {
                for (int i = 0; i < out.entries.size(); i++) if (out.entries.get(i).model.equals(s.model)) { out.entries.remove(i); break; }
                out.entries.add(s);                                    // a later line for the same body wins
            }
        }
        return out;
    }

    private static Slots parseLine(String line) {
        String model = null; int p = 0, ps = 0, c = 0, cs = 0, sw = 0, on = 0;
        boolean copyGiven = false;
        try {
            for (String part : line.split(";")) {
                int eq = part.indexOf('=');
                if (eq < 0) continue;
                String k = part.substring(0, eq).trim(), v = part.substring(eq + 1).trim();
                if (k.equals("model")) model = v;
                else if (k.equals("photographer")) { int[] x = idSize(v); p = x[0]; ps = x[1]; }
                else if (k.equals("copy")) { copyGiven = true; if (!v.equals("-")) { int[] x = idSize(v); c = x[0]; cs = x[1]; } }
                else if (k.equals("switch")) sw = (int) Long.parseLong(v, 16);
                else if (k.equals("on")) on = Integer.parseInt(v);
            }
        } catch (RuntimeException e) { return null; }
        if (model == null || model.length() == 0 || p == 0 || ps <= 1 || sw == 0 || on <= 0 || !copyGiven) return null;
        if (c != 0 && cs <= 1) return null;
        return new Slots(model, p, ps, c, cs, sw, on);
    }

    private static int[] idSize(String v) {
        int slash = v.indexOf('/');
        if (slash < 0) throw new NumberFormatException(v);
        return new int[] { (int) Long.parseLong(v.substring(0, slash).trim(), 16), Integer.parseInt(v.substring(slash + 1).trim()) };
    }

    /** one line of the file */
    static String line(Slots s) {
        return "model=" + s.model + "; photographer=" + hex(s.photographer) + "/" + s.photographerSize
            + "; copy=" + (s.hasCopy() ? hex(s.copy) + "/" + s.copySize : "-")
            + "; switch=" + hex(s.sw) + "; on=" + s.on;
    }

    /** the whole file, newest format, one line per body */
    static String serialize(Collection<Slots> entries) {
        StringBuilder b = new StringBuilder("format: " + FORMAT + "\n");
        b.append("# RecipeLab Plus: the Photographer slots of each camera model, found by the setup step and confirmed on the camera\n");
        for (Slots s : entries) b.append(line(s)).append('\n');
        return b.toString();
    }

    /** {@code saved} with {@code s} in place of any entry for its model */
    static List<Slots> with(Collection<Slots> saved, Slots s) {
        List<Slots> out = new ArrayList<Slots>();
        if (saved != null) for (Slots e : saved) if (!e.model.equals(s.model)) out.add(e);
        out.add(s);
        return out;
    }

    static String hex(int id) { return String.format("%08x", id); }

    // ------------------------------------------------------------ reading the store
    /** the settings store, read-only: a slot's bytes, or null when the slot is not there */
    interface Store { byte[] read(int id); }

    /** where a scan is; it stops early when {@link #cancelled} says so */
    interface Progress {
        void at(int done, int total, int slots);
        boolean cancelled();
    }

    /**
     * How far past a group's last answering id a scan keeps reading: a body has more slots than the A6000 list knows
     * (the ILCE-6500's Photographer is 0x010713e2, past group 0x107's 0xe0e), as sony-tether/slot-finder found.
     */
    static final int MISS_RUN = 0x400;

    /**
     * The last id of group {@code k} a scan reads at least: its known end, and past it every built-in body's slots
     * (+{@link #NEAR}) in that group, so a gap of missing ids before them never stops the scan short.
     */
    static int groupEnd(int k) {
        int end = END[k];
        for (Slots s : BUILT_IN)
            for (int id : new int[] { s.photographer, s.copy, s.sw })
                if (id != 0 && id >>> 16 == GROUP[k]) end = Math.max(end, Math.min(0xffff, (id & 0xffff) + NEAR));
        return end;
    }

    /** the ids a full scan reads at least (every known range); the progress is measured against it */
    static int scanSize() { int n = 0; for (int k = 0; k < GROUP.length; k++) n += groupEnd(k) + 1; return n; }

    /** a clock for the per-group times of the scan log (tests pass a fake one) */
    interface Clock { long ms(); }

    static final Clock SYSTEM_CLOCK = new Clock() { public long ms() { return System.nanoTime() / 1000000L; } };

    /** the scan with no log */
    static TreeMap<Integer, byte[]> scan(Store store, Progress p) { return scan(store, p, null, SYSTEM_CLOCK); }

    /**
     * Every readable slot of the known groups, by id; null when cancelled. Each group is read from 0 to
     * {@link #groupEnd}, then on while slots keep answering — until {@link #MISS_RUN} ids in a row are missing. The
     * group holding the built-in bodies' Copyright Info slots is read first. {@code log} (null: none) gets one line per
     * group: the ids read, the first and last that answered, how many did, and the time it took.
     */
    static TreeMap<Integer, byte[]> scan(Store store, Progress p, List<String> log, Clock clock) {
        TreeMap<Integer, byte[]> all = new TreeMap<Integer, byte[]>();
        int total = scanSize(), done = 0;
        for (int k : groupOrder()) {
            if (p != null && p.cancelled()) return null;
            long t0 = clock.ms();
            int miss = 0, end = groupEnd(k), lo = 0, first = -1, last = -1, n = 0;
            for (; lo <= 0xffff && (lo <= end || miss < MISS_RUN); lo++) {
                int id = GROUP[k] << 16 | lo;
                byte[] v = store.read(id);
                if (v != null) { all.put(id, v); miss = 0; n++; if (first < 0) first = id; last = id; } else miss++;
            }
            if (log != null) log.add("group " + String.format("%04x", GROUP[k]) + ": read " + hex(GROUP[k] << 16) + ".." + hex(GROUP[k] << 16 | (lo - 1))
                + ", " + n + " slots" + (n == 0 ? "" : " " + hex(first) + ".." + hex(last)) + ", " + (clock.ms() - t0) + " ms");
            done += end + 1;
            if (p != null) p.at(done, total, all.size());
        }
        return all;
    }

    /** the group indexes in scan order: the groups of the built-in bodies' slots first, then the rest as listed */
    static int[] groupOrder() {
        int[] out = new int[GROUP.length];
        boolean[] used = new boolean[GROUP.length];
        int n = 0;
        for (Slots s : BUILT_IN)
            for (int k = 0; k < GROUP.length; k++)
                if (!used[k] && GROUP[k] == s.photographer >>> 16) { out[n++] = k; used[k] = true; }
        for (int k = 0; k < GROUP.length; k++) if (!used[k]) out[n++] = k;
        return out;
    }

    /** how far around a built-in body's Photographer the quick read goes */
    static final int QUICK = 0x40;

    /**
     * The quick read the automatic way tries first: the slots within {@link #QUICK} of every built-in body's
     * Photographer (the Copyright Info ids seen so far), read-only. Most bodies of a family keep them in one place, so
     * {@link #byPattern} on this usually answers in well under a second instead of a full scan.
     */
    static TreeMap<Integer, byte[]> quickScan(Store store) {
        TreeMap<Integer, byte[]> all = new TreeMap<Integer, byte[]>();
        for (Slots s : BUILT_IN)
            for (int id = s.photographer - QUICK; id <= s.photographer + QUICK; id++) {
                if (!sameGroup(id, s.photographer) || all.containsKey(id)) continue;
                byte[] v = store.read(id);
                if (v != null) all.put(id, v);
            }
        return all;
    }

    /** the slots of {@code ids} again (the second scan of the toggle way reads only what the first found); null when cancelled */
    static TreeMap<Integer, byte[]> rescan(Store store, Collection<Integer> ids, Progress p) {
        TreeMap<Integer, byte[]> all = new TreeMap<Integer, byte[]>();
        int total = ids.size(), done = 0;
        for (int id : ids) {
            if ((done & 0x3ff) == 0 && p != null) { if (p.cancelled()) return null; p.at(done, total, all.size()); }
            byte[] v = store.read(id);
            if (v != null) all.put(id, v);
            done++;
        }
        if (p != null) p.at(total, total, all.size());
        return all;
    }

    // ------------------------------------------------------------ what a slot holds
    /**
     * A text field: printable ASCII (possibly none) up to a NUL; what follows the NUL is not looked at, since the camera
     * may leave an earlier, longer text behind it when the field is shortened or cleared. A field never written may also
     * be all 0xFF: that is an empty field too.
     */
    static boolean isText(byte[] v) { return whyNotText(v) == null; }

    /** why {@code v} is not a text field ({@link #isText}), or null when it is one */
    static String whyNotText(byte[] v) {
        if (v == null) return "missing";
        if (v.length < 2) return v.length + " bytes";
        if (erased(v)) return null;
        for (int i = 0; i < v.length; i++) {
            if (v[i] == 0) return null;
            if (v[i] < 32 || v[i] > 126) return "byte " + String.format("%02x", v[i] & 0xff) + " at " + i;
        }
        return "no NUL";
    }

    private static boolean erased(byte[] v) { for (byte x : v) if (x != (byte) 0xff) return false; return true; }

    /** the text of a slot {@link #isText} accepts (up to its first NUL, "" when empty or erased), else null */
    static String text(byte[] v) {
        if (!isText(v)) return null;
        if (erased(v)) return "";
        int n = 0;
        while (v[n] != 0) n++;
        return new String(v, 0, n);
    }

    /** a 1-byte slot holding the switch's Off or On */
    static boolean isSwitch(byte[] v) { return v != null && v.length == 1 && (v[0] == SWITCH_OFF || v[0] == SWITCH_ON); }

    /**
     * Whether a slot holds {@code marker}: as ASCII (any case), or as UTF-16 little- or big-endian — the encodings the
     * camera might keep a typed text in.
     */
    static boolean holdsMarker(byte[] v, String marker) {
        if (v == null || marker == null || marker.length() == 0) return false;
        String up = marker.toUpperCase(), low = marker.toLowerCase();
        return contains(v, up.getBytes(), 1, 0) || contains(v, low.getBytes(), 1, 0)
            || contains(v, up.getBytes(), 2, 0) || contains(v, up.getBytes(), 2, 1)
            || contains(v, low.getBytes(), 2, 0) || contains(v, low.getBytes(), 2, 1)
            || asciiUpper(v).contains(up);
    }

    /** {@code m} in {@code v} with each byte spread over {@code width} bytes, at {@code at} within them, the rest zero */
    private static boolean contains(byte[] v, byte[] m, int width, int at) {
        int n = m.length * width;
        outer:
        for (int i = 0; i + n <= v.length; i++) {
            for (int k = 0; k < m.length; k++)
                for (int b = 0; b < width; b++) {
                    byte want = b == at ? m[k] : 0;
                    if (v[i + k * width + b] != want) continue outer;
                }
            return true;
        }
        return false;
    }

    private static String asciiUpper(byte[] v) {
        StringBuilder s = new StringBuilder(v.length);
        for (byte x : v) s.append(x >= 32 && x < 127 ? Character.toUpperCase((char) x) : '.');
        return s.toString();
    }

    // ------------------------------------------------------------ the three ways
    /** what a way found: a single answer, or why there is none */
    static final class Result {
        /** the one set found; null when none or several */
        final Slots found;
        /** how many sets fit (0: none, more than 1: ambiguous) */
        final int count;
        Result(Slots found, int count) { this.found = found; this.count = count; }
        boolean ambiguous() { return count > 1; }
    }

    private static Result single(List<Slots> sets) {
        return sets.size() == 1 ? new Result(sets.get(0), 1) : new Result(null, sets.size());
    }

    /**
     * Why the slot {@code id} is not a Photographer by the automatic way's pattern, or null when it is one: a 47-byte
     * text field (empty is fine), a switch (1 byte, 1 or 2) at {@code id + 1}, and a 46-byte text field within
     * {@link #NEAR} in the same group (the copy).
     */
    static String whyNot(TreeMap<Integer, byte[]> all, int id) {
        byte[] v = all.get(id);
        if (v == null) return "not read";
        if (v.length != PHOTOGRAPHER_SIZE) return v.length + " bytes, not " + PHOTOGRAPHER_SIZE;
        String t = whyNotText(v);
        if (t != null) return "not text: " + t;
        byte[] sw = all.get(id + 1);
        if (sw == null) return "no switch at " + hex(id + 1) + ": not read";
        if (sw.length != 1) return "no switch at " + hex(id + 1) + ": " + sw.length + " bytes";
        if (!isSwitch(sw)) return "no switch at " + hex(id + 1) + ": value " + (sw[0] & 0xff);
        for (Map.Entry<Integer, byte[]> e : all.subMap(id - NEAR, true, id + NEAR, true).entrySet())
            if (e.getKey() != id && sameGroup(e.getKey(), id) && e.getValue().length == COPY_SIZE && isText(e.getValue())) return null;
        return "no " + COPY_SIZE + "-byte text slot within " + NEAR + " ids";
    }

    /**
     * For the scan log: every 47-byte slot (and each built-in Photographer id) within {@link #QUICK} of a built-in
     * body's Photographer, with its bytes in hex and why the pattern takes it or not, then its switch and copy slots.
     */
    static List<String> nearKnown(TreeMap<Integer, byte[]> all) {
        List<String> out = new ArrayList<String>();
        java.util.TreeSet<Integer> ids = new java.util.TreeSet<Integer>();
        for (Slots s : BUILT_IN) {
            ids.add(s.photographer);
            for (Map.Entry<Integer, byte[]> e : all.subMap(s.photographer - QUICK, true, s.photographer + QUICK, true).entrySet())
                if (e.getValue().length == PHOTOGRAPHER_SIZE && sameGroup(e.getKey(), s.photographer)) ids.add(e.getKey());
        }
        for (int id : ids) {
            String w = whyNot(all, id);
            out.add("candidate " + hex(id) + ": " + (w == null ? "fits" : w) + dump(all.get(id)));
        }
        for (Slots s : BUILT_IN) {
            out.add("known " + s.model + " switch " + hex(s.sw) + ":" + dump(all.get(s.sw)));
            if (s.hasCopy()) out.add("known " + s.model + " copy " + hex(s.copy) + ":" + dump(all.get(s.copy)));
        }
        return out;
    }

    private static String dump(byte[] v) {
        if (v == null) return " (not read)";
        StringBuilder b = new StringBuilder(" [" + v.length + "]");
        for (byte x : v) b.append(' ').append(String.format("%02x", x & 0xff));
        return b.toString();
    }

    /**
     * The automatic way: every slot {@link #whyNot} takes, its copy the nearest 46-byte text slot (one holding the same
     * text first). {@code artist}, an EXIF Artist from a recent photo (null or empty: none), keeps only the sets whose
     * Photographer holds that text, when any does.
     */
    static Result byPattern(TreeMap<Integer, byte[]> all, String artist) {
        List<Slots> sets = new ArrayList<Slots>();
        for (Map.Entry<Integer, byte[]> e : all.entrySet()) {
            int id = e.getKey();
            if (e.getValue().length != PHOTOGRAPHER_SIZE || whyNot(all, id) != null) continue;
            Slots s = around(all, id, id + 1, HOW_PATTERN);
            if (s != null && s.copySize == COPY_SIZE) sets.add(s);
        }
        if (artist != null && artist.trim().length() > 0) {
            List<Slots> match = new ArrayList<Slots>();
            for (Slots s : sets) if (artist.trim().equals(s.text == null ? null : s.text.trim())) { s.how = HOW_ARTIST; match.add(s); }
            if (!match.isEmpty()) return single(match);
        }
        return single(sets);
    }

    /**
     * The toggle way: the 1-byte slots that changed between the two scans are switch candidates; the one with a text
     * slot beside it is the switch. Its On value: 2 when the two values are 1 and 2 (the ILCE-6500's), else the value
     * after the toggle (the page asks for Off → On).
     */
    static Result byToggle(Map<Integer, byte[]> before, TreeMap<Integer, byte[]> after) {
        List<Slots> sets = new ArrayList<Slots>();
        for (int id : changed(before, after)) {
            byte[] was = before.get(id), now = after.get(id);
            if (was.length != 1 || now.length != 1) continue;
            int on = (was[0] == SWITCH_OFF && now[0] == SWITCH_ON) || (was[0] == SWITCH_ON && now[0] == SWITCH_OFF) ? SWITCH_ON : now[0] & 0xff;
            Integer text = nearestText(after, id, -1, PHOTOGRAPHER_SIZE);
            if (text == null) continue;
            Slots s = around(after, text, id, HOW_TOGGLE);
            if (s != null) sets.add(new Slots(null, s.photographer, s.photographerSize, s.copy, s.copySize, s.sw, on).withHow(HOW_TOGGLE, s.text));
        }
        return single(sets);
    }

    /** The marker way: the slot holding {@link #MARKER} (a copy may hold it too: the larger one, else the lower id, is the Photographer). */
    static Result byMarker(TreeMap<Integer, byte[]> all) {
        List<Integer> hits = new ArrayList<Integer>();
        for (Map.Entry<Integer, byte[]> e : all.entrySet()) if (holdsMarker(e.getValue(), MARKER)) hits.add(e.getKey());
        if (hits.isEmpty()) return new Result(null, 0);
        int best = hits.get(0);
        for (int id : hits) if (all.get(id).length > all.get(best).length) best = id;
        Integer sw = nearestSwitch(all, best);
        if (sw == null) return new Result(null, 0);
        Slots s = around(all, best, sw, HOW_MARKER);
        return s == null ? new Result(null, 0) : new Result(s, 1);
    }

    /** the ids whose bytes differ between the two scans (both present) */
    static List<Integer> changed(Map<Integer, byte[]> before, Map<Integer, byte[]> after) {
        List<Integer> out = new ArrayList<Integer>();
        for (Map.Entry<Integer, byte[]> e : after.entrySet()) {
            byte[] was = before.get(e.getKey());
            if (was != null && !Arrays.equals(was, e.getValue())) out.add(e.getKey());
        }
        return out;
    }

    /** a set around a Photographer slot and its switch: the copy is the nearest other text slot, preferring 46 bytes, then the same text */
    private static Slots around(TreeMap<Integer, byte[]> all, int photographer, int sw, int how) {
        byte[] p = all.get(photographer);
        if (p == null || !isText(p) && how != HOW_MARKER) return null;
        String t = text(p);
        Integer copy = null; int score = -1;
        for (Map.Entry<Integer, byte[]> e : all.subMap(photographer - NEAR, true, photographer + NEAR, true).entrySet()) {
            int id = e.getKey();
            if (id == photographer || id == sw || !sameGroup(id, photographer)) continue;
            byte[] v = e.getValue();
            boolean textual = isText(v) || how == HOW_MARKER && holdsMarker(v, MARKER);
            if (!textual || v.length < 8) continue;
            int sc = (v.length == COPY_SIZE ? 4 : 0) + (t != null && t.length() > 0 && t.equals(text(v)) ? 2 : 0)
                + (how == HOW_MARKER && holdsMarker(v, MARKER) ? 4 : 0);
            if (sc > score || sc == score && Math.abs(id - photographer) < Math.abs(copy - photographer)) { copy = id; score = sc; }
        }
        if (copy != null && score == 0 && all.get(copy).length != COPY_SIZE) copy = null;   // an unrelated text slot is no copy
        Slots s = new Slots(null, photographer, p.length, copy == null ? 0 : copy, copy == null ? 0 : all.get(copy).length, sw, SWITCH_ON);
        return s.withHow(how, t != null ? t : printable(p));
    }

    /** the text slot nearest {@code id} (the side {@code side} first at equal distance), {@code size} bytes preferred */
    private static Integer nearestText(TreeMap<Integer, byte[]> all, int id, int side, int size) {
        Integer best = null; int bestScore = Integer.MIN_VALUE;
        for (Map.Entry<Integer, byte[]> e : all.subMap(id - NEAR, true, id + NEAR, true).entrySet()) {
            int k = e.getKey(); byte[] v = e.getValue();
            if (k == id || !sameGroup(k, id) || v.length < 8 || !isText(v)) continue;
            int d = Math.abs(k - id), sc = (v.length == size ? 1000 : 0) - 2 * d + (Integer.signum(k - id) == side ? 1 : 0);
            if (sc > bestScore) { best = k; bestScore = sc; }
        }
        return best;
    }

    /** the switch nearest {@code id}, right after it first */
    private static Integer nearestSwitch(TreeMap<Integer, byte[]> all, int id) {
        Integer best = null;
        for (int d = 1; d <= NEAR && best == null; d++) {
            if (isSwitch(all.get(id + d)) && sameGroup(id + d, id)) best = id + d;
            else if (isSwitch(all.get(id - d)) && sameGroup(id - d, id)) best = id - d;
        }
        return best;
    }

    private static boolean sameGroup(int a, int b) { return a >>> 16 == b >>> 16; }

    private static String printable(byte[] v) {
        StringBuilder s = new StringBuilder();
        for (byte x : v) if (x >= 32 && x < 127) s.append((char) x);
        return s.toString();
    }

    // ------------------------------------------------------------ the toggle way's before-scan, kept while the person is in the camera menu
    private static final int SNAP_MAGIC = 0x524c5341;   // "RLSA"

    /** the before-scan, so it outlives leaving the app for the camera menu: magic, format, model, then id/length/bytes */
    static void writeSnapshot(OutputStream o, String model, Map<Integer, byte[]> all) throws IOException {
        DataOutputStream d = new DataOutputStream(o);
        d.writeInt(SNAP_MAGIC); d.writeInt(FORMAT); d.writeUTF(model == null ? "" : model); d.writeInt(all.size());
        for (Map.Entry<Integer, byte[]> e : all.entrySet()) { d.writeInt(e.getKey()); d.writeShort(e.getValue().length); d.write(e.getValue()); }
        d.flush();
    }

    /** a before-scan as written by {@link #writeSnapshot}; null when it is not one, is newer, or was taken on another model */
    static TreeMap<Integer, byte[]> readSnapshot(InputStream in, String model) throws IOException {
        DataInputStream d = new DataInputStream(in);
        if (d.readInt() != SNAP_MAGIC || d.readInt() != FORMAT) return null;
        if (!d.readUTF().equals(model == null ? "" : model)) return null;
        int n = d.readInt();
        TreeMap<Integer, byte[]> all = new TreeMap<Integer, byte[]>();
        for (int i = 0; i < n; i++) { int id = d.readInt(); byte[] v = new byte[d.readUnsignedShort()]; d.readFully(v); all.put(id, v); }
        return all;
    }

    // ------------------------------------------------------------ the setup page (MenuView draws it)
    /** the page's steps */
    static final int STEP_START = 0, STEP_SCANNING = 1, STEP_CONFIRM = 2, STEP_NONE = 3, STEP_TOGGLE = 4, STEP_MARKER = 5, STEP_SAVED = 6;

    static String title() { return Lang.t("artist_title"); }

    /** the page's lines, {name, value} each */
    static String[][] page(int step, String model, Slots current, Slots found, int count, int done, int total, int slots, String problem) {
        List<String[]> l = new ArrayList<String[]>();
        l.add(new String[] { Lang.t("about_camera"), model == null || model.length() == 0 ? Lang.t("value_unknown") : model });
        switch (step) {
            case STEP_START:
                l.add(new String[] { Lang.t("artist_now"), current == null ? Lang.t("artist_none") : idsLine(current) });
                if (current != null) {                               // built in or saved: ready, a scan is only a re-check
                    l.add(new String[] { Lang.t("artist_found_by"), how(current.how) });
                    l.add(new String[] { "", Lang.t("artist_ready") });
                    l.add(new String[] { "", Lang.t("artist_recheck") });
                } else l.add(new String[] { "", Lang.t("artist_start_1") });
                l.add(new String[] { "", Lang.t("artist_read_only") });
                break;
            case STEP_SCANNING:
                l.add(new String[] { Lang.t("artist_scanning"), Lang.t("artist_progress", total == 0 ? 0 : done * 100 / total, slots) });
                l.add(new String[] { "", Lang.t("artist_read_only") });
                break;
            case STEP_CONFIRM:
                l.add(new String[] { Lang.t("artist_found_by"), how(found.how) });
                l.add(new String[] { Lang.t("artist_photographer"), hex(found.photographer) + "  " + Lang.t("artist_bytes", found.photographerSize) });
                l.add(new String[] { Lang.t("artist_copy"), found.hasCopy() ? hex(found.copy) + "  " + Lang.t("artist_bytes", found.copySize) : Lang.t("artist_none") });
                l.add(new String[] { Lang.t("artist_switch"), hex(found.sw) + "  " + Lang.t("artist_bytes", 1) + "  " + Lang.t("artist_on_value", found.on) });
                if (found.text != null) l.add(new String[] { Lang.t("artist_text"), found.text.length() == 0 ? "-" : "\"" + found.text + "\"" });
                l.add(new String[] { "", Lang.t("artist_confirm") });
                break;
            case STEP_NONE:
                l.add(new String[] { "", count > 1 ? Lang.t("artist_ambiguous", count) : Lang.t("artist_not_found") });
                l.add(new String[] { "", Lang.t("artist_toggle_1") });
                break;
            case STEP_TOGGLE:
                l.add(new String[] { "", Lang.t("artist_toggle_2") });
                l.add(new String[] { "", Lang.t("artist_toggle_3") });
                break;
            case STEP_MARKER:
                l.add(new String[] { "", Lang.t("artist_marker_1", MARKER) });
                l.add(new String[] { "", Lang.t("artist_marker_2") });
                break;
            case STEP_SAVED:
                l.add(new String[] { Lang.t("artist_now"), current == null ? Lang.t("artist_none") : idsLine(current) });
                l.add(new String[] { "", Lang.t("artist_saved") });
                break;
        }
        if (problem != null) l.add(new String[] { "", problem });
        return l.toArray(new String[0][]);
    }

    private static String idsLine(Slots s) { return hex(s.photographer) + " / " + (s.hasCopy() ? hex(s.copy) : "-") + " / " + hex(s.sw); }

    static String how(int how) {
        switch (how) {
            case HOW_KNOWN: return Lang.t("artist_how_known");
            case HOW_PATTERN: return Lang.t("artist_how_pattern");
            case HOW_ARTIST: return Lang.t("artist_how_artist");
            case HOW_TOGGLE: return Lang.t("artist_how_toggle");
            case HOW_MARKER: return Lang.t("artist_how_marker");
            default: return Lang.t("artist_how_saved");
        }
    }
}
