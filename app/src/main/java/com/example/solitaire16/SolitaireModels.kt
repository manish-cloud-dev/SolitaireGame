package com.example.solitaire16

import androidx.compose.ui.graphics.Color

enum class Suit(val symbol: String, val isRed: Boolean) {
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false),
    SPADES("♠", false);

    val color: Color
        get() = if (isRed) Color(0xFFD32F2F) else Color(0xFF1A1A1A)
}

enum class Rank(val value: Int, val label: String) {
    ACE(1, "A"),
    TWO(2, "2"),
    THREE(3, "3"),
    FOUR(4, "4"),
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    EIGHT(8, "8"),
    NINE(9, "9"),
    TEN(10, "10"),
    JACK(11, "J"),
    QUEEN(12, "Q"),
    KING(13, "K")
}

enum class DeckTheme(
    val title: String,
    val cardBackOuter: Color,
    val cardBackInner: Color,
    val cardBackBorder: Color,
    val feltTop: Color,
    val feltBottom: Color
) {
    CLASSIC_BLUE(
        title = "Royal Blue & Emerald",
        cardBackOuter = Color(0xFF1565C0),
        cardBackInner = Color(0xFF0D47A1),
        cardBackBorder = Color(0xFF90CAF9),
        feltTop = Color(0xFF0E4A28),
        feltBottom = Color(0xFF09331B)
    ),
    CRIMSON_GOLD(
        title = "Crimson & Dark Jade",
        cardBackOuter = Color(0xFFB71C1C),
        cardBackInner = Color(0xFF7F0000),
        cardBackBorder = Color(0xFFFFD54F),
        feltTop = Color(0xFF0A3D2E),
        feltBottom = Color(0xFF05241B)
    ),
    MIDNIGHT_GOLD(
        title = "Midnight & Slate",
        cardBackOuter = Color(0xFF263238),
        cardBackInner = Color(0xFF102027),
        cardBackBorder = Color(0xFFFFCA28),
        feltTop = Color(0xFF1B3B36),
        feltBottom = Color(0xFF0F2421)
    ),
    ROYAL_PURPLE(
        title = "Amethyst & Forest",
        cardBackOuter = Color(0xFF6A1B9A),
        cardBackInner = Color(0xFF4A148C),
        cardBackBorder = Color(0xFFE1BEE7),
        feltTop = Color(0xFF134E2E),
        feltBottom = Color(0xFF092E1A)
    )
}

data class Card(
    val suit: Suit,
    val rank: Rank,
    val isFaceUp: Boolean = false
) {
    val id: String get() = "${rank.name}_${suit.name}"
}

sealed class CardLocation {
    data object Stock : CardLocation()
    data object Waste : CardLocation()
    data class Foundation(val index: Int) : CardLocation()
    data class Tableau(val colIndex: Int, val cardIndex: Int) : CardLocation()
}

data class Selection(
    val location: CardLocation,
    val cards: List<Card>
)

data class HintMove(
    val source: CardLocation,
    val destination: CardLocation?,
    val description: String
)

data class SolitaireState(
    val stock: List<Card> = emptyList(),
    val waste: List<Card> = emptyList(),
    val foundations: List<List<Card>> = List(4) { emptyList() },
    val tableau: List<List<Card>> = List(7) { emptyList() },
    val selection: Selection? = null,
    val moves: Int = 0,
    val isWon: Boolean = false,
    val drawCount: Int = 1,
    val canUndo: Boolean = false,
    val elapsedSeconds: Int = 0,
    val canAutoComplete: Boolean = false,
    val activeHint: HintMove? = null
)
