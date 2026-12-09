// Added for RecipeLab Plus (2026-12), GPL-3.0: tests for ArtistSlots.
// Not part of the original voxivoid/recipe-lab-sony-pmca.
package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * RecipeLab Plus, the Photographer tag setup: the marker in its encodings, the automatic pattern, the toggle diff, the
 * per-model file, the before-scan file, and which slots {@link ArtistTag} uses on a body. All read from fake stores:
 * what the camera really keeps is only shown by a real body.
 */
class ArtistSlotsTest {
    private static final int P = 0x010713e2, SW = 0x010713e3, COPY = 0x010713ee;

    private static byte[] text(String s, int size) {
        byte[] b = new byte[size];
        byte[] t = s.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(t, 0, b, 0, Math.min(t.length, size - 1));
        return b;
    }

    /** a store shaped like the ILCE-6500's group 0x107 around the Photographer, plus some noise */
    private static TreeMap<Integer, byte[]> a6500(String photographer, int sw, boolean copyFilled) {
        TreeMap<Integer, byte[]> m = new TreeMap<Integer, byte[]>();
        for (int lo = 0x3d0; lo < 0x400; lo++) m.put(0x01070000 | lo, new byte[] { 0 });
        m.put(P, text(photographer, 47));
        m.put(SW, new byte[] { (byte) sw });
        m.put(0x010713e4, text("", 47));                      // the copyright holder: a 47-byte text slot with no switch after it
        m.put(0x010713e5, new byte[] { 0, 0, 0, 0 });
        m.put(COPY, text(copyFilled ? photographer : "", 46));
        m.put(0x00020001, new byte[] { 1 });
        m.put(0x00030010, text("some other text", 32));
        return m;
    }

    // ---- the marker
    @Test void markerIsFoundInEveryEncoding() {
        assertTrue(ArtistSlots.holdsMarker(text("ZZRECIPE", 47), "ZZRECIPE"));
        assertTrue(ArtistSlots.holdsMarker(text("zzrecipe", 47), "ZZRECIPE"), "lower case");
        assertTrue(ArtistSlots.holdsMarker(text("ZzRecipe", 47), "ZZRECIPE"), "mixed case, as printable text");
        assertTrue(ArtistSlots.holdsMarker("xxZZRECIPE".getBytes(StandardCharsets.UTF_16LE), "ZZRECIPE"), "UTF-16 LE");
        assertTrue(ArtistSlots.holdsMarker("ZZRECIPE".getBytes(StandardCharsets.UTF_16BE), "ZZRECIPE"), "UTF-16 BE");
        assertTrue(ArtistSlots.holdsMarker("zzrecipe".getBytes(StandardCharsets.UTF_16LE), "ZZRECIPE"), "UTF-16 LE lower case");
        assertFalse(ArtistSlots.holdsMarker(text("ZZRECIP", 47), "ZZRECIPE"));
        assertFalse(ArtistSlots.holdsMarker(new byte[0], "ZZRECIPE"));
        assertFalse(ArtistSlots.holdsMarker(null, "ZZRECIPE"));
    }

    @Test void textIsNulTerminatedPrintableAscii() {
        assertTrue(ArtistSlots.isText(text("Recipe Lab: Classic", 47)));
        assertTrue(ArtistSlots.isText(new byte[47]), "an empty field is text");
        assertEquals("abc", ArtistSlots.text(text("abc", 8)));
        assertFalse(ArtistSlots.isText(new byte[] { 'a', 'b' }), "no NUL");
        assertFalse(ArtistSlots.isText(new byte[] { 'a', 0, 'b', 0 }), "bytes after the NUL");
        assertFalse(ArtistSlots.isText(new byte[] { 'a', 7, 0 }), "a control byte");
        assertFalse(ArtistSlots.isText(new byte[] { 0 }), "one byte is a switch, not text");
    }

    // ---- the automatic way
    @Test void patternFindsTheA6500Shape() {
        ArtistSlots.Result r = ArtistSlots.byPattern(a6500("Jane", 2, true), null);
        assertNotNull(r.found);
        assertEquals(P, r.found.photographer); assertEquals(47, r.found.photographerSize);
        assertEquals(COPY, r.found.copy); assertEquals(46, r.found.copySize);
        assertEquals(SW, r.found.sw); assertEquals(ArtistSlots.SWITCH_ON, r.found.on);
        assertEquals("Jane", r.found.text);
        assertEquals(ArtistSlots.HOW_PATTERN, r.found.how);
    }

