package com.scoredeck.games.sushigo

import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import com.scoredeck.core.stats.CompletedMatchRecord
import com.scoredeck.core.stats.GameStatHighlight
import com.scoredeck.core.stats.HighlightTone
import com.scoredeck.core.stats.MatchRoundSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SushiGoPlayer(
    val id: String,
    val name: String,
    val colorHex: Long
) {
    fun toCorePlayer(): Player = Player(id = id, name = name, colorHex = colorHex)

    companion object {
        fun fromCore(player: Player): SushiGoPlayer =
            SushiGoPlayer(id = player.id, name = player.name, colorHex = player.colorHex)
    }
}

@Serializable
enum class SushiGoGameMode {
    /** Classic Sushi Go! (2–5 players, fixed menu). */
    CLASSIC,

    /** Sushi Go Party! (2–8 players, customizable 8-slot menu with official presets). */
    PARTY
}

@Serializable
enum class SushiGoRollType {
    MAKI,
    TEMAKI,
    URAMAKI
}

@Serializable
enum class SushiGoAppetizerType {
    TEMPURA,
    SASHIMI,
    DUMPLING,
    EEL,
    TOFU,
    ONIGIRI,
    EDAMAME,
    MISO_SOUP
}

@Serializable
enum class SushiGoSpecialType {
    WASABI,
    CHOPSTICKS,
    SOY_SAUCE,
    TEA,
    MENU,
    SPOON,
    SPECIAL_ORDER,
    TAKEOUT_BOX
}

@Serializable
enum class SushiGoDessertType {
    PUDDING,
    GREEN_TEA_ICE_CREAM,
    FRUIT
}

/**
 * Official suggested menus from the Sushi Go Party! rulebook.
 * Every menu always includes Nigiri plus 1 Roll, 3 Appetizers, 2 Specials, and 1 Dessert.
 */
@Serializable
enum class SushiGoPartyPreset {
    MY_FIRST_MEAL,
    CLASSIC_SUSHI_GO,
    PARTY_SAMPLER,
    MASTER_MENU,
    POINTS_PLATTER,
    CUTTHROAT_COMBO,
    BIG_BANQUET,
    DINNER_FOR_TWO;

    fun toMenu(): SushiGoPartyMenu = when (this) {
        MY_FIRST_MEAL -> SushiGoPartyMenu(
            roll = SushiGoRollType.MAKI,
            appetizers = listOf(
                SushiGoAppetizerType.TEMPURA,
                SushiGoAppetizerType.SASHIMI,
                SushiGoAppetizerType.MISO_SOUP
            ),
            specials = listOf(
                SushiGoSpecialType.WASABI,
                SushiGoSpecialType.TEA
            ),
            dessert = SushiGoDessertType.GREEN_TEA_ICE_CREAM
        )

        CLASSIC_SUSHI_GO -> SushiGoPartyMenu(
            roll = SushiGoRollType.MAKI,
            appetizers = listOf(
                SushiGoAppetizerType.TEMPURA,
                SushiGoAppetizerType.SASHIMI,
                SushiGoAppetizerType.DUMPLING
            ),
            specials = listOf(
                SushiGoSpecialType.WASABI,
                SushiGoSpecialType.CHOPSTICKS
            ),
            dessert = SushiGoDessertType.PUDDING
        )

        PARTY_SAMPLER -> SushiGoPartyMenu(
            roll = SushiGoRollType.TEMAKI,
            appetizers = listOf(
                SushiGoAppetizerType.TEMPURA,
                SushiGoAppetizerType.DUMPLING,
                SushiGoAppetizerType.TOFU
            ),
            specials = listOf(
                SushiGoSpecialType.WASABI,
                SushiGoSpecialType.MENU
            ),
            dessert = SushiGoDessertType.GREEN_TEA_ICE_CREAM
        )

        MASTER_MENU -> SushiGoPartyMenu(
            roll = SushiGoRollType.TEMAKI,
            appetizers = listOf(
                SushiGoAppetizerType.SASHIMI,
                SushiGoAppetizerType.TOFU,
                SushiGoAppetizerType.ONIGIRI
            ),
            specials = listOf(
                SushiGoSpecialType.SPOON,
                SushiGoSpecialType.TAKEOUT_BOX
            ),
            dessert = SushiGoDessertType.FRUIT
        )

        POINTS_PLATTER -> SushiGoPartyMenu(
            roll = SushiGoRollType.URAMAKI,
            appetizers = listOf(
                SushiGoAppetizerType.DUMPLING,
                SushiGoAppetizerType.ONIGIRI,
                SushiGoAppetizerType.EDAMAME
            ),
            specials = listOf(
                SushiGoSpecialType.TEA,
                SushiGoSpecialType.SPECIAL_ORDER
            ),
            dessert = SushiGoDessertType.GREEN_TEA_ICE_CREAM
        )

        CUTTHROAT_COMBO -> SushiGoPartyMenu(
            roll = SushiGoRollType.TEMAKI,
            appetizers = listOf(
                SushiGoAppetizerType.EEL,
                SushiGoAppetizerType.TOFU,
                SushiGoAppetizerType.MISO_SOUP
            ),
            specials = listOf(
                SushiGoSpecialType.SOY_SAUCE,
                SushiGoSpecialType.SPOON
            ),
            dessert = SushiGoDessertType.PUDDING
        )

        BIG_BANQUET -> SushiGoPartyMenu(
            roll = SushiGoRollType.MAKI,
            appetizers = listOf(
                SushiGoAppetizerType.TEMPURA,
                SushiGoAppetizerType.DUMPLING,
                SushiGoAppetizerType.EEL
            ),
            specials = listOf(
                SushiGoSpecialType.CHOPSTICKS,
                SushiGoSpecialType.SPOON
            ),
            dessert = SushiGoDessertType.GREEN_TEA_ICE_CREAM
        )

        DINNER_FOR_TWO -> SushiGoPartyMenu(
            roll = SushiGoRollType.URAMAKI,
            appetizers = listOf(
                SushiGoAppetizerType.TOFU,
                SushiGoAppetizerType.ONIGIRI,
                SushiGoAppetizerType.MISO_SOUP
            ),
            specials = listOf(
                SushiGoSpecialType.MENU,
                SushiGoSpecialType.SPECIAL_ORDER
            ),
            dessert = SushiGoDessertType.FRUIT
        )
    }
}

/**
 * Active 8-slot menu for a Sushi Go Party! match (Nigiri is always included).
 */
