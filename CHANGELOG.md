# Changelog

## 0.7.0: Everyday power-ups
* Plain-words percentages in Quick Answer, the Solver and Ask MAGNUS: "20% off 500" (400), "200 + 10%" (220, like a pocket calculator), "100 + 50 + 10%" (165), "50 is what percent of 200" (25), "what is 15% of 80" (12).
* Combinations and permutations shorthand: "10C3" and "5P2" (capital C and P).
* Audit: scanned the whole app for crash-prone code (null handling, empty lists, unguarded maths); every tool runs inside a catch-all that shows a friendly message. 80,000 more random inputs fuzzed through the engine, converter and solver: no crashes. 339 engine tests pass. The Android UI was not compiled or run by the author of this change.

## 0.6.2: Scanner accuracy pass
* Tested the scanner pipeline on 12 generated pictures (light and dark, maths-style fonts): the cleaning and solving steps now repair common reader slips (V16 for the root sign, ? for a square, doubled x) and 9 of 12 solve end to end; the other 3 were reader errors such as ÷ read as +. Only a stand-in reader could be run here, not Google's on-device reader.
* Calculate answers every maths line in the photo, not just the first.

## 0.6.1: Scanner fixes (from a real failing photo)
* White-on-black photos are inverted before reading (readers handle dark backgrounds badly).
* Slanted maths letters (like the x in "3x + 15 = 60") are often read as the digit 2 or 7. The scanner now offers "Did you mean 3x + 15 = 60?" chips that actually solve, and converts Unicode maths letters (𝑥) to plain letters.
* Bug fixed: a "2:" at the end of a line merged it with the next line. Sentences like "Solve for x:" are now dropped and only maths lines are kept.
* Calculate now uses the full solver, so equations ("3x + 15 = 60" gives x = 15) work, not only plain sums.
* Limitation: the reader's own mistakes can't all be repaired; always check the text before trusting the answer.

## 0.6.0: Five new helpers
* Unit conversion in plain words ("5 km to miles", "100 celsius in fahrenheit", "37 c to f") in the Home search bar and in Ask MAGNUS, using the converter tables. Offline.
* Ask MAGNUS now answers "formula for ..." questions from the Formulas & Constants library.
* Share as picture: Quick Answer can share a sketchbook-style image of the sum and its answer. The picture is made on the phone and handed to the Android share sheet.
* Tape in the Scientific calculator: this session's results, tap one to reuse it.
* Home-screen widget (one-tap shortcut that opens MAGNUS).
* 4 new engine tests (330 pass). Android UI not compiled by the author of this change.

## 0.5.0: Quick Answer
* Type a sum into the Home search bar ("12*7", "15% of 80", "sin(30)+2^3") and get the answer instantly under it, offline. Copy it or save it to History. Tool search works as before.

## 0.4.1: Readability, comfort settings, audit
* Readability: handwriting kept for big titles only; tool names, section titles and body text use the sturdier Patrick Hand at larger sizes. New Settings > Comfort: text size (Small / Medium default / Large) and keep screen on.
* New: Export history (share as plain text) in Settings > Your data.
* Banner is now an adaptive banner with a pen line above it, sized to the screen.
* Audit: 80,000 random inputs fuzzed through the maths engine and solver, plus 5,000-deep nesting: no crashes. 326 engine tests pass. The Android UI was still not compiled or run by the author of this change.

## 0.4.0: Sketch-pen design, stage 1
* Hand-drawn look: cream sketchbook palette, ink pen outlines, uneven pen-drawn corners on every button, card, field and chip (one `SketchShape`), Caveat headings and Patrick Hand text (SIL OFL, see licenses/).
* One logo only: the supplied artwork replaces the old in-app mascot everywhere (Home, onboarding, empty states, splash).
* New splash: paper background, a pen draws a ring around the logo, wordmark appears letter by letter, maths symbols and petals drift by.
* Not done yet: doodle icons, page-turn transitions, frosted bottom navigation, paper texture, dialogs and loading states in the new style, dark "chalk" theme polish.

