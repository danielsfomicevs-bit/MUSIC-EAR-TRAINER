package com.earworm.core

/** Every sound and word the app can teach. */
object Concepts {
    private val registry = linkedMapOf<String, Concept>()

    val all: List<Concept> get() = registry.values.toList()

    operator fun get(id: String): Concept = registry[id] ?: error("Unknown concept $id")
    fun find(id: String): Concept? = registry[id]

    private fun add(
        id: String,
        track: Track,
        group: Group,
        name: String,
        meaning: String,
        tip: String,
        roots: IntRange = 55..67,
        compose: (Playing) -> Score,
    ): Concept = Concept(id, track, group, name, meaning, tip, roots, compose).also {
        check(registry.put(id, it) == null) { "Duplicate concept $id" }
    }

    // region Pitch

    private fun direction(id: String, name: String, meaning: String, tip: String, sign: Int) =
        add("pitch.$id", Track.PITCH, Group.DIRECTION, name, meaning, tip, 60..70) { p ->
            Compose.pair(p.root.toDouble(), p.root + sign * p.gap.toDouble(), p.instrument)
        }

    val higher = direction("higher", "Higher", "The pitch goes up", "Hum both notes. Your throat lifts when the pitch rises.", 1)
    val lower = direction("lower", "Lower", "The pitch goes down", "Hum both notes. Your voice relaxes as the pitch falls.", -1)
    val same = direction("same", "The same", "The pitch does not move", "Hum the first note and hold it. The second one melts into it.", 0)

    private fun shape(id: String, name: String, meaning: String, tip: String, vararg lines: List<Int>) =
        add("shape.$id", Track.PITCH, Group.SHAPE, name, meaning, tip) { p ->
            Compose.line(lines.toList().cycled(p.variation).map { p.root + it }, 0.36, p.instrument)
        }

    val rising = shape("rising", "Rising", "Climbs from low to high", "Trace it in the air with a finger. Your hand ends above where it began.",
        listOf(0, 2, 4, 7, 9), listOf(0, 4, 5, 7, 12), listOf(0, 2, 5, 7, 11))
    val falling = shape("falling", "Falling", "Drops from high to low", "Trace it with a finger. Your hand ends below where it began.",
        listOf(12, 9, 7, 4, 0), listOf(9, 7, 5, 2, 0), listOf(12, 7, 5, 4, 0))
    val arch = shape("arch", "Arch", "Goes up, then comes back down", "The highest note is in the middle.",
        listOf(0, 4, 9, 5, 0), listOf(2, 5, 12, 7, 2), listOf(0, 7, 11, 7, 4))
    val valley = shape("valley", "Valley", "Goes down, then comes back up", "The lowest note is in the middle.",
        listOf(9, 5, 0, 4, 9), listOf(12, 7, 2, 5, 12), listOf(11, 7, 0, 4, 7))

    private fun count(number: Int, name: String, tip: String, vararg stacks: List<Int>) =
        add("count.$number", Track.PITCH, Group.COUNT, name, if (number == 1) "A single pitch" else "$number pitches sounding together", tip) { p ->
            Compose.together(stacks.toList().cycled(p.variation).map { p.root + it }, 2.2, p.instrument)
        }

    val oneNote = count(1, "One note", "Clean and plain. You can hum the whole sound at once.", listOf(0), listOf(4), listOf(7))
    val twoNotes = count(2, "Two notes", "Find the bottom note, then the top. Nothing is left in between.", listOf(0, 4), listOf(0, 9), listOf(0, 7))
    val threeNotes = count(3, "Three notes", "Fuller. There is a note hiding in the middle.", listOf(0, 4, 7), listOf(0, 5, 9), listOf(0, 7, 16))
    val fourNotes = count(4, "Four notes", "Thick and rich, with two notes hiding in the middle.", listOf(0, 4, 7, 11), listOf(0, 7, 10, 16), listOf(-5, 0, 4, 9))

    private fun tuning(id: String, name: String, meaning: String, tip: String, sign: Int) =
        add("tune.$id", Track.PITCH, Group.TUNING, name, meaning, tip, 57..69) { p ->
            val root = p.root.toDouble()
            Score(
                listOf(root, root + 4, root + 7, root + sign * p.cents / 100.0).mapIndexed { i, pitch ->
                    Note(i * 0.5, if (i == 3) 1.3 else 0.48, pitch, 0.8, p.instrument)
                },
            )
        }

