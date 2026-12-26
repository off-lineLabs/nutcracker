# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [2.3.2] - 2026-12-26

### Added
- The food check-in dialog shows the food's meal types as tags, so you choose which meal a check-in belongs to; a food with only one has it selected already. They also show when editing a check-in, to move it to another meal
- The nutrition preview of a food from Open Food Facts lists fiber and salt too, and shows "—" for values Open Food Facts doesn't have
- In the Food and Exercise lists, the heading of the current group (meal type, NOVA, routine, muscle...) stays at the top while you scroll
- Long-press a value box in the Food and Exercise lists (amount, weight, reps, minutes) to type the value instead of turning the wheel
- Workout mode shows your max weight discreetly next to the weight
- A journal for each exercise: its notes card, in workout mode and in the exercise's details, switches between "Notes" and "Journal", which lists the notes of your sessions by date and opens at the latest one. Add or edit a session's note there, or with the note button next to the set you just finished

### Changed
- Searching Open Food Facts happens when you press Search instead of on every pause in typing. Recent searches are remembered for a while, each search shows more results, and the app stays below the limit of searches per minute
- When Open Food Facts is busy, the app shows a countdown and tries once more by itself before showing an error
- Requests to Open Food Facts no longer include the phone's model
- An exercise checked in outside a routine no longer ticks that exercise in your routines; only check-ins made in a routine count for it
- In Settings, the backup option is titled "Save to Google account", and the last section is now "Information" and includes the app version
- The titles of the values in workout mode (reps, weight) are centered
- Workout mode and the exercise's details show its pictures whole instead of cropped, and workout mode shows its instructions in full

### Fixed
- A food checked in without a meal type showed as checked in under every meal it belongs to; it now shows once, under the food's first meal type
- Changing the amount of a checked-in food with the wheel could look saved but go back to the old value
- Adding a food from Open Food Facts with a unit other than g or ml saved wrong nutrition values (1 kg counted as 1 g). Slices, pieces and portions are no longer offered there, since Open Food Facts doesn't say what they weigh
- Amounts below a tenth of a serving were raised to it (5 g of a food with a 100 g serving was saved as 10 g), and amounts in g or ml were shown without their decimals
- Dragging the same row a second time to reorder a list could lose the new order
- Some foods from Open Food Facts showed up without a name
- Scrolling the search results could stop loading more although Open Food Facts had many left

## [2.3.1] - 2026-12-21

### Added
- Exercises can have their own rest time (seconds or m:ss), used for the rest after each of their sets in workout mode instead of the general rest setting
- An RIR target (reps in reserve, 0–5) per exercise, with an explanation in the form; workout mode shows it discreetly by the set line
- An alternative exercise for when the machine is busy: rows that have one show a fork icon, and "Switch" in the row's swipe actions turns the row into the alternative for that day. Checked in inside a routine, it counts for that routine exercise
- In workout mode, a fork button switches to the alternative and back, and "Replace for this session" in the menu lets you do any other exercise instead (one of yours, one from the exercise database or a new one); the routine still counts as done
- The routine editor can add exercises straight from the exercise database or as a new exercise, without going to the Exercise tab first
- Pace bar options in the workout settings: a smooth motion that slows down at the top and bottom of each rep, and pauses of up to 5 s at the top and bottom
- A description of the backup file format (BACKUP_FORMAT.md on GitHub) for anyone who wants to inspect or edit an export by hand

### Changed
- A routine only counts as done on a day when at least half of its exercises were checked in, so a stray tick doesn't make it look freshly trained; the "Last workout" banner shows the routine you did most of on your latest training day
- The bottom bar's highlight is a single rounded pill that glides between the tabs and follows your finger when you swipe
- Workout mode starts each set at the weight of the set you just did, so a weight you raised (or lowered) carries over
- Workout mode shows the exercise's notes above its picture
- The rest chips in workout mode show the rest that actually applies, marked when it's the exercise's own
- The workout screen's timer, buttons and values are a little smaller, so notes, picture and controls fit together; the RIR target shows while resting too
- An exercise's details always show its rest (its own or the workout setting) and its RIR target