@Serializable
data class SushiGoPartyMenu(
    val roll: SushiGoRollType = SushiGoRollType.MAKI,
    val appetizers: List<SushiGoAppetizerType> = listOf(
        SushiGoAppetizerType.TEMPURA,
        SushiGoAppetizerType.SASHIMI,
        SushiGoAppetizerType.DUMPLING
    ),
    val specials: List<SushiGoSpecialType> = listOf(
        SushiGoSpecialType.WASABI,
        SushiGoSpecialType.CHOPSTICKS
    ),
    val dessert: SushiGoDessertType = SushiGoDessertType.PUDDING
) {
    val isValid: Boolean
        get() = appetizers.distinct().size == REQUIRED_APPETIZERS &&
            specials.distinct().size == REQUIRED_SPECIALS

    val hasWasabi: Boolean
        get() = SushiGoSpecialType.WASABI in specials

    val hasSoySauce: Boolean
        get() = SushiGoSpecialType.SOY_SAUCE in specials

    val hasTea: Boolean
        get() = SushiGoSpecialType.TEA in specials

    val hasTakeoutBox: Boolean
        get() = SushiGoSpecialType.TAKEOUT_BOX in specials

    val hasSpecialOrder: Boolean
        get() = SushiGoSpecialType.SPECIAL_ORDER in specials

    val hasScoringSpecials: Boolean
        get() = hasSoySauce || hasTea || hasTakeoutBox

    fun hasAppetizer(type: SushiGoAppetizerType): Boolean = type in appetizers

    fun hasSpecial(type: SushiGoSpecialType): Boolean = type in specials

    fun normalized(): SushiGoPartyMenu = copy(
        appetizers = appetizers.distinct().sortedBy { it.ordinal },
        specials = specials.distinct().sortedBy { it.ordinal }
    )

    fun toggleAppetizer(type: SushiGoAppetizerType): SushiGoPartyMenu {
        val current = appetizers.distinct()
        val updated = when {
            type in current -> current - type
            current.size < REQUIRED_APPETIZERS -> (current + type).sortedBy { it.ordinal }
            else -> current
        }
        return copy(appetizers = updated)
    }

    fun toggleSpecial(type: SushiGoSpecialType): SushiGoPartyMenu {
        val current = specials.distinct()
        val updated = when {
            type in current -> current - type
            current.size < REQUIRED_SPECIALS -> (current + type).sortedBy { it.ordinal }
            else -> current
        }
        return copy(specials = updated)
    }

    fun matchingPreset(): SushiGoPartyPreset? {
        val appSet = appetizers.toSet()
        val specSet = specials.toSet()
        return SushiGoPartyPreset.entries.firstOrNull { preset ->
            val target = preset.toMenu()
            target.roll == roll &&
                target.appetizers.toSet() == appSet &&
                target.specials.toSet() == specSet &&
                target.dessert == dessert
        }
    }

    companion object {
        const val REQUIRED_APPETIZERS = 3
        const val REQUIRED_SPECIALS = 2

        val CLASSIC: SushiGoPartyMenu = SushiGoPartyPreset.CLASSIC_SUSHI_GO.toMenu()
        val DEFAULT_PARTY: SushiGoPartyMenu = SushiGoPartyPreset.MY_FIRST_MEAL.toMenu()
    }
}

@Serializable
enum class SushiGoCardType {
    MAKI,
    TEMPURA,
    SASHIMI,
    DUMPLING,
    EGG_NIGIRI,
    SALMON_NIGIRI,
    SQUID_NIGIRI,
    WASABI_EGG,
    WASABI_SALMON,
    WASABI_SQUID,
    PUDDING,

    // Sushi Go Party! Rolls
    TEMAKI,
    URAMAKI_1ST,
    URAMAKI_2ND,
    URAMAKI_3RD,

    // Sushi Go Party! Appetizers
    EEL,
    TOFU,
    MISO_SOUP,
    ONIGIRI_CIRCLE,
    ONIGIRI_TRIANGLE,
    ONIGIRI_SQUARE,
    ONIGIRI_RECTANGLE,
    EDAMAME,

    // Sushi Go Party! Specials
    SOY_SAUCE,
    TEA,
    TEA_COLOR_SET,
    TAKEOUT_BOX_CARDS,

    // Sushi Go Party! Desserts
    GREEN_TEA_ICE_CREAM,
    FRUIT_WATERMELON,
    FRUIT_PINEAPPLE,
    FRUIT_ORANGE;

    val maxPerRound: Int
        get() = when (this) {
            MAKI -> 30
            URAMAKI_1ST, URAMAKI_2ND, URAMAKI_3RD -> 1
            FRUIT_WATERMELON, FRUIT_PINEAPPLE, FRUIT_ORANGE -> 20
            else -> 15
        }
}

/**
 * Cards collected by one player during a single Sushi Go! / Sushi Go Party! round.
 *
 * - [makiIcons] counts total Maki roll icons (1, 2, or 3 per card).
 * - Wasabi-boosted Nigiri are tracked separately from plain Nigiri so scoring is unambiguous.
 * - [puddings], [greenTeaIceCream], and Fruit icon counts are drafted per round, kept across
 *   all 3 rounds, and scored at game end (previewed live during Round 3).
 * - All Party fields default to 0 for seamless backward compatibility with Classic snapshots.
 */
