# The Last Verav

A small, exhausted charcoal creature that lives on the home screen of a Samsung Galaxy Z Fold 8.
Native Android, Kotlin, Jetpack Compose. Offline, no accounts, no ads, no INTERNET permission.

![all clips](art-preview/all_clips.png)

## What's in here

```
tools/artgen/          the character itself
  soot-rig.js          procedural charcoal rig: one fixed seed = one creature; every clip is a pose function
  render.mjs           renders every clip in headless Chromium -> WebP frames + ClipLibrary.kt
  previews.py          GIF previews and contact sheet
art-preview/           gif/<clip>.gif, verav_reel.gif, all_clips.png, per-clip strips
app/src/main/
  res/drawable-nodpi/  verav_<clip>_<nn>.webp: 258 frames, 23 clips, 384 px, ~6.9 MB
  java/com/lastverav/
    anim/              Clip, Scene (beats -> 125 ms frame steps), ClipLibrary (generated)
    life/              Brain (what he does next), VeravState (persisted mood + settings), Thoughts
    widget/            VeravWidget (AppWidgetProvider), WidgetDirector, WidgetClock
    player/            LivePlayer, Wanderer, FrameCache: continuous playback
    wallpaper/         VeravWallpaper: live wallpaper, he roams the whole home screen
    ui/                MainActivity: Compose companion screen + minimal settings
```

## The character

Verav is drawn procedurally, not by hand, but in a way that imitates a hand: a lumpy silhouette from
fixed low harmonics, ~1,400 diagonal charcoal hatch strokes, ~950 fur strokes breaking the outline,
a broken pencil underdrawing, a paper-grain pass over everything. Two big, slightly misaligned,
dirty-white eyeballs with veins, bags and heavy drooping lids. A barely visible mouth.
The only colour anywhere is the dull ember of the cigarette, and its orange cork filter.

Because the stroke layout comes from one fixed seed, he is the **same creature in every frame**;
only the pose changes, plus a small "line boil" jitter per frame, which keeps even motionless
frames alive the way hand-drawn animation does.

Moods (companion app → `···` → mood): **miserable** (default) and **mildly okay (still not happy)**:
lifted lids, a barely-there smirk, more bounce, humming, a content sigh, fewer existential voids.
Extra clips for it: idle_ok, still_ok, look_at_user_ok, humming, content_sigh.

Clips: idle, still, drift, offscreen, blink, look_around, look_at_user, eye_roll, stare_void,
window, falling_asleep, sleep, wake_up, upside_down, smoking, exhaling, bored, annoyed,
funny_cross_eyed, funny_startled, funny_skeptical, funny_dizzy, funny_squish, smoke_hold,
smoke_ring, vibing (nodding along with headphones on), and more: 40 clips, 448 frames.

Props: four crushed cigarette butts, headphones.

Regenerate after changing the rig:
```
node tools/artgen/render.mjs 384      # needs Playwright + Chromium
python3 tools/artgen/previews.py
```

## How he moves

**Brain** (`life/Brain.kt`) composes *scenes* of 15–40 s from beats (`still ×18, blink, still ×9`).
It is weighted heavily toward doing nothing, then random pointless events. Weights shift with the
hour (dozing and smoking at night), his energy (drops while awake, recovers asleep) and his
annoyance (rises when you poke him, half-life 8 minutes).

**Thoughts** (`life/Thoughts.kt`): he talks on a timer set by "he talks": rarely ≈ every 4–7 min,
sometimes ≈ every 1.5–2.5 min, often ≈ every 35–70 s, won't shut up ≈ every 15–30 s. Never while
asleep. He picks from philosophical questions, bits of his own (original) song lyrics, odd facts,
dry jokes, things he says to you, and lines about whatever is around him: the rain,
the music in his headphones, the night, his cigarette, his dreams.

**Texting him** (app, bottom left): type anything and he answers out loud and acts on it.
He catches the gist in English or Russian: hi, how are you, love you, I'm sad, jokes, questions,
insults, smoking, music, rain… "Good night" or "good evening" puts the moon in his window
(good night: he falls asleep); "good morning" brings a pale sun and he has his morning coffee;
asking about the weather takes the moon/sun away and brings back the full storm.
It always still rains, with lightning every few seconds.

