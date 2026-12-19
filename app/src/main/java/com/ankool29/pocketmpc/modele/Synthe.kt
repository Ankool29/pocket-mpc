package com.ankool29.pocketmpc.modele

/** Réglages du synthé Plaits des tracks keygroup (même ordre que ParamSynth côté C++). */
object Synthe {
    const val SOURCE = 0
    const val MOTEUR = 1
    const val HARMO = 2
    const val TIMBRE = 3
    const val MORPH = 4
    const val DECLIN = 5
    const val COULEUR = 6
    const val MODE_ENV = 7
    const val ATT = 8
    const val DEC = 9
    const val SUS = 10
    const val REL = 11
    const val VOLUME = 12
    const val MONO = 13
    const val TRANSPO = 14
    const val AUX = 15
    const val VEL_TIMBRE = 16
    const val GLISSE = 17 // TB-303 : temps de slide
    const val POLY_RINGS = 18 // Rings : 0 = 1 voix, 1 = 2, 2 = 4
    const val MODELE_RINGS = 19
    // Polysynthé analogique
    const val A_FORME1 = 20
    const val A_PW = 21
    const val A_FORME2 = 22
    const val A_DESACC = 23
    const val A_OCT2 = 24
    const val A_MIX = 25
    const val A_SUB = 26
    const val A_BRUIT = 27
    const val A_CUTOFF = 28
    const val A_RESO = 29
    const val A_ENVF = 30
    const val A_KBD = 31
    const val A_DRIVE = 32
    const val A_FATT = 33
    const val A_FDEC = 34
    const val A_FSUS = 35
    const val A_FREL = 36
    const val A_LFO_VIT = 37
    const val A_LFO_HAUT = 38
    const val A_LFO_FILT = 39
    const val A_LFO_PWM = 40
    const val A_UNI = 41
    const val A_CHORUS = 42
    const val NB = 43
    val DEFAUTS = listOf(
        1f, 8f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 1f, 0.005f, 0.3f, 0.7f, 0.3f, 0.8f, 0f, 0f, 0f, 0.3f, 0.3f, 2f, 0f,
        1f, 0f, 1f, 0.55f, 0f, 0.5f, 0f, 0f, 0.55f, 0.2f, 0.7f, 0.5f, 0.2f, 0.005f, 0.4f, 0.3f, 0.4f, 4f, 0f, 0f, 0f, 0f, 0.3f,
    )
    val CLES = listOf(
        "source", "moteur", "harmo", "timbre", "morph", "declin", "couleur", "modeEnv", "att", "dec", "sus", "rel", "volume", "mono", "transpo", "aux", "velTimbre", "glisse", "polyRings", "modeleRings",
        "aForme1", "aPw", "aForme2", "aDesacc", "aOct2", "aMix", "aSub", "aBruit", "aCutoff", "aReso", "aEnvF", "aKbd", "aDrive", "aFatt", "aFdec", "aFsus", "aFrel", "aLfoVit", "aLfoHaut", "aLfoFilt", "aLfoPwm", "aUni", "aChorus",
    )

    // Sources : 0 sample du pad A1, 1 Plaits, 2 TB-303, 3 Rings
    const val SRC_SAMPLE = 0
    const val SRC_PLAITS = 1
    const val SRC_303 = 2
    const val SRC_RINGS = 3
    const val SRC_VA = 4
    val SOURCES = listOf("Sample", "Plaits", "Acid 303", "Rings", "Analogique")

    /** Réglages de départ quand on choisit un moteur (les boutons sont partagés entre moteurs). */
    fun preReglages(source: Int): Map<Int, Float> = when (source) {
        SRC_303 -> mapOf(HARMO to 0.35f, TIMBRE to 0.7f, MORPH to 0.6f, DECLIN to 0.25f, COULEUR to 0.6f, AUX to 0f, GLISSE to 0.3f, VOLUME to 0.8f)
        SRC_VA -> mapOf(ATT to 0.01f, DEC to 0.3f, SUS to 0.8f, REL to 0.4f, VOLUME to 0.8f, VEL_TIMBRE to 0.3f, GLISSE to 0f, MONO to 0f)
        SRC_RINGS -> mapOf(HARMO to 0.3f, TIMBRE to 0.6f, MORPH to 0.55f, DECLIN to 0.3f, AUX to 0.6f, VEL_TIMBRE to 0.3f, VOLUME to 0.8f)
        else -> mapOf(HARMO to 0.5f, TIMBRE to 0.5f, MORPH to 0.5f, DECLIN to 0.5f, COULEUR to 0.5f, AUX to 0f, VOLUME to 0.8f)
    }

