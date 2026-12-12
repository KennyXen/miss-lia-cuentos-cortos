package continental.valdez.miss_lia_v0.ui.storyteller

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import continental.valdez.miss_lia_v0.BuildConfig
import continental.valdez.miss_lia_v0.MissLiaApplication
import continental.valdez.miss_lia_v0.R
import continental.valdez.miss_lia_v0.data.canon.CanonEnding
import continental.valdez.miss_lia_v0.data.canon.CanonRepository
import continental.valdez.miss_lia_v0.data.canon.CharacterCalibration
import continental.valdez.miss_lia_v0.data.canon.toCanonJson
import continental.valdez.miss_lia_v0.data.canon.withCalibration
import continental.valdez.miss_lia_v0.data.tts.AndroidStoryNarrator
import continental.valdez.miss_lia_v0.ui.components.BadgeIcon
import continental.valdez.miss_lia_v0.ui.components.ComposedScene
import continental.valdez.miss_lia_v0.ui.components.RoundIconButton
import continental.valdez.miss_lia_v0.ui.components.SquareIcon
import continental.valdez.miss_lia_v0.ui.rest.RestTimeScreen
import continental.valdez.miss_lia_v0.ui.theme.CardWhite
import continental.valdez.miss_lia_v0.ui.theme.HappyEndingBrush
import continental.valdez.miss_lia_v0.ui.theme.InkBrown
import continental.valdez.miss_lia_v0.ui.theme.ProgressDotActive
import continental.valdez.miss_lia_v0.ui.theme.ResumeGreen
import continental.valdez.miss_lia_v0.ui.theme.SelectionBlue
import continental.valdez.miss_lia_v0.ui.theme.StarBadgeOrange
import continental.valdez.miss_lia_v0.ui.theme.WaveBlue
import continental.valdez.miss_lia_v0.ui.theme.WaveLilac
import continental.valdez.miss_lia_v0.ui.theme.WavePink
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * Storyteller screen of DESIGN.md: header, framed composed illustration, four
 * progress dots, Miss with the voice wave and the two action cards.
 *
 * The child never reads: the four paragraphs live in the state, Miss narrates
 * them in order and the frame (or the dots) moves to the next one. The English
 * word of the paragraph sparkles in the top-right corner of the frame (RF-13)
 * and is highlighted while the narrator pronounces it. The wave animates while
 * Miss speaks; tapping it silences her or repeats the paragraph, and tapping
 * Miss repeats it too.
 *
 * In debug, a long press on the frame opens the calibration panel and a long
 * press on Miss opens the paragraph inspection dialog.
 */