### Fixed
- Saving a food from Open Food Facts could take several seconds with no sign of progress, because it waited for the product photo; the food is now saved at once and the photo follows
- Deleted exercises were still counted in a routine's number of exercises
- Editing an exercise during a workout (name, notes, rest, RIR, alternative) only showed up after restarting the workout
- Importing a backup edited on Windows lost the last column of every row, and some tables misread TRUE/FALSE or 1/0; both are accepted now

## [2.3.0] - 2026-12-16

### Added
- A "back to today" button in the middle of the top bar, greyed out when today is already shown
- The exercise database and small pictures of every exercise are built into the app, so exercise search works offline and lists all exercises alphabetically without needing a filter. Full-size pictures still download when you open or add an exercise; without a connection you see the small picture instead
- "Fully offline" mode in Settings (and at the end of the tutorial): the app makes no internet connections at all. Your data stays, foods can still be typed in, and you can turn it off any time; while it's on, the add-food sheet shows online search and barcode lookup as unavailable, with a switch right there to go back online
- Pause in workout mode, during a set or a rest: the set timer, the rest countdown and the workout time all stop, the screen and notification show "Paused", and a pause survives closing the app
- While resting, the workout screen shows the set you just did, with + and − to correct its reps and weight, and what comes next
- "Remind me in 30 min" on supplement reminders
- A FAQ answer about cloud backup

### Changed
- Android backup to your Google account is now off unless you turn it on (Settings, or the last tutorial question). When on, only the food log and settings are included, never photos, exported files or logs; transfers to a new phone follow the same switch
- The workout screen's "Rest" button (rest without logging the set) is replaced by Pause, and the reps and weight buttons are a bit smaller
- Supplement reminders read "Reminder: <supplement>" with "Taken" and "Remind me in 30 min"
- A slimmer bottom bar with just the icons (the tab names show during the tutorial)
- The tutorial spreads its three questions through the tour (scrolling hand first, internet after the tabs, backup near the end) and introduces the bonus-calorie buttons
- Food rows: a smaller picture lined up with the amount, the calories beside it above the NOVA score (now a small coloured dot with the group in plain words, like "Processed"), and the unit next to the amount
- Settings: sections ordered Theme, Language, Scrolling hand, Internet, Android backup, Database, without the extra frame around them
- The Home filters follow the tab order (Meals, All, Exercises) and their colours
- Equipment, category, level, force and mechanic of exercises are translated
- The privacy policy now describes exactly what the app does (no analytics, the only connections, backup and offline mode) and has a real contact address

### Fixed
- Food search said "check your connection" when Open Food Facts was busy or nothing was found; it now tells apart nothing found, no internet and Open Food Facts not responding, and searches less often to avoid being rate-limited
- Exercise search blamed the internet connection when nothing matched
- The terms could be accepted without scrolling through them

## [2.2.1] - 2026-12-11

### Added
- A light theme rebuilt around the brand: warm ivory pages with navy text and deep gold and red accents, every text and outline checked for contrast in both themes
- A workout summary when you finish: duration, exercises, sets, total volume, calories burned and any new personal bests
- An "Add food" button on the Food tab that opens one sheet with Scan barcode, Search, Type it in and From a recipe; the Exercise tab gets a matching "Add exercise" button
- Food search, recipes, exercise search and the terms and privacy pages open as full screens, with Back returning to where you were (search results are kept)
- Undo after deleting a check-in, hiding a food, removing a set or a supplement check-in
- "Discard changes?" when you leave a form you've edited with Back or by tapping outside
- Friendly empty states with one clear action on the Food, Exercise, History and Recipes lists
- Screen transitions and the Android back-swipe preview

### Changed
- One look across the app: shared dialogs, top bars, date and time pickers, section headers and menus; Inter for all text with even-width numbers
- The dark theme's buttons, selections and progress use a steel-blue accent that stands out on navy
- Food and Exercise lists: the name runs across the whole row, every row has the same height, the calories sit under the amount and the time you checked in under the box
- Home: recent check-ins are more compact (time under the icon, name and one line of details, a small gym label above exercises from the same gym), the bonus toggles show their state with a ring and fill, and an "Over by N" label appears on the ring
- One set of icons for exercise types (a runner for cardio), and a flat tinted tile for exercises without a photo
- Terms come first on a full screen, then the tutorial; the tutorial's card no longer jumps and the spotlight moves in one smooth step
- The gym selector uses the free width next to Routines; Sort and Group fields fit their text
- Clearer wording in English, Portuguese and Spanish: one term per action, sentence case, errors without technical details
- Larger touch targets, labels for TalkBack on the value wheel, thumbwheel, chips and toggles, and reorder by tapping the drag handle

