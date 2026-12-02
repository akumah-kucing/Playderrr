package com.playder.ui.player.ipod

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.playder.LocalPlayerConnection
import com.playder.ui.component.BottomSheetState
import com.playder.ui.component.LocalPlayerBottomSheetState
import com.playder.ui.player.findActivity
import com.playder.ui.player.styles.LocalStyleInteractive
import com.playder.ui.player.styles.rememberStyleShowing
import com.playder.ui.player.styles.whileStyleInteractive
import com.playder.ui.theme.LocalIsDarkTheme
import com.playder.ui.theme.InterFontFamily
import com.playder.ui.utils.stableSystemBars
import com.playder.viewmodels.IpodLibraryViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

// the ipod classic as a player: fills a phone edge to edge, sits whole on black on a big screen
@Composable
fun IpodPlayerStyle(modifier: Modifier = Modifier, preview: Boolean = false) {
    val density = LocalDensity.current
    val bars = WindowInsets.stableSystemBars
    val topInset = bars.getTop(density)
    val bottomInset = bars.getBottom(density)
    val look = rememberIpodLook()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(if (preview) SwallowTouches else Modifier),
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // a tablet, or a phone on its side, has no room for a full-height ipod, so it gets the whole device instead
        val wholeDevice = minOf(maxWidth, maxHeight) >= 600.dp || maxWidth > maxHeight * 0.62f
        val geometry = remember(w, h, topInset, bottomInset, wholeDevice, look.tall) {
            if (wholeDevice) deviceGeometry(w, h, topInset.toFloat(), bottomInset.toFloat(), look.tall)
            else phoneGeometry(w, h, topInset.toFloat(), bottomInset.toFloat(), look.tall)
        }
        if (!wholeDevice && !preview && look.body.light) DarkStatusIcons()
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val paint = IpodBodyPaint(geometry, look)
                    onDrawBehind { with(paint) { draw(onBlack = wholeDevice) } }
                },
        )
        CompositionLocalProvider(
            LocalIpodLook provides look,
            androidx.compose.material3.LocalTextStyle provides androidx.compose.ui.text.TextStyle(fontFamily = InterFontFamily),
        ) {
            IpodFace(geometry, preview, density)
        }
    }
}

@Composable
private fun IpodFace(geometry: IpodGeometry, preview: Boolean, density: Density) {
    val connection = LocalPlayerConnection.current
    val sheet = LocalPlayerBottomSheetState.current
    val look = LocalIpodLook.current
    val library: IpodLibraryViewModel? = if (preview) null else hiltViewModel()
    val scope = rememberCoroutineScope()
    val nav = remember(scope) { IpodNavigator(scope) }
    val nowPlaying = remember { IpodNowPlayingState() }
    val coverFlow = remember(scope) { IpodCoverFlowState(scope) }
    val haptics = rememberIpodHaptics()
    val context = LocalContext.current
    val controller = remember(nav, nowPlaying, coverFlow, scope, connection, library, haptics, context) {
        IpodController(nav, nowPlaying, coverFlow, scope, connection, library, context.getSystemService(Context.AUDIO_SERVICE) as AudioManager, haptics)
    }
    val showing = rememberStyleShowing()
    val open by remember(sheet) { derivedStateOf { sheet == null || sheet.isExpanded } }
    val marquee = open && !preview

    BarTimeout(nowPlaying)
    Chevron(geometry, sheet, preview, density)

    val bezel = with(density) { geometry.bezel.toDp() }
    val outerCorner = with(density) { geometry.screenCorner.toDp() }
    val innerW = with(density) { (geometry.screen.width - geometry.bezel * 2f).toDp() }
    val innerH = with(density) { (geometry.screen.height - geometry.bezel * 2f).toDp() }
    val scale = remember(innerW, innerH, density.fontScale) { IpodScale(innerW, innerH, density.fontScale) }
    Box(
        modifier = Modifier
            .place(geometry.screen, density)
            .clip(RoundedCornerShape(outerCorner))
            .background(look.body.bezel),
    ) {
        Box(
            modifier = Modifier
                .padding(bezel)
                .fillMaxSize()
                .clip(RoundedCornerShape((outerCorner - bezel).coerceAtLeast(0.dp)))
                .background(look.screen.background),
        ) {
            Column(Modifier.fillMaxSize()) {
                TitleBar(nav, coverFlow, scale)
                IpodPages(nav, Modifier.fillMaxWidth().weight(1f)) { entry, slideX ->
                    IpodPageContent(entry, slideX, controller, library, scale, marquee, showing)
                }
            }
        }
    }

    IpodClickWheel(
        actions = controller,
        haptics = haptics,
        enabled = !preview && connection != null,
        modifier = Modifier.place(geometry.wheel, density),
    )
}