    @Test void patternWithAnEmptyPhotographerAndCopyStillFindsThem() {
        ArtistSlots.Result r = ArtistSlots.byPattern(a6500("", 1, false), null);
        assertNotNull(r.found);
        assertEquals(COPY, r.found.copy, "the 46-byte slot nearby, empty as well");
    }

    @Test void patternWithoutACopyLeavesItOut() {
        TreeMap<Integer, byte[]> m = a6500("Jane", 2, true);
        m.remove(COPY);
        ArtistSlots.Result r = ArtistSlots.byPattern(m, null);
        assertNotNull(r.found);
        assertFalse(r.found.hasCopy(), "the 47-byte holder slot is no copy: it does not hold the same text and is not 46 bytes");
    }

    @Test void twoSetsAreAmbiguousUntilAPhotoArtistTellsThem() {
        TreeMap<Integer, byte[]> m = a6500("Jane", 2, true);
        m.put(0x00050100, text("Someone", 47));
        m.put(0x00050101, new byte[] { 1 });
        ArtistSlots.Result r = ArtistSlots.byPattern(m, null);
        assertNull(r.found); assertEquals(2, r.count); assertTrue(r.ambiguous());
        ArtistSlots.Result a = ArtistSlots.byPattern(m, "Jane");
        assertNotNull(a.found); assertEquals(P, a.found.photographer); assertEquals(ArtistSlots.HOW_ARTIST, a.found.how);
        ArtistSlots.Result none = ArtistSlots.byPattern(m, "Nobody");
        assertEquals(2, none.count, "an Artist no slot holds leaves the pattern's answer as it was");
    }

    @Test void nothingShapedLikeItIsNotFound() {
        TreeMap<Integer, byte[]> m = new TreeMap<Integer, byte[]>();
        m.put(0x00020001, new byte[] { 1 });
        m.put(0x00020002, text("x", 40));
        ArtistSlots.Result r = ArtistSlots.byPattern(m, null);
        assertNull(r.found); assertEquals(0, r.count);
    }

    // ---- the toggle way
    @Test void toggleFindsTheSwitchThatChangedAndTheTextBesideIt() {
        TreeMap<Integer, byte[]> before = a6500("Jane", 1, false), after = a6500("Jane", 2, true);
        after.put(0x00020001, new byte[] { 1, 2, 3 });        // a slot that changed size: no switch
        before.put(0x00020001, new byte[] { 9, 9, 9 });
        ArtistSlots.Result r = ArtistSlots.byToggle(before, after);
        assertNotNull(r.found);
        assertEquals(SW, r.found.sw); assertEquals(P, r.found.photographer); assertEquals(COPY, r.found.copy);
        assertEquals(2, r.found.on); assertEquals(ArtistSlots.HOW_TOGGLE, r.found.how);
    }

    @Test void toggleOnToOffStillKnowsOn() {
        ArtistSlots.Result r = ArtistSlots.byToggle(a6500("Jane", 2, true), a6500("Jane", 1, true));
        assertNotNull(r.found);
        assertEquals(ArtistSlots.SWITCH_ON, r.found.on, "1 and 2: 2 is on, whichever way it was switched");
    }

    @Test void toggleWithOtherValuesTakesTheValueAfter() {
        TreeMap<Integer, byte[]> before = a6500("Jane", 0, false), after = a6500("Jane", 3, false);
        ArtistSlots.Result r = ArtistSlots.byToggle(before, after);
        assertNotNull(r.found);
        assertEquals(3, r.found.on);
    }

    @Test void toggleWithNothingChangedFindsNothing() {
        ArtistSlots.Result r = ArtistSlots.byToggle(a6500("Jane", 1, false), a6500("Jane", 1, false));
        assertNull(r.found); assertEquals(0, r.count);
    }

    @Test void changedListsOnlySlotsInBothThatDiffer() {
        Map<Integer, byte[]> a = new HashMap<Integer, byte[]>(), b = new HashMap<Integer, byte[]>();
        a.put(1, new byte[] { 1 }); b.put(1, new byte[] { 1 });
        a.put(2, new byte[] { 1 }); b.put(2, new byte[] { 2 });
        a.put(3, new byte[] { 1 });
        b.put(4, new byte[] { 1 });
        assertEquals(Arrays.asList(2), ArtistSlots.changed(a, b));
    }