    val flat = tuning("flat", "Flat", "Slightly too low", "The last note sags just under the first one.", -1)
    val inTune = tuning("in", "In tune", "Exactly the right pitch", "The last note lands exactly where the first one was.", 0)
    val sharp = tuning("sharp", "Sharp", "Slightly too high", "The last note strains just above the first one.", 1)

    // endregion

    // region Notes

    private val noteTips = listOf(
        "Home. It sounds finished and at rest.",
        "One key above home, tense and close.",
        "One step above home. It wants to step back down.",
        "The darker third. It turns the mood minor.",
        "Bright and sweet. It is the note that makes C sound major.",
        "Leans down towards E, like the end of “Amen”.",
        "Restless, exactly halfway up the octave.",
        "Strong and open, like the second “twinkle” in the song.",
        "Dramatic, leaning down onto G.",
        "Warm and wide, like “My” to “Bonnie”.",
        "Bluesy, like the start of a question.",
        "One key below home. It aches to climb up to C.",
    )
    val noteNames = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
    private val flatNames = mapOf(1 to "D♭", 3 to "E♭", 6 to "G♭", 8 to "A♭", 10 to "B♭")

    /** All twelve notes; the index is the number of semitones above C. */
    val notes: List<Concept> = noteNames.mapIndexed { i, name ->
        add(
            "note.$i", Track.NOTES, Group.KEY, name,
            flatNames[i]?.let { "The black key also called $it" } ?: "A white key",
            noteTips[i], 60..60,
        ) { p -> noteAfterHome(listOf(i), p.instrument) }
    }

    fun noteAfterHome(offsets: List<Int>, instrument: Instrument): Score =
        homeNote(instrument).then(Compose.line(offsets.map { 60 + it }, 0.6, instrument), gap = 0.5)

    fun homeNote(instrument: Instrument = Instrument.PIANO): Score = Compose.line(listOf(60), 0.8, instrument, lastExtra = 0.0)

    // endregion

    // region Intervals

    /** All twelve intervals; index 0 is one semitone. */
    val intervals: List<Concept> = listOf(
        Triple("Minor 2nd", "Tight and tense. Going up it is the shark theme from “Jaws”.", "minor2"),
        Triple("Major 2nd", "One plain step. Going up it starts “Happy Birthday” on “birth”.", "major2"),
        Triple("Minor 3rd", "Gently sad. Going up it opens “Greensleeves”.", "minor3"),
        Triple("Major 3rd", "Sunny. Going up it opens “When the Saints Go Marching In”.", "major3"),
        Triple("Perfect 4th", "A firm call. Going up it is “Here Comes the Bride”.", "perfect4"),
        Triple("Tritone", "Uneasy, wanting to move. Going up it opens “The Simpsons”.", "tritone"),
        Triple("Perfect 5th", "Open and strong. Going up it is “Twinkle, Twinkle”.", "perfect5"),
        Triple("Minor 6th", "Wide and wistful, like a major 3rd turned upside down.", "minor6"),
        Triple("Major 6th", "Wide and warm. Going up it opens “My Bonnie”.", "major6"),
        Triple("Minor 7th", "A big stretch that wants to fall back. Going up it opens “Somewhere” from West Side Story.", "minor7"),
        Triple("Major 7th", "Nearly an octave, but painfully short of it. Going up it is the “Take On Me” chorus.", "major7"),
        Triple("Octave", "The same note, higher. Going up it is “Some-where” in “Over the Rainbow”.", "octave"),
    ).mapIndexed { i, (name, tip, id) ->
        val size = i + 1
        add("interval.$id", Track.INTERVALS, Group.INTERVAL, name, "$size semitone${if (size == 1) "" else "s"} apart", tip, 53..67) { p ->
            Compose.interval(size, p)
        }
    }

    fun interval(semitones: Int): Concept = intervals[semitones - 1]

    // endregion

    // region Chords

    private fun chord(id: String, name: String, meaning: String, tip: String, vararg offsets: Int) =
        add("chord.$id", Track.CHORDS, Group.CHORD, name, meaning, tip, 50..64) { p -> Compose.chord(offsets.toList(), p) }