    /** Nom d'un réglage selon le moteur de la track. */
    fun nomParam(source: Int, k: Int): String? = when (source) {
        SRC_303 -> mapOf(HARMO to "Cutoff", TIMBRE to "Résonance", MORPH to "Env mod", DECLIN to "Decay", COULEUR to "Accent", AUX to "Forme d'onde", GLISSE to "Slide")[k]
        SRC_RINGS -> mapOf(HARMO to "Structure", TIMBRE to "Brillance", MORPH to "Amortissement", DECLIN to "Position", AUX to "Largeur stéréo")[k]
        SRC_VA -> mapOf(A_CUTOFF to "Coupure", A_RESO to "Résonance", A_ENVF to "Env filtre", A_DRIVE to "Drive", A_DESACC to "Désaccord", A_MIX to "Osc 1/2", A_PW to "Largeur", A_LFO_VIT to "LFO vitesse", A_LFO_HAUT to "LFO → hauteur", A_LFO_FILT to "LFO → filtre", A_LFO_PWM to "LFO → largeur", A_UNI to "Unisson", A_CHORUS to "Chorus", A_SUB to "Sub", A_BRUIT to "Bruit", GLISSE to "Glide")[k]
        else -> null
    }
    val MODELES_RINGS = listOf("Modal" to "Résonateur modal : cloches, bois, verre", "Cordes sympathiques" to "Cordes qui vibrent par sympathie", "Corde" to "Corde pincée modélisée", "Voix FM" to "Synthé FM à deux opérateurs", "Cordes sympa. (accord)" to "Cordes sympathiques accordées en accord", "Corde + réverbe" to "Corde avec réverbe intégrée")

    /** Les 24 moteurs de Plaits : nom, rôle de Harmoniques / Timbre / Morph. */
    val MOTEURS = listOf(
        "VA + filtre" to "H : résonance · T : coupure · M : forme d'onde",
        "Distorsion de phase" to "H : fréquence de distorsion · T : quantité · M : asymétrie",
        "FM 6 op. · banque 1" to "H : patch (32) · T : brillance · M : enveloppe",
        "FM 6 op. · banque 2" to "H : patch (32) · T : brillance · M : enveloppe",
        "FM 6 op. · banque 3" to "H : patch (32) · T : brillance · M : enveloppe",
        "Wave terrain" to "H : terrain · T : rayon du chemin · M : décalage",
        "String machine" to "H : accord · T : chorus et filtre · M : registres",
        "Chiptune" to "H : accord · T : arpège · M : largeur d'impulsion",
        "Analogique virtuel" to "H : désaccord · T : forme carrée · M : dent de scie / triangle",
        "Waveshaping" to "H : forme du shaper · T : repliement · M : asymétrie",
        "FM 2 op." to "H : rapport de fréquences · T : indice de modulation · M : réinjection",
        "Formants (granulaire)" to "H : rapport des formants · T : fréquence des formants · M : largeur",
        "Additif" to "H : nombre de bosses · T : harmonique dominant · M : forme",
        "Wavetable" to "H : banque · T : ligne · M : colonne",
        "Accords" to "H : type d'accord · T : renversement · M : forme d'onde",
        "Voix (parole)" to "H : type de synthèse · T : espèce (formants) · M : phonème / mot",
        "Essaim" to "H : dispersion des hauteurs · T : densité · M : durée des grains",
        "Bruit filtré" to "H : type de filtre · T : fréquence · M : résonance",
        "Particules" to "H : dispersion · T : densité · M : filtre / réverbe",
        "Corde inharmonique" to "H : inharmonicité · T : brillance de l'excitation · M : durée",
        "Modal (résonateur)" to "H : matière · T : brillance de l'excitation · M : durée",
        "Grosse caisse" to "H : attaque / saturation · T : brillance · M : durée",
        "Caisse claire" to "H : timbre / bruit · T : modes · M : durée",
        "Charleston" to "H : métal / bruit · T : filtre · M : durée",
    )
}