    // ---- the marker way
    @Test void markerWayFindsTheSlotHoldingIt() {
        TreeMap<Integer, byte[]> m = a6500(ArtistSlots.MARKER, 2, true);
        ArtistSlots.Result r = ArtistSlots.byMarker(m);
        assertNotNull(r.found);
        assertEquals(P, r.found.photographer, "the larger of the two slots holding it");
        assertEquals(COPY, r.found.copy); assertEquals(SW, r.found.sw);
        assertEquals(ArtistSlots.HOW_MARKER, r.found.how);
        assertNull(ArtistSlots.byMarker(a6500("Jane", 2, true)).found);
    }

    // ---- scanning
    @Test void scanReadsEveryKnownGroupAndStopsWhenCancelled() {
        final Map<Integer, byte[]> store = new HashMap<Integer, byte[]>();
        store.put(0x01070100, text("x", 47)); store.put(0x00020000, new byte[] { 1 }); store.put(0x7fff0000, new byte[] { 1 });
        final int[] reads = { 0 };
        ArtistSlots.Store s = new ArtistSlots.Store() { public byte[] read(int id) { reads[0]++; return store.get(id); } };
        TreeMap<Integer, byte[]> all = ArtistSlots.scan(s, null);
        assertEquals(2, all.size(), "only the known groups");
        assertTrue(reads[0] >= ArtistSlots.scanSize(), "every known range is read");
        assertTrue(reads[0] <= ArtistSlots.scanSize() + ArtistSlots.MISS_RUN * ArtistSlots.GROUP.length, "and at most a run of missing ids past each");
        assertEquals(ArtistSlots.GROUP.length, ArtistSlots.END.length);
        final int[] calls = { 0 };
        assertNull(ArtistSlots.scan(s, new ArtistSlots.Progress() {
            public void at(int done, int total, int slots) { calls[0]++; }
            public boolean cancelled() { return calls[0] >= 3; }
        }));
        TreeMap<Integer, byte[]> again = ArtistSlots.rescan(s, all.keySet(), null);
        assertEquals(all.keySet(), again.keySet());
    }

    @Test void scanFollowsARunOfSlotsPastTheKnownEnd() {
        final Map<Integer, byte[]> store = new HashMap<Integer, byte[]>();
        for (int lo = 0xe00; lo <= 0x2000; lo += 0x300) store.put(0x01070000 | lo, new byte[] { 1 });
        store.put(0x01070000 | 0x2000 + ArtistSlots.MISS_RUN + 1, new byte[] { 1 });   // past a whole run of missing ids
        TreeMap<Integer, byte[]> all = ArtistSlots.scan(new ArtistSlots.Store() { public byte[] read(int id) { return store.get(id); } }, null);
        assertTrue(all.containsKey(0x01070000 | 0x1d00), "a chain of slots past group 0x107's known end (0xe0e), as on the ILCE-6500");
        assertTrue(all.containsKey(0x01070000 | 0x2000));
        assertFalse(all.containsKey(0x01070000 | 0x2000 + ArtistSlots.MISS_RUN + 1));
    }

    @Test void beforeScanRoundTripsForItsModelOnly() throws Exception {
        TreeMap<Integer, byte[]> m = a6500("Jane", 1, false);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        ArtistSlots.writeSnapshot(o, "ILCE-6500", m);
        TreeMap<Integer, byte[]> back = ArtistSlots.readSnapshot(new ByteArrayInputStream(o.toByteArray()), "ILCE-6500");
        assertNotNull(back);
        assertEquals(m.keySet(), back.keySet());
        for (int id : m.keySet()) assertArrayEquals(m.get(id), back.get(id));
        assertNull(ArtistSlots.readSnapshot(new ByteArrayInputStream(o.toByteArray()), "ILCE-6400"), "taken on another body");
        assertNull(ArtistSlots.readSnapshot(new ByteArrayInputStream(new byte[] { 1, 2, 3, 4, 5, 6, 7, 8 }), "ILCE-6500"));
    }