// the volume and scrub bars give way to the song's time once the wheel's been left alone
@Composable
private fun BarTimeout(nowPlaying: IpodNowPlayingState) {
    LaunchedEffect(nowPlaying.bar, nowPlaying.touchedAt) {
        if (nowPlaying.bar == IpodBar.PROGRESS) return@LaunchedEffect
        delay(if (nowPlaying.bar == IpodBar.VOLUME) VolumeShownMs else ScrubShownMs)
        nowPlaying.bar = IpodBar.PROGRESS
    }
}

// read here so a page change only redraws the header, not the whole face; a turned over album names itself
@Composable
private fun TitleBar(nav: IpodNavigator, coverFlow: IpodCoverFlowState, scale: IpodScale) {
    val page = nav.top.page
    val title = if (page == IpodPage.CoverFlow && coverFlow.flipped) coverFlow.current?.title ?: page.title else page.title
    IpodHeader(title, scale)
}

// one page of the menu tree: a list, the main menu with its slideshow, cover flow or now playing
@Composable
private fun IpodPageContent(
    entry: IpodEntry,
    slideX: () -> Float,
    controller: IpodController,
    library: IpodLibraryViewModel?,
    scale: IpodScale,
    marquee: Boolean,
    showing: () -> Boolean,
) {
    when (entry.page) {
        IpodPage.NowPlaying -> IpodNowPlaying(controller.nowPlaying, scale, marquee)
        IpodPage.CoverFlow -> IpodCoverFlow(controller.coverFlow, scale, controller::tapCoverFlow, controller::tapTrack)
        IpodPage.Main -> Box(Modifier.fillMaxSize()) {
            // read once each time the main menu comes up, not kept live while music plays
            val covers by produceState(emptyList<String>(), library) { library?.let { value = it.covers() } }
            val fallback = rememberArtwork()
            IpodCoverCycle(
                covers = covers.ifEmpty { listOfNotNull(fallback) },
                running = showing,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.5f).fillMaxHeight(),
            )
            // only the menu slides, a whole page width, while the covers beside it hold still like on the classic
            IpodMenuList(
                entry = entry,
                scale = scale,
                marquee = marquee,
                onTapRow = { controller.tapRow(entry, it) },
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = size.width * 2f * slideX() },
            )
        }
        else -> {
            IpodMenuList(entry, scale, marquee, { controller.tapRow(entry, it) }, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun rememberArtwork(): String? {
    val connection = LocalPlayerConnection.current ?: return null
    val track by connection.uiState.trackInfo.collectAsState()
    return track.thumbnailUrl
}

// the chevron at the top of the body closes the player, the same as the bar on every other style
@Composable
private fun Chevron(geometry: IpodGeometry, sheet: BottomSheetState?, preview: Boolean, density: Density) {
    val interactive = LocalStyleInteractive.current
    val ink = LocalIpodLook.current.body.chevron
    val chevron = geometry.chevron ?: return
    val target = with(density) { Rect(Offset(chevron.x - 32.dp.toPx(), chevron.y - 24.dp.toPx()), Size(64.dp.toPx(), 48.dp.toPx())) }
    Box(
        modifier = Modifier
            .place(target, density)
            .then(
                if (preview || sheet == null) Modifier else Modifier.pointerInput(sheet, interactive) {
                    whileStyleInteractive(interactive) { detectTapGestures { sheet.collapseSoft() } }
                }
            )
            .drawWithCache {
                val half = geometry.unit * 0.0367f
                val depth = geometry.unit * 0.026f
                val path = Path().apply {
                    moveTo(size.width / 2f - half, size.height / 2f - depth / 2f)
                    lineTo(size.width / 2f, size.height / 2f + depth / 2f)
                    lineTo(size.width / 2f + half, size.height / 2f - depth / 2f)
                }
                val stroke = Stroke(width = geometry.unit * 0.0075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind { drawPath(path, ink, style = stroke) }
            },
    )
}

// dark status bar icons over the light body, back to white once the player is mostly closed or the style changes
@Composable
private fun DarkStatusIcons() {
    val view = LocalView.current
    val sheet = LocalPlayerBottomSheetState.current
    val isDarkTheme = LocalIsDarkTheme.current
    LaunchedEffect(view, sheet, isDarkTheme) {
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        try {
            snapshotFlow { sheet == null || sheet.progress > 0.5f }
                .distinctUntilChanged()
                .collect { light -> controller.isAppearanceLightStatusBars = light || !isDarkTheme }
        } finally {
            controller.isAppearanceLightStatusBars = !isDarkTheme
        }
    }
}

// a style card in the picker shows the ipod, it doesn't work it
private val SwallowTouches = Modifier.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

private const val VolumeShownMs = 1_600L
private const val ScrubShownMs = 4_000L
