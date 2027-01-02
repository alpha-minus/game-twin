# Game Twin video direction

Start with [Essentials](../../tutorials/v1/tour_essentials.mp4). The 1:47 cut in
[2606012](https://github.com/alpha-minus/game-twin/tree/260601270330f36f615dfb8db3fd0dedca35c986)
is the visual reference for Full Features and the nine Tools previews. All eleven
lessons share the caption treatment and use the same clamshell artwork when hardware
appears. Check controls against the branch you are editing.

![Twelve frames from Essentials with timestamps in seconds](reference.jpg)

## What the viewer needs

People are playing a game, collecting items, reading classic walkthroughs or coming
back after a break. Show how quickly they can find something helpful, keep it with
that game and bring it back during play. Every sequence should work with sound off.

| Video | Editorial job | Example |
| --- | --- | --- |
| Essentials | A short product overview. Lead with the benefit and show the action. Leave permissions and setup to Full Features. | Type “full map” and let the result reveal the appended game name. |
| Full Features | Independently useful chapters. Show where to start, what to tap and what changed. Explain prerequisites when needed. | Open a title-specific recommendation, search a saved guide set, then tap a fitted ASCII maze and drag it to see both edges. |
| Tools preview | One useful basic action first, then a shortcut or deeper use. Keep the loop intelligible on its own. | Tick a task, switch to a Codes tab, then show sections used as organized notes. |

Use Metro-Droid as a consistent example. Keep the humor in sample content. Avoid opening
with a fictional puzzle, explaining why a second screen is useful, or ending with a
prompt to watch another video. Let the app demonstrate its value.

## Directing a shot

- Start wide when physical context matters. Keep gameplay moving above the lower
  library. Refresh adds one cover beside the existing games. The full cover and
  achievement badges appear automatically. The next tap opens the game.
- Follow the lower screen into a close-up. Show the control, the tap and its visible
  result. Signal tab switches. Keep the same cover, guide title, chapter, pin and
  progress across cuts. Show a short hold ring on long presses.
- Show a recommended guide in one tap, save the set, then demonstrate Overlay Mode.
  Begin with both screens occupied. Open the guide over the lower game map, keep the
  handle visible and tap again to bring the game back. For screenshots, zoom out to
  reveal the source code **7319** on top, then return to the saved image below.
- Keep routine actions short. Allow roughly 2–4 seconds to read a new idea.
  Use one plain sentence at a time. A caption like “Game Twin adds the game name
  for you” explains what a viewer might miss. Avoid repeating a menu word for word.
- Close on ownership and portability. Show dual screen, phone and single-screen
  overlay in action. Use “Free and open source”, “No ads. No tracking.” and
  “No subscription required.” Keep text legible at handheld size.

## Visual system

| Element | Implementation |
| --- | --- |
| Canvas | 960 × 864 at 24 fps. Fit 1200 × 960 UI captures into 900 × 720, centered at x = 30. The remaining height holds captions. |
| Color | Near black `#0B0B10`, caption background `#13111F`, ink `#F5F4FA`, lilac `#BD9FFF`, mint `#78F6CB` for secondary emphasis. Use the constants in [scenes.py](scenes.py). |
| Typography | Use Noto Sans Bold for captions, a 23 px topic and a main line up to 36 px. Use bundled JetBrains Mono on title cards. Courier Prime, Share Tech Mono and Press Start 2P demonstrate reader customization. Preserve ASCII spacing. |
| Hardware | Use [promo-handheld.svg](promo-handheld.svg) for the front-facing, camera-free Thor. Keep the physical button spacing, silver hinge and stick positions. Fill the displays without black side bands. Check that the crop preserves the action. |
| Motion | Ease into the target. Keep the lilac tap ring centered on the control through zoom. Use the amber hold indicator for long presses. Preserve a clear view of the result before the next action. |

## Where to edit

Read [the build and publishing instructions](../README.md#game-twin-tutorial-videos)
for dependencies and the complete command sequence. Run commands from the repository root.

| Change | Source |
| --- | --- |
| Timing, chapter order, captions, gestures and focus | [lessons.tsv](lessons.tsv). Start with the requested clip section. Chapter names must be distinct within a video. |
| Essentials | [essentials.py](essentials.py) dispatches through `frames` and `still`. Animated `intro`, `overlay`, `capture` and `devices` draw their own captions and gestures. Change their internal timings alongside the TSV. The generic focus field does not control this camera. |
| Full Features and previews | [render.py](render.py) handles the camera, gestures and encoding. [story.py](story.py) resolves scenes with `frame_at` and `fixed`. [scenes.py](scenes.py) provides the shared caption band and device artwork. |
| Real UI | [TutorialCaptureTest.kt](../../app/src/tutorial/java/com/twinlore/app/ui/screens/TutorialCaptureTest.kt) renders Compose with local fixtures. Refresh captures after UI changes. Generated PNGs live under `app/build/tutorials`. |
| Sample content | [render-previews.py](../render-previews.py) generates fixtures. Use existing original artwork, fictional accounts and dummy content. Web pages, some dialogs, hardware, badges and game interactions are illustrated. Check illustrated controls against current Kotlin sources. |

To reuse an Essentials treatment in another video, extract a shared function in
`scenes.py` or `story.py` and compare both outputs. Importing `essentials.py`
directly loads generated captures. Keep that dependency out of lightweight
verification. A change to a shared helper can affect other clips.

## Accuracy checks

- Confirm the current detection behavior in `LibraryScreen.kt`. ES-DE, Cocoon,
  NeoStation and RetroArch supply local history. Check account-based recent games
  separately. A phone may require manual Refresh. Use integration names unless
  artwork rights are clear.
- Distinguish offline storage from optional folder sync with tools such as Syncthing
  or DriveSync. External AI requests send user-selected context off device.
  Use the Gemini key notice, review the screenshot before sending and illustrate
  a sample response. Never show real keys or private data.
- Guides keeps Browser enabled. Show the shortened toolbar after changing Tools,
  then take a note and open Guide. Show RetroAchievements comments for hints.
  Distinguish those comments from Steam achievement support.
- For deeper lessons consider multi-page chapter selection, multiple VGMaps images,
  search templates, per-game tabs, opening externally, checklist tabs and the
  different screenshot permission flows in debug and release builds.
- Lead Guides with Browse guides and a title match. Use Zelda Dungeon for the
  Ocarina of Time example and the original Metro-Droid guide for the reading
  examples. Demonstrate game-name search on a live guide page and This page /
  All pages on a saved guide set.
- Show where the flow starts and where it leads. Save a video page from Browser
  and reopen it from Home. Open Find from the guide toolbar and use Markers to
  jump to the saved location in another chapter. Show the frontend folder
  Game Twin detected before demonstrating how to add a storage folder manually.

## Review a change

With only Python, Pillow, FFmpeg and the checkout, inspect a shipped clip without
building Android. Use several frames around each transition. The default output
is ignored by Git.

```sh
python3 scripts/tour/reference.py
python3 scripts/tour/reference.py --video tutorials/v1/preview_guides.mp4 \
  --times 1 4 8 12 16 --output app/build/tour-media/guides-review.jpg
```

After generating fixtures and captures, render a subset and check the encoded file.

```sh
python3 scripts/tour/render.py app/build/tour-media preview_guides --sheet
python3 scripts/tour/render.py app/build/tour-media preview_guides
ffmpeg -v error -xerror -i app/build/tour-media/preview_guides.mp4 -f null -
```

A renderer sheet samples one frame per cue. Watch the actual transitions at normal
speed and small size. Inspect clipping, text contrast, tap accuracy, screen ownership
and continuity. For a direction change, show a short sample before rebuilding every
clip. Update the checked-in board deliberately by editing `SHOTS` in
[reference.py](reference.py) and passing `--output scripts/tour/reference.jpg`.

Before publishing, sync durations, chapter files, README and tests. Commit media
first, generate the index in a separate commit and run `python3 scripts/tour/verify.py`.
Preserve pinned media SHAs when merging. Verify public downloads and distinguish
desktop decode checks from actual device playback in the handoff.