### Fixed
- The time picker (supplement reminder, check-in time) crashed when opened
- Food checked in from search could land on today instead of the day you were viewing
- The calendar could pick the day before in time zones behind UTC
- Changing the theme restarted the tutorial and jumped Home back to today
- "1 sets" and other plurals; text cut off in the Sort field and the bonus calories

## [2.2.0] - 2026-12-07

### Added
- Workout mode: a Play button on the Exercise tab opens your routines with the gym on top (the one selected on the tab, and you can switch it). Each routine shows when you last did it, with a coloured ring that goes from calm to bright the longer it's been, and the top shows your last workout at any gym, so you know what's due today
- A workout screen to follow a routine set by set: a session stopwatch, a big timer that counts up while you exercise and down while you rest, and the current set with its reps and weight (prefilled from your last session) that you adjust with + and − or by tapping the number. Done checks the set in and starts the rest; Rest takes a break without checking in; Start ends the rest early
- Change the rest time any time during a workout. When it runs out, the next set can start by itself (Auto-start), or an "Extra rest" timer shows how long you've gone over until you tap Start
- A rep pace bar on the side of the screen fills and empties with your up and down tempo (2 s + 2 s by default) to help you keep a steady rhythm
- Exercise pictures and instructions on the workout screen, a list to jump to or skip an exercise (and come back to it), and cardio exercises timed in minutes
- A coffee button that keeps the screen on while you work out
- A timer notification, also on the lock screen, with Done, Rest, Start and +15 s buttons, and a vibration and short beep when rest is over (both can be turned off). The beep plays in your headphones when they're connected, even in silent mode, and briefly lowers your music instead of pausing it. It sits next to music players like Spotify. The workout keeps running if you leave the app, and the Play button becomes Resume workout
- Every set, rest and extra rest is saved with its start and end time, ready for future workout statistics
- A new Help entry explaining workout mode

### Fixed
- The max weight shown when picking an exercise uses the app's usual decimal format

## [2.1.0] - 2026-12-05

### Added
- Supplement icons: pick one from a preset (pill, vitamin D, omega-3, protein, iron, herbal, sleep and more) for each supplement
- Supplement reminders: set a daily time for a supplement and get a notification around then, with a "Mark as taken" button. It is skipped when you've already taken it that day, and reminders come back after a restart
- Meal types when adding a food from the barcode scan or the food database search, as in the manual form; a check-in made there is logged under the chosen meal type
- An eye button next to the Food tab's sort and group bar shows your hidden foods, struck through, so you can still log them or restore them

### Changed
- Logged foods stand out in the Food tab: the row is highlighted with a bar on its edge and the time it was logged shows under its box. Changing its amount updates the log (e.g. 200 ml of milk becomes 400 ml), and like an exercise's sets the row expands to list each log of the day, where you can change or remove one or Log again as a separate entry. With two or more logs the box shows a double tick and opens that list instead of removing them all
- Food rows are more compact: box, amount and picture side by side, with the name on one line and the calories and NOVA group under it
- The amount wheel starts from what you last logged under the same meal type, so Breakfast and Snack keep their own usual portions
- Supplements show as tiles with their full name, icon and taken or reminder time (tiles in a row stay aligned), and there is no longer a limit of 5
- Deleting a food from the Food tab now hides it (with Undo) and keeps its picture, so it can be restored later
- The day at the top returns to today when you come back to the app after 30 minutes or on a new day; quick app switches keep the day you were browsing

## [2.0.0] - 2026-11-24

