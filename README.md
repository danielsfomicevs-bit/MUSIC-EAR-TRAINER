# Earworm

An Android app that trains your musical ear in short daily sessions.

You follow an earworm through eight tracks. Every session teaches new sounds, practises them, and ends
with a test. Pass the test and the worm grows a segment and the next, harder level opens.

| Track | What you learn to hear |
| --- | --- |
| Pitch | Higher or lower, melody shapes, how many notes, in tune or not |
| Notes | Naming notes after a reference C, then playing back whole tunes |
| Intervals | All twelve, going up, going down and played together |
| Chords | Triads, sevenths, richer chords, inversions, cadences, progressions |
| Scales | Major, minor, pentatonic, blues and all the modes |
| Tempo | Faster or slower, tapping along, tempo words, guessing bpm |
| Time signatures | 2/4 to 12/8, odd meters, swing and triplets |
| Words & sounds | Dynamics, articulation, instruments, drums, effects, textures |

- **Learn** is the path of levels. Already know something? Skip to a level's test, or take a jump test to a locked level.
- **Practice** lets you mix any sounds from any track, or drill the ones you get wrong most.
- **Sounds** is a dictionary of everything in the app that you can listen to.
- **You** shows your streak, daily goal, badges and settings.

All sounds are synthesised on the phone. The app needs no account, no internet and no permissions.

## Building

Open the folder in Android Studio, or with an Android SDK installed:

```
./gradlew :app:installDebug        # build and install on a connected phone (Android 8 or newer)
./gradlew test                     # run all tests
```

Running the app tests also saves screenshots to `app/build/screens`.

## Finding your way around

- `core` is plain Kotlin with no Android in it.
  - `Concepts.kt`: every sound and word, with its explanation and how to play it.
  - `Curriculum.kt`: the levels, what each introduces, and how hard its questions are.
  - `Question.kt`, `Session.kt`, `Profile.kt`: writing questions, running a session, XP, streaks and unlocking.
  - `Synth.kt`: turns notes and drum hits into audio.
- `app` is the Jetpack Compose interface, audio output and storage.

To add a sound, define it in `Concepts.kt` and introduce it in a level in `Curriculum.kt`. The tests check that
everything taught is introduced once, before it is tested.

## Licence notes

The typeface is [Bricolage Grotesque](https://github.com/ateliertriay/bricolage), under the SIL Open Font License
(`app/src/main/assets/bricolage-grotesque-OFL.txt`).
