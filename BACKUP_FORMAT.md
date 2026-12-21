# Backup file format

This document describes the backup (export) file of Food log (NutCracker) so you can inspect it, edit it by hand and import it back.

Describes: **app 2.3.1, database version 27**. It was written from the export and import code of that version. Older backups have fewer files and columns; import tolerates that (see [Editing tips](#editing-tips-and-pitfalls)).

## 1. What a backup is

- A **ZIP file** named `nutcracker_export_yyyyMMdd_HHmmss.zip` (the name is only a suggestion; any name works).
- Inside are **TSV files** (tab-separated values), one per table, at the top level of the ZIP, plus optional picture folders.
- Text encoding is **UTF-8**. The app writes no BOM and ends rows with a single **LF** (`\n`). Import also accepts a leading BOM and CRLF or lone CR line endings. Every file has a header row.

```
nutcracker_export_20261221_093000.zip
  meals.tsv  user_goals.tsv  recipes.tsv  recipe_ingredients.tsv  meal_check_ins.tsv
  gyms.tsv  exercises.tsv  routines.tsv  routine_exercises.tsv
  meal_categories.tsv  meal_category_meals.tsv
  exercise_logs.tsv  exercise_sets.tsv
  pills.tsv  pill_check_ins.tsv
  tags.tsv  meal_tags.tsv  exercise_tags.tsv
  export_info.tsv
  images/meals/<file>   images/recipes/<file>   images/exercises/<file>
```

**Create a backup:** Settings → Database → Export database, then choose where to save it.
**Import a backup:** Settings → Database → Import database, pick the ZIP, then choose **Merge** or **Replace** (see [Import modes](#import-modes)).

Not part of a backup: app settings, workout sessions in progress, and the bundled exercise catalogue itself.

## 2. General encoding rules

| Topic | Rule |
|---|---|
| Separator | One tab between columns. |
| Header | First line holds the column names. Import finds columns **by name**, so column order does not matter. |
| Escaping | In text values: backslash is written `\\`, tab `\t`, line feed `\n`, carriage return `\r`. Any other `\x` sequence is kept as typed. |
| Empty value | An empty cell means "no value" (null) for optional columns. For optional text columns, empty and blank text are the same thing. For required columns an empty cell is an error or a default (see each table). |
| Numbers | Decimal **point**, no thousands separator (`12.5`, not `12,5`). Whole-number columns must not have a decimal part. The app writes values with Kotlin's default formatting, so very large or small numbers may appear as `1.0E-4`. |
| Booleans | Written as `true` / `false`. Import accepts `true`/`false`, `1`/`0` and `yes`/`no` in any case, see [Booleans](#booleans). |
| Dates | `yyyy-MM-dd` (for example `2026-12-21`). |
| Date-times | `yyyy-MM-dd HH:mm:ss`, 24-hour clock (for example `2026-12-21 18:30:00`). Pill check-ins are different: ISO local date-time such as `2026-12-21T18:30` (seconds are omitted when zero; seconds and fractions are accepted). |
| Time zone | None is stored. All times are the phone's local time when the entry was made. Nothing is converted on import. |
| Lists | Muscles, instructions and image paths are written as one cell, items joined with `;` (semicolon, no space). Empty items are dropped. Note the in-app database uses `|` internally, but the backup uses `;`. |
| IDs | Every row has a numeric `id` unique within its file. Other files refer to it (foreign keys). Ids are only labels: import gives rows **new** ids and remaps references. |
| Enums and keys | Written as the stored key, see the tables. |

### Booleans

The same rule applies to every boolean column: `true`/`false`, `1`/`0` or `yes`/`no`, in any letter case, surrounding spaces allowed. A blank cell, a missing column or any other text counts as "not given" and the column's default applies (true for `isVisible`). One difference: in `gyms.tsv` a non-blank `isVisible` value that is not recognised rejects the row as an error instead of falling back to the default.

`isVisible=false` means soft-deleted: the row is hidden in the app but kept because history refers to it.

### Units

- Weights (`weight`, `defaultWeight`) are in **kilograms**.
- Meal nutrition is per the meal's reference amount (`servingSize_value` + `servingSize_unit`), not per 100 g.
- `meals.sodium_mg` holds **salt** in milligrams, not sodium (despite the name). The same applies to `user_goals.sodiumGoal_mg`.
- `servingSize_unit` / `unit` use the abbreviation key; the match is not case sensitive:

| Key | Unit | Key | Unit |
|---|---|---|---|
| `g` | gram | `tbsp` | tablespoon |
| `kg` | kilogram | `tsp` | teaspoon |
| `lb` | pound | `pcs` | pieces |
| `oz` | ounce | `slice` | slice |
| `ml` | millilitre | `unit` | unit |
| `L` | litre | `serving` | serving |
| `cup` | cup | `portion` | portion |
| `fl oz` | fluid ounce | | |

## 3. Files

Files are listed in the order the app imports them (so parents come before the files that refer to them). "Req." = required: the row is rejected (skipped and counted as an error) if the value is missing or invalid. Optional columns may be left out of the header entirely.

### meals.tsv

Food library, including hidden foods and the hidden snapshot foods created for recipe check-ins.

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no* | Label for references. *Without a usable id nothing can refer to the row. Do not use ids of 0 or below (reserved for a legacy placeholder). |
| `name` | text | yes | Not blank. |
| `brand` | text | no | |
| `calories` | integer | yes | kcal, 0 or more. |
| `carbohydrates_g` | decimal | yes | g, 0 or more. |
| `protein_g` | decimal | yes | g, 0 or more. |
| `fat_g` | decimal | yes | g, 0 or more. |
| `fiber_g` | decimal | yes | g, 0 or more. |
| `sodium_mg` | decimal | yes | **Salt** in mg, 0 or more. |
| `servingSize_value` | decimal | yes | Reference amount, above 0. |
| `servingSize_unit` | key | no | Unit key from the table above. If the column is present it must be a valid key (an empty cell is invalid); if the column is missing, `g` is used. |
| `notes` | text | no | |
| `isVisible` | boolean | no | Default true. |
| `saturatedFat_g`, `sugars_g` | decimal | no | g. |
| `cholesterol_mg`, `vitaminC_mg`, `calcium_mg`, `iron_mg` | decimal | no | mg. |
| `imageUrl` | text | no | Web address of the picture (Open Food Facts). Kept as is. |
| `localImagePath` | text | no | Path of the picture on the old device; see [Pictures](#pictures). |
| `novaClassification` | integer | no | NOVA group 1 to 4. Another number is stored as group 0 ("Unknown"); non-numbers are ignored. The description text is not in the backup. |
| `greenScore` | text | no | Eco-Score grade (for example `a`). The numeric score is not exported and is empty after import. |
| `nutriscore` | text | no | Nutri-Score grade. Same note as `greenScore`. |
| `ingredients` | text | no | Ingredient text from the product. |
| `quantity` | text | no | Package quantity text. |
| `servingSize` | text | no | Serving text from the product (separate from `servingSize_value`). |
| `barcode` | text | no | |
| `source` | text | no | `manual`, `search` or `barcode`. Default `manual`. Not validated. |
| `sortOrder` | integer | no | Position in the custom order, ascending. Default 0. |

### user_goals.tsv

At most one row (the app has one set of daily goals). Import always stores it with id 1.

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Ignored on import. |
| `caloriesGoal` | integer | yes | kcal per day, 0 or more. |
| `carbsGoal_g`, `proteinGoal_g`, `fatGoal_g`, `fiberGoal_g` | integer | yes | g per day, 0 or more. |
| `sodiumGoal_mg` | integer | yes | **Salt** in mg per day, 0 or more. |

### gyms.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by `exercises.gymId` and `routines.gymId`. |
| `name` | text | yes | Not blank. Trimmed. |
| `unit` | text | no | Optional location label shown next to the name. |
| `mapsPlaceId`, `mapsProvider` | text | no | Reserved, normally empty. |
| `isVisible` | boolean | no | Default true. An unrecognised non-blank value rejects the row (see Booleans). |

### exercises.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by routine, log and tag files and by `alternativeExerciseId`. |
| `name` | text | yes | Not blank. |
| `kcalBurnedPerUnit` | decimal | no | kcal per set (strength), per minute (cardio) or per rep (bodyweight). 0 or more. |
| `defaultWeight` | decimal | no | kg, 0 or more. Default 0. |
| `defaultReps`, `defaultSets` | integer | no | 0 or more. Default 0. |
| `category` | text | no | `powerlifting`, `strength`, `stretching`, `cardio`, `olympic weightlifting`, `strongman`, `plyometrics`. Default `strength`. Not validated; unknown values are kept (the app treats them as strength). |
| `equipment` | text | no | `medicine ball`, `dumbbell`, `body only`, `bands`, `kettlebells`, `foam roll`, `cable`, `machine`, `barbell`, `exercise ball`, `e-z curl bar`, `other`. Not validated. |
| `primaryMuscles`, `secondaryMuscles` | list (`;`) | no | `abdominals`, `abductors`, `adductors`, `biceps`, `calves`, `chest`, `forearms`, `glutes`, `hamstrings`, `lats`, `lower back`, `middle back`, `neck`, `quadriceps`, `shoulders`, `traps`, `triceps`. Not validated. |
| `force` | text | no | `static`, `pull`, `push`. |
| `level` | text | no | `beginner`, `intermediate`, `expert`. |
| `mechanic` | text | no | `compound`, `isolation`. |
| `instructions` | list (`;`) | no | One step per item. A step that itself contains `;` is split in two on import. |
| `notes` | text | no | |
| `imagePaths` | list (`;`) | no | See [Pictures](#pictures). |
| `isVisible` | boolean | no | Default true. |
| `gymId` | integer | no | Id from `gyms.tsv`; empty means shared by all gyms. An id that is not in `gyms.tsv` also becomes shared. |
| `sortOrder` | integer | no | Default 0. |
| `syncGroupId` | text (UUID) | no | Exercises at different gyms that share this value keep their settings in sync. Copied as is. |
| `restSeconds` | integer | no | Rest after each set, seconds. Empty means use the global setting. (New in 2.3.1.) |
| `rirTarget` | integer | no | Target reps in reserve, 0 to 5 (not range-checked on import). Empty means not set. (New in 2.3.1.) |
| `alternativeExerciseId` | integer | no | Id (in this file) of one exercise to do instead. Remapped after all exercises are imported; a link to an unknown row or to the exercise itself is dropped. (New in 2.3.1.) |

### routines.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by `routine_exercises` and `exercise_logs.routineId`. |
| `name` | text | yes | Not blank. |
| `gymId` | integer | yes | Id from `gyms.tsv`. A row whose gym was not imported is skipped. |
| `sortOrder` | integer | no | Default 0. |
| `isVisible` | boolean | no | Default true. |

### routine_exercises.tsv

Which exercises belong to which routine. There is no `id`; the pair `routineId` + `exerciseId` is the key.

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `routineId` | integer | yes | Id from `routines.tsv`. |
| `exerciseId` | integer | yes | Id from `exercises.tsv`. |
| `position` | integer | no | Order inside the routine, ascending. Default 0. |

Rows with an unknown id are skipped. A repeated pair is ignored.

### meal_categories.tsv

Meal types such as Breakfast or Snack.

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by `meal_category_meals` and `meal_check_ins.mealCategoryId`. |
| `name` | text | yes* | *Either `name` or `defaultKey` must be non-blank. |
| `defaultKey` | text | no | `breakfast`, `lunch`, `dinner` or `snack` for the built-in (translated) ones; empty for your own. |
| `sortOrder` | integer | no | Default 0. |
| `isVisible` | boolean | no | Default true. |

If, after import, no category exists at all, the four defaults are created.

### meal_category_meals.tsv

Which foods belong to which meal type (a food can be in several). No `id`.

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `categoryId` | integer | yes | Id from `meal_categories.tsv`. |
| `mealId` | integer | yes | Id from `meals.tsv`. |

### pills.tsv

Supplements.

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by `pill_check_ins.pillId`. |
| `name` | text | yes | Not blank. |
| `iconKey` | text | no | `pill` (default), `liquid`, `sun`, `drop`, `fish`, `strength`, `blood`, `herbal`, `sleep` (the list in the app may be longer). Unknown keys are kept and show the default icon. |
| `reminderMinutes` | integer | no | Daily reminder as minutes after midnight, 0 to 1439 (`480` = 08:00). Anything else becomes no reminder. |

### tags.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by `meal_tags` and `exercise_tags`. |
| `name` | text | yes | |
| `color` | text | yes | Hex color such as `#FF5722`. Not validated. |
| `type` | enum | yes | Exactly `MEAL` or `EXERCISE` (upper case). Anything else fails the row. |

### recipes.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by `recipe_ingredients.recipeId`. |
| `name` | text | yes | Not blank. |
| `description` | text | no | |
| `imageUrl` | text | no | Web address, kept as is. |
| `localImagePath` | text | no | See [Pictures](#pictures). |
| `isVisible` | boolean | no | Default true. |
| `createdDate` | date-time | no | `yyyy-MM-dd HH:mm:ss`. Not validated. Also used (with the name) to recognise an existing recipe when merging. |

### recipe_ingredients.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Ignored. |
| `recipeId` | integer | yes | Id from `recipes.tsv`, above 0. |
| `mealId` | integer | yes | Id from `meals.tsv`, above 0. |
| `quantity` | decimal | yes | Above 0, in `unit`. |
| `unit` | key | no | Unit key. Unknown or empty becomes `g` (no error). |
| `order` | integer | no | Display order, ascending. Default 0. |

Rows whose recipe or food was not imported are dropped without a message.

### meal_check_ins.tsv

Food eaten ("check-ins").

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Ignored. |
| `mealId` | integer | yes | Id from `meals.tsv`, above 0. A row whose food is missing is dropped. |
| `checkInDate` | date | yes* | `yyyy-MM-dd`. *Checked only if the column exists; if the column is missing the date is stored empty, which breaks day lists. Keep it consistent with `checkInDateTime`. |
| `checkInDateTime` | date-time | yes* | `yyyy-MM-dd HH:mm:ss`. Same note. |
| `servingSize` | decimal | yes | Multiplier of the food's reference amount (`1.5` means 1.5 servings). Above 0. |
| `notes` | text | no | Free text. Notes of the form `recipe:<id>` mark a recipe check-in; do not edit them. |
| `mealCategoryId` | integer | no | Id from `meal_categories.tsv` (meal type). Empty or unknown becomes none. |

Recipe check-ins point at **hidden snapshot foods** in `meals.tsv` that hold the recipe's nutrition at that time. Keep those foods when you edit.

### exercise_logs.tsv

Exercise check-ins (one row per exercise per session).

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Referenced by `exercise_sets.logId`. |
| `exerciseId` | integer | yes | Id from `exercises.tsv`. A row whose exercise is missing is dropped. |
| `logDate` | date | yes* | `yyyy-MM-dd`. *Format checked only when the column exists. |
| `logDateTime` | date-time | yes* | `yyyy-MM-dd HH:mm:ss`. |
| `weight` | decimal | no | kg, heaviest set. 0 or more. Default 0. |
| `reps` | integer | no | Reps of the last set. 0 or more. |
| `sets` | integer | no | Number of sets. 0 or more. |
| `caloriesBurned` | decimal | no | kcal, 0 or more. |
| `notes` | text | no | |
| `routineId` | integer | no | Id from `routines.tsv` the exercise was done under. Unknown becomes none. |
| `routineSlotExerciseId` | integer | no | Id from `exercises.tsv` of the routine exercise this log stood in for (alternative or replacement). Unknown becomes none. (New in 2.3.1.) |

The log row is a summary of its sets in `exercise_sets.tsv`. If you change weights or reps, change both.

### exercise_sets.tsv

The individual sets of each log. Present from 2.0.

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Ignored. |
| `logId` | integer | yes | Id from `exercise_logs.tsv`. |
| `setIndex` | integer | yes | Position in the session, 0 for the first set. |
| `weight` | decimal | no | kg. Default 0. |
| `reps` | integer | no | Default 0. |
| `completedAt` | date-time | no | `yyyy-MM-dd HH:mm:ss`. Not validated. |

For logs that end up with no sets (for example from backups made before 2.0), import creates identical sets from the log's `weight`, `reps` and `sets`.

### pill_check_ins.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Ignored. |
| `pillId` | integer | yes | Id from `pills.tsv`, above 0. A row whose supplement is missing is dropped. |
| `timestamp` | ISO date-time | no | `2026-12-21T08:30` or `2026-12-21T08:30:15`. An empty cell is accepted and becomes the import time; invalid text rejects the row. |

### meal_tags.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Ignored. |
| `mealId` | integer | yes | Id from `meals.tsv`. |
| `tagId` | integer | yes | Id from `tags.tsv` (type `MEAL`). |

### exercise_tags.tsv

| Column | Type | Req. | Meaning |
|---|---|---|---|
| `id` | integer | no | Ignored. |
| `exerciseId` | integer | yes | Id from `exercises.tsv`. |
| `tagId` | integer | yes | Id from `tags.tsv` (type `EXERCISE`). |

### export_info.tsv

A small information file: one row with `export_type`, `export_date` (`yyyy-MM-dd HH:mm:ss`), `app_version` (the app's version name), `database_version` (the live database version) and `table_count` (18), then a blank line and a list of table names with descriptions. **Import does not read it.** Files made by older versions have stale values there (app `1.0`, database `22`, 17 tables).

## 4. Pictures

- Meal, recipe and exercise pictures are stored as `images/meals/<file>`, `images/recipes/<file>` and `images/exercises/<file>` in the ZIP. Only pictures that exist as files on the phone are included; web pictures (`imageUrl`) are only a link.
- `localImagePath` / `imagePaths` in the TSV are absolute paths on the **old** phone and are meaningless elsewhere. On import only the **file name** is used: it is looked up as `images/<type>/<file name>` in the ZIP. If the ZIP has that file it is copied into the app and the path is replaced by the new location. If not, a meal's or recipe's local picture is cleared, and exercise paths without a matching file are removed from the list.
- To give an item a picture by hand: put the file in the right folder of the ZIP and write any path ending in that file name (for example `/x/photo.jpg`) in the TSV. Recipe pictures are stored in the same app folder as meal pictures, so give recipes and meals different file names.
- Pictures with the same file name overwrite each other on import.

## 5. Import modes

| | Merge (recommended) | Replace |
|---|---|---|
| Effect | Adds what is not already in the app; nothing is deleted. | Deletes all current data, then restores the backup. |
| Safety copy | none | The current data is first exported to the app's private storage as `backups/auto-before-restore.zip` (only the latest one is kept). If that fails, nothing happens. |
| Failed rows | Reported and skipped; the rest is imported. | **Any** row that fails to insert cancels the whole restore and nothing changes. |
| Missing files | Fine. | Tables that are not in the ZIP are still **wiped**, so a ZIP with only `meals.tsv` leaves you with only foods. |

Both modes run in a single database transaction: an unexpected error rolls everything back. A ZIP without any known table file is refused before anything is changed (`export_info.tsv` and pictures alone do not count).

How Merge decides that a row "already exists" (matching ignores leading and trailing spaces):

| Data | Matched by |
|---|---|
| Foods | name, brand, calories, serving amount, serving unit and visibility |
| Exercises | name, category and gym |
| Gyms | name and unit, not case sensitive |
| Routines | gym and name, not case sensitive |
| Meal types | `defaultKey` if set, else name (not case sensitive) |
| Recipes | name and `createdDate` (their ingredients are not re-added) |
| Tags | name and type |
| Supplements | name |
| Check-ins, logs, supplement check-ins | the matched parent plus the exact date-time or timestamp |
| Tag links | the matched food or exercise plus the matched tag |
| Daily goals | the backup goal replaces yours only if yours is still the untouched default |

Several identical rows are matched one to one (two identical foods in the backup match two in the app, a third is added).

## Editing tips and pitfalls

1. **Make a fresh export first** and keep it. Prefer **Merge** while testing, since Replace deletes everything first.
2. **Keep the header row** and the exact column names (they are case sensitive). Import ignores columns it does not know. Optional columns can be missing from the header; they get the defaults above. A header name that does not match is treated as a missing column, usually without any message.
3. **Save as UTF-8.** LF, CRLF and a leading BOM are all accepted, so Windows and Excel tools are fine. Other encodings (for example Windows-1252 or UTF-16) will garble text.
4. **Use a text editor, or a spreadsheet with care.** Import every column as **Text**. Turn off autoformatting: spreadsheets tend to change dates, turn `true`/`false` into `TRUE`/`FALSE` (accepted), switch to a decimal comma (`12,5` is not valid), drop trailing zeros and add quotes. Export as "Tab separated (.tsv/.txt)" with UTF-8.
5. **Safe to edit:** names, notes, brands, nutrition values, amounts (`servingSize`), dates and times, goals, `sortOrder`. Keep dates and times in the exact formats above and keep `checkInDate` equal to the date part of `checkInDateTime` (and `logDate` for `logDateTime`).
6. **Risky:** `id` and every `...Id` column, `defaultKey`, unit keys, `type`, `syncGroupId`, `recipe:<id>` notes and hidden (`isVisible=false`) rows. If you change an id, change it everywhere it appears in all files. A reference to an id that does not exist is silently dropped together with its row (for example a check-in whose food is missing).
7. **Adding a row:** append a line with one value per header column, separated by tabs (keep empty cells as empty, so tabs still line up). Give it an `id` not used in that file (largest id plus 1) if anything else will point to it. Fill all required columns. Example food row (tabs shown as `<TAB>`; one line in the file, columns up to `servingSize_unit`):
   `900<TAB>Oat flakes<TAB><TAB>370<TAB>59.0<TAB>13.0<TAB>7.0<TAB>10.0<TAB>0.0<TAB>100.0<TAB>g`
   To log it, add a row to `meal_check_ins.tsv` with `mealId` 900.
8. **Deleting a row** is fine for leaf rows (check-ins, sets, tag links). Deleting a food, exercise, recipe or tag that other rows refer to makes those rows get dropped on import. To retire something instead, set `isVisible` to `false`.
9. **Text with tabs or line breaks** must use `\t` and `\n`, never a real tab or newline. A literal backslash is `\\`. A real line break inside a cell splits the row and corrupts the file. Blank lines inside a file create rows that are rejected.
10. **Pictures** will not be there on another device unless the ZIP contains them (see [Pictures](#pictures)). Re-zip with the TSV files at the top level (not inside a subfolder) and keep the `images/...` folders.
11. After an import the result dialog lists processed, imported, skipped and failed rows. Skipped rows in Merge usually just mean "already there".
