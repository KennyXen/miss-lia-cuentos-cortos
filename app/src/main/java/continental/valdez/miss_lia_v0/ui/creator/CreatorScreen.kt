package continental.valdez.miss_lia_v0.ui.creator

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.viewmodel.compose.viewModel
import continental.valdez.miss_lia_v0.MissLiaApplication
import continental.valdez.miss_lia_v0.R
import continental.valdez.miss_lia_v0.data.canon.CanonCharacter
import continental.valdez.miss_lia_v0.data.canon.CanonEnding
import continental.valdez.miss_lia_v0.data.canon.CanonScene
import continental.valdez.miss_lia_v0.data.creator.CircularPaging
import continental.valdez.miss_lia_v0.data.creator.PairSelection
import continental.valdez.miss_lia_v0.data.creator.StoryChoices
import continental.valdez.miss_lia_v0.data.library.LibraryImageSource
import continental.valdez.miss_lia_v0.ui.components.BadgeIcon
import continental.valdez.miss_lia_v0.ui.components.LibraryImage
import continental.valdez.miss_lia_v0.ui.components.RoundIconButton
import continental.valdez.miss_lia_v0.ui.components.SquareIcon
import continental.valdez.miss_lia_v0.ui.theme.BackgroundMiddle
import continental.valdez.miss_lia_v0.ui.theme.CardWhite
import continental.valdez.miss_lia_v0.ui.theme.CreatorBackgroundBrush
import continental.valdez.miss_lia_v0.ui.theme.InkBrown
import continental.valdez.miss_lia_v0.ui.theme.SelectionBlue
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Central card full size; side cards shrink to this. */
private const val SIDE_SCALE = 0.72f

/** DESIGN.md: side cards tilt ±4°. */
private const val TILT_DEGREES = 4f

/** White border of every carousel card. */
private val CARD_BORDER = 6.dp

private val CARD_SHAPE = RoundedCornerShape(28.dp)
private val CARD_INNER_SHAPE = RoundedCornerShape(24.dp)

/**
 * Creator screen of DESIGN.md:
 * pair tray, character carousel, place carousel, endings tray, dice and play.
 *
 * Everything the child needs is a big card or one of the two round buttons;
 * nothing has to be read.
 */
@Composable
fun CreatorScreen(
    onPlay: (StoryChoices) -> Unit,
    onOpenParentalGate: () -> Unit = {},
    onRestTime: () -> Unit = {},
    modifier: Modifier = Modifier,
    clearSelection: Boolean = false,
    onClearSelectionHandled: () -> Unit = {},
    viewModel: CreatorViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val application = LocalContext.current.applicationContext as MissLiaApplication
    val settingsRepository = application.settingsRepository

    LaunchedEffect(viewModel) {
        viewModel.openStory.collect { choices ->
            // HU-12: when the daily limit is over, «Jugar» leads to the rest
            // screen instead of starting another story.
            if (settingsRepository.settings.value.isDailyLimitReached) {
                onRestTime()
            } else {
                onPlay(choices)
            }
        }
    }
    // «Terminar historia» comes back with this flag set: start from scratch.
    LaunchedEffect(clearSelection) {
        if (clearSelection) {
            viewModel.clearSelection()
            onClearSelectionHandled()
        }
    }
    // Refresh the daily usage when coming back from the storyteller or rest screen.
    LaunchedEffect(Unit) {
        settingsRepository.refresh()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CreatorBackgroundBrush),
    ) {
        when {
            state.loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = SelectionBlue)
            }

            state.error != null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.error.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }

            else -> CreatorContent(
                state = state,
                onOpenParentalGate = onOpenParentalGate,
                onToggleCharacter = viewModel::toggleCharacter,
                onSelectScene = viewModel::selectScene,
                onSelectEnding = viewModel::selectEnding,
                onDice = viewModel::rollDice,
                onPlay = viewModel::play,
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
            )
        }
    }
}

