@file:OptIn(UnstableApi::class)

package com.novastream.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun PlayerScreen(
    title: String,
    urls: List<String>,
    startMs: Long,
    isLive: Boolean,
    onProgress: (Long, Long) -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val activity = remember(ctx) { ctx.findActivity() }

    var urlIndex by remember { mutableIntStateOf(0) }
    var retry by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var barVisible by remember { mutableStateOf(true) }
    var landscape by remember { mutableStateOf(true) }

    val player = remember {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("NovaStream/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(20000)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ctx).setDataSourceFactory(http))
            .build()
    }

    // ملء الشاشة + التدوير
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    // تجهيز التشغيل (ويُعاد عند التبديل إلى رابط بديل أو إعادة المحاولة)
    LaunchedEffect(urlIndex, retry) {
        failed = false
        val start = if (urlIndex == 0 && !isLive && startMs > 0) startMs else C.TIME_UNSET
        player.setMediaItem(MediaItem.fromUri(urls[urlIndex]), start)
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (urlIndex + 1 < urls.size) urlIndex++ else failed = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            if (!isLive) onProgress(player.currentPosition, player.duration)
            player.release()
        }
    }

    // حفظ التقدّم كل 10 ثوانٍ
    LaunchedEffect(player) {
        while (true) {
            delay(10_000)
            if (!isLive && player.isPlaying) onProgress(player.currentPosition, player.duration)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    this.player = player
                    useController = true
                    keepScreenOn = true
                    setShowSubtitleButton(true)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { v -> barVisible = v == View.VISIBLE }
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(visible = barVisible, modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .displayCutoutPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
                }
                Text(
                    title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    landscape = !landscape
                    activity?.requestedOrientation =
                        if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }) {
                    Icon(Icons.Filled.ScreenRotation, null, tint = Color.White)
                }
            }
        }

        if (failed) {
            Column(
                Modifier.align(Alignment.Center).background(Color(0xDD000000)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("تعذّر تشغيل هذا البث", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("قد يكون الرابط متوقفًا أو الاشتراك منتهيًا.", color = NovaSoft, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { urlIndex = 0; retry++ },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaRedDeep)
                    ) { Text("إعادة المحاولة") }
                    OutlinedButton(onClick = onBack) { Text("رجوع", color = Color.White) }
                }
            }
        }
    }
}