    val major = chord("major", "Major", "Root, major 3rd, 5th", "Bright, settled and happy.", 0, 4, 7)
    val minor = chord("minor", "Minor", "Root, minor 3rd, 5th", "Darker and sadder. Only the middle note has dropped.", 0, 3, 7)
    val diminished = chord("dim", "Diminished", "Two minor 3rds stacked", "Cramped and nervous, like a silent-film villain.", 0, 3, 6)
    val augmented = chord("aug", "Augmented", "Two major 3rds stacked", "Dreamy and floating, as if a question has been asked.", 0, 4, 8)
    val sus2 = chord("sus2", "Sus 2", "Root, 2nd, 5th", "Open and airy. Neither happy nor sad.", 0, 2, 7)
    val sus4 = chord("sus4", "Sus 4", "Root, 4th, 5th", "Tense and expectant. It wants to fall into major.", 0, 5, 7)
    val dominant7 = chord("dom7", "Dominant 7th", "Major chord with a minor 7th", "Bluesy, and pulling hard towards home.", 0, 4, 7, 10)
    val major7 = chord("maj7", "Major 7th", "Major chord with a major 7th", "Soft, warm and jazzy, like a slow sunset.", 0, 4, 7, 11)
    val minor7 = chord("min7", "Minor 7th", "Minor chord with a minor 7th", "Mellow and smooth. Sad, but relaxed about it.", 0, 3, 7, 10)
    val halfDim = chord("m7b5", "Half-diminished", "Diminished with a minor 7th", "Shadowy and unresolved. Softer than fully diminished.", 0, 3, 6, 10)
    val dim7 = chord("dim7", "Diminished 7th", "Three minor 3rds stacked", "Pure suspense, evenly spaced and going nowhere.", 0, 3, 6, 9)
    val minorMajor7 = chord("mmaj7", "Minor-major 7th", "Minor chord with a major 7th", "Mysterious and sharp-edged, like the end of a spy film.", 0, 3, 7, 11)
    val six = chord("6", "Major 6th", "Major chord with a 6th", "Cheerful and vintage, like an old swing ending.", 0, 4, 7, 9)
    val add9 = chord("add9", "Add 9", "Major chord with a 9th on top", "Major with sparkle. A pop ballad favourite.", 0, 4, 7, 14)
    val nine = chord("9", "Dominant 9th", "Dominant 7th plus a 9th", "Funky and full. A bluesy 7th with extra colour.", 0, 4, 7, 10, 14)
    val minor9 = chord("m9", "Minor 9th", "Minor 7th plus a 9th", "Lush and late-night. Smooth soul harmony.", 0, 3, 7, 10, 14)

    private fun inversion(id: String, name: String, meaning: String, tip: String, vararg offsets: Int) =
        add("inversion.$id", Track.CHORDS, Group.INVERSION, name, meaning, tip, 50..60) { p -> Compose.chord(offsets.toList(), p) }

    val rootPosition = inversion("root", "Root position", "The root is at the bottom", "Solid and grounded. The bottom note feels like home.", 0, 4, 7)
    val firstInversion = inversion("first", "1st inversion", "The 3rd is at the bottom", "Lighter, leaning forward. Home is the top note.", 4, 7, 12)
    val secondInversion = inversion("second", "2nd inversion", "The 5th is at the bottom", "Open and unfinished. Home is the middle note.", 7, 12, 16)

    private fun cadence(id: String, name: String, meaning: String, tip: String, vararg chords: String) =
        add("cadence.$id", Track.CHORDS, Group.CADENCE, name, meaning, tip, 57..64) { p -> Compose.harmony(chords.toList(), p) }

    val perfectCadence = cadence("perfect", "Perfect", "V to I: a full stop", "Completely finished, like the last chord of a hymn.", "I", "ii", "V7", "I")
    val plagalCadence = cadence("plagal", "Plagal", "IV to I: the “Amen” ending", "Finished but gentle. Sing “A-men” over the last two chords.", "I", "vi", "IV", "I")
    val halfCadence = cadence("half", "Half", "Stops on V: a comma", "It halts mid-sentence and waits for more.", "I", "vi", "ii", "V")
    val deceptiveCadence = cadence("deceptive", "Deceptive", "V to vi: a surprise", "You expect home, then the floor gives way to a minor chord.", "I", "ii", "V7", "vi")