    // ---- the per-model file
    @Test void fileRoundTrips() {
        ArtistSlots.Slots a = new ArtistSlots.Slots("ILCE-6400", 0x01071000, 47, 0x0107100c, 46, 0x01071001, 2);
        ArtistSlots.Slots b = new ArtistSlots.Slots("ILCE-7M3", 0x01072000, 64, 0, 0, 0x01072001, 2);
        String text = ArtistSlots.serialize(Arrays.asList(a, b));
        assertTrue(text.startsWith("format: 1\n"));
        assertTrue(text.contains("model=ILCE-6400; photographer=01071000/47; copy=0107100c/46; switch=01071001; on=2"));
        assertTrue(text.contains("copy=-"), "a body with no copy");
        ArtistSlots.Saved s = ArtistSlots.parse(text);
        assertFalse(s.newer());
        assertEquals(2, s.entries.size());
        assertTrue(a.sameIds(s.entries.get(0)));
        assertTrue(b.sameIds(s.entries.get(1)));
        assertFalse(s.entries.get(1).hasCopy());
    }

    @Test void fileReaderSkipsWhatItCannotUse() {
        ArtistSlots.Saved s = ArtistSlots.parse("# no format line: format 1\n"
            + "model=A; photographer=00000010/47; copy=-; switch=00000011; on=2; extra=passed over\n"
            + "model=B; photographer=zz/47; copy=-; switch=1; on=2\n"          // not hex: dropped
            + "model=C; photographer=00000010/47; switch=00000011; on=2\n"     // no copy key: dropped
            + "garbage\n"
            + "model=A; photographer=00000020/47; copy=-; switch=00000021; on=2\n");   // a later line for A wins
        assertEquals(1, s.entries.size());
        assertEquals(0x20, s.entries.get(0).photographer);
        assertEquals(0, ArtistSlots.parse(null).entries.size());
        assertEquals(0, ArtistSlots.parse("").entries.size());
    }

    @Test void aNewerFileIsNotRead() {
        ArtistSlots.Saved s = ArtistSlots.parse("format: 2\nmodel=A; photographer=00000010/47; copy=-; switch=00000011; on=2\n");
        assertTrue(s.newer());
        assertTrue(s.entries.isEmpty());
    }

    @Test void withReplacesTheModelsEntry() {
        ArtistSlots.Slots a = new ArtistSlots.Slots("A", 1, 47, 0, 0, 2, 2), b = new ArtistSlots.Slots("B", 3, 47, 0, 0, 4, 2);
        ArtistSlots.Slots a2 = new ArtistSlots.Slots("A", 5, 47, 0, 0, 6, 2);
        List<ArtistSlots.Slots> l = ArtistSlots.with(Arrays.asList(a, b), a2);
        assertEquals(2, l.size());
        assertSame(b, l.get(0)); assertSame(a2, l.get(1));
    }

    // ---- which slots ArtistTag uses
    @Test void lookupPrefersSavedThenBuiltInElseNothing() {
        ArtistSlots.Slots k = ArtistSlots.lookup("ILCE-6500", null);
        assertNotNull(k);
        assertEquals(0x010713e2, k.photographer); assertEquals(47, k.photographerSize);
        assertEquals(0x010713ee, k.copy); assertEquals(46, k.copySize);
        assertEquals(0x010713e3, k.sw); assertEquals(2, k.on);
        assertEquals(ArtistSlots.HOW_KNOWN, k.how);
        assertNull(ArtistSlots.lookup("ILCE-6000", null), "an unknown body is left alone");
        assertNull(ArtistSlots.lookup(null, null));
        assertNull(ArtistSlots.lookup("", null));
        List<ArtistSlots.Slots> saved = new ArrayList<ArtistSlots.Slots>();
        saved.add(new ArtistSlots.Slots("ILCE-6000", 0x01070010, 47, 0, 0, 0x01070011, 2));
        assertEquals(0x01070010, ArtistSlots.lookup("ILCE-6000", saved).photographer);
        saved.add(new ArtistSlots.Slots("ILCE-6500", 0x01079000, 47, 0, 0, 0x01079001, 2));
        assertEquals(0x01079000, ArtistSlots.lookup("ILCE-6500", saved).photographer, "confirmed on this body: saved wins");
        assertEquals(0x010713e2, ArtistSlots.BUILT_IN[0].photographer, "the built-in table is not changed by a lookup");
    }

