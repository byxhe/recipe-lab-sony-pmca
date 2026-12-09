# Modification notice (RecipeLab Plus)

RecipeLab Plus is a modified version of [voxivoid/recipe-lab-sony-pmca](https://github.com/voxivoid/recipe-lab-sony-pmca),
licensed under the GNU General Public License v3.0 (see [LICENSE](LICENSE)). As required by GPL-3.0 section 5(a), this
file lists what was changed and when. All changes were made in 2026-12 on the `feat/artist-tag` branch, starting from
upstream commit `22829cf`.

## Added files

| File | Date | Reason |
|---|---|---|
| `src/com/voxivoid/recipelab/ArtistSlots.java` | 2026-12 | Finds (read-only scans) and writes the Photographer / Write Copyright Info slots per camera body |
| `src/com/voxivoid/recipelab/ArtistTag.java` | 2026-12 | Records the applied recipe name as the Photographer and switches Write Copyright Info on |
| `test/com/voxivoid/recipelab/ArtistSlotsTest.java` | 2026-12 | Unit tests for ArtistSlots |
| `README.ko.md` | 2026-12 | Korean description of RecipeLab Plus |
| `NOTICE.md` | 2026-12 | This modification notice |

## Modified files

| File | Date | Reason |
|---|---|---|
| `src/com/voxivoid/recipelab/MainActivity.java` | 2026-12 | Writes the recipe name as the Photographer after a recipe write; adds the Photographer tag setup page |
| `src/com/voxivoid/recipelab/DevTools.java` | 2026-12 | Adds the "Photographer tag" item to the app menu |
| `src/com/voxivoid/recipelab/ExifDates.java` | 2026-12 | Reads a JPEG's EXIF Artist, used as a hint when finding the slots |
| `src/com/voxivoid/recipelab/Keys.java` | 2026-12 | Key hints for the Photographer tag setup page |
| `src/com/voxivoid/recipelab/TextEn.java`, `TextJa.java`, `TextKo.java`, `TextVi.java`, `TextZhHans.java`, `TextZhHant.java` | 2026-12 | Strings for the Photographer tag and its setup page |
| `test/com/voxivoid/recipelab/DevToolsTest.java` | 2026-12 | Expects the new menu item |
| `test/com/voxivoid/recipelab/KeysTest.java` | 2026-12 | Covers the new key hints |
| `tools/test.sh` | 2026-12 | Adds ArtistSlots.java to the test build |
| `assets/fonts/RecipeLabCJKjp-Regular.ttf`, `RecipeLabCJKkr-Regular.ttf`, `RecipeLabCJKsc-Regular.ttf`, `RecipeLabCJKtc-Regular.ttf` | 2026-12 | Font subsets regenerated to cover the characters of the new strings |
| `.gitignore` | 2026-12 | Ignores local signing material, credentials and generated files |
| `README.md` | 2026-12 | Adds the RecipeLab Plus section (the upstream text is unchanged) |

The modified source, test and script files carry a one-line "Modified for RecipeLab Plus (2026-12)" comment at the top;
the added source files carry an "Added for RecipeLab Plus (2026-12), GPL-3.0" header.