@Serializable
data class SushiGoRoundEntry(
    val makiIcons: Int = 0,
    val tempura: Int = 0,
    val sashimi: Int = 0,
    val dumplings: Int = 0,
    val eggNigiri: Int = 0,
    val salmonNigiri: Int = 0,
    val squidNigiri: Int = 0,
    val wasabiEgg: Int = 0,
    val wasabiSalmon: Int = 0,
    val wasabiSquid: Int = 0,
    val puddings: Int = 0,
    // Sushi Go Party! Rolls
    val temaki: Int = 0,
    val uramaki1st: Int = 0,
    val uramaki2nd: Int = 0,
    val uramaki3rd: Int = 0,
    // Sushi Go Party! Appetizers
    val eel: Int = 0,
    val tofu: Int = 0,
    val misoSoup: Int = 0,
    val onigiriCircle: Int = 0,
    val onigiriTriangle: Int = 0,
    val onigiriSquare: Int = 0,
    val onigiriRectangle: Int = 0,
    val edamame: Int = 0,
    // Sushi Go Party! Specials
    val soySauce: Int = 0,
    val tea: Int = 0,
    val teaColorSet: Int = 0,
    val takeoutBoxCards: Int = 0,
    // Sushi Go Party! Desserts
    val greenTeaIceCream: Int = 0,
    val fruitWatermelon: Int = 0,
    val fruitPineapple: Int = 0,
    val fruitOrange: Int = 0
) {
    val isEmpty: Boolean
        get() = makiIcons == 0 &&
            tempura == 0 &&
            sashimi == 0 &&
            dumplings == 0 &&
            eggNigiri == 0 &&
            salmonNigiri == 0 &&
            squidNigiri == 0 &&
            wasabiEgg == 0 &&
            wasabiSalmon == 0 &&
            wasabiSquid == 0 &&
            puddings == 0 &&
            temaki == 0 &&
            uramaki1st == 0 &&
            uramaki2nd == 0 &&
            uramaki3rd == 0 &&
            eel == 0 &&
            tofu == 0 &&
            misoSoup == 0 &&
            onigiriCircle == 0 &&
            onigiriTriangle == 0 &&
            onigiriSquare == 0 &&
            onigiriRectangle == 0 &&
            edamame == 0 &&
            soySauce == 0 &&
            tea == 0 &&
            teaColorSet == 0 &&
            takeoutBoxCards == 0 &&
            greenTeaIceCream == 0 &&
            fruitWatermelon == 0 &&
            fruitPineapple == 0 &&
            fruitOrange == 0

    /** +5 points per pair of Tempura. */
    val tempuraPoints: Int
        get() = (tempura / 2) * SushiGoScoring.TEMPURA_PAIR_POINTS

    /** +10 points per triplet of Sashimi. */
    val sashimiPoints: Int
        get() = (sashimi / 3) * SushiGoScoring.SASHIMI_TRIO_POINTS

    /** Dumpling ladder: 0, 1, 3, 6, 10, 15 (5+ caps at 15). */
    val dumplingPoints: Int
        get() = SushiGoScoring.dumplingPoints(dumplings)

    /** Eel: 0 -> 0, 1 -> -3, 2+ -> +7. */
    val eelPoints: Int
        get() = SushiGoScoring.eelPoints(eel)

    /** Tofu: 1 -> +2, 2 -> +6, 3+ -> 0. */
    val tofuPoints: Int
        get() = SushiGoScoring.tofuPoints(tofu)

    /** Miso Soup: +3 per surviving card. */
    val misoSoupPoints: Int
        get() = misoSoup * SushiGoScoring.MISO_SOUP_POINTS

    /** Total Onigiri cards collected this round across all 4 shapes. */
    val onigiriCount: Int
        get() = onigiriCircle + onigiriTriangle + onigiriSquare + onigiriRectangle

    /** Optimal Onigiri score from maximal sets of distinct shapes (1 / 4 / 9 / 16). */
    val onigiriPoints: Int
        get() = SushiGoScoring.onigiriPoints(
            circle = onigiriCircle,
            triangle = onigiriTriangle,
            square = onigiriSquare,
            rectangle = onigiriRectangle
        )

    /** Uramaki race prizes earned this round (1st +8, 2nd +5, 3rd +2). */
    val uramakiPoints: Int
        get() = (if (uramaki1st > 0) SushiGoScoring.URAMAKI_FIRST_POINTS else 0) +
            (if (uramaki2nd > 0) SushiGoScoring.URAMAKI_SECOND_POINTS else 0) +
            (if (uramaki3rd > 0) SushiGoScoring.URAMAKI_THIRD_POINTS else 0)

    /** Soy Sauce: +4 per winning Soy Sauce card (most or tied-most card background colors). */
    val soySaucePoints: Int
        get() = soySauce * SushiGoScoring.SOY_SAUCE_POINTS

    /** Tea: 1 point per card in your largest same-color set, multiplied by your Tea cards. */
    val teaPoints: Int
        get() = tea * teaColorSet

    /** Takeout Box: +2 points per flipped face-down card. */
    val takeoutBoxPoints: Int
        get() = takeoutBoxCards * SushiGoScoring.TAKEOUT_BOX_POINTS

    /** Plain Nigiri (1/2/3) + Wasabi-tripled Nigiri (3/6/9). */
    val nigiriPoints: Int
        get() = (eggNigiri * 1) +
            (salmonNigiri * 2) +
            (squidNigiri * 3) +
            (wasabiEgg * 3) +
            (wasabiSalmon * 6) +
            (wasabiSquid * 9)

    val wasabiPoints: Int
        get() = (wasabiEgg * 3) + (wasabiSalmon * 6) + (wasabiSquid * 9)

    val fruitIconsThisRound: Int
        get() = fruitWatermelon + fruitPineapple + fruitOrange

    /**
     * All individual card points for this round (excluding shared Roll bonuses like Maki/Temaki/Uramaki,
     * cross-player Edamame bonuses, and end-game Dessert scoring).
     */
    val individualPoints: Int
        get() = tempuraPoints +
            sashimiPoints +
            dumplingPoints +
            eelPoints +
            tofuPoints +
            misoSoupPoints +
            onigiriPoints +
            nigiriPoints +
            soySaucePoints +
            teaPoints +
            takeoutBoxPoints

    fun countOf(type: SushiGoCardType): Int = when (type) {
        SushiGoCardType.MAKI -> makiIcons
        SushiGoCardType.TEMPURA -> tempura
        SushiGoCardType.SASHIMI -> sashimi
        SushiGoCardType.DUMPLING -> dumplings
        SushiGoCardType.EGG_NIGIRI -> eggNigiri
        SushiGoCardType.SALMON_NIGIRI -> salmonNigiri
        SushiGoCardType.SQUID_NIGIRI -> squidNigiri
        SushiGoCardType.WASABI_EGG -> wasabiEgg
        SushiGoCardType.WASABI_SALMON -> wasabiSalmon
        SushiGoCardType.WASABI_SQUID -> wasabiSquid
        SushiGoCardType.PUDDING -> puddings
        SushiGoCardType.TEMAKI -> temaki
        SushiGoCardType.URAMAKI_1ST -> uramaki1st
        SushiGoCardType.URAMAKI_2ND -> uramaki2nd
        SushiGoCardType.URAMAKI_3RD -> uramaki3rd
        SushiGoCardType.EEL -> eel
        SushiGoCardType.TOFU -> tofu
        SushiGoCardType.MISO_SOUP -> misoSoup
        SushiGoCardType.ONIGIRI_CIRCLE -> onigiriCircle
        SushiGoCardType.ONIGIRI_TRIANGLE -> onigiriTriangle
        SushiGoCardType.ONIGIRI_SQUARE -> onigiriSquare
        SushiGoCardType.ONIGIRI_RECTANGLE -> onigiriRectangle
        SushiGoCardType.EDAMAME -> edamame
        SushiGoCardType.SOY_SAUCE -> soySauce
        SushiGoCardType.TEA -> tea
        SushiGoCardType.TEA_COLOR_SET -> teaColorSet
        SushiGoCardType.TAKEOUT_BOX_CARDS -> takeoutBoxCards
        SushiGoCardType.GREEN_TEA_ICE_CREAM -> greenTeaIceCream
        SushiGoCardType.FRUIT_WATERMELON -> fruitWatermelon
        SushiGoCardType.FRUIT_PINEAPPLE -> fruitPineapple
        SushiGoCardType.FRUIT_ORANGE -> fruitOrange
    }

    fun withCount(type: SushiGoCardType, value: Int): SushiGoRoundEntry {
        val clamped = value.coerceIn(0, type.maxPerRound)
        return when (type) {
            SushiGoCardType.MAKI -> copy(makiIcons = clamped)
            SushiGoCardType.TEMPURA -> copy(tempura = clamped)
            SushiGoCardType.SASHIMI -> copy(sashimi = clamped)
            SushiGoCardType.DUMPLING -> copy(dumplings = clamped)
            SushiGoCardType.EGG_NIGIRI -> copy(eggNigiri = clamped)
            SushiGoCardType.SALMON_NIGIRI -> copy(salmonNigiri = clamped)
            SushiGoCardType.SQUID_NIGIRI -> copy(squidNigiri = clamped)
            SushiGoCardType.WASABI_EGG -> copy(wasabiEgg = clamped)
            SushiGoCardType.WASABI_SALMON -> copy(wasabiSalmon = clamped)
            SushiGoCardType.WASABI_SQUID -> copy(wasabiSquid = clamped)
            SushiGoCardType.PUDDING -> copy(puddings = clamped)
            SushiGoCardType.TEMAKI -> copy(temaki = clamped)
            SushiGoCardType.URAMAKI_1ST -> copy(uramaki1st = clamped)
            SushiGoCardType.URAMAKI_2ND -> copy(uramaki2nd = clamped)
            SushiGoCardType.URAMAKI_3RD -> copy(uramaki3rd = clamped)
            SushiGoCardType.EEL -> copy(eel = clamped)
            SushiGoCardType.TOFU -> copy(tofu = clamped)
            SushiGoCardType.MISO_SOUP -> copy(misoSoup = clamped)
            SushiGoCardType.ONIGIRI_CIRCLE -> copy(onigiriCircle = clamped)
            SushiGoCardType.ONIGIRI_TRIANGLE -> copy(onigiriTriangle = clamped)
            SushiGoCardType.ONIGIRI_SQUARE -> copy(onigiriSquare = clamped)
            SushiGoCardType.ONIGIRI_RECTANGLE -> copy(onigiriRectangle = clamped)
            SushiGoCardType.EDAMAME -> copy(edamame = clamped)
            SushiGoCardType.SOY_SAUCE -> copy(soySauce = clamped)
            SushiGoCardType.TEA -> copy(
                tea = clamped,
                teaColorSet = if (clamped == 0) 0 else teaColorSet
            )
            SushiGoCardType.TEA_COLOR_SET -> copy(teaColorSet = clamped)
            SushiGoCardType.TAKEOUT_BOX_CARDS -> copy(takeoutBoxCards = clamped)
            SushiGoCardType.GREEN_TEA_ICE_CREAM -> copy(greenTeaIceCream = clamped)
            SushiGoCardType.FRUIT_WATERMELON -> copy(fruitWatermelon = clamped)
            SushiGoCardType.FRUIT_PINEAPPLE -> copy(fruitPineapple = clamped)
            SushiGoCardType.FRUIT_ORANGE -> copy(fruitOrange = clamped)
        }
    }

    fun adjusted(type: SushiGoCardType, delta: Int): SushiGoRoundEntry =
        withCount(type, countOf(type) + delta)
}