    @Test void tagTextIsAsciiAndPaddedToTheSlot() {
        assertEquals("Recipe Lab: Classic Chrome", ArtistSlots.tagText("Classic Chrome", false));
        assertEquals("Recipe Lab: Classic Chrome (edited)", ArtistSlots.tagText("Classic Chrome", true));
        assertEquals("Recipe Lab: Caf", ArtistSlots.tagText("Caf\u00e9", false), "non-ASCII is dropped");
        assertTrue(ArtistSlots.tagText("A very very very very very long recipe name indeed", true).length() <= 46, "fits the 46-byte copy");
        byte[] p = ArtistSlots.padded("abc", 8);
        assertArrayEquals(new byte[] { 'a', 'b', 'c', 0, 0, 0, 0, 0 }, p);
        assertEquals(7, ArtistSlots.text(ArtistSlots.padded("abcdefghij", 8)).length(), "always NUL-terminated");
    }

    // ---- the page
    @Test void everyStepHasLines() {
        ArtistSlots.Slots f = ArtistSlots.byPattern(a6500("Jane", 2, true), null).found;
        for (int step = ArtistSlots.STEP_START; step <= ArtistSlots.STEP_SAVED; step++) {
            String[][] l = ArtistSlots.page(step, "ILCE-6500", ArtistSlots.lookup("ILCE-6500", null), f, 2, 10, 100, 5, "problem");
            assertTrue(l.length >= 2, "step " + step);
            for (String[] line : l) { assertEquals(2, line.length); assertNotNull(line[0]); assertNotNull(line[1]); }
        }
        String[][] c = ArtistSlots.page(ArtistSlots.STEP_CONFIRM, "ILCE-6500", null, f, 1, 0, 0, 0, null);
        String all = Arrays.deepToString(c);
        assertTrue(all.contains("010713e2") && all.contains("010713ee") && all.contains("010713e3") && all.contains("47 bytes") && all.contains("46 bytes"), all);
    }

    // ---- the EXIF Artist of a photo
    @Test void exifArtistIsRead() {
        assertEquals("Recipe Lab: Classic Chrome", ExifDates.artist(jpegWithArtist("Recipe Lab: Classic Chrome", true)));
        assertEquals("Jo", ExifDates.artist(jpegWithArtist("Jo", false)), "inline in the entry, big-endian");
        assertNull(ExifDates.artist(jpegWithArtist("", true)));
        assertNull(ExifDates.artist(new byte[] { (byte) 0xFF, (byte) 0xD8, 0, 0 }));
    }

    /** a minimal JPEG: SOI, an APP1 Exif segment whose IFD0 holds only Artist */
    private static byte[] jpegWithArtist(String artist, boolean le) {
        byte[] s = (artist + "\0").getBytes(StandardCharsets.US_ASCII);
        int tiffLen = 8 + 2 + 12 + 4 + s.length;
        byte[] t = new byte[tiffLen];
        t[0] = t[1] = (byte) (le ? 'I' : 'M');
        put16(t, 2, 42, le); put32(t, 4, 8, le);
        put16(t, 8, 1, le);
        put16(t, 10, 0x013B, le); put16(t, 12, 2, le); put32(t, 14, s.length, le);
        if (s.length <= 4) System.arraycopy(s, 0, t, 18, s.length); else put32(t, 18, 26, le);
        put32(t, 22, 0, le);
        System.arraycopy(s, 0, t, 26, s.length);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(0xFF); o.write(0xD8); o.write(0xFF); o.write(0xE1);
        int len = 2 + 6 + t.length;
        o.write(len >> 8); o.write(len & 0xFF);
        o.write('E'); o.write('x'); o.write('i'); o.write('f'); o.write(0); o.write(0);
        o.write(t, 0, t.length);
        o.write(0xFF); o.write(0xD9);
        return o.toByteArray();
    }

    private static void put16(byte[] b, int p, int v, boolean le) {
        if (le) { b[p] = (byte) v; b[p + 1] = (byte) (v >> 8); } else { b[p] = (byte) (v >> 8); b[p + 1] = (byte) v; }
    }

    private static void put32(byte[] b, int p, int v, boolean le) {
        if (le) { put16(b, p, v & 0xFFFF, true); put16(b, p + 2, v >>> 16, true); } else { put16(b, p, v >>> 16, false); put16(b, p + 2, v & 0xFFFF, false); }
    }
}