### Added
- Gyms: the same machine can weigh differently at different gyms, so you can now keep separate exercises per gym. Create a gym with a name and an optional unit or location, edit it, or delete it
- Deleting a gym asks whether to keep its exercises as shared or remove them too
- A gym dropdown at the top of the Exercise tab: pick a gym to see its exercises followed by a Shared section, or choose All gyms to see the shared exercises. Your selection is remembered
- Assign an exercise to a gym, move it to another gym, or copy it to another gym (a copy starts with no history)
- Gym names show on exercise check-ins on Home and in the exercise details
- Backups now include your gyms
- A new Help entry explaining gyms
- Sort the Food and Exercise lists by your own order, name, date added or last check-in, ascending or descending, and group them (Food by meal type or NOVA; Exercise by gym, routine, muscle group or exercise type). In your own order, hold an item and drag it to move it. Your choices are remembered
- Routines: plan workouts like “Leg day” at a gym, with that gym’s and shared exercises in your own order. Group the Exercise list by routine to follow it
- Meal types: tag foods as Breakfast, Lunch, Dinner, Snack or your own types, and group the Food list by them
- Synced copies: when copying an exercise to another gym you can keep the copies in sync, so changing one updates the other. Stop syncing any time from the edit screen
- Quick check-in from the Exercise tab: set the weight (starting at your heaviest logged weight) and the reps (starting at your last check-in), or the minutes / reps for cardio and bodyweight, and tick the box. The number boxes only show the chosen value; tap one to open its wheel, which closes itself once you stop turning it; untick to remove that day's check-in. Swipe an exercise left to edit or delete it
- Quick check-in from the Food tab: set the portion on the wheel (starting at your last portion, with the kcal shown as you scroll) and tick the box. Swipe a food left to edit or delete it
- Checking in under a routine or meal type remembers it: an exercise in two routines, or a food in Breakfast and Snack, is only ticked where you checked it in
- Add an exercise to routines from its add/edit form
- Sets: open a strength exercise's sets, shown as steps you tick one by one (each with its own weight and reps, changing one carries over to the next sets, and the time each was done), or add an extra set. The row's box shows when only some sets are done, and Home lists sets that differ, like "40×8 · 45×6 · 50×6 kg"
- Settings: choose the hand you scroll with, and the number wheels and check-in boxes move to the other side so scrolling doesn't change them
- Choose muscle groups when adding or editing an exercise by searching the exercise database's list (shown in your language) or typing your own
- Backups now include your list order, routines, meal types and synced copies

### Changed
- The two buttons on the home screen are replaced by a tab bar with Food, Home and Exercise. Swipe between tabs or tap them
- The Food tab shows the meal picker directly (search, add, barcode scan, food database and recipes) and the Exercise tab shows your exercise list, both full height under the same header
- After logging from the Food or Exercise tab you stay on that tab and a "Logged · View" message appears; View takes you to Home
- Back from the Food or Exercise tab returns to Home
- The tutorial and Help now describe the tabs instead of the buttons
- Logging from the Food or Exercise tab uses the day shown at the top, so you can fill in a past day without changing the date in each check-in
- Analytics opens on the Exercise section when you come from the Exercise tab, and going back returns you to the same tab and day
- Picking a gym for an exercise uses a dropdown, and Copy to another gym opens a sheet listing each gym with its unit
- All gyms in the Exercise tab now lists every exercise, grouped by gym by default
- The Food and Exercise lists use the full screen width, with one compact row per item instead of cards
- Adding exercises to a routine opens a dialog that no longer closes when you pull down while scrolling
- Help is grouped into Food, Exercise and General, with the questions of the tab you opened it from first, and new questions about quick check-ins, sets, routines, meal types, synced copies, swiping to edit or delete, the number boxes, sorting and the scrolling hand

### Fixed
- The meal details dialog stays open when the phone is rotated
- The Copy to another gym button was hard to read in dark mode

## [1.4.0] - 2026-11-22

### Added
- Redesigned Analytics: a summary of your average intake against your goal, tiles for average calories burned, average balance, days logged and logging streak, a clearer chart with a goal line, and a macro breakdown (carbs, protein, fat, fiber and salt) against your goals
- Analytics weeks and months now show up to 12 weeks and 12 months of history; tap a bar to see that period
- Redesigned Exercise tab in Analytics, matching the nutrition view
- Daily goals: link calories and macros with the arrow next to Calories. Down lets calories set the macros, Up lets the macros set the calories. Your choice is remembered
- Daily goals: each macro now shows its calories and its share of the total next to the grams
- Daily goals: a "?" explains how the Real value is calculated
- Importing a backup now asks whether to merge it with your data (nothing is deleted) or replace your data with it; replacing saves a safety copy first
- Every delete now asks for confirmation, and deleted check-ins can be restored with Undo