@Composable
fun StorytellerScreen(
    mainId: String?,
    companionId: String?,
    sceneId: String?,
    endingId: String?,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onOpenParentalGate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val application = context.applicationContext as MissLiaApplication

    val viewModel: StorytellerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                StorytellerViewModel(
                    resources = LibraryStorytellerResources(application),
                    storyEngine = application.storyRepository,
                    storyNarrator = AndroidStoryNarrator(application),
                    mainId = mainId,
                    companionId = companionId,
                    endingId = endingId,
                    initialSceneId = sceneId,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsState()

    val settingsRepository = application.settingsRepository
    val parentalSettings by settingsRepository.settings.collectAsState()
    var restTime by rememberSaveable { mutableStateOf(false) }

    // HU-13: the speed chosen in the parental settings reaches the TTS engine.
    LaunchedEffect(parentalSettings.narrationRate) {
        viewModel.setNarrationRate(parentalSettings.narrationRate)
    }

    // HU-12: the child finishes the story on screen and then goes to rest.
    LaunchedEffect(state.actionsEnabled, parentalSettings.isDailyLimitReached) {
        if (state.actionsEnabled && parentalSettings.isDailyLimitReached) {
            viewModel.stopNarration()
            restTime = true
        }
    }

    // If a parent raised the limit from the rest screen, the story is available
    // again without leaving the storyteller.
    LaunchedEffect(parentalSettings.isDailyLimitReached) {
        if (!parentalSettings.isDailyLimitReached) restTime = false
    }

    // SESION_USO: counts the reading time while this screen is visible.
    LaunchedEffect(restTime) {
        if (!restTime) settingsRepository.trackUsage()
    }

    // HU-08: the system Back behaves like the `<` button of the header.
    BackHandler { viewModel.onBackRequested() }

    // The ViewModel decides when the story is over; here we only navigate.
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                StorytellerEvent.ExitToCreator -> onBack()
            }
        }
    }

    // Leaving the screen (back to the creator) must silence Miss immediately.
    DisposableEffect(viewModel) {
        onDispose { viewModel.stopNarration() }
    }

    // The loading screen is debounced: a fast story never paints it. Once it is
    // visible it stays at least a second, while the model works in the
    // background from the first frame.
    val preparing = (state.loading || state.isGenerating) && state.error == null
    val hasStory = state.paragraphs.isNotEmpty()
    var loadingVisible by remember { mutableStateOf(false) }
    var loadingShownAt by remember { mutableStateOf(0L) }
    var fullScreenLoading by remember { mutableStateOf(false) }

    LaunchedEffect(preparing, state.error) {
        if (state.error != null) {
            loadingVisible = false
            return@LaunchedEffect
        }
        if (preparing) {
            fullScreenLoading = !hasStory
            delay(LOADING_SHOW_DELAY_MS)
            loadingShownAt = SystemClock.elapsedRealtime()
            loadingVisible = true
        } else if (loadingVisible) {
            val elapsed = SystemClock.elapsedRealtime() - loadingShownAt
            if (elapsed < LOADING_MIN_VISIBLE_MS) {
                delay(LOADING_MIN_VISIBLE_MS - elapsed)
            }
            loadingVisible = false
        }
    }

    val phase = when {
        state.error != null -> StorytellerPhase.Error
        loadingVisible && fullScreenLoading -> StorytellerPhase.Loading
        state.loading -> StorytellerPhase.Preparing
        state.isGenerating && !hasStory -> StorytellerPhase.Preparing
        else -> StorytellerPhase.Content
    }

    // Paragraph narration only starts once the story is on screen, never behind
    // Miss's loading card.
    val storyOnScreen = phase == StorytellerPhase.Content &&
        !loadingVisible &&
        !state.isGenerating &&
        hasStory
    LaunchedEffect(storyOnScreen) {
        if (storyOnScreen) {
            delay(PHASE_FADE_MS.toLong())
            viewModel.onStoryVisible()
        }
    }

    val background = remember(state.ending) { endingBrush(state.ending) }
    val iconRes = remember(state.ending, context) {
        state.ending?.let { ending ->
            context.resources.getIdentifier(ending.icon, "drawable", context.packageName)
        } ?: 0
    }

    var showCalibration by remember { mutableStateOf(false) }
    var showInspection by rememberSaveable { mutableStateOf(false) }
    var savedPath by remember { mutableStateOf<String?>(null) }
    var saveFailed by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val calibration = remember { mutableStateMapOf<String, CharacterCalibration>() }

    fun valueOf(id: String): CharacterCalibration {
        calibration[id]?.let { return it }
        val character = state.main?.character?.takeIf { it.id == id }
            ?: state.companion?.character?.takeIf { it.id == id }
        return character?.let { CharacterCalibration(it.scale, it.dy) }
            ?: CharacterCalibration(scale = 1f, dy = 0f)
    }

    fun openCalibration() {
        listOfNotNull(state.main, state.companion).forEach { composed ->
            val id = composed.character.id
            if (calibration[id] == null) {
                calibration[id] = CharacterCalibration(composed.character.scale, composed.character.dy)
            }
        }
        savedPath = null
        saveFailed = false
        copied = false
        showCalibration = true
    }

    fun calibratedJson(): String? {
        val base = runCatching { CanonRepository.load(context) }.getOrNull() ?: return null
        return base.withCalibration(calibration).toCanonJson()
    }

    fun saveCanon() {
        val text = calibratedJson()
        if (text == null) {
            savedPath = null
            saveFailed = true
            return
        }
        val directory = context.getExternalFilesDir(null) ?: context.filesDir
        val file = File(directory, "canon.json")
        val saved = runCatching { file.writeText(text) }.isSuccess
        savedPath = if (saved) file.absolutePath else null
        saveFailed = !saved
    }

    fun copyCanon() {
        val text = calibratedJson() ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("canon.json", text))
        copied = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background),
    ) {
        Crossfade(
            targetState = phase,
            animationSpec = tween(PHASE_FADE_MS),
            label = "storytellerPhase",
        ) { currentPhase ->
            when (currentPhase) {
                StorytellerPhase.Preparing -> Spacer(Modifier.fillMaxSize())

                StorytellerPhase.Loading -> StoryLoadingScreen(
                    modifier = Modifier.fillMaxSize(),
                )

                StorytellerPhase.Error -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.storyteller_error),
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkBrown,
                        textAlign = TextAlign.Center,
                    )
                }

                StorytellerPhase.Content -> StorytellerContent(
                    state = state,
                    iconRes = iconRes,
                    calibration = calibration,
                    showGeneratingOverlay = loadingVisible && !fullScreenLoading,
                    onWaveTap = {
                        when {
                            state.isPaused -> viewModel.togglePause()
                            state.isSpeaking -> viewModel.stopNarration()
                            else -> viewModel.repeatParagraph()
                        }
                    },
                    onTogglePause = viewModel::togglePause,
                    onRepeat = viewModel::repeatParagraph,
                    onAdvance = viewModel::nextParagraph,
                    onBackRequested = viewModel::onBackRequested,
                    onFinish = onFinish,
                    onContinue = viewModel::continueAdventure,
                    onInspectParagraph = if (BuildConfig.DEBUG) {
                        { showInspection = true }
                    } else {
                        null
                    },
                    onOpenCalibration = if (BuildConfig.DEBUG) ::openCalibration else null,
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding(),
                )
            }
        }

        if (BuildConfig.DEBUG && showCalibration) {
            CalibrationPanel(
                characters = listOfNotNull(state.main?.character, state.companion?.character),
                values = calibration,
                savedPath = savedPath,
                saveFailed = saveFailed,
                copied = copied,
                onScaleChange = { id, scale ->
                    calibration[id] = valueOf(id).copy(scale = scale)
                    savedPath = null
                    saveFailed = false
                    copied = false
                },
                onDyChange = { id, dy ->
                    calibration[id] = valueOf(id).copy(dy = dy)
                    savedPath = null
                    saveFailed = false
                    copied = false
                },
                onSave = ::saveCanon,
                onCopy = ::copyCanon,
                onDismiss = { showCalibration = false },
                preview = { previewModifier ->
                    ComposedScene(
                        scene = state.scene,
                        sceneImage = state.sceneImage,
                        main = state.main,
                        companion = state.companion,
                        contentDescription = stringResource(R.string.storyteller_composition_fallback),
                        calibration = calibration,
                        modifier = previewModifier.aspectRatio(1f),
                    )
                },
            )
        }

        if (BuildConfig.DEBUG && showInspection) {
            ParagraphInspectionDialog(
                state = state,
                onDismiss = { showInspection = false },
            )
        }

        if (state.showExitConfirmation) {
            ExitConfirmationDialog(
                onContinueListening = viewModel::dismissExitConfirmation,
                onExitToCreator = viewModel::confirmExitToCreator,
            )
        }

        if (restTime) {
            RestTimeScreen(
                onOpenParentalGate = onOpenParentalGate,
                onBackToCreator = onFinish,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun StorytellerContent(
    state: StorytellerUiState,
    iconRes: Int,
    calibration: Map<String, CharacterCalibration>,
    showGeneratingOverlay: Boolean,
    onWaveTap: () -> Unit,
    onTogglePause: () -> Unit,
    onRepeat: () -> Unit,
    onAdvance: () -> Unit,
    onBackRequested: () -> Unit,
    onFinish: () -> Unit,
    onContinue: () -> Unit,
    onInspectParagraph: (() -> Unit)?,
    onOpenCalibration: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val sceneName = state.scene?.name
    val mainName = state.main?.character?.displayName
    val companionName = state.companion?.character?.displayName
    val description = when {
        sceneName != null && mainName != null && companionName != null ->
            stringResource(R.string.storyteller_composition, mainName, sceneName, companionName)

        sceneName != null -> stringResource(R.string.storyteller_scene, sceneName)
        else -> stringResource(R.string.storyteller_composition_fallback)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        // DESIGN.md: the square frame and the two action cards. The frame takes
        // the leftover height; the cards keep a stable share of the screen.
        val cardWidth = (maxWidth - ACTIONS_GAP) / 2
        val actionsHeight = (maxHeight * ACTIONS_HEIGHT_FRACTION)
            .coerceIn(ACTIONS_MIN_HEIGHT, cardWidth)

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HEADER_HEIGHT),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(
                    icon = R.drawable.ic_back,
                    description = stringResource(R.string.storyteller_back),
                    onClick = onBackRequested,
                )
                Spacer(Modifier.weight(1f))
                EndingBadge(ending = state.ending, iconRes = iconRes)
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val side = minOf(maxWidth * FRAME_WIDTH_FRACTION, maxHeight)
                    SceneFrame(
                        state = state,
                        description = description,
                        calibration = calibration,
                        showGeneratingOverlay = showGeneratingOverlay,
                        onAdvance = onAdvance,
                        onOpenCalibration = onOpenCalibration,
                        modifier = Modifier
                            .size(side)
                            .align(Alignment.Center),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            ProgressDots(
                currentIndex = state.currentParagraphIndex,
                isGenerating = state.isGenerating,
                onAdvance = onAdvance,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            VoiceRow(
                speaking = state.isSpeaking,
                paused = state.isPaused,
                narrationEnabled = !state.isGenerating && state.paragraphs.isNotEmpty(),
                onWaveTap = onWaveTap,
                onTogglePause = onTogglePause,
                onRepeat = onRepeat,
                onInspectParagraph = onInspectParagraph,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VOICE_ROW_HEIGHT),
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(actionsHeight),
                horizontalArrangement = Arrangement.spacedBy(ACTIONS_GAP),
            ) {
                StoryAction(
                    icon = R.drawable.ic_check_green,
                    label = stringResource(R.string.storyteller_finish),
                    enabled = state.actionsEnabled,
                    onClick = onFinish,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                StoryAction(
                    icon = R.drawable.ic_footprints_arrow,
                    label = stringResource(R.string.storyteller_continue),
                    enabled = state.actionsEnabled,
                    onClick = onContinue,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun EndingBadge(ending: CanonEnding?, iconRes: Int) {
    if (ending == null || iconRes == 0) return

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(CardWhite),
        contentAlignment = Alignment.Center,
    ) {
        SquareIcon(
            icon = iconRes,
            contentDescription = stringResource(R.string.storyteller_ending_icon, ending.name),
            size = 40.dp,
        )
    }
}

@Composable
private fun SceneFrame(
    state: StorytellerUiState,
    description: String,
    calibration: Map<String, CharacterCalibration>,
    showGeneratingOverlay: Boolean,
    onAdvance: () -> Unit,
    onOpenCalibration: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val advanceLabel = stringResource(R.string.storyteller_next_paragraph)
    val gestures = Modifier.pointerInput(onAdvance, onOpenCalibration, state.isGenerating) {
        detectTapGestures(
            onTap = { if (!state.isGenerating) onAdvance() },
            onLongPress = onOpenCalibration?.let { callback -> { _ -> callback() } },
        )
    }

    Box(
        modifier = modifier
            .shadow(16.dp, RoundedCornerShape(28.dp))
            .background(CardWhite, RoundedCornerShape(28.dp))
            .then(gestures)
            .semantics {
                contentDescription = description
                role = Role.Button
                onClick(label = advanceLabel) {
                    if (state.isGenerating) {
                        false
                    } else {
                        onAdvance()
                        true
                    }
                }
            }
            .padding(FRAME_BORDER)
            .clip(RoundedCornerShape(20.dp)),
    ) {
        ComposedScene(
            scene = state.scene,
            sceneImage = state.sceneImage,
            main = state.main,
            companion = state.companion,
            contentDescription = description,
            calibration = calibration,
            modifier = Modifier.fillMaxSize(),
        )

        if (state.showEnglishFlash) {
            val word = state.targetEnglishWord.ifBlank {
                EnglishTags.word(state.currentParagraph).orEmpty()
            }
            if (word.isNotBlank()) {
                EnglishWordFlash(
                    word = word,
                    gloss = state.spanishGloss,
                    active = state.isEnglishSegmentActive,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = showGeneratingOverlay,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(PHASE_FADE_MS)),
            exit = fadeOut(tween(PHASE_FADE_MS)),
        ) {
            GeneratingOverlay(modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * RF-13: the English word sparkles in the top-right corner of the frame while
 * the current paragraph carries it. The gentle pulse is the «destello».
 */
@Composable
private fun EnglishWordFlash(
    word: String,
    gloss: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "englishWordFlash")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 1.14f else 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 380 else 700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "englishWordScale",
    )
    val description = stringResource(R.string.storyteller_english_word, word)

    Row(
        modifier = modifier
            .scale(pulse)
            .shadow(if (active) 16.dp else 8.dp, RoundedCornerShape(18.dp))
            .background(
                if (active) SelectionBlue.copy(alpha = 0.18f) else CardWhite,
                RoundedCornerShape(18.dp),
            )
            .border(
                width = if (active) 4.dp else 3.dp,
                color = if (active) StarBadgeOrange else SelectionBlue.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BadgeIcon(
            icon = R.drawable.ic_star_badge,
            contentDescription = null,
            size = if (active) 30.dp else 26.dp,
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                text = word,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (active) StarBadgeOrange else SelectionBlue,
            )
            if (gloss.isNotBlank()) {
                Text(
                    text = gloss,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkBrown,
                )
            }
        }
    }
}

/** Friendly wait while [continental.valdez.miss_lia_v0.data.story.StoryEngine] writes. */
@Composable
private fun GeneratingOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(CardWhite.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        LoadingMessage()
    }
}

/** Full-screen version of the wait, used before the story frame exists. */
@Composable
private fun StoryLoadingScreen(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        LoadingMessage()
    }
}

@Composable
private fun LoadingMessage() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.logo_miss),
            contentDescription = null,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.storyteller_generating),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = InkBrown,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

/**
 * Four dots, one per paragraph. The row keeps a 72 dp touch area and advances
 * to the next paragraph, so the child never needs to read a label.
 */
@Composable
private fun ProgressDots(
    currentIndex: Int,
    isGenerating: Boolean,
    onAdvance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = StorytellerUiState.PARAGRAPH_COUNT
    val description = stringResource(
        R.string.storyteller_paragraph_progress,
        (currentIndex + 1).coerceAtMost(total),
        total,
    )
    val advanceLabel = stringResource(R.string.storyteller_next_paragraph)

    Row(
        modifier = modifier
            .height(DOTS_ROW_HEIGHT)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                enabled = !isGenerating,
                role = Role.Button,
                onClickLabel = advanceLabel,
                onClick = onAdvance,
            )
            .semantics { contentDescription = description }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { index ->
            val active = index == currentIndex
            val done = index < currentIndex
            Box(
                modifier = Modifier
                    .size(if (active) 12.dp else 9.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            active -> ProgressDotActive
                            done -> ProgressDotActive.copy(alpha = 0.55f)
                            else -> CardWhite.copy(alpha = 0.75f)
                        },
                    ),
            )
        }
    }
}

@Composable
private fun VoiceRow(
    speaking: Boolean,
    paused: Boolean,
    narrationEnabled: Boolean,
    onWaveTap: () -> Unit,
    onTogglePause: () -> Unit,
    onRepeat: () -> Unit,
    onInspectParagraph: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val waveActive = speaking && !paused
    val waveDescription = stringResource(
        when {
            paused -> R.string.storyteller_wave_paused
            speaking -> R.string.storyteller_wave_listening
            else -> R.string.storyteller_wave_idle
        },
    )
    val repeatLabel = stringResource(R.string.storyteller_repeat_paragraph)
    val inspectLabel = stringResource(R.string.storyteller_inspect_title)
    val pauseLabel = stringResource(
        when {
            paused -> R.string.storyteller_resume_narration
            speaking -> R.string.storyteller_pause_narration
            else -> R.string.storyteller_replay_narration
        },
    )
    val pauseIcon = if (waveActive) R.drawable.ic_pause_rounded else R.drawable.ic_play_rounded

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The visible circle stays 40 dp (DESIGN.md); the touch target is 72 dp.
        Box(
            modifier = Modifier
                .size(72.dp)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = repeatLabel,
                    onLongClickLabel = if (onInspectParagraph != null) inspectLabel else null,
                    onLongClick = onInspectParagraph,
                    onClick = onRepeat,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CardWhite),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_miss),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        VoiceWave(
            active = waveActive,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = waveDescription,
                    onClick = onWaveTap,
                )
                .semantics { contentDescription = waveDescription },
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(56.dp)
                .alpha(if (narrationEnabled) 1f else 0.45f)
                .clip(CircleShape)
                .background(SelectionBlue)
                .clickable(
                    enabled = narrationEnabled,
                    role = Role.Button,
                    onClickLabel = pauseLabel,
                    onClick = onTogglePause,
                )
                .semantics { contentDescription = pauseLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(pauseIcon),
                contentDescription = null,
                tint = CardWhite,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/**
 * Wave of the mock: a ribbon with the pink → lilac → blue gradient.
 *
 * The phase only advances while [active]; pausing stops the frame loop while
 * the amplitude eases down to a thin, almost flat ribbon.
 */
@Composable
private fun VoiceWave(active: Boolean, modifier: Modifier = Modifier) {
    var phase by remember { mutableFloatStateOf(0f) }
    val amplitude by animateFloatAsState(
        targetValue = if (active) 1f else MIN_WAVE_AMPLITUDE,
        animationSpec = tween(durationMillis = WAVE_SETTLE_MS),
        label = "waveAmplitude",
    )

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var previous = 0L
        while (true) {
            withFrameNanos { now ->
                if (previous != 0L) {
                    phase += ((now - previous) / 1_000_000_000f) * WAVE_SPEED
                }
                previous = now
            }
        }
    }

    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas

        val centerY = size.height / 2f
        val path = Path()
        path.moveTo(0f, centerY)
        for (step in 0..WAVE_STEPS) {
            val t = step / WAVE_STEPS.toFloat()
            path.lineTo(size.width * t, centerY - halfWave(t, size.height, phase, amplitude))
        }
        for (step in WAVE_STEPS downTo 0) {
            val t = step / WAVE_STEPS.toFloat()
            path.lineTo(size.width * t, centerY + halfWave(t, size.height, phase, amplitude))
        }
        path.close()

        drawPath(
            path = path,
            brush = Brush.horizontalGradient(listOf(WavePink, WaveLilac, WaveBlue)),
        )
    }
}

private fun halfWave(t: Float, height: Float, phase: Float, amplitude: Float): Float {
    val envelope = sin(PI.toFloat() * t)
    val ripple = 0.55f + 0.45f * sin(t * 10f * PI.toFloat() + phase)
    return height / 2f * envelope * ripple * amplitude
}

/**
 * One of the two cards of the mock. It only reacts on the fourth paragraph
 * (RF-15): before that it stays visible but dimmed, so the layout never jumps.
 */
@Composable
private fun StoryAction(
    @DrawableRes icon: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .shadow(if (enabled) 10.dp else 0.dp, RoundedCornerShape(28.dp))
            .background(
                color = if (enabled) CardWhite else CardWhite.copy(alpha = 0.65f),
                shape = RoundedCornerShape(28.dp),
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BadgeIcon(
            icon = icon,
            contentDescription = null,
            size = 46.dp,
            modifier = Modifier.alpha(if (enabled) 1f else 0.45f),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = InkBrown.copy(alpha = if (enabled) 1f else 0.45f),
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/**
 * Debug-only dialog opened from Miss: the raw paragraph, the English word and
 * the fallback flag. It is the only place where the text is printed before the
 * narration phase.
 */
@Composable
private fun ParagraphInspectionDialog(
    state: StorytellerUiState,
    onDismiss: () -> Unit,
) {
    val total = StorytellerUiState.PARAGRAPH_COUNT
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.storyteller_inspect_close))
            }
        },
        title = { Text(stringResource(R.string.storyteller_inspect_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.storyteller_paragraph_progress,
                        (state.currentParagraphIndex + 1).coerceAtMost(total),
                        total,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkBrown,
                )
                Text(
                    text = BilingualTextFormatter.formatAnnotatedParagraph(
                        rawParagraph = state.currentParagraph.ifBlank { "—" },
                        highlightColor = StarBadgeOrange,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkBrown,
                )
                if (state.targetEnglishWord.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.storyteller_inspect_word,
                            state.targetEnglishWord,
                            state.spanishGloss.ifBlank { "—" },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SelectionBlue,
                    )
                }
                Text(
                    text = "Estado: ${if (state.isFallback) "FALLBACK" else "GENERATED"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkBrown.copy(alpha = 0.75f),
                )
                if (state.isFallback) {
                    val reasonLabel = state.fallbackReason
                        ?.takeIf { it.isNotBlank() }
                        ?.let { "Motivo: $it" }
                        ?: stringResource(R.string.storyteller_inspect_fallback)
                    Text(
                        text = reasonLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkBrown.copy(alpha = 0.7f),
                    )
                }
            }
        },
    )
}