## 0.3.3: OCR + calculation fixes
* OCR: big camera photos are scaled before reading (no more out-of-memory crashes), rotation is read from the photo so sideways photos are read and previewed correctly, the recogniser is released after each scan, and Calculate now tries every line. Cleaning now handles √, π, ², ³, fractions like ½, brackets, 1,000, "1." numbering, and the O/l/S-for-digit mix-ups; lines with no digits are dropped.
* Maths: `log2(8)` and `atan2(1,1)` failed because the digit was split from the name; fixed. "10% of 200" now works in the solver. 4 new tests (326 pass).
* Not changed: `10C3` / `10P3` shorthand (use nCr(10,3)); `5 % 3` still means 5 percent times 3 (use `mod` for remainders).

## 0.3.2: Privacy link + banner
* Privacy policy button in Settings. One AdMob banner (320x50) at the bottom of Home, using Google test ids until you add your own. Texts that said "no ads" are updated. Adds play-services-ads 23.6.0 (Google Mobile Ads SDK terms apply).

## 0.3.1: Icon + splash
* Launcher icon is the supplied artwork; new night-sky splash.

## 0.3.0: Sakura redesign + offline assistant
* Launcher icon is the supplied MAGNUS artwork, unmodified (adaptive icon on black; 512 px copy in docs/store). No themed monochrome icon, since the artwork cannot be converted without altering it.
* New splash, separate from the icon: a night sky with twinkling stars, drifting maths symbols, falling sakura petals, and a parabola that draws itself inside an orbit ring, then the MAGNUS wordmark letter by letter. Skipped when system animations are off; tap to skip.
* Palette: midnight / plum / sakura pink / lavender.
* Light theme is the default again; Dark is chosen in Settings. Accents: Sakura, Lavender, Matcha, Peach.
* Removed the online AI solver and the Claude API key setting. The solver's second tab is now "Ask MAGNUS", an offline assistant: solves maths with the built-in engine, explains and finds tools from the real tool list, remembers what you teach it ("remember that ..."), keeps chat history. Memory and chat are local; view, forget or clear them in the Solver tab and Settings. It retrieves saved notes, it does not retrain itself. Delete My Data also purges any key saved by older versions.
* New tool: My Formulas (save your own formulas, fill in values, calculate offline).
* Build fixes: missing imports in Panel.kt, Onboarding.kt, SolverScreen.kt (Brain) and AppNav.kt (animateFloat) (animateColorAsState), maxHeight scope, nullable maths in the dilution calculator.
* No new dependencies. 322 engine checks pass. The Android UI was not compiled by the author of this change; build and test on a device.

## 0.2.1: Audit fixes
18 bugs fixed (crashes on odd input, silent wrong answers, recalculation on every redraw, tablet and landscape onboarding layout). Details in docs/AUDIT.md. 322 automated checks pass.

## 0.2.0 — Design v2
* New visual identity ("paper & ink"): flat surfaces, hairlines, ink outlines, one accent, no gradients, fewer and smaller corner radii.
* New mascot and launcher icon (strawberry-calculator), themed monochrome icon for Android 13+, matching system splash on Android 12+.
* New in-app splash (about 1.3 s, tap to skip) and a 4-step onboarding shown only on first launch (works offline, completion saved locally).
* **Light theme is now the default.** Settings has a visual theme picker (Light / Dark / Match phone) and accent swatches. The theme is stored under a new key (`theme2`), so earlier test installs start in Light once.
* Home screen is now grouped lists with a custom 22-icon set instead of a grid of coloured cards; Bricolage Grotesque + DM Sans replace Fredoka + Nunito.
* Calculator tools: inputs sit directly on the page, results are a single "receipt" slip, scientific keypad restyled. Calculation logic untouched.

## 0.1.0 — Phase 1 (unreleased)
* New project. 22 tools, kawaii design, light/dark themes, 4 accents, splash, adaptive icon.
* Maths engine with expression parser, symbolic derivatives and antiderivatives, numeric calculus, solver, matrices, statistics, finance, chemistry, number theory.
* Live currency (cached), optional AI solver (user's own key, Keystore-encrypted), on-device OCR.
* History (pin/search), live Notebook with variables, Settings with standard CartonIQ rows.
