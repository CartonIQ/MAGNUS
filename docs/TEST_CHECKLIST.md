# MAGNUS design v2: on-device test checklist

Logic that is unit-tested (`sh tools/engine-tests/run.sh`, 305 checks): light default, theme persistence rules, onboarding step logic, splash/onboarding/app stage rules, plus the whole maths engine.
Everything below needs a phone or emulator.

## Fresh install (uninstall first, or Settings > Apps > MAGNUS > Storage > Clear data)
1. Phone in DARK mode. Open MAGNUS. Expect: cream splash, mascot drops in, wordmark, ~1.3 s, then onboarding. The whole app is LIGHT.
2. Onboarding shows 1/4 -> Next -> 2/4 -> Next -> 3/4 -> Next -> 4/4. No swiping between pages. Skip is visible on 1-3, "Get started" on 4. System Back goes to the previous page.
3. Tap Skip on page 1 in another fresh install: you land on the home screen. Force-stop and reopen: no onboarding.
4. Complete all 4 pages, force-stop, reopen: splash then straight to home.
5. Turn on airplane mode, clear data, reopen: onboarding works with no internet.

## Theme
6. Settings > Look & feel: Light is selected. Choose Dark: the whole app turns dark at once. Force-stop, reopen: still dark (and the splash background is dark).
7. Choose Match phone, switch the phone between light/dark: the app follows. Choose Light again: stays light on a dark phone.
8. Change accent colour: buttons, chips and icons pick it up in both themes.
9. Pin a tool, open tools, change settings: the theme never changes by itself.

## Navigation and screens
10. Bottom bar: Tools, History, Notebook, Settings. Back from History/Notebook/Settings returns to Tools; Back on Tools exits.
11. Open Scientific: type 2+3×4, press =, check 14. Rotate the phone: layout switches to side-by-side and keeps the numbers.
12. Open any tool, open the keyboard, rotate, press Back (keyboard closes first, then the screen).
13. Home: search "loan" finds Finance; long-press a tool pins it (star) and it appears under PINNED.
14. Small phone (<=360 dp wide) and a tablet/foldable: no clipped text, onboarding illustrations fit, home groups become two columns on wide screens.
15. TalkBack: bottom-bar items, back and star buttons, theme and accent options announce their names.
16. Launcher: icon is the strawberry-calculator on a butter background. Long-press the home screen > Themed icons (Android 13+) shows the single-colour version.
