package com.example.solitaire16

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class GameEvent {
    FLIP, MOVE, FOUNDATION, WIN
}

class SolitaireGameEngine(
    private val onEvent: (GameEvent) -> Unit = {}
) {
    var state by mutableStateOf(SolitaireState())
        private set

    private val history = ArrayDeque<SolitaireState>()

    init {
        newGame(drawCount = 1)
    }

    fun newGame(drawCount: Int = state.drawCount) {
        history.clear()
        val deck = mutableListOf<Card>()
        for (suit in Suit.entries) {
            for (rank in Rank.entries) {
                deck.add(Card(suit = suit, rank = rank, isFaceUp = false))
            }
        }
        deck.shuffle()

        val tableau = MutableList(7) { mutableListOf<Card>() }
        var deckIndex = 0
        for (col in 0 until 7) {
            for (row in 0..col) {
                val isTop = (row == col)
                tableau[col].add(deck[deckIndex++].copy(isFaceUp = isTop))
            }
        }

        val remainingStock = deck.subList(deckIndex, deck.size).map { it.copy(isFaceUp = false) }

        state = SolitaireState(
            stock = remainingStock,
            waste = emptyList(),
            foundations = List(4) { emptyList() },
            tableau = tableau,
            selection = null,
            moves = 0,
            isWon = false,
            drawCount = drawCount,
            canUndo = false,
            elapsedSeconds = 0,
            canAutoComplete = false
        )
    }

    fun toggleDrawMode() {
        val nextMode = if (state.drawCount == 1) 3 else 1
        newGame(drawCount = nextMode)
    }

    fun tickTimer() {
        if (!state.isWon && state.moves > 0) {
            state = state.copy(elapsedSeconds = state.elapsedSeconds + 1)
        }
    }

    fun undo() {
        if (history.isEmpty() || state.isWon) return
        val previous = history.removeLast()
        state = previous.copy(
            selection = null,
            canUndo = history.isNotEmpty(),
            elapsedSeconds = state.elapsedSeconds,
            canAutoComplete = checkCanAutoComplete(previous.stock, previous.waste, previous.tableau)
        )
        onEvent(GameEvent.FLIP)
    }

    private fun saveSnapshot() {
        if (history.size >= 100) {
            history.removeFirst()
        }
        history.addLast(state.copy(selection = null))
    }

    private fun checkCanAutoComplete(
        stock: List<Card>,
        waste: List<Card>,
        tableau: List<List<Card>>
    ): Boolean {
        val allTableauFaceUp = tableau.all { col -> col.all { it.isFaceUp } }
        val hasRemainingCards = tableau.any { it.isNotEmpty() } || waste.isNotEmpty() || stock.isNotEmpty()
        return stock.isEmpty() && waste.size <= 1 && allTableauFaceUp && hasRemainingCards
    }

    fun autoCompleteStep(): Boolean {
        if (state.isWon) return false

        // Try moving top waste card first
        state.waste.lastOrNull()?.let { wasteCard ->
            for (fIdx in 0 until 4) {
                if (canMoveToFoundation(wasteCard, state.foundations[fIdx])) {
                    executeMove(Selection(CardLocation.Waste, listOf(wasteCard)), CardLocation.Foundation(fIdx))
                    return true
                }
            }
        }

        // Try moving lowest eligible tableau top card
        val candidates = state.tableau.mapIndexedNotNull { colIdx, col ->
            col.lastOrNull()?.let { colIdx to it }
        }.sortedBy { it.second.rank.value }

        for ((colIdx, card) in candidates) {
            for (fIdx in 0 until 4) {
                if (canMoveToFoundation(card, state.foundations[fIdx])) {
                    val cardIdx = state.tableau[colIdx].lastIndex
                    executeMove(Selection(CardLocation.Tableau(colIdx, cardIdx), listOf(card)), CardLocation.Foundation(fIdx))
                    return true
                }
            }
        }
        return false
    }

    fun drawFromStock() {
        if (state.isWon) return
        val currentStock = state.stock.toMutableList()
        val currentWaste = state.waste.toMutableList()

        if (currentStock.isNotEmpty()) {
            saveSnapshot()
            val toDraw = minOf(state.drawCount, currentStock.size)
            repeat(toDraw) {
                val drawn = currentStock.removeAt(currentStock.lastIndex).copy(isFaceUp = true)
                currentWaste.add(drawn)
            }
            state = state.copy(
                stock = currentStock,
                waste = currentWaste,
                selection = null,
                moves = state.moves + 1,
                canUndo = history.isNotEmpty(),
                canAutoComplete = checkCanAutoComplete(currentStock, currentWaste, state.tableau)
            )
            onEvent(GameEvent.FLIP)
        } else if (currentWaste.isNotEmpty()) {
            saveSnapshot()
            val recycled = currentWaste.reversed().map { it.copy(isFaceUp = false) }
            state = state.copy(
                stock = recycled,
                waste = emptyList(),
                selection = null,
                moves = state.moves + 1,
                canUndo = history.isNotEmpty(),
                canAutoComplete = false
            )
            onEvent(GameEvent.FLIP)
        }
    }

    fun onWasteClick() {
        if (state.isWon || state.waste.isEmpty()) return
        val topWaste = state.waste.last()
        val currentSel = state.selection

        if (currentSel?.location is CardLocation.Waste) {
            state = state.copy(selection = null)
        } else {
            state = state.copy(
                selection = Selection(CardLocation.Waste, listOf(topWaste))
            )
        }
    }

    fun onFoundationClick(foundationIndex: Int) {
        if (state.isWon) return
        val currentSel = state.selection
        val targetPile = state.foundations[foundationIndex]

        if (currentSel == null) {
            if (targetPile.isNotEmpty()) {
                state = state.copy(
                    selection = Selection(
                        CardLocation.Foundation(foundationIndex),
                        listOf(targetPile.last())
                    )
                )
            }
            return
        }

        if (currentSel.cards.size == 1 && canMoveToFoundation(currentSel.cards.first(), targetPile)) {
            executeMove(currentSel, CardLocation.Foundation(foundationIndex))
        } else {
            state = state.copy(selection = null)
        }
    }

    fun onTableauClick(colIndex: Int, cardIndex: Int) {
        if (state.isWon) return
        val column = state.tableau[colIndex]
        val currentSel = state.selection

        if (column.isEmpty()) {
            if (currentSel != null && canMoveToTableau(currentSel.cards.first(), column)) {
                executeMove(currentSel, CardLocation.Tableau(colIndex, 0))
            } else {
                state = state.copy(selection = null)
            }
            return
        }

        val validIdx = cardIndex.coerceIn(0, column.lastIndex)
        val clickedCard = column[validIdx]

        if (!clickedCard.isFaceUp) {
            if (validIdx == column.lastIndex) {
                saveSnapshot()
                val updatedTableau = state.tableau.mapIndexed { idx, list ->
                    if (idx == colIndex) {
                        list.dropLast(1) + clickedCard.copy(isFaceUp = true)
                    } else list
                }
                state = state.copy(
                    tableau = updatedTableau,
                    selection = null,
                    moves = state.moves + 1,
                    canUndo = history.isNotEmpty(),
                    canAutoComplete = checkCanAutoComplete(state.stock, state.waste, updatedTableau)
                )
                onEvent(GameEvent.FLIP)
            }
            return
        }

        if (currentSel == null) {
            val stackToSelect = column.subList(validIdx, column.size).toList()
            state = state.copy(
                selection = Selection(CardLocation.Tableau(colIndex, validIdx), stackToSelect)
            )
            return
        }

        if (currentSel.location is CardLocation.Tableau &&
            currentSel.location.colIndex == colIndex &&
            currentSel.location.cardIndex == validIdx
        ) {
            state = state.copy(selection = null)
            return
        }

        if (canMoveToTableau(currentSel.cards.first(), column)) {
            executeMove(currentSel, CardLocation.Tableau(colIndex, column.size))
        } else {
            val stackToSelect = column.subList(validIdx, column.size).toList()
            state = state.copy(
                selection = Selection(CardLocation.Tableau(colIndex, validIdx), stackToSelect)
            )
        }
    }
    fun handleDragDrop(source: CardLocation, target: CardLocation): Boolean {
        if (state.isWon) return false
        val cardsToMove: List<Card> = when (source) {
            is CardLocation.Waste -> state.waste.lastOrNull()?.let { listOf(it) } ?: return false
            is CardLocation.Foundation -> state.foundations[source.index].lastOrNull()?.let { listOf(it) } ?: return false
            is CardLocation.Tableau -> {
                val col = state.tableau[source.colIndex]
                if (source.cardIndex !in col.indices || !col[source.cardIndex].isFaceUp) return false
                col.subList(source.cardIndex, col.size).toList()
            }
        }

        val selection = Selection(source, cardsToMove)
        return when (target) {
            is CardLocation.Foundation -> {
                if (cardsToMove.size == 1 && canMoveToFoundation(cardsToMove.first(), state.foundations[target.index])) {
                    executeMove(selection, target)
                    true
                } else false
            }
            is CardLocation.Tableau -> {
                if (source is CardLocation.Tableau && source.colIndex == target.colIndex) return false
                if (canMoveToTableau(cardsToMove.first(), state.tableau[target.colIndex])) {
                    executeMove(selection, CardLocation.Tableau(target.colIndex, state.tableau[target.colIndex].size))
                    true
                } else false
            }
            is CardLocation.Waste -> false
        }
    }

    fun autoMoveToFoundation(location: CardLocation) {
        if (state.isWon) return
        val cardToMove: Card = when (location) {
            is CardLocation.Waste -> state.waste.lastOrNull() ?: return
            is CardLocation.Tableau -> {
                val col = state.tableau[location.colIndex]
                if (location.cardIndex != col.lastIndex) return
                col.lastOrNull()?.takeIf { it.isFaceUp } ?: return
            }
            is CardLocation.Foundation -> return
        }

        for (fIdx in 0 until 4) {
            if (canMoveToFoundation(cardToMove, state.foundations[fIdx])) {
                executeMove(Selection(location, listOf(cardToMove)), CardLocation.Foundation(fIdx))
                return
            }
        }
    }

    private fun canMoveToFoundation(card: Card, foundation: List<Card>): Boolean {
        return if (foundation.isEmpty()) {
            card.rank == Rank.ACE
        } else {
            val top = foundation.last()
            top.suit == card.suit && card.rank.value == top.rank.value + 1
        }
    }

    private fun canMoveToTableau(card: Card, column: List<Card>): Boolean {
        return if (column.isEmpty()) {
            card.rank == Rank.KING
        } else {
            val top = column.last()
            top.isFaceUp && top.suit.isRed != card.suit.isRed && card.rank.value == top.rank.value - 1
        }
    }

    private fun executeMove(selection: Selection, destination: CardLocation) {
        saveSnapshot()
        val newWaste = state.waste.toMutableList()
        val newFoundations = state.foundations.mapTo(mutableListOf()) { it.toMutableList() }
        val newTableau = state.tableau.mapTo(mutableListOf()) { it.toMutableList() }

        when (val src = selection.location) {
            is CardLocation.Waste -> newWaste.removeAt(newWaste.lastIndex)
            is CardLocation.Foundation -> newFoundations[src.index].removeAt(newFoundations[src.index].lastIndex)
            is CardLocation.Tableau -> {
                val col = newTableau[src.colIndex]
                val remaining = col.subList(0, src.cardIndex).toMutableList()
                if (remaining.isNotEmpty() && !remaining.last().isFaceUp) {
                    remaining[remaining.lastIndex] = remaining.last().copy(isFaceUp = true)
                }
                newTableau[src.colIndex] = remaining
            }
        }

        when (destination) {
            is CardLocation.Foundation -> newFoundations[destination.index].addAll(selection.cards)
            is CardLocation.Tableau -> newTableau[destination.colIndex].addAll(selection.cards)
            is CardLocation.Waste -> Unit
        }

        val won = newFoundations.all { it.size == 13 }

        state = state.copy(
            waste = newWaste,
            foundations = newFoundations,
            tableau = newTableau,
            selection = null,
            moves = state.moves + 1,
            isWon = won,
            canUndo = history.isNotEmpty(),
            canAutoComplete = !won && checkCanAutoComplete(state.stock, newWaste, newTableau)
        )

        when {
            won -> onEvent(GameEvent.WIN)
            destination is CardLocation.Foundation -> onEvent(GameEvent.FOUNDATION)
            else -> onEvent(GameEvent.MOVE)
        }
    }
}