/**
 * HU-08: white card over a dimmed story, with the official Miss Lia logo and
 * two round choices big enough for a child's hand.
 *
 * The artwork of `ic_play` and `ic_back` was exported with its own disk colour;
 * [recolorMatrix] shifts that colour to the green and blue of the sprint while
 * leaving the white glyph untouched, so no new icon is drawn.
 */
@Composable
private fun ExitConfirmationDialog(
    onContinueListening: () -> Unit,
    onExitToCreator: () -> Unit,
) {
    val continueLabel = stringResource(R.string.storyteller_exit_continue)
    val exitLabel = stringResource(R.string.storyteller_exit_back)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkBrown.copy(alpha = SCRIM_ALPHA))
            // Tapping the dimmed story is the harmless choice: keep listening.
            .pointerInput(onContinueListening) {
                detectTapGestures { onContinueListening() }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .widthIn(max = EXIT_CARD_MAX_WIDTH)
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(28.dp))
                .background(CardWhite, RoundedCornerShape(28.dp))
                // Taps on the card itself must not reach the scrim.
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.logo_miss),
                contentDescription = null,
                modifier = Modifier.size(104.dp),
            )
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ExitOption(
                    icon = R.drawable.ic_play,
                    artColor = PLAY_ART_GREEN,
                    buttonColor = ResumeGreen,
                    label = continueLabel,
                    buttonSize = 84.dp,
                    onClick = onContinueListening,
                )
                ExitOption(
                    icon = R.drawable.ic_back,
                    artColor = BACK_ART_BLUE,
                    buttonColor = SelectionBlue,
                    label = exitLabel,
                    buttonSize = 72.dp,
                    onClick = onExitToCreator,
                )
            }
        }
    }
}