**Graffiti**: everything else you text him (not the greetings) he sprays on his walls in a
style of a real writer: bouncy throw-up letters (Knewave, SIL OFL) with a background cloud,
3D block, black outline, fading off-white fill, shine, sparkles, an arrow and his signature
(Sedgwick Ave Display, SIL OFL; licences in `licenses/`). He picks
the spot himself (anywhere on his walls, often the page you're on, away from his other work),
floats over, shakes the can and sprays it letter by letter, with spray grain, overspray and drips
running down. Ask him to draw something ("draw a christian cross", "нарисуй сердце") and he
sprays a picture: cross, heart, star, smiley, sun, moon, flower, house, cat, skull, crown,
lightning, arrow, peace sign, music note, cigarette, eye, tree, fish, ghost, cloud, anarchy,
himself. Anything he can't draw, he writes instead. It appears in the app right away and on the wallpaper (on the page you're looking at) when
you go home. When he's done he throws the empty can over his shoulder onto the floor.
Pieces stay on the wall until you pick "make him clean the graffiti off the wall" in `···`:
he gets a soapy sponge, floats to each piece and scrubs it off under a layer of foam;
empty cans stay until "clean up his ashes, butts and spray cans". Cleaning those makes them fade
away and lift off like blown dust. He also has coffee on his own most mornings.
The window pops up in the app straight away and on the wallpaper when you go back home,
where he answers you again. The moon or sun stays in his window for 10 hours.

**Headphones** (app → `···`): he puts them on (they slide down onto his head) and genuinely
cheers up a bit: he nods along, hums, smokes a little less, says music things.

**Phone reactions** (companion app and wallpaper, accelerometer only while he's on screen):
turn the phone upside down and he flips round to stay upright for you, then complains; turn it
back and he's dizzy. Shake it and he's not a snow globe. Fold or unfold and he notices the room
changing size. Tap twice quickly: "what. again." Three times: annoyed. Four: he leaves.
Tap anywhere else and he glances toward it.

**Settings** (app → `···`): how often he talks (never / rarely / sometimes / often / won't shut up),
how often he smokes (never / sometimes / often / like a chimney), mood, widget background,
and "clean up his ashes".

**Ashes** (wallpaper): when he taps his cigarette after a drag, flakes fall and leave a small
charcoal pile; when he finishes, he leaves a crushed orange-filtered butt. A few old butts are
always lying around. "Clean up his ashes" in the app clears the wallpaper straight away,
and no old butts reappear for 3 hours. Piles fade away after 25–50 minutes, butts after 1–2 hours. Remembered across restarts.

**The window** (wallpaper): every few minutes a charcoal window fades in somewhere in his world,
with rain falling outside, drops sliding down the glass and the odd far-off flicker. He drifts
over and stares out of it. It stays a few minutes, then fades away.

**Tapping** gives an unpredictable reaction: he looks at you, gets annoyed and rolls his eyes,
ignores you completely, says something, or floats away. Asleep, he sometimes wakes up, sometimes
sleeps through it. The more you poke, the more annoyed and the more likely to leave.

## The widget, and Android's limits

Android does not let widgets run code continuously, and Glance cannot animate. The approach here
is the most animated thing a widget can legally do:

* The widget is a **`ViewFlipper`** whose children are the frames of the current scene
  (up to 320 steps = 40 s, at 125 ms). **The launcher animates it by itself**, at 8 fps, with no
  app process running, and only while the widget is on screen. Repeated frames reuse the same
  resource id, so long holds cost nothing.
* Every 3–9 minutes (9–20 asleep) an **inexact, non-waking alarm** asks the Brain for a new scene.
  It never wakes the phone; if the screen is off it skips the work.
* A tap sends a broadcast; the reaction scene replaces the current one immediately.
  Messages are hidden 7 s later with a *partial* update, so the animation does not restart.
* Background: "almost black" (translucent, system-rounded corners) or fully transparent.
  The frames are square with a transparent background; `fitCenter` keeps him large at every size,
  from 1×1 on the cover screen to most of the inner display.

Limitations, honestly:
* Within one scene the widget loops. Between scene changes (a few minutes), a long scene repeats.
* The launcher decides when to flip. One UI pauses widgets that are off screen, which is what you want.
* Moving between home-screen pages does not move him: in the widget he stays in his box.
  "Drifting off-screen" there means out of his box and back.

For him to genuinely roam the whole home screen, use **the live wallpaper** (`VeravWallpaper`):
continuous 8 fps drawing. His world is as wide as all your home-screen pages: he drifts slowly
between pages (you may have to swipe to find him) and keeps coming back to the page you're on.
If the launcher keeps the wallpaper still while swiping, he roams the one screen and is on every page.
leaving and coming back, tap him to poke. It draws only while visible. Widget and wallpaper can
be used together. Fold/unfold just changes the surface size, and both modes adapt.

The **companion app** is a full-screen, continuously animated Verav, plus a hidden `···` menu:
widget background, how often he talks, pin the widget, set the live wallpaper.

## Build

Requirements: JDK 17+, Android SDK with platform 36 (`ANDROID_HOME` or `local.properties`).

```
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
```

The release build is signed with the debug key so it installs directly; use your own keystore
before distributing it anywhere.

Install on the Fold: enable *Install unknown apps* for your file manager, open the APK.
Or with USB debugging: `adb install app-release.apk`.
Then long-press the home screen → Widgets → The Last Verav. Or open the app → `···`.