@Composable
private fun CreatorContent(
    state: CreatorUiState,
    onOpenParentalGate: () -> Unit,
    onToggleCharacter: (String) -> Unit,
    onSelectScene: (String) -> Unit,
    onSelectEnding: (String) -> Unit,
    onDice: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val contentHeight = maxHeight - 16.dp
        // DESIGN.md: three near-square ending tiles of about 96 dp. The tray
        // keeps that size and centres itself instead of stretching the tiles.
        val endingTile = (
            maxWidth - 40.dp - ENDING_TRAY_PADDING * 2 - ENDING_TILE_GAP * 2
            ) / 3
        val endingTileSize = endingTile.coerceAtMost(ENDING_TILE_MAX)
        val endingsHeight = endingTileSize + ENDING_TRAY_PADDING * 2
        val carouselSpace = (
            contentHeight - HEADER_HEIGHT - TRAY_HEIGHT - endingsHeight - ACTIONS_HEIGHT - SECTION_GAP
            ).coerceAtLeast(190.dp)

        val characterHeight = carouselSpace * 0.62f
        val sceneHeight = carouselSpace - characterHeight
        val characterCardWidth = ((characterHeight - 8.dp) / 1.38f).coerceAtLeast(96.dp)
        val sceneCardWidth = ((sceneHeight - 6.dp) * 1.22f).coerceAtLeast(96.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            CreatorHeader(
                onOpenParentalGate = onOpenParentalGate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HEADER_HEIGHT)
                    .padding(horizontal = 20.dp),
            )

            PairTray(
                pair = state.pair,
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TRAY_HEIGHT)
                    .padding(horizontal = 20.dp),
            )

            CharacterCarousel(
                characters = state.characters,
                images = state.characterImages,
                pair = state.pair,
                cardWidth = characterCardWidth,
                onToggle = onToggleCharacter,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(characterHeight),
            )

            SceneCarousel(
                scenes = state.scenes,
                images = state.sceneImages,
                selectedId = state.sceneId,
                cardWidth = sceneCardWidth,
                onSelect = onSelectScene,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sceneHeight),
            )

            EndingTray(
                endings = state.endings,
                selectedId = state.endingId,
                tileSize = endingTileSize,
                onSelect = onSelectEnding,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(endingsHeight)
                    .padding(horizontal = 20.dp),
            )

            CreatorActions(
                onDice = onDice,
                onPlay = onPlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ACTIONS_HEIGHT)
                    .padding(horizontal = 24.dp),
            )
        }
    }
}

private val HEADER_HEIGHT = 56.dp
private val TRAY_HEIGHT = 64.dp
private val ACTIONS_HEIGHT = 96.dp
private val SECTION_GAP = 24.dp
private val ENDING_TRAY_PADDING = 8.dp
private val ENDING_TILE_GAP = 8.dp
private val ENDING_TILE_MAX = 96.dp

@Composable
private fun CreatorHeader(
    onOpenParentalGate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.logo_miss),
            contentDescription = stringResource(R.string.creator_miss_logo),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.weight(1f))
        // Discreet adult access (HU-11): the only lock-like artwork available
        // is the gear of design/icons, so it opens the parental gate.
        RoundIconButton(
            icon = R.drawable.ic_gear,
            description = stringResource(R.string.parental_gate_open),
            onClick = onOpenParentalGate,
            size = 48.dp,
            modifier = Modifier.alpha(0.68f),
        )
    }
}

@Composable
private fun PairTray(
    pair: PairSelection,
    state: CreatorUiState,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .shadow(10.dp, RoundedCornerShape(28.dp))
                .background(CardWhite, RoundedCornerShape(28.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PairAvatar(
                character = state.character(pair.mainId),
                image = pair.mainId?.let { state.characterImages[it] },
                badge = if (pair.mainId != null) R.drawable.ic_crown else null,
                badgeDescription = stringResource(R.string.creator_character_main),
            )
            Text(
                text = "+",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = InkBrown.copy(alpha = 0.75f),
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            PairAvatar(
                character = state.character(pair.companionId),
                image = pair.companionId?.let { state.characterImages[it] },
                badge = if (pair.companionId != null) R.drawable.ic_star_badge else null,
                badgeDescription = stringResource(R.string.creator_character_companion),
            )
        }
    }
}

@Composable
private fun PairAvatar(
    character: CanonCharacter?,
    image: LibraryImageSource?,
    badge: Int?,
    badgeDescription: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(48.dp)) {
        if (character == null) {
            EmptyAvatar(size = 48.dp)
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(BackgroundMiddle),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) {
                    LibraryImage(
                        source = image,
                        contentDescription = character.displayName,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp),
                    )
                } else {
                    Text(
                        text = character.displayName.take(1),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = InkBrown,
                    )
                }
            }
        }

        if (badge != null) {
            BadgeIcon(
                icon = badge,
                contentDescription = badgeDescription,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 7.dp, y = (-5).dp),
                size = 23.dp,
            )
        }
    }
}

@Composable
private fun EmptyAvatar(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    color = InkBrown.copy(alpha = 0.35f),
                    radius = this.size.minDimension / 2f - 1.dp.toPx(),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)),
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "+",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = InkBrown.copy(alpha = 0.55f),
        )
    }
}