/** Gammes pour jouer une track keygroup sur les 16 pads. */
object Gammes {
    val NOMS = listOf("Chromatique", "Majeure", "Mineure", "Dorien", "Phrygien", "Lydien", "Mixolydien", "Mineure harm.", "Penta majeure", "Penta mineure", "Blues")
    private val INTERVALLES = listOf(
        (0..11).toList(), listOf(0, 2, 4, 5, 7, 9, 11), listOf(0, 2, 3, 5, 7, 8, 10), listOf(0, 2, 3, 5, 7, 9, 10),
        listOf(0, 1, 3, 5, 7, 8, 10), listOf(0, 2, 4, 6, 7, 9, 11), listOf(0, 2, 4, 5, 7, 9, 10), listOf(0, 2, 3, 5, 7, 8, 11),
        listOf(0, 2, 4, 7, 9), listOf(0, 3, 5, 7, 10), listOf(0, 3, 5, 6, 7, 10),
    )
    val NOTES = listOf("Do", "Do#", "Ré", "Ré#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")

    /** Décalage en demi-tons (par rapport au Do 4) du pad [local] (0..15). */
    fun accord(local: Int, octave: Int, gamme: Int, tonique: Int): Float {
        val iv = INTERVALLES.getOrElse(gamme) { INTERVALLES[0] }
        if (gamme == 0) return (local + 12 * octave + tonique).toFloat()
        // floorMod / floorDiv : les degrés négatifs (sous la tonique) restent valides
        return (tonique + iv[Math.floorMod(local, iv.size)] + 12 * (octave + Math.floorDiv(local, iv.size))).toFloat()
    }

    // Accords sur un pad : en gamme, empilement de degrés ; en chromatique, intervalles en demi-tons.
    val TYPES_GAMME = listOf("Triade", "Septième", "Neuvième", "Sus2", "Sus4", "Quinte")
    private val DEGRES = listOf(listOf(0, 2, 4), listOf(0, 2, 4, 6), listOf(0, 2, 4, 6, 8), listOf(0, 1, 4), listOf(0, 3, 4), listOf(0, 4))
    val TYPES_CHROMA = listOf("Majeur", "Mineur", "7", "Maj7", "m7", "Sus4", "Dim", "Quinte")
    private val INTERV = listOf(listOf(0, 4, 7), listOf(0, 3, 7), listOf(0, 4, 7, 10), listOf(0, 4, 7, 11), listOf(0, 3, 7, 10), listOf(0, 5, 7), listOf(0, 3, 6), listOf(0, 7))

    fun typesAccord(gamme: Int) = if (gamme == 0) TYPES_CHROMA else TYPES_GAMME

    /** Notes (décalages par rapport au Do 4) de l'accord joué par le pad [local]. */
    fun accords(local: Int, octave: Int, gamme: Int, tonique: Int, type: Int, renversement: Int): FloatArray {
        val notes = if (gamme == 0) {
            val r = accord(local, octave, 0, tonique)
            INTERV.getOrElse(type) { INTERV[0] }.map { r + it }
        } else DEGRES.getOrElse(type) { DEGRES[0] }.map { accord(local + it, octave, gamme, tonique) }
        val l = notes.toMutableList()
        repeat(renversement.coerceIn(0, l.size - 1)) { l.add(l.removeAt(0) + 12f) } // renversement : la basse monte d'une octave
        return l.toFloatArray()
    }

    /** Nom court de l'accord (fondamentale + qualité de la triade). */
    fun nomAccord(notes: FloatArray): String {
        if (notes.isEmpty()) return ""
        val tri = notes.sorted()
        val f = tri.first()
        val iv = tri.map { Math.round(it - f) % 12 }.toSet()
        val q = when {
            4 in iv && 7 in iv -> ""
            3 in iv && 7 in iv -> "m"
            3 in iv && 6 in iv -> "dim"
            4 in iv && 8 in iv -> "aug"
            5 in iv && 7 in iv -> "sus4"
            2 in iv && 7 in iv -> "sus2"
            else -> "5"
        } + when { 10 in iv -> "7"; 11 in iv -> "M7"; else -> "" }
        return NOTES[Math.floorMod(60 + Math.round(f), 12)] + q
    }

    fun nomNote(accord: Float): String {
        val n = 60 + Math.round(accord)
        return NOTES[Math.floorMod(n, 12)] + (Math.floorDiv(n, 12) - 1)
    }
}