### Changed
- Salt is shown and entered in milligrams everywhere (e.g. "1,500 mg")
- Redesigned backup screen with clearer export and import buttons and readable import results in dark mode
- Dates and decimal numbers follow your language (e.g. "12,5 g" in Spanish and Portuguese)

### Fixed
- Logging a recipe overwrote the nutrition of earlier recipe logs, added a stray item to your food list and could fail; existing recipe logs are repaired automatically
- Backups were missing deleted foods and recipe logs, so restoring could lose history, and recipe check-ins failed to import ("Meal ID must be a positive integer")
- Importing the same backup twice duplicated your data and the default supplement
- Choosing a file that is not a backup no longer changes your data
- Average balance per day in Analytics was not divided by the number of days
- Exercises picked from the exercise database left "Kcal per set" empty
- Meal details showed salt as "1500.0mg"
- Daily goals: with one macro locked, the target markers on the macro bars were in the wrong place; they now show their target grams and calories
- The FAQ said daily goals are set in Settings; they are edited with the pencil on the home screen
- Rotating the phone or changing the language closed Settings, Analytics and Help

## [1.3.0] - 2026-11-20

### Added
- Redesigned value entry in every dialog (meals, serving size, recipe ingredients, check-ins, exercises and goals): unit labels, coloured nutrient rows, inline error messages, and Save is disabled until the input is valid
- Numbers can be typed with a comma or a dot (e.g. "12,5")
- Remaining English-only texts are now translated into Spanish and Portuguese, including unit names such as cup, slice and serving

### Changed
- Release builds are optimized and shrunk with R8, making the app about 35% smaller
- Salt is entered in grams in the meal form and the daily goal
- Calories with decimals are rounded to the nearest whole number instead of being rejected
- Dialogs keep what you typed when the screen rotates and scroll properly with the keyboard open on small phones and in landscape

### Fixed
- Weekly and monthly calorie targets in Analytics were wrong in Spanish and Portuguese
- Check-ins logged for another day could be saved one day early in time zones behind UTC
- Cardio check-ins could not be confirmed
- Editing a cardio or bodyweight exercise reset its default minutes or reps to 0
- Typing a decimal comma saved the value as 0
- The export confirmation message never appeared
- The import result dialog cut off its close button and numbers in Spanish and Portuguese
- The app could not be installed on devices without portrait support, such as some Chromebooks and XR headsets

## [1.2.0] - 2026-11-18

### Added
- Recipes: combine foods into a recipe, see its total nutrition and log it like any other meal
- Redesigned goal dialog with draggable macro bars and the TEF bonus
- Max weight shown on the exercise screen and in exercise details
- Recipes are included in database export/import backups

### Changed
- Upgraded the build toolchain (Android Gradle Plugin 9.5, Gradle 9.6) and Room 2.8.5
- Removed an unused dependency and debug logging

### Fixed
- Recipe nutrition now respects the unit chosen for each ingredient (e.g. kg vs g, L vs ml, servings)
- Dragging a macro bar a second time could jump back to an old value
- Missing Portuguese and Spanish translation for "Edit"

## [1.1.1] - 2025-11-09

### Changed
- Proper source for exercises

## [1.1.0] - 2025-11-09

### Added
- Support to new languages via Google Play

### Changed
- Edge-to-edge theming improvements

## [1.0.0] - 2025-11-09

### Added
- Complete nutrition tracking with calorie and macro monitoring
- Barcode scanning for instant product information
- Search millions of food products via Open Food Facts
- Hundreds of preloaded exercises from open-source database
- Supplement tracking for up to 5 daily supplements
- TEF (Thermic Effect of Food) bonus calculator
- Thumbwheel control for adjusting portion sizes
- Interactive tutorial screen for new users
- Material Design 3 UI with dark/light themes
- Multi-language support (English, Spanish, Portuguese)
- Fully offline functionality
- No ads, no tracking, no data collection

### Changed
- Faster and more efficient meal search
- Completely revamped and improved tutorial
- Interface improvements: smoother scrolling and color fixes
- Better colors for higher contrast on some dialogs

### Fixed
- R8 bug that would crash the app when opening the exercise dialog
- Hard-coded / untranslated strings on the nutrient details dialog
- List of muscle groups showing incomplete when searching for exercises


