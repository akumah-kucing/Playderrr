// SearchScreen.kt

package com.playder.ui.screens.search

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.playder.ui.screens.Screens
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.utils.YouTubeUrlParser
import com.playder.LocalDatabase
import com.playder.LocalPlayerAwareWindowInsets
import com.playder.LocalPlayerConnection
import com.playder.R
import com.playder.constants.PauseSearchHistoryKey
import com.playder.constants.ProfilePicUriKey
import com.playder.db.entities.SearchHistory
import com.playder.models.toMediaMetadata
import com.playder.playback.queues.YouTubeQueue
import com.playder.recognition.MusicRecognitionService
import com.music.shazamkit.models.RecognitionStatus
import com.playder.ui.component.GlassState
import com.playder.ui.component.glassRoot
import com.playder.ui.theme.PlayderTheme
import com.playder.utils.rememberPreference
import com.playder.viewmodels.MoodAndGenresViewModel
import com.playder.viewmodels.coverKey
import com.playder.viewmodels.OnlineSearchSuggestionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLEncoder
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import com.playder.ui.component.navigateToTab

/** set on the search page's entry to open its field with the keyboard up */
private const val SearchFocusKey = "focusSearch"

/** opens the search page's field, ready to type (the Search tab's double tap) */
fun NavController.requestSearchFocus() {
    runCatching { getBackStackEntry(Screens.Search.route) }.getOrNull()
        ?.savedStateHandle?.set(SearchFocusKey, true)
}