/**
 * Pure official Sushi Go! and Sushi Go Party! scoring rules.
 */
object SushiGoScoring {
    const val MAKI_FIRST_POINTS = 6
    const val MAKI_SECOND_POINTS = 3
    const val MAKI_LARGE_SECOND_POINTS = 4
    const val MAKI_LARGE_THIRD_POINTS = 2
    const val TEMAKI_MOST_POINTS = 4
    const val TEMAKI_FEWEST_PENALTY = 4
    const val URAMAKI_FIRST_POINTS = 8
    const val URAMAKI_SECOND_POINTS = 5
    const val URAMAKI_THIRD_POINTS = 2
    const val TEMPURA_PAIR_POINTS = 5
    const val SASHIMI_TRIO_POINTS = 10
    const val EEL_SINGLE_PENALTY = -3
    const val EEL_PAIR_OR_MORE_POINTS = 7
    const val MISO_SOUP_POINTS = 3
    const val EDAMAME_MAX_POINTS_PER_CARD = 4
    const val SOY_SAUCE_POINTS = 4
    const val TAKEOUT_BOX_POINTS = 2
    const val PUDDING_MOST_POINTS = 6
    const val PUDDING_FEWEST_PENALTY = 6
    const val GREEN_TEA_ICE_CREAM_SET_SIZE = 4
    const val GREEN_TEA_ICE_CREAM_SET_POINTS = 12

    fun dumplingPoints(count: Int): Int = when {
        count <= 0 -> 0
        count == 1 -> 1
        count == 2 -> 3
        count == 3 -> 6
        count == 4 -> 10
        else -> 15
    }

    /** Eel: 0 -> 0, 1 -> -3, 2+ -> +7. */
    fun eelPoints(count: Int): Int = when {
        count <= 0 -> 0
        count == 1 -> EEL_SINGLE_PENALTY
        else -> EEL_PAIR_OR_MORE_POINTS
    }

    /** Tofu: 1 -> +2, 2 -> +6, 3+ -> 0. */
    fun tofuPoints(count: Int): Int = when (count) {
        1 -> 2
        2 -> 6
        else -> 0
    }

    /**
     * Optimal Onigiri score from maximal sets of distinct shapes (1 -> 1, 2 -> 4, 3 -> 9, 4 -> 16).
     * Because k² is strictly convex, greedily forming the largest distinct set at each layer
     * is guaranteed to maximize total score.
     */
    fun onigiriPoints(
        circle: Int,
        triangle: Int,
        square: Int,
        rectangle: Int
    ): Int {
        val counts = intArrayOf(
            circle.coerceAtLeast(0),
            triangle.coerceAtLeast(0),
            square.coerceAtLeast(0),
            rectangle.coerceAtLeast(0)
        )
        val maxLayer = counts.maxOrNull() ?: 0
        var total = 0
        for (layer in 1..maxLayer) {
            var distinctInLayer = 0
            for (c in counts) {
                if (c >= layer) distinctInLayer++
            }
            total += distinctInLayer * distinctInLayer
        }
        return total
    }

    /** Green Tea Ice Cream: +12 per complete set of 4 cards. */
    fun greenTeaIceCreamPoints(totalCount: Int): Int =
        (totalCount.coerceAtLeast(0) / GREEN_TEA_ICE_CREAM_SET_SIZE) * GREEN_TEA_ICE_CREAM_SET_POINTS

    /** Official Fruit table per single fruit type (Watermelon, Pineapple, or Orange). */
    fun fruitTypePoints(icons: Int): Int = when {
        icons <= 0 -> -2
        icons == 1 -> 0
        icons == 2 -> 1
        icons == 3 -> 3
        icons == 4 -> 6
        else -> 10
    }

    /** Total end-of-game Fruit score across all 3 fruit types. */
    fun fruitPoints(watermelon: Int, pineapple: Int, orange: Int): Int =
        fruitTypePoints(watermelon) + fruitTypePoints(pineapple) + fruitTypePoints(orange)

    /**
     * Official starting hand size per round:
     * - Classic Sushi Go! (2–5 players): 10 / 9 / 8 / 7.
     * - Sushi Go Party! (2–8 players): 2–3p -> 10, 4–5p -> 9, 6–7p -> 8, 8p -> 7.
     */
    fun cardsPerRound(
        playerCount: Int,
        mode: SushiGoGameMode = SushiGoGameMode.CLASSIC
    ): Int? = when (mode) {
        SushiGoGameMode.CLASSIC -> when (playerCount) {
            2 -> 10
            3 -> 9
            4 -> 8
            5 -> 7
            else -> null
        }

        SushiGoGameMode.PARTY -> when (playerCount) {
            2, 3 -> 10
            4, 5 -> 9
            6, 7 -> 8
            8 -> 7
            else -> null
        }
    }

    /**
     * Official Sushi Go Party! number of dessert cards shuffled into the deck at the start
     * of each round:
     * - 2–5 players: 5 / 3 / 2 (10 total)
     * - 6–8 players: 7 / 5 / 3 (15 total)
     */
    fun partyDessertsForRound(playerCount: Int, round: Int): Int? = when (playerCount) {
        in 2..5 -> when (round) {
            1 -> 5
            2 -> 3
            3 -> 2
            else -> null
        }

        in 6..8 -> when (round) {
            1 -> 7
            2 -> 5
            3 -> 3
            else -> null
        }

        else -> null
    }

    /**
     * Official Maki Roll scoring for one round:
     * - Only players with at least 1 Maki icon can score.
     * - 2–5 players (or Classic): 1st = 6, 2nd = 3.
     * - 6–8 players (Party flipped tile): 1st = 6, 2nd = 4, 3rd = 2.
     * - Ties split that placement's points evenly (rounded down) and skip subsequent
     *   placements occupied by the tie (e.g., 2 tied for 1st skip 2nd; in 6–8p next gets 3rd).
     */
    fun computeMakiBonuses(
        makiCounts: Map<String, Int>,
        useSixToEightRules: Boolean = false
    ): Map<String, Int> {
        val result = makiCounts.keys.associateWith { 0 }.toMutableMap()
        var remaining = makiCounts.filterValues { it > 0 }
        if (remaining.isEmpty()) return result

        val slots = if (useSixToEightRules) {
            intArrayOf(MAKI_FIRST_POINTS, MAKI_LARGE_SECOND_POINTS, MAKI_LARGE_THIRD_POINTS)
        } else {
            intArrayOf(MAKI_FIRST_POINTS, MAKI_SECOND_POINTS)
        }

        var slotIndex = 0
        while (slotIndex < slots.size && remaining.isNotEmpty()) {
            val topMaki = remaining.values.max()
            val tiedIds = remaining.filterValues { it == topMaki }.keys
            val share = slots[slotIndex] / tiedIds.size
            tiedIds.forEach { result[it] = share }
            slotIndex += tiedIds.size
            remaining = remaining.filterKeys { it !in tiedIds }
        }
        return result
    }

