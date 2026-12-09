// Added for RecipeLab Plus (2026-12), GPL-3.0: records the applied recipe name as the Photographer and switches Write Copyright Info on.
// Not part of the original voxivoid/recipe-lab-sony-pmca.
package com.voxivoid.recipelab;

/**
 * Recipe Lab+ addition: after a recipe is written, record its name as the camera's Photographer, and switch
 * "Write Copyright Info" on, so every photo carries the look in its EXIF Artist field — with or without tethering.
 *
 * Which slots hold them is per body ({@link ArtistSlots}): the ones found and confirmed on this camera by the setup step
 * (app menu, "Photographer tag"), else the built-in table (ILCE-6500: Photographer 0x010713e2, 47 bytes, NUL-terminated
 * ASCII; a 46-byte copy 0x010713ee the camera fills when writing is switched on; the switch 0x010713e3, 1 off, 2 on).
 * A body with neither is left alone.
 */
final class ArtistTag {
    private ArtistTag() {}

    /** "Recipe Lab: Classic Chrome", ASCII only (the camera's Photographer field takes nothing else), at most 46 chars */
    static String text(Recipes.Recipe r, boolean edited) { return ArtistSlots.tagText(r.name, edited); }

    /**
     * write the tag into {@code slots} (null: this body is not supported, nothing is done); returns null on success or
     * when nothing was to be done, else what failed. Every slot's size is checked against what was found before anything
     * is written; a body without a copy slot gets the Photographer and the switch only.
     */
    static String write(Recipes.Recipe r, boolean edited, ArtistSlots.Slots slots) {
        if (slots == null) return null;
        String t = text(r, edited);
        try {
            byte[] a = NativeBackup.read(slots.photographer), sw = NativeBackup.read(slots.sw);
            byte[] b = slots.hasCopy() ? NativeBackup.read(slots.copy) : null;
            if (a == null || a.length != slots.photographerSize || sw == null || sw.length != 1
                    || slots.hasCopy() && (b == null || b.length != slots.copySize))
                return "photographer slots look different on this camera";
            NativeBackup.write(slots.photographer, ArtistSlots.padded(t, a.length));
            if (slots.hasCopy()) NativeBackup.write(slots.copy, ArtistSlots.padded(t, b.length));
            NativeBackup.writeByte(slots.sw, slots.on);
            return null;
        } catch (Throwable e) {
            return String.valueOf(e.getMessage());
        }
    }
}