@Composable
fun SearchScreen(
    navController: NavController,
    pureBlack: Boolean,
) {
    val database = LocalDatabase.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val playerConnection = LocalPlayerConnection.current
    val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)
    val offlineMode by rememberPreference(com.playder.constants.OfflineModeKey, defaultValue = false)
    val profilePicStr by rememberPreference(ProfilePicUriKey, defaultValue = "")

    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    var active by rememberSaveable { mutableStateOf(false) }
    var recognitionDialogOpen by remember { mutableStateOf(false) }
    var recognitionJob by remember { mutableStateOf<Job?>(null) }
    var recognitionHapticPulse by remember { mutableStateOf(0) }
    var microphoneCenter by remember { mutableStateOf(Offset.Zero) }
    var recognitionOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootCenter by remember { mutableStateOf(Offset.Zero) }
    val recognitionStatus by MusicRecognitionService.recognitionStatus.collectAsState()
    val audioAmplitude by MusicRecognitionService.audioAmplitude.collectAsState()
    val recognitionOrbProgress by animateFloatAsState(
        targetValue = if (recognitionDialogOpen) 1f else 0f,
        animationSpec = tween(650, delayMillis = 130, easing = FastOutSlowInEasing),
        label = "recognitionOrbMorph",
    )
    val microphoneSlotWidth by animateDpAsState(
        targetValue = if (recognitionDialogOpen) 0.dp else 48.dp,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "microphoneSlot",
    )
    val microphoneSpacerWidth by animateDpAsState(
        targetValue = if (recognitionDialogOpen) 0.dp else 8.dp,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "microphoneSpacer",
    )
    val backgroundZoom by animateFloatAsState(
        targetValue = if (recognitionDialogOpen) 1.06f else 1f,
        animationSpec = tween(900, delayMillis = 130, easing = FastOutSlowInEasing),
        label = "recognitionBackgroundZoom",
    )
    val backgroundBlur by animateDpAsState(
        targetValue = if (recognitionDialogOpen) 12.dp else 0.dp,
        animationSpec = tween(600, delayMillis = 180, easing = FastOutSlowInEasing),
        label = "recognitionBackgroundBlur",
    )

    val startRecognition: () -> Unit = {
        MusicRecognitionService.reset()
        recognitionDialogOpen = true
        recognitionJob = coroutineScope.launch {
            MusicRecognitionService.recognize(context)
        }
    }
    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecognition()
    }
    val dismissRecognition: () -> Unit = {
        if (recognitionStatus !is RecognitionStatus.Success) {
            recognitionDialogOpen = false
            recognitionJob?.cancel()
            recognitionJob = null
            MusicRecognitionService.reset()
        }
    }

    val suggestionViewModel: OnlineSearchSuggestionViewModel = hiltViewModel()
    val suggestionState by suggestionViewModel.viewState.collectAsState()

    LaunchedEffect(active, query.text) {
        if (active) suggestionViewModel.query.value = query.text
    }

    val browseListState = rememberLazyListState()
    val activeListState = rememberLazyListState()
    val glassState = remember { GlassState() }

    val collapse = rememberCollapseProgress(browseListState)

    val activeProgress = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(
            durationMillis = SearchCollapseDurationMs,
            easing = SearchCollapseEasing,
        ),
        label = "searchActive",
    )

    val progressProvider = remember(collapse, activeProgress) {
        { maxOf(collapse.value, activeProgress.value) }
    }

    val commit: (String) -> Unit = remember(navController, pauseSearchHistory, offlineMode) {
        { raw ->
            val text = raw.trim()
            if (offlineMode && text.isNotEmpty()) {
                // offline: the library results above are the whole search; stay on them
                focusManager.clearFocus()
            } else if (text.isNotEmpty()) {
                focusManager.clearFocus()
                active = false
                when (val parsed = YouTubeUrlParser.parse(text)) {
                    is YouTubeUrlParser.ParsedUrl.Video ->
                        playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = parsed.id)))

                    is YouTubeUrlParser.ParsedUrl.Artist ->
                        navController.navigate("artist/${parsed.id}")

                    null ->
                        navController.navigate("search/${URLEncoder.encode(text, "UTF-8")}")
                }
                if (!pauseSearchHistory) {
                    coroutineScope.launch(Dispatchers.IO) {
                        database.query { insert(SearchHistory(query = text)) }
                    }
                }
            }
        }
    }

    LaunchedEffect(recognitionDialogOpen, recognitionStatus) {
        when (val status = recognitionStatus) {
            is RecognitionStatus.Success -> if (recognitionDialogOpen) {
                recognitionHapticPulse++
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                delay(180)
                val title = status.result.title
                query = TextFieldValue(title, TextRange(title.length))
                if (offlineMode) {
                    active = true
                } else {
                    commit(title)
                }
                recognitionDialogOpen = false
                MusicRecognitionService.reset()
            }
            is RecognitionStatus.NoMatch, is RecognitionStatus.Error -> if (recognitionDialogOpen) {
                recognitionHapticPulse++
                haptic.performHapticFeedback(HapticFeedbackType.Reject)
            }
            else -> Unit
        }
    }

    LaunchedEffect(recognitionDialogOpen, recognitionOrbProgress) {
        if (recognitionDialogOpen && recognitionOrbProgress >= 1f) {
            recognitionHapticPulse++
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        }
    }

    BackHandler(enabled = recognitionDialogOpen) {
        dismissRecognition()
    }

    BackHandler(enabled = active) {
        active = false
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    LaunchedEffect(active) {
        if (active) {
            runCatching { focusRequester.requestFocus() }
        } else {
            keyboardController?.hide()
        }
    }

    // two taps on the Search tab ask for the field (requestSearchFocus). Read from this page's own
    // entry, the one the tab flags, so other pages opening don't recompose the search page
    val backStackEntry = androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current
        as? androidx.navigation.NavBackStackEntry
    val focusAsked = remember(backStackEntry) {
        backStackEntry?.savedStateHandle?.getStateFlow(SearchFocusKey, false)
    }?.collectAsState()
    LaunchedEffect(focusAsked?.value) {
        if (focusAsked?.value != true) return@LaunchedEffect
        backStackEntry?.savedStateHandle?.set(SearchFocusKey, false)
        if (active) {
            // already open: just bring the keyboard back
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            active = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recognitionJob?.cancel()
            MusicRecognitionService.reset()
            focusManager.clearFocus()
        }
    }

    val showBrowse by remember { derivedStateOf { activeProgress.value < 0.995f } }
    val showActive by remember { derivedStateOf { activeProgress.value > 0.005f } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SearchColors.page(pureBlack))
            .onGloballyPositioned {
                rootCenter = Offset(it.size.width / 2f, it.size.height / 2f)
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = backgroundZoom
                    scaleY = backgroundZoom
                }
                .blur(backgroundBlur)
                // recorded while scrolling too, so the bar's blur never drops out mid-scroll
                .glassRoot(glassState, isActive = { progressProvider() > 0.01f })
        ) {
            if (showBrowse) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 1f - activeProgress.value }
                ) {
                    SearchBrowseContent(
                        listState = browseListState,
                        navController = navController,
                    )
                }
            }
            if (showActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = activeProgress.value }
                ) {
                    SearchActiveContent(
                        listState = activeListState,
                        query = query.text,
                        state = suggestionState,
                        onFill = { text ->
                            query = TextFieldValue(text, TextRange(text.length))
                        },
                        onSubmit = commit,
                        onDeleteHistory = { entry ->
                            coroutineScope.launch(Dispatchers.IO) {
                                database.query { delete(entry) }
                            }
                        },
                        navController = navController,
                    )
                }
            }
        }

        SearchGlassTopBar(
            glassState = glassState,
            progressProvider = progressProvider,
            pureBlack = pureBlack,
            title = stringResource(R.string.search),
            trailing = {
                SearchAvatar(imageUrl = profilePicStr.ifBlank { null }, onClick = { navController.navigateToTab("settings") })
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    onSearch = commit,
                    placeholder = stringResource(R.string.search_any_tracks_albums_lyrics),
                    modifier = Modifier.weight(1f),
                    focused = active,
                    leading = if (active) {
                        {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back),
                                contentDescription = null,
                                tint = SearchColors.Secondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        active = false
                                        focusManager.clearFocus()
                                    },
                            )
                        }
                    } else {
                        null
                    },
                    trailing = if (query.text.isNotEmpty()) {
                        {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = null,
                                tint = SearchColors.Secondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { query = TextFieldValue("") },
                            )
                        }
                    } else {
                        null
                    },
                    focusRequester = focusRequester,
                    onFocusChanged = { focused -> if (focused) active = true },
                    readOnlyClick = if (!active) {
                        { active = true }
                    } else {
                        null
                    },
                )
                Spacer(Modifier.width(microphoneSpacerWidth))
                Box(
                    modifier = Modifier
                        .width(microphoneSlotWidth)
                        .height(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!recognitionDialogOpen) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (PlayderTheme.isDark) Color.White else Color.Black)
                                .clickable(role = Role.Button) {
                                    recognitionOrigin = microphoneCenter
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    active = false
                                    if (MusicRecognitionService.hasRecordPermission(context)) {
                                        startRecognition()
                                    } else {
                                        microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                                .onGloballyPositioned {
                                    microphoneCenter = it.positionInRoot() +
                                        Offset(it.size.width / 2f, it.size.height / 2f)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.wave),
                                contentDescription = stringResource(R.string.recognize_music),
                                tint = if (PlayderTheme.isDark) Color.Black else Color.White,
                            )
                        }
                    }
                }
            }
        }

        if (recognitionDialogOpen) {
            MusicRecognitionOverlay(
                status = recognitionStatus,
                amplitude = audioAmplitude,
                progress = recognitionOrbProgress,
                hapticPulse = recognitionHapticPulse,
                origin = recognitionOrigin,
                center = rootCenter,
                onDismiss = dismissRecognition,
            )
        }
    }
}