/** One round choice of [ExitConfirmationDialog], label included. */
@Composable
private fun ExitOption(
    @DrawableRes icon: Int,
    artColor: Color,
    buttonColor: Color,
    label: String,
    buttonSize: Dp,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(EXIT_OPTION_WIDTH),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Both buttons share the same slot so their centres and labels line up.
        Box(
            modifier = Modifier.height(EXIT_BUTTON_SLOT),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = label,
                        onClick = onClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(icon),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(
                        recolorMatrix(source = artColor, target = buttonColor),
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(EXIT_ICON_OVERSHOOT),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = InkBrown,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/**
 * Maps the baked disk colour of an icon to [target] and keeps white (the glyph)
 * white, with a per-channel affine transform. `f(1) = 1` and `f(source) = target`
 * fix both coefficients, so the official artwork can wear the exact palette of
 * the sprint without exporting a new file.
 */
private fun recolorMatrix(source: Color, target: Color): ColorMatrix {
    val values = FloatArray(20)
    val from = floatArrayOf(source.red, source.green, source.blue)
    val to = floatArrayOf(target.red, target.green, target.blue)
    for (channel in 0..2) {
        val denominator = 1f - from[channel]
        if (denominator <= 0f) continue
        val scale = (1f - to[channel]) / denominator
        values[channel * 5 + channel] = scale
        values[channel * 5 + 4] = 255f * (1f - scale)
    }
    values[18] = 1f // alpha stays untouched
    return ColorMatrix(values)
}

/** White border of the framed illustration, per DESIGN.md. */
private val FRAME_BORDER = 8.dp

private val HEADER_HEIGHT = 56.dp
private val VOICE_ROW_HEIGHT = 72.dp
private val DOTS_ROW_HEIGHT = 72.dp
private val ACTIONS_GAP = 12.dp

/** Height the two cards keep even on a very short screen. */
private val ACTIONS_MIN_HEIGHT = 96.dp

/** Share of the screen height the two cards may take. */
private const val ACTIONS_HEIGHT_FRACTION = 0.20f

/** DESIGN.md: the square frame is most of the width; the height caps it. */
private const val FRAME_WIDTH_FRACTION = 0.88f

private const val WAVE_STEPS = 96
private const val WAVE_SPEED = 5f

/** Ease from the moving wave to the thin ribbon of a paused narration. */
private const val WAVE_SETTLE_MS = 260

/** Amplitude of the still ribbon: visible, but clearly flat. */
private const val MIN_WAVE_AMPLITUDE = 0.06f

/** Baked disk colours of design/icons/ic_play.png and ic_back.png. */
private val PLAY_ART_GREEN = Color(0xFF41E56A)
private val BACK_ART_BLUE = Color(0xFF8EB6F1)

private val EXIT_CARD_MAX_WIDTH = 360.dp
private val EXIT_OPTION_WIDTH = 120.dp
private val EXIT_BUTTON_SLOT = 84.dp
private const val EXIT_ICON_OVERSHOOT = 1.22f
private const val SCRIM_ALPHA = 0.55f

/** Debounce before Miss's loading card appears. */
private const val LOADING_SHOW_DELAY_MS = 250L

/** Once visible, the loading card is never shown for less than this. */
private const val LOADING_MIN_VISIBLE_MS = 1000L

/** Duration of the loading -> story crossfade. */
private const val PHASE_FADE_MS = 250

private enum class StorytellerPhase { Preparing, Loading, Content, Error }

/** Background gradient of the chosen ending, or the happy ending by default. */
private fun endingBrush(ending: CanonEnding?): Brush {
    val colors = ending?.gradient.orEmpty().mapNotNull { hex ->
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
    }
    return if (colors.size >= 2) Brush.verticalGradient(colors) else HappyEndingBrush
}