@Composable
private fun CharacterCarousel(
    characters: List<CanonCharacter>,
    images: Map<String, LibraryImageSource>,
    pair: PairSelection,
    cardWidth: Dp,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (characters.isEmpty()) return

    val initialRealIndex = characters
        .indexOfFirst { it.id == pair.mainId || it.id == pair.companionId }
        .coerceAtLeast(0)
    val pagerState = rememberPagerState(
        initialPage = CircularPaging.centeredPage(initialRealIndex, characters.size),
    ) { CircularPaging.PAGE_COUNT }

    // Main character in the centre, also when the dice or the play button
    // changed the pair while this screen was not showing.
    val focusId = pair.mainId ?: pair.companionId
    LaunchedEffect(focusId, pair.companionId, characters.size) {
        val targetRealIndex = characters
            .indexOfFirst { it.id == focusId }
            .takeIf { it >= 0 }
            ?: 0
        pagerState.animateScrollToPage(
            CircularPaging.nearestPage(
                currentPage = pagerState.currentPage,
                targetRealIndex = targetRealIndex,
                size = characters.size,
            ),
        )
    }

    BoxWithConstraints(modifier = modifier) {
        val sidePadding = ((maxWidth - cardWidth) / 2).coerceAtLeast(0.dp)

        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(cardWidth),
            contentPadding = PaddingValues(horizontal = sidePadding),
            beyondViewportPageCount = 1,
            key = { page -> page },
        ) { page ->
            val character = characters[CircularPaging.realIndex(page, characters.size)]
            val role = when (character.id) {
                pair.mainId -> CharacterRole.MAIN
                pair.companionId -> CharacterRole.COMPANION
                else -> null
            }

            val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val distance = abs(offset).coerceAtMost(1f)
            val scale = lerp(1f, SIDE_SCALE, distance)
            val tilt = -offset.coerceIn(-1f, 1f) * TILT_DEGREES

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                CharacterCard(
                    character = character,
                    image = images[character.id],
                    role = role,
                    onClick = { onToggle(character.id) },
                    modifier = Modifier
                        .width(cardWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            rotationZ = tilt
                            translationX = offset.coerceIn(-1f, 1f) * size.width * (1f - scale) * 0.35f
                        },
                )
            }
        }
    }
}

@Composable
private fun CharacterCard(
    character: CanonCharacter,
    image: LibraryImageSource?,
    role: CharacterRole?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .shadow(8.dp, CARD_SHAPE, clip = false)
                .clip(CARD_SHAPE)
                .background(CardWhite)
                .clickable(
                    onClickLabel = stringResource(R.string.creator_select_character, character.displayName),
                    onClick = onClick,
                )
                .padding(CARD_BORDER),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CARD_INNER_SHAPE)
                    .background(BackgroundMiddle),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) {
                    LibraryImage(
                        source = image,
                        contentDescription = character.displayName,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                    )
                } else {
                    Placeholder(
                        name = character.displayName,
                        detail = character.species,
                    )
                }
            }
        }

        val badge = when (role) {
            CharacterRole.MAIN -> R.drawable.ic_crown
            CharacterRole.COMPANION -> R.drawable.ic_star_badge
            null -> null
        }
        if (badge != null) {
            BadgeIcon(
                icon = badge,
                contentDescription = stringResource(
                    when (role) {
                        CharacterRole.MAIN -> R.string.creator_character_main
                        else -> R.string.creator_character_companion
                    },
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                size = 28.dp,
            )
        }
    }
}

@Composable
private fun SceneCarousel(
    scenes: List<CanonScene>,
    images: Map<String, LibraryImageSource>,
    selectedId: String?,
    cardWidth: Dp,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (scenes.isEmpty()) return

    val initialRealIndex = scenes.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val pagerState = rememberPagerState(
        initialPage = CircularPaging.centeredPage(initialRealIndex, scenes.size),
    ) { CircularPaging.PAGE_COUNT }
    val scope = rememberCoroutineScope()

    // Keep the chosen place in the centre, also after the dice picked one.
    LaunchedEffect(selectedId, scenes.size) {
        val targetRealIndex = scenes
            .indexOfFirst { it.id == selectedId }
            .takeIf { it >= 0 }
            ?: 0
        pagerState.animateScrollToPage(
            CircularPaging.nearestPage(
                currentPage = pagerState.currentPage,
                targetRealIndex = targetRealIndex,
                size = scenes.size,
            ),
        )
    }

    BoxWithConstraints(modifier = modifier) {
        val sidePadding = ((maxWidth - cardWidth) / 2).coerceAtLeast(0.dp)

        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(cardWidth),
            contentPadding = PaddingValues(horizontal = sidePadding),
            beyondViewportPageCount = 1,
            key = { page -> page },
        ) { page ->
            val scene = scenes[CircularPaging.realIndex(page, scenes.size)]
            val selected = scene.id == selectedId
            val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val distance = abs(offset).coerceAtMost(1f)
            val scale = lerp(1f, SIDE_SCALE, distance)
            val tilt = -offset.coerceIn(-1f, 1f) * TILT_DEGREES

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                SceneCard(
                    scene = scene,
                    image = images[scene.id],
                    selected = selected,
                    onClick = {
                        onSelect(scene.id)
                        scope.launch { pagerState.animateScrollToPage(page) }
                    },
                    modifier = Modifier
                        .width(cardWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            rotationZ = tilt
                            translationX = offset.coerceIn(-1f, 1f) * size.width * (1f - scale) * 0.35f
                        },
                )
            }
        }
    }
}