@Composable
private fun MusicRecognitionOverlay(
    status: RecognitionStatus,
    amplitude: Float,
    progress: Float,
    hapticPulse: Int,
    origin: Offset,
    center: Offset,
    onDismiss: () -> Unit,
) {
    val pulse by animateFloatAsState(
        targetValue = 1f + sqrt(amplitude.coerceIn(0f, 1f)) * 0.38f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f),
        label = "recognitionPulse",
    )
    val isFailed = status is RecognitionStatus.NoMatch || status is RecognitionStatus.Error
    val failureProgress by animateFloatAsState(
        targetValue = if (isFailed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
        label = "recognitionFailure",
    )
    val twitch = remember { Animatable(0f) }
    LaunchedEffect(hapticPulse) {
        if (hapticPulse > 0) {
            twitch.snapTo(0f)
            twitch.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 180
                    1f at 30
                    -0.7f at 60
                    0.4f at 95
                },
            )
        }
    }
    val dark = PlayderTheme.isDark
    val orbColor = if (dark) Color.White else Color.Black
    val lava = rememberInfiniteTransition(label = "recognitionLava")
    val closeDescription = stringResource(R.string.close)
    val lavaPhase by lava.animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "lavaPhase",
    )
    val baseColors = if (dark) {
        listOf(Color(0xFF08090D), Color(0xFF171A22), Color(0xFF282C35))
    } else {
        listOf(Color(0xFFF7F8FA), Color(0xFFE2E5EA), Color(0xFFBDC2CC))
    }
    val blobColors = if (dark) {
        listOf(
            Color(0xFF242832),
            Color(0xFF626A78),
            Color(0xFFDCE1EA),
            Color(0xFF89919F),
            Color(0xFF3B404A),
        )
    } else {
        listOf(
            Color(0xFFCFD3DB),
            Color(0xFF858B96),
            Color(0xFF20232A),
            Color(0xFF5C626D),
            Color(0xFFB0B5BF),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.12f * progress))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onDismiss,
            )
            .semantics { contentDescription = closeDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(240.dp)
                .graphicsLayer {
                    val scale = progress * pulse * (1f - 0.2f * failureProgress) *
                        (1f + kotlin.math.abs(twitch.value) * 0.035f)
                    scaleX = scale
                    scaleY = scale
                    translationX = (origin.x - center.x) * (1f - progress) +
                        twitch.value * 7.dp.toPx()
                    translationY = (origin.y - center.y) * (1f - progress)
                    alpha = 1f - failureProgress
                }
                .clip(CircleShape),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = baseColors,
                        start = Offset.Zero,
                        end = Offset(size.width * 0.2f, size.height),
                    ),
                )
            }
            Canvas(Modifier.fillMaxSize().blur(20.dp)) {
                val width = size.width
                val height = size.height
                val blobs = listOf(
                    Triple(0.20f, 0.12f, 0.52f),
                    Triple(0.77f, 0.22f, 0.48f),
                    Triple(0.45f, 0.67f, 0.57f),
                    Triple(0.86f, 0.78f, 0.42f),
                    Triple(0.12f, 0.88f, 0.43f),
                )
                blobs.forEachIndexed { index, (baseX, baseY, radiusFraction) ->
                    val phase = lavaPhase + index * 1.35f
                    val x = (baseX + sin(phase * 0.42f) * 0.12f) * width
                    val y = (baseY + cos(phase * 0.34f) * 0.14f) * height
                    val radius = radiusFraction * width *
                        (1f + sin(lavaPhase * 0.7f + index) * 0.1f)
                    val color = blobColors[index]
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                color.copy(alpha = 0.94f),
                                color.copy(alpha = 0.55f),
                                color.copy(alpha = 0f),
                            ),
                            center = Offset(x - radius * 0.18f, y - radius * 0.24f),
                            radius = radius,
                        ),
                        radius = radius,
                        center = Offset(x, y),
                    )
                }
                val mistY = height * (0.60f + sin(lavaPhase * 0.45f) * 0.045f)
                val mistPath = Path().apply {
                    moveTo(0f, mistY)
                    for (step in 0..24) {
                        val x = width * step / 24f
                        val y = mistY +
                            sin(step / 24f * 7f + lavaPhase * 0.8f) * height * 0.035f +
                            sin(step / 24f * 13f - lavaPhase * 0.55f) * height * 0.018f
                        lineTo(x, y)
                    }
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(
                    path = mistPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            orbColor.copy(alpha = 0.28f),
                            orbColor.copy(alpha = 0.72f),
                        ),
                        startY = mistY - height * 0.18f,
                        endY = height,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SearchBrowseContent(
    listState: LazyListState,
    navController: NavController,
    viewModel: MoodAndGenresViewModel = hiltViewModel(),
) {
    val sections by viewModel.moodAndGenres.collectAsState()
    val bottomInset = LocalPlayerAwareWindowInsets.current
        .asPaddingValues()
        .calculateBottomPadding()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = searchTopBarHeight(withTitle = true),
            bottom = bottomInset + 24.dp,
        ),
    ) {
        val list = sections
        if (list == null) {
            item(key = "loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SearchLoadingDots()
                }
            }
        } else {
            list.forEachIndexed { sectionIndex, section ->
                item(key = "header_${sectionIndex}_${section.title}") {
                    SearchSectionHeader(
                        title = section.title,
                        ruleAbove = false,
                        ruleBelow = true,
                    )
                }
                val rows = section.items.chunked(2)
                itemsIndexed(
                    items = rows,
                    key = { rowIndex, _ -> "row_${sectionIndex}_$rowIndex" },
                    contentType = { _, _ -> "moodRow" },
                ) { _, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SearchHorizontalPadding, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { item ->

                            LaunchedEffect(item.endpoint.browseId, item.endpoint.params) {
                                viewModel.requestCovers(item.endpoint.browseId, item.endpoint.params)
                            }
                            MoodTile(
                                title = item.title,
                                stripeColor = item.stripeColor,
                                covers = viewModel.covers[
                                    coverKey(item.endpoint.browseId, item.endpoint.params)
                                ].orEmpty(),
                                onClick = {
                                    navController.navigate(
                                        "genre/${item.endpoint.browseId}?params=${item.endpoint.params}"
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
                item(key = "gap_${sectionIndex}") { Spacer(modifier = Modifier.height(22.dp)) }
            }
        }
    }
}

@Composable
private fun SearchActiveContent(
    listState: LazyListState,
    query: String,
    state: com.playder.viewmodels.SearchSuggestionViewState,
    onFill: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onDeleteHistory: (SearchHistory) -> Unit,
    navController: NavController,
) {
    val playerConnection = LocalPlayerConnection.current
    val offlineMode by rememberPreference(com.playder.constants.OfflineModeKey, defaultValue = false)
    val bottomInset = LocalPlayerAwareWindowInsets.current
        .asPaddingValues()
        .calculateBottomPadding()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = searchTopBarHeight(withTitle = false),
            bottom = bottomInset + 24.dp,
        ),
    ) {
        if (query.isEmpty()) {
            if (state.history.isNotEmpty()) {
                item(key = "history_header") {
                    SearchSectionHeader(title = stringResource(R.string.search_history))
                }
                items(
                    items = state.history,
                    key = { "history_${it.query}" },
                    contentType = { "history" },
                ) { entry ->
                    SearchSimpleRow(
                        text = entry.query,
                        leadingIcon = R.drawable.history,
                        onClick = { onSubmit(entry.query) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RowGlyph(R.drawable.close) { onDeleteHistory(entry) }
                                Spacer(modifier = Modifier.width(4.dp))
                                RowGlyph(R.drawable.arrow_top_left) { onFill(entry.query) }
                            }
                        },
                    )
                }
            }
        } else {
            if (state.suggestions.isNotEmpty()) {
                item(key = "suggestion_header") {
                    SearchSectionHeader(title = stringResource(R.string.suggestions))
                }
                items(
                    items = state.suggestions,
                    key = { "suggestion_$it" },
                    contentType = { "suggestion" },
                ) { suggestion ->
                    SearchSimpleRow(
                        text = suggestion,
                        pill = true,
                        onClick = { onSubmit(suggestion) },
                        trailing = { RowGlyph(R.drawable.arrow_top_left) { onFill(suggestion) } },
                    )
                }
            }

            if (state.items.isNotEmpty()) {
                item(key = "top_result_header") {
                    Spacer(modifier = Modifier.height(10.dp))
                    SearchSectionHeader(title = stringResource(R.string.top_result))
                }
                items(
                    items = state.items,
                    key = { "item_${it.id}" },
                    contentType = { "ytItem" },
                ) { item ->
                    SuggestionResultRow(
                        item = item,
                        onClick = {
                            when (item) {
                                is SongItem -> playerConnection?.playQueue(
                                    YouTubeQueue.radio(item.toMediaMetadata())
                                )

                                is AlbumItem -> navController.navigate("album/${item.id}")
                                is ArtistItem -> navController.navigate("artist/${item.id}")
                                is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                            }
                        },
                    )
                }
            }

            if (state.suggestions.isEmpty() && state.items.isEmpty()) {
                item(key = "suggest_loading") {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // offline there's nothing on its way: the library just has no match
                        if (offlineMode) {
                            Text(
                                text = stringResource(R.string.offline_search_no_matches),
                                color = SearchColors.Secondary,
                                fontSize = 13.sp,
                            )
                        } else {
                            SearchLoadingDots()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowGlyph(icon: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = SearchColors.Secondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SuggestionResultRow(
    item: YTItem,
    onClick: () -> Unit,
) {
    val subtitle = when (item) {
        is SongItem -> item.artists.joinToString { it.name }
        is AlbumItem -> stringResource(R.string.loc_search_type_album) + (item.artists?.takeIf { it.isNotEmpty() }
            ?.let { " • " + it.joinToString { a -> a.name } } ?: "")

        is ArtistItem -> stringResource(R.string.loc_search_type_artist)
        is PlaylistItem -> stringResource(R.string.loc_search_type_playlist) + (item.author?.name?.let { " • $it" } ?: "")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SearchHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchArtwork(
            url = item.thumbnail,
            size = 44.dp,
            circle = item is ArtistItem,
            sharedElementKey = com.playder.ui.component.coverTransitionKey(item),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = SearchColors.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = SearchColors.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