    private fun progression(id: String, name: String, meaning: String, tip: String, vararg chords: String) =
        add("progression.$id", Track.CHORDS, Group.PROGRESSION, name, meaning, tip, 57..64) { p ->
            Compose.harmony(chords.toList(), p, step = 0.8)
        }

    val popProgression = progression("pop", "I – V – vi – IV", "The four-chord pop song", "Starts at home and turns sad on the third chord.", "I", "V", "vi", "IV")
    val doowop = progression("doowop", "I – vi – IV – V", "The 1950s doo-wop turn", "Turns sad straight away, then builds back up.", "I", "vi", "IV", "V")
    val minorStart = progression("sad", "vi – IV – I – V", "The emotional pop ballad", "Starts on the sad chord and opens out into light.", "vi", "IV", "I", "V")
    val twoFiveOne = progression("jazz", "ii – V – I", "The backbone of jazz", "Three smooth steps, each falling into the next.", "ii7", "V7", "Imaj7", "Imaj7")
    val rockProgression = progression("rock", "I – ♭VII – IV – I", "The classic rock loop", "The second chord drops just below home, loose and swaggering.", "I", "bVII", "IV", "I")

    // endregion

    // region Scales

    private fun scale(id: String, name: String, meaning: String, tip: String, vararg offsets: Int) =
        add("scale.$id", Track.SCALES, Group.SCALE, name, meaning, tip, 57..65) { p -> Compose.scale(offsets.toList(), p) }

    val majorScale = scale("major", "Major", "Do re mi fa so la ti do", "The familiar “do re mi”. Bright all the way up.", 0, 2, 4, 5, 7, 9, 11, 12)
    val minorScale = scale("minor", "Natural minor", "The standard minor scale", "Darker from the third note onwards.", 0, 2, 3, 5, 7, 8, 10, 12)
    val majorPentatonic = scale("majpent", "Major pentatonic", "Five notes, bright and open", "No tense steps. Folk songs and country guitar.", 0, 2, 4, 7, 9, 12)
    val minorPentatonic = scale("minpent", "Minor pentatonic", "Five notes, dark and bold", "The rock guitar solo scale, with gaps between notes.", 0, 3, 5, 7, 10, 12)
    val blues = scale("blues", "Blues", "Minor pentatonic plus a blue note", "Listen for the gritty slide of three close notes in the middle.", 0, 3, 5, 6, 7, 10, 12)
    val harmonicMinor = scale("harmonic", "Harmonic minor", "Minor with a raised 7th", "A big exotic leap just before the top.", 0, 2, 3, 5, 7, 8, 11, 12)
    val melodicMinor = scale("melodic", "Melodic minor", "Minor below, major above", "Starts sad, ends bright.", 0, 2, 3, 5, 7, 9, 11, 12)
    val dorian = scale("dorian", "Dorian", "Minor with a raised 6th", "Minor but hopeful. Think “Scarborough Fair”.", 0, 2, 3, 5, 7, 9, 10, 12)
    val mixolydian = scale("mixolydian", "Mixolydian", "Major with a lowered 7th", "Major until the seventh note, which drops. Bagpipes and rock.", 0, 2, 4, 5, 7, 9, 10, 12)
    val lydian = scale("lydian", "Lydian", "Major with a raised 4th", "The fourth note lifts off the ground. Film-score wonder.", 0, 2, 4, 6, 7, 9, 11, 12)
    val phrygian = scale("phrygian", "Phrygian", "Minor with a lowered 2nd", "The very first step is tiny and dark. Flamenco.", 0, 1, 3, 5, 7, 8, 10, 12)
    val locrian = scale("locrian", "Locrian", "Lowered 2nd and lowered 5th", "Never settles. Even its fifth note sounds wrong.", 0, 1, 3, 5, 6, 8, 10, 12)
    val wholeTone = scale("whole", "Whole tone", "Only whole steps", "A dream sequence. Every step is the same size.", 0, 2, 4, 6, 8, 10, 12)
    val chromatic = scale("chromatic", "Chromatic", "Every single key in order", "Creeps up by the smallest possible steps.", 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)

    // endregion

    // region Tempo