    /**
     * Official Sushi Go Party! Temaki scoring for one round:
     * - If all players have the same count, nobody gains or loses points.
     * - Most Temaki receives +4 (tied players each receive the full +4).
     * - Fewest Temaki loses -4 (tied players each lose the full -4), EXCEPT in 2-player games
     *   where nobody loses points.
     */
    fun computeTemakiBonuses(
        temakiCounts: Map<String, Int>,
        playerCount: Int = temakiCounts.size
    ): Map<String, Int> {
        val result = temakiCounts.keys.associateWith { 0 }.toMutableMap()
        if (temakiCounts.size < 2) return result

        val maxTemaki = temakiCounts.values.max()
        val minTemaki = temakiCounts.values.min()
        if (maxTemaki == minTemaki) return result

        temakiCounts.filterValues { it == maxTemaki }.keys.forEach {
            result[it] = TEMAKI_MOST_POINTS
        }
        if (playerCount > 2) {
            temakiCounts.filterValues { it == minTemaki }.keys.forEach {
                result[it] = -TEMAKI_FEWEST_PENALTY
            }
        }
        return result
    }

    /**
     * Official Sushi Go Party! Edamame scoring for one round:
     * - Each Edamame card scores +1 point for each OTHER player who played at least 1 Edamame
     *   this round, capped at 4 points per Edamame card.
     */
    fun computeEdamameBonuses(edamameCounts: Map<String, Int>): Map<String, Int> {
        val playersWithEdamame = edamameCounts.values.count { it > 0 }
        return edamameCounts.mapValues { (_, count) ->
            if (count <= 0) {
                0
            } else {
                val otherPlayers = (playersWithEdamame - 1).coerceIn(0, EDAMAME_MAX_POINTS_PER_CARD)
                count * otherPlayers
            }
        }
    }

    /**
     * Official end-of-game Pudding scoring:
     * - If all players have the same total number of Puddings, nobody scores or loses points.
     * - Most Puddings splits +6 (rounded down).
     * - Fewest Puddings splits -6 (rounded down), EXCEPT in 2-player games where nobody loses points.
     */
    fun computePuddingBonuses(
        puddingTotals: Map<String, Int>,
        playerCount: Int = puddingTotals.size
    ): Map<String, Int> {
        val result = puddingTotals.keys.associateWith { 0 }.toMutableMap()
        if (puddingTotals.size < 2) return result

        val maxPuddings = puddingTotals.values.max()
        val minPuddings = puddingTotals.values.min()
        if (maxPuddings == minPuddings) return result

        val mostIds = puddingTotals.filterValues { it == maxPuddings }.keys
        val mostShare = PUDDING_MOST_POINTS / mostIds.size
        mostIds.forEach { result[it] = mostShare }

        if (playerCount > 2) {
            val fewestIds = puddingTotals.filterValues { it == minPuddings }.keys
            val fewestPenalty = -(PUDDING_FEWEST_PENALTY / fewestIds.size)
            fewestIds.forEach { result[it] = fewestPenalty }
        }
        return result
    }
}

@Serializable
data class SushiGoRoundRecord(
    val roundNumber: Int,
    val entries: Map<String, SushiGoRoundEntry>,
    val makiBonuses: Map<String, Int>,
    val roundDeltas: Map<String, Int>,
    val rollBonuses: Map<String, Int> = emptyMap(),
    val edamameBonuses: Map<String, Int> = emptyMap()
) {
    fun effectiveRollBonuses(): Map<String, Int> =
        if (rollBonuses.isNotEmpty()) rollBonuses else makiBonuses
}

data class SushiGoTvRoundRow(
    val roundNumber: Int,
    val roundDeltas: Map<String, Int>,
    val makiBonuses: Map<String, Int>,
    val rollBonuses: Map<String, Int> = makiBonuses,
    val isLive: Boolean = false
)