@Composable
private fun SceneCard(
    scene: CanonScene,
    image: LibraryImageSource?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(8.dp, CARD_SHAPE, clip = false)
                .clip(CARD_SHAPE)
                .background(CardWhite)
                .clickable(
                    onClickLabel = stringResource(R.string.creator_select_scene, scene.name),
                    onClick = onClick,
                )
                .padding(CARD_BORDER),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CARD_INNER_SHAPE)
                    .background(BackgroundMiddle),
                contentAlignment = Alignment.Center,
            ) {
                if (image != null) {
                    LibraryImage(
                        source = image,
                        contentDescription = scene.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                    )
                } else {
                    Placeholder(name = scene.name, detail = null)
                }
            }
        }

        if (selected) {
            BadgeIcon(
                icon = R.drawable.ic_check_blue,
                contentDescription = stringResource(R.string.creator_selected),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                size = 26.dp,
            )
        }
    }
}

@Composable
private fun EndingTray(
    endings: List<CanonEnding>,
    selectedId: String?,
    tileSize: Dp,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (endings.isEmpty()) return

    val trayWidth = tileSize * endings.size +
        ENDING_TILE_GAP * (endings.size - 1) +
        ENDING_TRAY_PADDING * 2
    val iconSize = (tileSize * 0.46f).coerceIn(34.dp, 44.dp)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .width(trayWidth)
                .fillMaxHeight()
                .shadow(10.dp, RoundedCornerShape(28.dp))
                .background(CardWhite, RoundedCornerShape(28.dp))
                .padding(ENDING_TRAY_PADDING),
            horizontalArrangement = Arrangement.spacedBy(ENDING_TILE_GAP),
        ) {
            endings.forEach { ending ->
                EndingTile(
                    ending = ending,
                    selected = ending.id == selectedId,
                    iconSize = iconSize,
                    onClick = { onSelect(ending.id) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun EndingTile(
    ending: CanonEnding,
    selected: Boolean,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val iconRes = remember(ending.icon) {
        context.resources.getIdentifier(ending.icon, "drawable", context.packageName)
    }
    val gradient = remember(ending.gradient) { parseGradient(ending.gradient) }
    val shape = RoundedCornerShape(22.dp)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .then(
                    if (gradient.isNotEmpty()) {
                        Modifier.background(
                            brush = if (selected) {
                                Brush.verticalGradient(gradient)
                            } else {
                                Brush.verticalGradient(gradient.map { it.copy(alpha = 0.35f) })
                            },
                        )
                    } else {
                        Modifier.background(CardWhite)
                    },
                )
                .then(if (selected) Modifier.border(3.dp, SelectionBlue, shape) else Modifier)
                .clickable(
                    onClickLabel = stringResource(R.string.creator_select_ending, ending.name),
                    onClick = onClick,
                )
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (iconRes != 0) {
                    SquareIcon(
                        icon = iconRes,
                        contentDescription = null,
                        size = iconSize,
                    )
                }
                Text(
                    text = ending.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = InkBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (selected) {
            BadgeIcon(
                icon = R.drawable.ic_check_blue,
                contentDescription = stringResource(R.string.creator_selected),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-4).dp),
                size = 22.dp,
            )
        }
    }
}

@Composable
private fun CreatorActions(
    onDice: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        RoundIconButton(
            icon = R.drawable.ic_dice,
            description = stringResource(R.string.creator_dice),
            onClick = onDice,
            size = 72.dp,
        )
        RoundIconButton(
            icon = R.drawable.ic_play,
            description = stringResource(R.string.creator_play),
            onClick = onPlay,
            size = 96.dp,
        )
    }
}

@Composable
private fun Placeholder(name: String, detail: String?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = InkBrown,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = InkBrown.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private enum class CharacterRole { MAIN, COMPANION }

private fun parseGradient(hexColors: List<String>): List<Color> = hexColors.mapNotNull { hex ->
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}