    private fun speed(id: String, name: String, meaning: String, tip: String, ratio: (Double) -> Double) =
        add("speed.$id", Track.TEMPO, Group.SPEED, name, meaning, tip) { p -> Compose.compareBeats(ratio(p.speedRatio), p) }

    val faster = speed("faster", "Faster", "More beats in the same time", "Nod to the first beat and keep nodding. The second one runs ahead of you.") { it }
    val slower = speed("slower", "Slower", "Fewer beats in the same time", "Nod to the first beat and keep nodding. The second one lags behind you.") { 1 / it }

    val pulse = add("tempo.pulse", Track.TEMPO, Group.PULSE, "The pulse", "The steady beat under the music",
        "Let your foot find it first, then copy your foot with your thumb.") { p -> Compose.beat(p.bpm, 16, p) }

    private fun tempoWord(id: String, name: String, meaning: String, tip: String, range: IntRange) =
        add("word.$id", Track.TEMPO, Group.TEMPO_WORD, name, meaning, tip) { p ->
            val spots = range.toList()
            Compose.beat(spots.cycled(p.variation * 3).toDouble(), 8, p)
        }

    val largo = tempoWord("largo", "Largo", "Very slow and broad, about 50 bpm", "Slower than a resting heartbeat.", 46..54)
    val andante = tempoWord("andante", "Andante", "Walking pace, about 80 bpm", "A relaxed stroll. One step for each beat.", 76..86)
    val moderato = tempoWord("moderato", "Moderato", "Moderate, about 110 bpm", "A brisk, purposeful walk.", 107..113)
    val allegro = tempoWord("allegro", "Allegro", "Fast and lively, about 140 bpm", "A jog. Most dance and pop lives near here.", 134..146)
    val presto = tempoWord("presto", "Presto", "Very fast, about 185 bpm", "A sprint. Hard to count out loud.", 178..192)

    private fun change(id: String, name: String, meaning: String, tip: String, factor: Double) =
        add("change.$id", Track.TEMPO, Group.SPEED_CHANGE, name, meaning, tip) { p -> Compose.changingBeat(factor, p) }

    val accelerando = change("accel", "Accelerando", "Gradually getting faster", "The gaps between beats keep shrinking.", 0.94)
    val steady = change("steady", "Steady", "The speed stays the same", "You can predict every beat to the end.", 1.0)
    val ritardando = change("rit", "Ritardando", "Gradually getting slower", "Like a train arriving at a station.", 1.065)

    val bpms: List<Concept> = listOf(
        60 to "One beat every second, like a clock.",
        75 to "A little quicker than a clock.",
        90 to "Three beats every two seconds. Laid-back hip-hop.",
        105 to "An easy groove, a touch under marching speed.",
        120 to "Two beats every second. March and disco speed.",
        135 to "A push past two beats a second. Trance and techno.",
        150 to "Five beats every two seconds.",
        180 to "Three beats every second. Running speed.",
    ).map { (bpm, tip) ->
        add("bpm.$bpm", Track.TEMPO, Group.BPM, "$bpm", "$bpm beats per minute", tip) { p -> Compose.beat(bpm.toDouble(), if (bpm < 100) 8 else 12, p) }
    }

    fun bpm(value: Int): Concept = this["bpm.$value"]

    // endregion

    // region Meter

    private fun meter(id: String, name: String, meaning: String, tip: String, vararg pattern: Int) =
        add("meter.$id", Track.METER, Group.METER, name, meaning, tip, 57..62) { p -> Compose.bars(pattern.toList(), p) }

    val twoFour = meter("2-4", "2/4", "Two beats in each bar", "Left, right, left, right. A march.", 3, 0, 1, 0)
    val threeFour = meter("3-4", "3/4", "Three beats in each bar", "ONE two three, ONE two three. A waltz.", 3, 0, 1, 0, 1, 0)
    val fourFour = meter("4-4", "4/4", "Four beats in each bar", "ONE two Three four. Nearly every pop song.", 3, 0, 1, 0, 2, 0, 1, 0)
    val fiveFour = meter("5-4", "5/4", "Five beats: three plus two", "ONE two three Four five. “Take Five” and “Mission: Impossible”.", 3, 0, 1, 0, 1, 0, 2, 0, 1, 0)
    val sixEight = meter("6-8", "6/8", "Two big beats, each split in three", "ONE-two-three FOUR-five-six. A rocking boat or a jig.", 3, 0, 0, 2, 0, 0)
    val sevenEight = meter("7-8", "7/8", "Seven quick pulses: 2 + 2 + 3", "Short, short, long. It always seems to trip forward.", 3, 0, 2, 0, 2, 0, 0)
    val nineEight = meter("9-8", "9/8", "Three big beats, each split in three", "A waltz in which every beat rolls in threes.", 3, 0, 0, 2, 0, 0, 2, 0, 0)
    val twelveEight = meter("12-8", "12/8", "Four big beats, each split in three", "A slow blues or doo-wop ballad.", 3, 0, 0, 2, 0, 0, 2, 0, 0, 2, 0, 0)

