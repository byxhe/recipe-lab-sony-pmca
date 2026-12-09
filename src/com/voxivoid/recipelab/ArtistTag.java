package com.voxivoid.recipelab;

/**
 * Recipe Lab+ addition: after a recipe is written, record its name as the camera's Photographer, and switch
 * "Write Copyright Info" on, so every photo carries the look in its EXIF Artist field — with or without tethering.
 *
 * The slots were found on an ILCE-6500 with a read-only scan (sony-tether/slot-finder): Photographer 0x010713e2
 * (47 bytes, NUL-terminated ASCII), a 46-byte copy 0x010713ee the camera fills when writing is switched on, and the
 * switch 0x010713e3 (1 off, 2 on). Other bodies are left alone: their ids are unknown.
 */
final class ArtistTag {
    private ArtistTag() {}

    static final int PHOTOGRAPHER = 0x010713e2, PHOTOGRAPHER_COPY = 0x010713ee, WRITE_COPYRIGHT = 0x010713e3;
    static final int WRITE_ON = 2;
    static final String MODEL = "ILCE-6500";

    /** "Recipe Lab: Classic Chrome", ASCII only (the camera's Photographer field takes nothing else), at most 46 chars */
    static String text(Recipes.Recipe r, boolean edited) {
        String s = "Recipe Lab: " + r.name + (edited ? " (edited)" : "");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < 46; i++) {
            char c = s.charAt(i);
            if (c >= 32 && c < 127) b.append(c);
        }
        return b.toString().trim();
    }

    /** write the tag; returns null on success or when this body is not supported, else what failed */
    static String write(Recipes.Recipe r, boolean edited) {
        if (!MODEL.equals(KeyProbe.prop("model.name"))) return null;
        String t = text(r, edited);
        try {
            byte[] a = NativeBackup.read(PHOTOGRAPHER), b = NativeBackup.read(PHOTOGRAPHER_COPY);
            byte[] sw = NativeBackup.read(WRITE_COPYRIGHT);
            if (a.length != 47 || b.length != 46 || sw.length != 1) return "photographer slots look different on this camera";
            NativeBackup.write(PHOTOGRAPHER, padded(t, a.length));
            NativeBackup.write(PHOTOGRAPHER_COPY, padded(t, b.length));
            NativeBackup.writeByte(WRITE_COPYRIGHT, WRITE_ON);
            return null;
        } catch (Throwable e) {
            return String.valueOf(e.getMessage());
        }
    }

    private static byte[] padded(String t, int size) {
        byte[] out = new byte[size];
        byte[] s = t.getBytes();
        System.arraycopy(s, 0, out, 0, Math.min(s.length, size - 1));
        return out;
    }
}
