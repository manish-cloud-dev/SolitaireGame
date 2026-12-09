package com.example.solitaire16

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private class DragState {
    var activeSource by mutableStateOf<CardLocation?>(null)
    var draggedCards by mutableStateOf<List<Card>>(emptyList())
    var cardTopLeftInRoot by mutableStateOf(Offset.Zero)
    var dragDelta by mutableStateOf(Offset.Zero)
    var boardOriginInRoot by mutableStateOf(Offset.Zero)
    val foundationBounds = mutableMapOf<Int, Rect>()
    val tableauBounds = mutableMapOf<Int, Rect>()

    fun startDrag(source: CardLocation, cards: List<Card>, originInRoot: Offset) {
        activeSource = source
        draggedCards = cards
        cardTopLeftInRoot = originInRoot
        dragDelta = Offset.Zero
    }

    fun updateDrag(delta: Offset) {
        dragDelta += delta
    }

    fun clear() {
        activeSource = null
        draggedCards = emptyList()
        dragDelta = Offset.Zero
    }
}

private fun formatTime(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolitaireScreen(onQuitApp: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember { SolitairePrefs(context) }
    val soundPlayer = remember { SoundEffectsPlayer(prefs) }
    var soundEnabled by remember { mutableStateOf(prefs.isSoundEnabled()) }
    var isAutoCompleting by remember { mutableStateOf(false) }
    var latestBestScore by remember { mutableStateOf<BestScore?>(null) }

    DisposableEffect(Unit) {
        onDispose { soundPlayer.release() }
    }

    val engine = remember {
        SolitaireGameEngine { event ->
            when (event) {
                GameEvent.FLIP -> {
                    soundPlayer.playFlip()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                GameEvent.MOVE -> {
                    soundPlayer.playDrop()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                GameEvent.FOUNDATION -> {
                    soundPlayer.playFoundation()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                GameEvent.WIN -> {
                    soundPlayer.playWin()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }
    }

    val state = engine.state
    val dragState = remember { DragState() }
    var showRestartDialog by remember { mutableStateOf(false) }
    var showQuitDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var pendingDrawToggle by remember { mutableStateOf(false) }

    // Record high score when game is won
    LaunchedEffect(state.isWon) {
        if (state.isWon) {
            isAutoCompleting = false
            latestBestScore = prefs.recordWin(state.drawCount, state.moves, state.elapsedSeconds)
        }
    }

    // Auto-complete cascade loop
    LaunchedEffect(isAutoCompleting) {
        while (isAutoCompleting && !state.isWon) {
            delay(110L)
            if (!engine.autoCompleteStep()) {
                isAutoCompleting = false
            }
        }
    }

    // Live game timer
    LaunchedEffect(state.moves, state.isWon) {
        while (!state.isWon && state.moves > 0) {
            delay(1000L)
            engine.tickTimer()
        }
    }

    val feltGradient = Brush.verticalGradient(
        colors = listOf(Color(0xFF0E4A28), Color(0xFF09331B))
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Solitaire",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                        Text(
                            text = "${state.moves}m • ${formatTime(state.elapsedSeconds)}",
                            fontSize = 11.sp,
                            color = Color(0xFFB9F6CA)
                        )
                    }
                },
                actions = {
                    FilterChip(
                        selected = state.drawCount == 3,
                        onClick = {
                            if (state.moves > 0 && !state.isWon) {
                                pendingDrawToggle = true
                            } else {
                                engine.toggleDrawMode()
                            }
                        },
                        label = {
                            Text(
                                text = "D${state.drawCount}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color(0xFF0F4D2A),
                            labelColor = Color.White,
                            selectedContainerColor = Color(0xFFFFD54F),
                            selectedLabelColor = Color(0xFF1A1A1A)
                        )
                    )

                    IconButton(
                        onClick = { engine.undo() },
                        enabled = state.canUndo && !state.isWon && !isAutoCompleting
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (state.canUndo && !state.isWon) Color.White else Color(0x55FFFFFF)
                        )
                    }

                    IconButton(onClick = { showStatsDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Best Scores",
                            tint = Color(0xFFFFD54F)
                        )
                    }

                    IconButton(
                        onClick = {
                            soundEnabled = !soundEnabled
                            prefs.setSoundEnabled(soundEnabled)
                        }
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Toggle Sound",
                            tint = Color.White
                        )
                    }

                    IconButton(onClick = { showRestartDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Restart",
                            tint = Color(0xFFFFD54F)
                        )
                    }

                    IconButton(onClick = { showQuitDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Quit",
                            tint = Color(0xFFFF8A80)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF072916)
                )
            )
        }
    ) { innerPadding ->        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(feltGradient)
                .padding(innerPadding)
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .onGloballyPositioned { coords ->
                    dragState.boardOriginInRoot = coords.boundsInRoot().topLeft
                }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val spacing = 4.dp
                val cardWidth = (maxWidth - spacing * 6) / 7
                val cardHeight = cardWidth * 1.42f

                fun finishDrag(cardWidthPx: Float, cardHeightPx: Float) {
                    val src = dragState.activeSource
                    if (src != null) {
                        val center = Offset(
                            x = dragState.cardTopLeftInRoot.x + dragState.dragDelta.x + cardWidthPx / 2f,
                            y = dragState.cardTopLeftInRoot.y + dragState.dragDelta.y + cardHeightPx / 2f
                        )
                        val targetFoundation = dragState.foundationBounds.entries.firstOrNull { (_, rect) ->
                            rect.inflate(16f).contains(center)
                        }?.key

                        if (targetFoundation != null) {
                            engine.handleDragDrop(src, CardLocation.Foundation(targetFoundation))
                        } else {
                            val targetTableau = dragState.tableauBounds.entries.firstOrNull { (_, rect) ->
                                rect.inflate(14f).contains(center)
                            }?.key
                            if (targetTableau != null) {
                                engine.handleDragDrop(src, CardLocation.Tableau(targetTableau, 0))
                            }
                        }
                    }
                    dragState.clear()
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        StockSlot(
                            count = state.stock.size,
                            width = cardWidth,
                            height = cardHeight,
                            onClick = { engine.drawFromStock() }
                        )

                        Box(modifier = Modifier.width(cardWidth * 1.65f).height(cardHeight)) {
                            if (state.waste.isEmpty()) {
                                EmptyCardSlot(width = cardWidth, height = cardHeight, label = "")
                            } else {
                                val visibleWaste = if (state.drawCount == 3) {
                                    state.waste.takeLast(3)
                                } else {
                                    state.waste.takeLast(1)
                                }
                                visibleWaste.forEachIndexed { idx, card ->
                                    val isTopCard = idx == visibleWaste.lastIndex
                                    val isBeingDragged = isTopCard && dragState.activeSource is CardLocation.Waste
                                    val isWasteSelected = isTopCard && state.selection?.location is CardLocation.Waste
                                    val fanOffset = if (state.drawCount == 3) (idx * 11).dp else 0.dp

                                    DraggableCardItem(
                                        card = card,
                                        width = cardWidth,
                                        height = cardHeight,
                                        isSelected = isWasteSelected,
                                        isGhost = isBeingDragged,
                                        canDrag = isTopCard && !state.isWon && !isAutoCompleting,
                                        modifier = Modifier.offset(x = fanOffset),
                                        onClick = { if (isTopCard) engine.onWasteClick() },
                                        onDoubleClick = { if (isTopCard) engine.autoMoveToFoundation(CardLocation.Waste) },
                                        onDragStart = { origin ->
                                            dragState.startDrag(CardLocation.Waste, listOf(card), origin)
                                        },
                                        onDrag = { delta -> dragState.updateDrag(delta) },
                                        onDragEnd = { wPx, hPx -> finishDrag(wPx, hPx) }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        val suitHints = listOf("♥", "♦", "♣", "♠")
                        for (i in 0 until 4) {
                            val pile = state.foundations[i]
                            val topCard = pile.lastOrNull()
                            val isSelected = (state.selection?.location as? CardLocation.Foundation)?.index == i
                            val isBeingDragged = (dragState.activeSource as? CardLocation.Foundation)?.index == i

                            Box(
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    dragState.foundationBounds[i] = coords.boundsInRoot()
                                }
                            ) {
                                if (topCard != null) {
                                    DraggableCardItem(
                                        card = topCard,
                                        width = cardWidth,
                                        height = cardHeight,
                                        isSelected = isSelected,
                                        isGhost = isBeingDragged,
                                        canDrag = !state.isWon && !isAutoCompleting,
                                        onClick = { engine.onFoundationClick(i) },
                                        onDragStart = { origin ->
                                            dragState.startDrag(CardLocation.Foundation(i), listOf(topCard), origin)
                                        },
                                        onDrag = { delta -> dragState.updateDrag(delta) },
                                        onDragEnd = { wPx, hPx -> finishDrag(wPx, hPx) }
                                    )
                                } else {
                                    EmptyCardSlot(
                                        width = cardWidth,
                                        height = cardHeight,
                                        label = suitHints[i],
                                        onClick = { engine.onFoundationClick(i) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        for (colIdx in 0 until 7) {
                            TableauColumnView(
                                colIndex = colIdx,
                                cards = state.tableau[colIdx],
                                selection = state.selection,
                                dragState = dragState,
                                cardWidth = cardWidth,
                                cardHeight = cardHeight,
                                isGameWon = state.isWon || isAutoCompleting,
                                onBoundsChanged = { rect -> dragState.tableauBounds[colIdx] = rect },
                                onCardClick = { cardIdx -> engine.onTableauClick(colIdx, cardIdx) },
                                onCardDoubleClick = { cardIdx ->
                                    engine.autoMoveToFoundation(CardLocation.Tableau(colIdx, cardIdx))
                                },
                                onDragEnd = { wPx, hPx -> finishDrag(wPx, hPx) }
                            )
                        }
                    }
                }

                if (dragState.activeSource != null && dragState.draggedCards.isNotEmpty()) {
                    val localX = dragState.cardTopLeftInRoot.x - dragState.boardOriginInRoot.x + dragState.dragDelta.x
                    val localY = dragState.cardTopLeftInRoot.y - dragState.boardOriginInRoot.y + dragState.dragDelta.y

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(localX.roundToInt(), localY.roundToInt()) }
                            .zIndex(50f)
                    ) {
                        dragState.draggedCards.forEachIndexed { idx, card ->
                            PlayingCardFace(
                                card = card,
                                width = cardWidth,
                                height = cardHeight,
                                isSelected = true,
                                modifier = Modifier.offset(y = (idx * 22).dp)
                            )
                        }
                    }
                }
            }

            if (state.canAutoComplete && !state.isWon && !isAutoCompleting) {
                ExtendedFloatingActionButton(
                    onClick = { isAutoCompleting = true },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    text = { Text("Auto-Complete", fontWeight = FontWeight.Bold) },
                    containerColor = Color(0xFFFFD54F),
                    contentColor = Color(0xFF1A1A1A),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                )
            }

            if (state.isWon) {
                ConfettiOverlay()
                WinBannerDialog(
                    moves = state.moves,
                    elapsedSeconds = state.elapsedSeconds,
                    bestScore = latestBestScore ?: prefs.getBestScore(state.drawCount),
                    onPlayAgain = {
                        latestBestScore = null
                        engine.newGame()
                    },
                    onQuit = onQuitApp
                )
            }
        }
    }

    if (showStatsDialog) {
        val d1 = prefs.getBestScore(1)
        val d3 = prefs.getBestScore(3)
        AlertDialog(
            onDismissRequest = { showStatsDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = Color(0xFFFFD54F)
                )
            },
            title = { Text("Best Records") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Draw-1 Mode", fontWeight = FontWeight.Bold, color = Color(0xFFFFD54F))
                    Text(
                        "Fewest Moves: ${d1.bestMoves ?: "—"}\nFastest Time: ${d1.bestTimeSeconds?.let { formatTime(it) } ?: "—"}"
                    )
                    HorizontalDivider()
                    Text("Draw-3 Mode", fontWeight = FontWeight.Bold, color = Color(0xFFFFD54F))
                    Text(
                        "Fewest Moves: ${d3.bestMoves ?: "—"}\nFastest Time: ${d3.bestTimeSeconds?.let { formatTime(it) } ?: "—"}"
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showStatsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (pendingDrawToggle) {
        val nextDraw = if (state.drawCount == 1) 3 else 1
        AlertDialog(
            onDismissRequest = { pendingDrawToggle = false },
            title = { Text("Switch to Draw-$nextDraw?") },
            text = { Text("Changing draw mode will deal a fresh shuffled game.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDrawToggle = false
                        isAutoCompleting = false
                        engine.toggleDrawMode()
                    }
                ) {
                    Text("Switch & Deal", color = Color(0xFFFFD54F))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDrawToggle = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = { showRestartDialog = false },
            title = { Text("Restart & Shuffle?") },
            text = { Text("Start a new shuffled game? Your current progress will be reset.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartDialog = false
                        isAutoCompleting = false
                        engine.newGame()
                    }
                ) {
                    Text("Shuffle & Restart", color = Color(0xFFFFD54F))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showQuitDialog) {
        AlertDialog(
            onDismissRequest = { showQuitDialog = false },
            title = { Text("Quit Solitaire?") },
            text = { Text("Are you sure you want to exit the game?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showQuitDialog = false
                        onQuitApp()
                    }
                ) {
                    Text("Quit", color = Color(0xFFFF8A80))
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuitDialog = false }) {
                    Text("Keep Playing")
                }
            }
        )
    }
}

@Composable
private fun TableauColumnView(
    colIndex: Int,
    cards: List<Card>,
    selection: Selection?,
    dragState: DragState,
    cardWidth: Dp,
    cardHeight: Dp,
    isGameWon: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onCardClick: (Int) -> Unit,
    onCardDoubleClick: (Int) -> Unit,
    onDragEnd: (Float, Float) -> Unit
) {
    val selectedIds = remember(selection) {
        selection?.cards?.map { it.id }?.toSet() ?: emptySet()
    }
    val draggedIds = remember(dragState.draggedCards) {
        dragState.draggedCards.map { it.id }.toSet()
    }

    Box(
        modifier = Modifier
            .width(cardWidth)
            .fillMaxHeight()
            .onGloballyPositioned { coords ->
                onBoundsChanged(coords.boundsInRoot())
            }
    ) {
        if (cards.isEmpty()) {
            EmptyCardSlot(
                width = cardWidth,
                height = cardHeight,
                label = "K",
                onClick = { onCardClick(0) }
            )
        } else {
            var yOffset = 0.dp
            cards.forEachIndexed { idx, card ->
                val currentOffset = yOffset
                val isSelected = card.id in selectedIds
                val isGhost = card.id in draggedIds

                DraggableCardItem(
                    card = card,
                    width = cardWidth,
                    height = cardHeight,
                    isSelected = isSelected,
                    isGhost = isGhost,
                    canDrag = card.isFaceUp && !isGameWon,
                    modifier = Modifier.offset(y = currentOffset),
                    onClick = { onCardClick(idx) },
                    onDoubleClick = { onCardDoubleClick(idx) },
                    onDragStart = { origin ->
                        val stack = cards.subList(idx, cards.size).toList()
                        dragState.startDrag(CardLocation.Tableau(colIndex, idx), stack, origin)
                    },
                    onDrag = { delta -> dragState.updateDrag(delta) },
                    onDragEnd = onDragEnd
                )
                yOffset += if (card.isFaceUp) 22.dp else 10.dp
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DraggableCardItem(
    card: Card,
    width: Dp,
    height: Dp,
    isSelected: Boolean,
    isGhost: Boolean,
    canDrag: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Float, Float) -> Unit
) {
    var topLeftInRoot by remember { mutableStateOf(Offset.Zero) }
    var sizePx by remember { mutableStateOf(Offset.Zero) }

    val dragModifier = if (canDrag) {
        Modifier.pointerInput(card.id, canDrag) {
            detectDragGestures(
                onDragStart = { onDragStart(topLeftInRoot) },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount)
                },
                onDragEnd = { onDragEnd(sizePx.x, sizePx.y) },
                onDragCancel = { onDragEnd(sizePx.x, sizePx.y) }
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                topLeftInRoot = bounds.topLeft
                sizePx = Offset(bounds.width, bounds.height)
            }
            .alpha(if (isGhost) 0.25f else 1f)
            .then(dragModifier)
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick
            )
    ) {
        PlayingCardFace(
            card = card,
            width = width,
            height = height,
            isSelected = isSelected
        )
    }
}


@Composable
private fun PlayingCardFace(
    card: Card,
    width: Dp,
    height: Dp,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    val borderStroke = if (isSelected) {
        BorderStroke(2.5.dp, Color(0xFFFFD54F))
    } else {
        BorderStroke(1.dp, Color(0xFF424242))
    }

    Surface(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(shape),
        shape = shape,
        border = borderStroke,
        shadowElevation = if (isSelected) 8.dp else 2.dp,
        color = if (card.isFaceUp) Color.White else Color(0xFF1565C0)
    ) {
        if (card.isFaceUp) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = card.rank.label,
                        color = card.suit.color,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        lineHeight = 14.sp
                    )
                    Text(
                        text = card.suit.symbol,
                        color = card.suit.color,
                        fontSize = 12.sp,
                        lineHeight = 13.sp
                    )
                }

                Text(
                    text = card.suit.symbol,
                    color = card.suit.color,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .border(1.dp, Color(0xFF90CAF9), RoundedCornerShape(4.dp))
                    .background(Color(0xFF0D47A1))
            )
        }
    }
}

@Composable
private fun StockSlot(
    count: Int,
    width: Dp,
    height: Dp,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(if (count > 0) Color(0xFF1565C0) else Color(0x33FFFFFF))
            .border(1.5.dp, Color(0x88FFFFFF), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (count > 0) {
            Text(
                text = "$count",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Recycle Stock",
                tint = Color.White
            )
        }
    }
}

@Composable
private fun EmptyCardSlot(
    width: Dp,
    height: Dp,
    label: String,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(Color(0x22000000))
            .border(1.dp, Color(0x55FFFFFF), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color(0x66FFFFFF),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun WinBannerDialog(
    moves: Int,
    elapsedSeconds: Int,
    bestScore: BestScore,
    onPlayAgain: () -> Unit,
    onQuit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        icon = {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = Color(0xFFFFD54F),
                modifier = Modifier.size(40.dp)
            )
        },
        title = { Text("You Won!", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Cleared in $moves moves and ${formatTime(elapsedSeconds)}!")
                HorizontalDivider()
                Text(
                    text = "Best Moves: ${bestScore.bestMoves ?: moves}  •  Best Time: ${
                        bestScore.bestTimeSeconds?.let { formatTime(it) } ?: formatTime(elapsedSeconds)
                    }",
                    fontSize = 13.sp,
                    color = Color(0xFFFFD54F)
                )
            }
        },
        confirmButton = {
            Button(onClick = onPlayAgain) {
                Text("Play Again (Shuffle)")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onQuit) {
                Text("Quit Game")
            }
        }
    )
}