    private fun feel(id: String, name: String, meaning: String, tip: String, vararg splits: Double) =
        add("feel.$id", Track.METER, Group.FEEL, name, meaning, tip) { p -> Compose.divided(splits.toList(), p) }

    val straight = feel("straight", "Straight 8ths", "Each beat split evenly in two", "Say “one and two and”, perfectly even.", 0.0, 0.5)
    val swing = feel("swing", "Swing", "Long-short, long-short", "Say “doo-bah doo-bah”. The second note comes late.", 0.0, 2.0 / 3)
    val triplets = feel("triplets", "Triplets", "Each beat split evenly in three", "Say “straw-ber-ry” on every beat.", 0.0, 1.0 / 3, 2.0 / 3)
    val sixteenths = feel("sixteenths", "16th notes", "Each beat split evenly in four", "Say “wa-ter-mel-on” on every beat.", 0.0, 0.25, 0.5, 0.75)

    // endregion

    // region Words and sounds

    private fun word(id: String, group: Group, name: String, meaning: String, tip: String, roots: IntRange = 57..65, compose: (Playing) -> Score) =
        add("sound.$id", Track.WORDS, group, name, meaning, tip, roots, compose)

    val piano = word("p", Group.LOUDNESS, "Piano", "Soft", "Written p. The second phrase shrinks back.") { Compose.loudness(0.24, it) }
    val mezzo = word("m", Group.LOUDNESS, "Mezzo", "Medium", "Mezzo means “half”. Nothing changes in the second phrase.") { Compose.loudness(0.55, it) }
    val forte = word("f", Group.LOUDNESS, "Forte", "Loud", "Written f. The second phrase steps forward, brighter as well as louder.") { Compose.loudness(1.0, it) }

    val crescendo = word("cresc", Group.LOUDNESS_CHANGE, "Crescendo", "Gradually getting louder", "Like someone walking towards you.") { Compose.swell(0.2, 1.0, it) }
    val diminuendo = word("dim", Group.LOUDNESS_CHANGE, "Diminuendo", "Gradually getting softer", "Like someone walking away.") { Compose.swell(1.0, 0.2, it) }
    val evenVolume = word("even", Group.LOUDNESS_CHANGE, "Sempre", "Staying the same throughout", "Sempre means “always”. The last note is as strong as the first.") { Compose.swell(0.6, 0.6, it) }

    val legato = word("legato", Group.TOUCH, "Legato", "Smooth and joined up", "Each note flows into the next with no gap.") { p ->
        Compose.phrase(p, 0.36, hold = 1.04)
    }
    val staccato = word("staccato", Group.TOUCH, "Staccato", "Short and detached", "Like tapping on a hot plate, with silence between notes.") { p ->
        Compose.phrase(p, 0.36, hold = 0.2)
    }
    val accented = word("marcato", Group.TOUCH, "Marcato", "Marked, with strong accents", "Some notes punch out well above the others.") { p ->
        Compose.phrase(p, 0.36, hold = 0.75) { if (it % 2 == 0) 1.0 else 0.38 }
    }

    private fun instrument(voice: Instrument, name: String, meaning: String, tip: String, roots: IntRange = 55..65) =
        word("inst.${voice.name.lowercase()}", Group.INSTRUMENT, name, meaning, tip, roots) { p ->
            Compose.phrase(p.copy(instrument = voice), 0.34)
        }