@Serializable
data class SushiGoMatch(
    val groupName: String,
    val totalRounds: Int = SushiGoController.TOTAL_ROUNDS,
    val players: List<SushiGoPlayer>,
    val previousScores: Map<String, Int>,
    val currentEntries: Map<String, SushiGoRoundEntry>,
    val round: Int = 1,
    val isFinished: Boolean = false,
    val history: List<SushiGoRoundRecord> = emptyList(),
    val mode: SushiGoGameMode = SushiGoGameMode.CLASSIC,
    val menu: SushiGoPartyMenu = SushiGoPartyMenu.CLASSIC
) {
    val isPartyMode: Boolean
        get() = mode == SushiGoGameMode.PARTY

    val activeMenu: SushiGoPartyMenu
        get() = if (isPartyMode) menu else SushiGoPartyMenu.CLASSIC

    val activeRoll: SushiGoRollType
        get() = activeMenu.roll

    val activeDessert: SushiGoDessertType
        get() = activeMenu.dessert

    val usesSixToEightMakiRules: Boolean
        get() = isPartyMode && activeRoll == SushiGoRollType.MAKI && players.size >= 6

    val canGoToPreviousRound: Boolean
        get() = history.isNotEmpty()

    val isFinalRound: Boolean
        get() = round >= totalRounds

    val hasInProgressEntries: Boolean
        get() = currentEntries.values.any { !it.isEmpty }

    fun playersMissingRoundEntry(): List<SushiGoPlayer> =
        players.filter { entryOf(it.id).isEmpty }

    fun entryOf(playerId: String): SushiGoRoundEntry =
        currentEntries[playerId] ?: SushiGoRoundEntry()

    fun currentMakiBonuses(): Map<String, Int> =
        SushiGoScoring.computeMakiBonuses(
            makiCounts = players.associate { it.id to entryOf(it.id).makiIcons },
            useSixToEightRules = usesSixToEightMakiRules
        )

    fun currentMakiBonus(playerId: String): Int =
        currentMakiBonuses()[playerId] ?: 0

    fun currentRollBonuses(): Map<String, Int> = when (activeRoll) {
        SushiGoRollType.MAKI -> currentMakiBonuses()
        SushiGoRollType.TEMAKI -> SushiGoScoring.computeTemakiBonuses(
            temakiCounts = players.associate { it.id to entryOf(it.id).temaki },
            playerCount = players.size
        )

        SushiGoRollType.URAMAKI -> players.associate { it.id to entryOf(it.id).uramakiPoints }
    }

    fun currentRollBonus(playerId: String): Int =
        currentRollBonuses()[playerId] ?: 0

    fun currentEdamameBonuses(): Map<String, Int> =
        if (activeMenu.hasAppetizer(SushiGoAppetizerType.EDAMAME)) {
            SushiGoScoring.computeEdamameBonuses(
                players.associate { it.id to entryOf(it.id).edamame }
            )
        } else {
            players.associate { it.id to 0 }
        }

    fun currentEdamameBonus(playerId: String): Int =
        currentEdamameBonuses()[playerId] ?: 0

    fun currentRoundScore(playerId: String): Int =
        if (isFinished) {
            0
        } else {
            entryOf(playerId).individualPoints +
                currentRollBonus(playerId) +
                currentEdamameBonus(playerId)
        }

    /** Total Puddings collected across all completed rounds plus the active round (if unfinished). */
    fun totalPuddings(playerId: String): Int {
        val past = history.sumOf { it.entries[playerId]?.puddings ?: 0 }
        val active = if (isFinished) 0 else entryOf(playerId).puddings
        return past + active
    }

    fun puddingTotalsMap(): Map<String, Int> =
        players.associate { it.id to totalPuddings(it.id) }

    /** Total Green Tea Ice Cream cards collected across all rounds. */
    fun totalGreenTeaIceCream(playerId: String): Int {
        val past = history.sumOf { it.entries[playerId]?.greenTeaIceCream ?: 0 }
        val active = if (isFinished) 0 else entryOf(playerId).greenTeaIceCream
        return past + active
    }

    fun greenTeaIceCreamTotalsMap(): Map<String, Int> =
        players.associate { it.id to totalGreenTeaIceCream(it.id) }

    /** Total cumulative Fruit icons (Watermelon, Pineapple, Orange) collected across all rounds. */
    fun totalFruitCounts(playerId: String): Triple<Int, Int, Int> {
        val pastW = history.sumOf { it.entries[playerId]?.fruitWatermelon ?: 0 }
        val pastP = history.sumOf { it.entries[playerId]?.fruitPineapple ?: 0 }
        val pastO = history.sumOf { it.entries[playerId]?.fruitOrange ?: 0 }
        val active = if (isFinished) SushiGoRoundEntry() else entryOf(playerId)
        return Triple(
            pastW + active.fruitWatermelon,
            pastP + active.fruitPineapple,
            pastO + active.fruitOrange
        )
    }

    fun totalFruitIcons(playerId: String): Int {
        val (w, p, o) = totalFruitCounts(playerId)
        return w + p + o
    }

    /**
     * Dessert count used for the official end-of-game tiebreaker ("most desserts").
     * For Fruit, each physical card has 2 icons, so comparing total icons preserves exact card ordering.
     */
    fun dessertTiebreakValue(playerId: String): Int = when (activeDessert) {
        SushiGoDessertType.PUDDING -> totalPuddings(playerId)
        SushiGoDessertType.GREEN_TEA_ICE_CREAM -> totalGreenTeaIceCream(playerId)
        SushiGoDessertType.FRUIT -> totalFruitIcons(playerId)
    }

    /** Number of dessert cards for display (for Fruit, 2 icons = 1 card). */
    fun totalDessertCardCount(playerId: String): Int = when (activeDessert) {
        SushiGoDessertType.PUDDING -> totalPuddings(playerId)
        SushiGoDessertType.GREEN_TEA_ICE_CREAM -> totalGreenTeaIceCream(playerId)
        SushiGoDessertType.FRUIT -> totalFruitIcons(playerId) / 2
    }

    /**
     * End-of-game Pudding bonuses based on cumulative Pudding totals.
     */
    fun puddingBonuses(): Map<String, Int> =
        SushiGoScoring.computePuddingBonuses(
            puddingTotals = puddingTotalsMap(),
            playerCount = players.size
        )

    /**
     * End-of-game Dessert bonuses for whichever dessert is on the active menu.
     * Applied live during the final round (so players see projected final standings) and once finished.
     */
    fun dessertBonuses(): Map<String, Int> = when (activeDessert) {
        SushiGoDessertType.PUDDING -> puddingBonuses()
        SushiGoDessertType.GREEN_TEA_ICE_CREAM -> players.associate {
            it.id to SushiGoScoring.greenTeaIceCreamPoints(totalGreenTeaIceCream(it.id))
        }

        SushiGoDessertType.FRUIT -> players.associate { p ->
            val (w, pi, o) = totalFruitCounts(p.id)
            p.id to SushiGoScoring.fruitPoints(w, pi, o)
        }
    }

    fun appliedDessertBonus(playerId: String): Int =
        if (isFinished || isFinalRound) (dessertBonuses()[playerId] ?: 0) else 0

    fun appliedPuddingBonus(playerId: String): Int =
        if (activeDessert == SushiGoDessertType.PUDDING) appliedDessertBonus(playerId) else 0

    fun totalScore(playerId: String): Int =
        (previousScores[playerId] ?: 0) +
            currentRoundScore(playerId) +
            appliedDessertBonus(playerId)

    fun hasAnyRecordedProgress(): Boolean =
        history.isNotEmpty() || currentEntries.values.any { !it.isEmpty }

    /**
     * Official Sushi Go! / Sushi Go Party! ranking:
     * 1. Highest total score
     * 2. Most total Dessert cards (official tiebreaker)
     * 3. Alphabetical by name for stable display
     */
    fun rankedPlayers(): List<SushiGoPlayer> =
        players.sortedWith(
            compareByDescending<SushiGoPlayer> { totalScore(it.id) }
                .thenByDescending { dessertTiebreakValue(it.id) }
                .thenBy { it.name.lowercase() }
        )

    fun rankOf(playerId: String): Int {
        val myScore = totalScore(playerId)
        val myDesserts = dessertTiebreakValue(playerId)
        return 1 + players.count { other ->
            val otherScore = totalScore(other.id)
            otherScore > myScore ||
                (otherScore == myScore && dessertTiebreakValue(other.id) > myDesserts)
        }
    }

    fun leaderIds(): Set<String> {
        if (players.isEmpty() || !hasAnyRecordedProgress()) return emptySet()
        val maxScore = players.maxOf { totalScore(it.id) }
        val topByScore = players.filter { totalScore(it.id) == maxScore }
        val maxDesserts = topByScore.maxOf { dessertTiebreakValue(it.id) }
        return topByScore.filter { dessertTiebreakValue(it.id) == maxDesserts }.map { it.id }.toSet()
    }

    fun winners(): List<SushiGoPlayer> {
        if (!isFinished || players.isEmpty()) return emptyList()
        val ids = leaderIds()
        return if (ids.isEmpty()) {
            rankedPlayers()
        } else {
            rankedPlayers().filter { it.id in ids }
        }
    }

    /** True when the final victory was decided by the official Dessert tiebreaker. */
    fun wonByDessertTiebreaker(): Boolean {
        if (!isFinished || players.size < 2) return false
        val maxScore = players.maxOf { totalScore(it.id) }
        val topByScore = players.filter { totalScore(it.id) == maxScore }
        if (topByScore.size < 2) return false
        val winnerSet = leaderIds()
        return winnerSet.size < topByScore.size
    }

    /** Back-compat alias for Classic Pudding tiebreaker checks. */
    fun wonByPuddingTiebreaker(): Boolean =
        activeDessert == SushiGoDessertType.PUDDING && wonByDessertTiebreaker()

    fun roundsForTv(): List<SushiGoTvRoundRow> {
        val completed = history.sortedBy { it.roundNumber }.map { rec ->
            val roll = rec.effectiveRollBonuses()
            SushiGoTvRoundRow(
                roundNumber = rec.roundNumber,
                roundDeltas = rec.roundDeltas,
                makiBonuses = rec.makiBonuses,
                rollBonuses = roll
            )
        }
        return if (!isFinished && players.any { !entryOf(it.id).isEmpty }) {
            val liveMaki = if (activeRoll == SushiGoRollType.MAKI) currentMakiBonuses() else emptyMap()
            val liveRoll = currentRollBonuses()
            completed + SushiGoTvRoundRow(
                roundNumber = round,
                roundDeltas = players.associate { it.id to currentRoundScore(it.id) },
                makiBonuses = liveMaki,
                rollBonuses = liveRoll,
                isLive = true
            )
        } else {
            completed
        }
    }

    fun toCastScoreboard(gameTitle: String): CastScoreboardState {
        val leaders = leaderIds()
        val displayTitle = if (isPartyMode) "Sushi Go Party!" else gameTitle
        return CastScoreboardState(
            gameTitle = displayTitle,
            groupName = groupName,
            roundNumber = round,
            targetScore = null,
            rankedScores = rankedPlayers().map { player ->
                val delta = if (isFinished) {
                    appliedDessertBonus(player.id).takeIf { it != 0 }
                } else {
                    (currentRoundScore(player.id) + appliedDessertBonus(player.id))
                        .takeIf { it != 0 || !entryOf(player.id).isEmpty }
                }
                CastPlayerScore(
                    player = player.toCorePlayer(),
                    score = totalScore(player.id),
                    roundDelta = delta,
                    isLeader = player.id in leaders
                )
            }
        )
    }

    fun toMatchRecord(
        gameTitle: String,
        completedAtEpochMs: Long,
        isLive: Boolean
    ): CompletedMatchRecord? {
        if (players.isEmpty()) return null
        if (!isLive && !hasAnyRecordedProgress()) return null

        val completedRounds = history.sortedBy { it.roundNumber }
        val includeCurrentRound = !isFinished && (
            currentEntries.values.any { !it.isEmpty } || completedRounds.isEmpty()
        )
        val liveMaki = if (activeRoll == SushiGoRollType.MAKI) currentMakiBonuses() else emptyMap()
        val liveRoll = currentRollBonuses()
        val liveEdamame = currentEdamameBonuses()

        val allRecords = buildList {
            addAll(completedRounds)
            if (includeCurrentRound) {
                add(
                    SushiGoRoundRecord(
                        roundNumber = round,
                        entries = players.associate { it.id to entryOf(it.id) },
                        makiBonuses = liveMaki,
                        roundDeltas = players.associate { it.id to currentRoundScore(it.id) },
                        rollBonuses = liveRoll,
                        edamameBonuses = liveEdamame
                    )
                )
            }
        }

        val dessertBonusMap = if (isFinished || isFinalRound) dessertBonuses() else emptyMap()
        val finalScores = players.associate { it.id to totalScore(it.id) }
        val winnerIds = if (hasAnyRecordedProgress()) {
            leaderIds().toList()
        } else {
            emptyList()
        }

        val roundSnapshots = allRecords.mapIndexed { idx, rec ->
            val isLastIncludedFinalRound =
                (isFinished || isFinalRound) && idx == allRecords.lastIndex && rec.roundNumber >= totalRounds
            val deltas = players.associate { p ->
                val base = rec.roundDeltas[p.id] ?: 0
                val dessert = if (isLastIncludedFinalRound) (dessertBonusMap[p.id] ?: 0) else 0
                p.id to (base + dessert)
            }
            val effectiveRoll = rec.effectiveRollBonuses()
            val tags = players.associate { p ->
                val entry = rec.entries[p.id] ?: SushiGoRoundEntry()
                val rollPts = effectiveRoll[p.id] ?: 0
                val dessert = if (isLastIncludedFinalRound) (dessertBonusMap[p.id] ?: 0) else 0
                val list = buildList {
                    when (activeRoll) {
                        SushiGoRollType.MAKI -> {
                            if (rollPts >= SushiGoScoring.MAKI_FIRST_POINTS) add("maki_1st")
                            else if (rollPts > 0) add("maki_bonus")
                        }

                        SushiGoRollType.TEMAKI -> {
                            if (rollPts > 0) add("temaki_most")
                            else if (rollPts < 0) add("temaki_fewest")
                        }

                        SushiGoRollType.URAMAKI -> {
                            if (entry.uramaki1st > 0) add("uramaki_1st")
                            else if (rollPts > 0) add("uramaki_bonus")
                        }
                    }
                    if (entry.sashimi >= 3) add("sashimi")
                    if (entry.onigiriPoints >= 16) add("onigiri_full")
                    if (entry.wasabiSquid > 0) add("wasabi_squid")
                    when (activeDessert) {
                        SushiGoDessertType.PUDDING -> {
                            if (dessert > 0) add("pudding_most")
                            if (dessert < 0) add("pudding_fewest")
                        }

                        SushiGoDessertType.GREEN_TEA_ICE_CREAM -> {
                            if (dessert >= SushiGoScoring.GREEN_TEA_ICE_CREAM_SET_POINTS) {
                                add("ice_cream_set")
                            }
                        }

                        SushiGoDessertType.FRUIT -> {
                            if (dessert > 0) add("fruit_bonus")
                            if (dessert < 0) add("fruit_penalty")
                        }
                    }
                }
                p.id to list
            }.filterValues { it.isNotEmpty() }

            MatchRoundSnapshot(
                roundNumber = rec.roundNumber,
                deltas = deltas,
                tags = tags
            )
        }

        val displayTitle = if (isPartyMode) "Sushi Go Party!" else gameTitle
        return CompletedMatchRecord(
            gameId = SushiGoController.GAME_ID,
            gameTitle = displayTitle,
            groupName = groupName,
            completedAtEpochMs = completedAtEpochMs,
            targetScore = null,
            lowestScoreWins = false,
            players = players.map { it.toCorePlayer() },
            rounds = roundSnapshots,
            finalScores = finalScores,
            winnerIds = winnerIds,
            extraHighlights = computeSushiGoHighlights(allRecords, dessertBonusMap),
            isLive = isLive
        )
    }

    private fun computeSushiGoHighlights(
        records: List<SushiGoRoundRecord>,
        dessertBonusMap: Map<String, Int>
    ): List<GameStatHighlight> {
        if (records.isEmpty()) return emptyList()
        val highlights = mutableListOf<GameStatHighlight>()

        // 1. Roll highlight (Maki / Temaki / Uramaki)
        when (activeRoll) {
            SushiGoRollType.MAKI -> {
                val makiTotals = players.associateWith { p ->
                    records.sumOf { it.entries[p.id]?.makiIcons ?: 0 }
                }
                val topMaki = makiTotals.maxByOrNull { it.value }
                if (topMaki != null && topMaki.value > 0) {
                    val totalMakiPts = records.sumOf { it.effectiveRollBonuses()[topMaki.key.id] ?: 0 }
                    highlights += GameStatHighlight(
                        id = "sushigo_maki_master",
                        title = "Maki Master",
                        playerName = topMaki.key.name,
                        detail = "${topMaki.value} icons (+$totalMakiPts pts)",
                        tone = HighlightTone.PRIMARY
                    )
                }
            }

            SushiGoRollType.TEMAKI -> {
                val temakiTotals = players.associateWith { p ->
                    records.sumOf { it.entries[p.id]?.temaki ?: 0 }
                }
                val topTemaki = temakiTotals.maxByOrNull { it.value }
                if (topTemaki != null && topTemaki.value > 0) {
                    val totalTemakiPts = records.sumOf { it.effectiveRollBonuses()[topTemaki.key.id] ?: 0 }
                    val signed = if (totalTemakiPts >= 0) "+$totalTemakiPts" else "$totalTemakiPts"
                    highlights += GameStatHighlight(
                        id = "sushigo_temaki_champ",
                        title = "Temaki Champion",
                        playerName = topTemaki.key.name,
                        detail = "${topTemaki.value} cards ($signed pts)",
                        tone = HighlightTone.PRIMARY
                    )
                }
            }

            SushiGoRollType.URAMAKI -> {
                val uramakiTotals = players.associateWith { p ->
                    records.sumOf { it.effectiveRollBonuses()[p.id] ?: 0 }
                }
                val topUramaki = uramakiTotals.maxByOrNull { it.value }
                if (topUramaki != null && topUramaki.value > 0) {
                    highlights += GameStatHighlight(
                        id = "sushigo_uramaki_racer",
                        title = "Uramaki Racer",
                        playerName = topUramaki.key.name,
                        detail = "+${topUramaki.value} pts across races",
                        tone = HighlightTone.PRIMARY
                    )
                }
            }
        }

        // 2. Dessert highlight (Pudding / Green Tea Ice Cream / Fruit)
        when (activeDessert) {
            SushiGoDessertType.PUDDING -> {
                val puddingTotals = players.associateWith { p ->
                    records.sumOf { it.entries[p.id]?.puddings ?: 0 }
                }
                val topPudding = puddingTotals.maxByOrNull { it.value }
                if (topPudding != null && topPudding.value > 0) {
                    val bonus = dessertBonusMap[topPudding.key.id] ?: 0
                    val detail = if (bonus > 0) {
                        "${topPudding.value} puddings (+$bonus pts)"
                    } else {
                        "${topPudding.value} puddings"
                    }
                    highlights += GameStatHighlight(
                        id = "sushigo_sweet_tooth",
                        title = "Sweet Tooth",
                        playerName = topPudding.key.name,
                        detail = detail,
                        tone = HighlightTone.TERTIARY
                    )
                }
            }

            SushiGoDessertType.GREEN_TEA_ICE_CREAM -> {
                val iceCreamTotals = players.associateWith { p ->
                    records.sumOf { it.entries[p.id]?.greenTeaIceCream ?: 0 }
                }
                val topIceCream = iceCreamTotals.maxByOrNull { it.value }
                if (topIceCream != null && topIceCream.value > 0) {
                    val sets = topIceCream.value / SushiGoScoring.GREEN_TEA_ICE_CREAM_SET_SIZE
                    val pts = sets * SushiGoScoring.GREEN_TEA_ICE_CREAM_SET_POINTS
                    val detail = if (pts > 0) {
                        "${topIceCream.value} cards (+$pts pts)"
                    } else {
                        "${topIceCream.value} cards"
                    }
                    highlights += GameStatHighlight(
                        id = "sushigo_matcha_lover",
                        title = "Matcha Lover",
                        playerName = topIceCream.key.name,
                        detail = detail,
                        tone = HighlightTone.TERTIARY
                    )
                }
            }

            SushiGoDessertType.FRUIT -> {
                val fruitScores = players.associateWith { p ->
                    val w = records.sumOf { it.entries[p.id]?.fruitWatermelon ?: 0 }
                    val pi = records.sumOf { it.entries[p.id]?.fruitPineapple ?: 0 }
                    val o = records.sumOf { it.entries[p.id]?.fruitOrange ?: 0 }
                    SushiGoScoring.fruitPoints(w, pi, o)
                }
                val topFruit = fruitScores.maxByOrNull { it.value }
                if (topFruit != null && topFruit.value > 0) {
                    highlights += GameStatHighlight(
                        id = "sushigo_fruit_basket",
                        title = "Fruit Connoisseur",
                        playerName = topFruit.key.name,
                        detail = "+${topFruit.value} pts on Fruit",
                        tone = HighlightTone.TERTIARY
                    )
                }
            }
        }

        // 3. Wasabi Kick — most Wasabi-tripled Nigiri points
        if (activeMenu.hasWasabi) {
            val wasabiTotals = players.associateWith { p ->
                records.sumOf { it.entries[p.id]?.wasabiPoints ?: 0 }
            }
            val topWasabi = wasabiTotals.maxByOrNull { it.value }
            if (topWasabi != null && topWasabi.value >= 9) {
                highlights += GameStatHighlight(
                    id = "sushigo_wasabi_kick",
                    title = "Wasabi Kick",
                    playerName = topWasabi.key.name,
                    detail = "+${topWasabi.value} pts on Wasabi combos",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        // 4. Sashimi Chef — most completed Sashimi triplets
        if (activeMenu.hasAppetizer(SushiGoAppetizerType.SASHIMI)) {
            val sashimiSets = players.associateWith { p ->
                records.sumOf { (it.entries[p.id]?.sashimi ?: 0) / 3 }
            }
            val topSashimi = sashimiSets.maxByOrNull { it.value }
            if (topSashimi != null && topSashimi.value >= 1) {
                val sets = topSashimi.value
                val label = if (sets == 1) "1 set" else "$sets sets"
                highlights += GameStatHighlight(
                    id = "sushigo_sashimi_chef",
                    title = "Sashimi Chef",
                    playerName = topSashimi.key.name,
                    detail = "$label (+${sets * SushiGoScoring.SASHIMI_TRIO_POINTS} pts)",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        // 5. Dumpling Feast — best single-round Dumpling haul (>= 4)
        if (activeMenu.hasAppetizer(SushiGoAppetizerType.DUMPLING)) {
            var bestDumplingPlayer: SushiGoPlayer? = null
            var bestDumplingCount = 0
            records.forEach { rec ->
                players.forEach { p ->
                    val count = rec.entries[p.id]?.dumplings ?: 0
                    if (count > bestDumplingCount) {
                        bestDumplingCount = count
                        bestDumplingPlayer = p
                    }
                }
            }
            if (bestDumplingPlayer != null && bestDumplingCount >= 4) {
                val pts = SushiGoScoring.dumplingPoints(bestDumplingCount)
                highlights += GameStatHighlight(
                    id = "sushigo_dumpling_feast",
                    title = "Dumpling Feast",
                    playerName = bestDumplingPlayer.name,
                    detail = "$bestDumplingCount in one round (+$pts pts)",
                    tone = HighlightTone.PRIMARY
                )
            }
        }

        // 6. Onigiri Artist — best single-round Onigiri haul (>= 9 pts)
        if (activeMenu.hasAppetizer(SushiGoAppetizerType.ONIGIRI)) {
            var bestOnigiriPlayer: SushiGoPlayer? = null
            var bestOnigiriPts = 0
            records.forEach { rec ->
                players.forEach { p ->
                    val pts = rec.entries[p.id]?.onigiriPoints ?: 0
                    if (pts > bestOnigiriPts) {
                        bestOnigiriPts = pts
                        bestOnigiriPlayer = p
                    }
                }
            }
            if (bestOnigiriPlayer != null && bestOnigiriPts >= 9) {
                highlights += GameStatHighlight(
                    id = "sushigo_onigiri_artist",
                    title = "Onigiri Artist",
                    playerName = bestOnigiriPlayer.name,
                    detail = "+$bestOnigiriPts pts in one round",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        // 7. Tea Sommelier — most total Tea points
        if (activeMenu.hasTea) {
            val teaTotals = players.associateWith { p ->
                records.sumOf { it.entries[p.id]?.teaPoints ?: 0 }
            }
            val topTea = teaTotals.maxByOrNull { it.value }
            if (topTea != null && topTea.value >= 5) {
                highlights += GameStatHighlight(
                    id = "sushigo_tea_sommelier",
                    title = "Tea Sommelier",
                    playerName = topTea.key.name,
                    detail = "+${topTea.value} pts from Tea",
                    tone = HighlightTone.SECONDARY
                )
            }
        }

        return highlights
    }
}

@Serializable
enum class SushiGoActionType {
    ADJUST_CARD,
    SET_CARD_COUNT,
    CLEAR_PLAYER_ROUND,
    NEXT_ROUND,
    PREVIOUS_ROUND,
    REMATCH
}

@Serializable
data class SushiGoRemoteAction(
    val type: SushiGoActionType,
    val playerId: String? = null,
    val cardType: SushiGoCardType? = null,
    val value: Int = 0
)

object SushiGoSyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeMatch(match: SushiGoMatch): String = json.encodeToString(match)

    fun decodeMatch(snapshotJson: String): SushiGoMatch? =
        runCatching { json.decodeFromString<SushiGoMatch>(snapshotJson) }.getOrNull()

    fun encodeAction(action: SushiGoRemoteAction): String = json.encodeToString(action)

    fun decodeAction(actionJson: String): SushiGoRemoteAction? =
        runCatching { json.decodeFromString<SushiGoRemoteAction>(actionJson) }.getOrNull()
}
