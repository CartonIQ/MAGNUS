# Audit of design v2 (version 0.2.1)

Method: (1) 2,953 random arithmetic expressions compared with Python as a reference, (2) 6,000 garbage strings thrown at every maths entry point plus hostile structures
(60,000 nested brackets, 30,000-deep functions), (3) hand-picked probes of expressions and equations, (4) a read-through of the UI code, (5) a compiler pass over every source file.

## Bugs found and fixed
| # | Where | Problem | Fix |
|---|-------|---------|-----|
| 1 | Solver | Typing just `;` crashed the app (empty list index). | Clear message instead. |
| 2 | Expression parser | Very deep nesting (pasted text, 60,000 brackets) overflowed the stack and crashed the app. | Max 100 nesting levels and 3,000 characters, with a friendly message. |
| 3 | Expression parser | `1 000` or `3 4` silently evaluated as `0` / `12`. | Now reports "missing operator between two numbers". |
| 4 | Scientific keypad | Typing `2`, `e`, `3` produced `2e3` = 2000 (read as scientific notation) instead of 2×e×3. | The `e` key now inserts the unambiguous constant `ℯ`. |
| 5 | Parser | `10 mod 3` gave an error. | `mod` works as an operator and as `mod(a, b)`. |
| 6 | Parser | `1,000` gave "Unexpected input". | Explains that commas aren't used inside numbers. |
| 7 | Every Panel-based tool (about 60 calculators) | Results were recomputed on every redraw (focus, keyboard animation), which could stall the UI on heavy inputs such as primes to 5,000,000. | Results are computed only when an input changes. |
| 8 | Panel error handling | Only some exception types were caught, so odd inputs (for example a date 2 billion years ahead) could crash. | Anything unexpected becomes a friendly message. |
| 9 | Solver, Scientific, Matrix | Same: only maths errors were caught. | Generic safety net added. |
| 10 | Solver (numeric equations) | `sin(x) = 0.5` listed 20 answers from −100 upward, hiding the useful ones. | Shows the 10 closest to zero and says how many exist. |
| 11 | Graph | A far-away pan with a tiny zoom could loop forever drawing grid lines. | Loop guard. |
| 12 | Calculus sums | Up to 2 million terms on the UI thread. | Capped at 200,000. |
| 13 | Number Lab | Worst-case factoring could run for seconds. | Effort capped. |
| 14 | Finance (EMI) | A huge loan term could wrap around to a small number. | Clamped before conversion. |
| 15 | History | The 500-item limit could silently delete pinned items. | Pinned items are never dropped. |
| 16 | Onboarding | Content width limit was applied after "fill size", so on tablets it spread to the full width; short and landscape screens clipped the illustrations. | Fixed order; landscape layout; shrinking art; scrolling benefit list. |
| 17 | Icons | A malformed icon path string could crash. | Safe parsing. |
| 18 | Terms text | Mentioned medical results the app doesn't have. | Removed. |

## Checked and fine
Arithmetic engine: 0 mismatches in 2,953 cases. Calculus, matrices, statistics, units, finance, chemistry, programmer and number-theory tools: all known-answer tests pass.
Robustness fuzz: 0 crashes after the fixes (8 before). Theme default, theme persistence, onboarding steps and the splash/onboarding/app sequence are unit-tested.

## Still not verified here
The Android/Compose layer could not be compiled or run in this environment (no Android SDK). Of the compiler messages, 99%+ are "unresolved reference" for Android/Compose
classes, and none are syntax or declaration errors; a few type-inference messages cascade from those. Expect a small number of genuine compile errors on the first build, and please run docs/TEST_CHECKLIST.md on a device.