    val pianoVoice = instrument(Instrument.PIANO, "Grand piano", "Hammers striking strings", "A clear knock at the start, then a long fade.")
    val guitar = instrument(Instrument.GUITAR, "Guitar", "Strings plucked by hand", "A bright pluck that fades quickly.", 48..58)
    val flute = instrument(Instrument.FLUTE, "Flute", "Air blown across a hole", "Pure and breathy, almost like whistling.", 67..74)
    val organ = instrument(Instrument.ORGAN, "Organ", "Pipes that sound while a key is held", "Full and unchanging. It never fades until released.")
    val violin = instrument(Instrument.VIOLIN, "Violin", "A bow drawn across strings", "Each note swells in and wavers, like a voice.", 62..72)
    val trumpet = instrument(Instrument.TRUMPET, "Trumpet", "Buzzing lips and brass", "Bright and brassy, with a bold front edge.", 58..67)
    val clarinet = instrument(Instrument.CLARINET, "Clarinet", "A single reed in a wooden tube", "Hollow, woody and smooth.", 53..65)
    val marimba = instrument(Instrument.MARIMBA, "Marimba", "Wooden bars struck by mallets", "A round wooden “tok” that is gone at once.", 57..69)

    private fun drum(drum: Drum, name: String, meaning: String, tip: String) =
        word("drum.${drum.name.lowercase()}", Group.DRUM, name, meaning, tip) { Compose.drums(drum) }

    val kick = drum(Drum.KICK, "Kick drum", "The big low drum, played by foot", "A deep thump you feel in your chest.")
    val snare = drum(Drum.SNARE, "Snare drum", "Metal wires rattle underneath", "A sharp crack with a buzz.")
    val hat = drum(Drum.HAT, "Hi-hat", "Two small cymbals closed together", "A short, crisp “tss”.")
    val tom = drum(Drum.TOM, "Tom", "A tuned drum used in fills", "A round “doom” that falls in pitch.")
    val crash = drum(Drum.CRASH, "Crash cymbal", "A big cymbal for big moments", "A splash that hangs in the air.")

    private fun held(p: Playing, effect: Effect) = Score(listOf(Note(0.0, 2.2, p.root + 5.0, 0.8, Instrument.VIOLIN, effect)))

    val vibrato = word("vibrato", Group.EFFECT, "Vibrato", "The pitch wavers gently", "Singers do this on long notes. The pitch wobbles, the volume does not.") { held(it, Effect.VIBRATO) }
    val tremolo = word("tremolo", Group.EFFECT, "Tremolo", "The note trembles rapidly", "The pitch stays put while the sound flutters on and off.") { held(it, Effect.TREMOLO) }
    val trill = word("trill", Group.EFFECT, "Trill", "Two neighbouring notes alternate fast", "A flutter between two keys, like a bird or an old telephone.") { p ->
        Compose.line(List(22) { p.root + 5 + if (it % 2 == 0) 0 else 2 }, 0.09, Instrument.FLUTE, lastExtra = 0.4)
    }
    val glissando = word("gliss", Group.EFFECT, "Glissando", "Sliding from one note to another", "One continuous slide, like a siren or a slide whistle.") { p ->
        Score(listOf(Note(0.0, 0.5, p.root.toDouble(), 0.8, Instrument.VIOLIN), Note(0.5, 1.4, p.root.toDouble(), 0.8, Instrument.VIOLIN, Effect.GLIDE, p.root + 12.0)))
    }
    val arpeggio = word("arp", Group.EFFECT, "Arpeggio", "A chord played one note at a time", "A chord spread out like a rolling harp.") { p ->
        Compose.line(listOf(0, 4, 7, 12, 16, 12, 7, 4, 0).map { p.root - 5 + it }, 0.2, Instrument.GUITAR)
    }

    val soloLine = word("solo", Group.TEXTURE, "Monophony", "One melody, completely alone", "Nothing underneath. A single thread.") { Compose.texture("solo", it) }
    val accompanied = word("homophony", Group.TEXTURE, "Homophony", "A melody supported by chords", "One tune on top, with changing chords below. Most songs.") { Compose.texture("chords", it) }
    val drone = word("drone", Group.TEXTURE, "Drone", "A melody over one held sound", "Something underneath that never moves, like bagpipes.") { Compose.texture("drone", it) }
    val round = word("round", Group.TEXTURE, "Canon", "The same tune starts again, overlapping", "A second voice copies the first, like singing “Frère Jacques” in a round.") { Compose.texture("round", it) }

    // endregion
}
