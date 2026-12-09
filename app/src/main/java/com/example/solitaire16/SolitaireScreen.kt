package com.example.solitaire16

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolitaireScreen(onQuitApp: () -> Unit) {
    val engine = remember { SolitaireGameEngine() }
    val state = engine.state
    var showRestartDialog by remember { mutableStateOf(false) }
    var showQuitDialog by remember { mutableStateOf(false) }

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
                            fontSize = 20.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Moves: ${state.moves}",
                            fontSize = 12.sp,
                            color = Color(0xFFB9F6CA)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showRestartDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Restart & Shuffle",
                            tint = Color(0xFFFFD54F)
                        )
                    }
                    IconButton(onClick = { showQuitDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Quit Game",
                            tint = Color(0xFFFF8A80)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF072916)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(feltGradient)
                .padding(innerPadding)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val spacing = 4.dp
                val cardWidth = (maxWidth - spacing * 6) / 7
                val cardHeight = cardWidth * 1.42f

                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Row: Stock, Waste, Spacer, 4 Foundations
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        // Stock Pile
                        StockSlot(
                            count = state.stock.size,
                            width = cardWidth,
                            height = cardHeight,
                            onClick = { engine.drawFromStock() }
                        )

                        // Waste Pile
                        val topWaste = state.waste.lastOrNull()
                        val isWasteSelected = state.selection?.location is CardLocation.Waste
                        if (topWaste != null) {
                            PlayingCardView(
                                card = topWaste,
                                width = cardWidth,
                                height = cardHeight,
                                isSelected = isWasteSelected,
                                onClick = { engine.onWasteClick() },
                                onDoubleClick = { engine.autoMoveToFoundation(CardLocation.Waste) }
                            )
                        } else {
                            EmptyCardSlot(width = cardWidth, height = cardHeight, label = "")
                        }

                        Spacer(modifier = Modifier.width(cardWidth))

                        // 4 Foundation Piles
                        val suitHints = listOf("♥", "♦", "♣", "♠")
                        for (i in 0 until 4) {
                            val pile = state.foundations[i]
                            val topCard = pile.lastOrNull()
                            val isSelected = (state.selection?.location as? CardLocation.Foundation)?.index == i
                            if (topCard != null) {
                                PlayingCardView(
                                    card = topCard,
                                    width = cardWidth,
                                    height = cardHeight,
                                    isSelected = isSelected,
                                    onClick = { engine.onFoundationClick(i) }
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Bottom Row: 7 Tableau Columns
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        for (colIdx in 0 until 7) {
                            TableauColumnView(
                                colIndex = colIdx,
                                cards = state.tableau[colIdx],
                                selection = state.selection,
                                cardWidth = cardWidth,
                                cardHeight = cardHeight,
                                onCardClick = { cardIdx -> engine.onTableauClick(colIdx, cardIdx) },
                                onCardDoubleClick = { cardIdx ->
                                    engine.autoMoveToFoundation(CardLocation.Tableau(colIdx, cardIdx))
                                }
                            )
                        }
                    }
                }
            }

            // Victory Confetti & Win Modal
            if (state.isWon) {
                ConfettiOverlay()
                WinBannerDialog(
                    moves = state.moves,
                    onPlayAgain = { engine.newGame() },
                    onQuit = onQuitApp
                )
            }
        }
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
    cardWidth: Dp,
    cardHeight: Dp,
    onCardClick: (Int) -> Unit,
    onCardDoubleClick: (Int) -> Unit
) {
    val selectedIds = remember(selection) {
        selection?.cards?.map { it.id }?.toSet() ?: emptySet()
    }

    Box(modifier = Modifier.width(cardWidth).fillMaxHeight()) {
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
                PlayingCardView(
                    card = card,
                    width = cardWidth,
                    height = cardHeight,
                    isSelected = isSelected,
                    modifier = Modifier.offset(y = currentOffset),
                    onClick = { onCardClick(idx) },
                    onDoubleClick = { onCardDoubleClick(idx) }
                )
                yOffset += if (card.isFaceUp) 22.dp else 10.dp
            }
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayingCardView(
    card: Card,
    width: Dp,
    height: Dp,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null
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
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick
            ),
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
        text = { Text("Congratulations! You cleared the deck in $moves moves.") },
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
