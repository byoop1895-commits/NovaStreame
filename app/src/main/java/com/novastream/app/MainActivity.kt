package com.novastream.app

import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        setContent { NovaApp() }
    }
}

private sealed interface Route
private data class RouteDetails(val media: Media) : Route
private data class RoutePlayer(
    val media: Media,
    val title: String,
    val urls: List<String>,
    val label: String,
    val startMs: Long
) : Route
private object RouteSearch : Route

@Composable
private fun NovaApp(vm: AppViewModel = viewModel()) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = NovaRed, secondary = NovaRed, background = NovaBg, surface = NovaCard,
            onPrimary = Color.White, onBackground = Color.White, onSurface = Color.White
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            var stack by remember { mutableStateOf(listOf<Route>()) }
            var tab by rememberSaveable { mutableIntStateOf(0) }

            BackHandler(enabled = stack.isNotEmpty()) { stack = stack.dropLast(1) }

            fun push(r: Route) { stack = stack + r }
            fun open(m: Media) {
                if (m.kind == Kind.LIVE) push(RoutePlayer(m, m.title, listOf(m.url) + m.alts, "", 0L))
                else push(RouteDetails(m))
            }

            Box(Modifier.fillMaxSize().background(NovaBg)) {
                // الشاشة الرئيسية تبقى مركّبة تحت الطبقات للحفاظ على موضع التمرير
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    when (tab) {
                        0 -> HomeScreen(
                            vm = vm,
                            onOpen = { open(it) },
                            onSearch = { push(RouteSearch) },
                            onResume = { w ->
                                push(
                                    RoutePlayer(
                                        w.media, w.media.title,
                                        listOf(w.playUrl) + if (w.media.kind == Kind.MOVIE) w.media.alts else emptyList(),
                                        w.label, w.position
                                    )
                                )
                            },
                            onGoto = { tab = it }
                        )
                        1 -> BrowseScreen("الأفلام", vm.movies, vm.loading) { open(it) }
                        2 -> BrowseScreen("المسلسلات", vm.series, vm.loading) { open(it) }
                        3 -> ChannelsScreen("البث المباشر", vm.live, vm.loading, vm) { open(it) }
                        4 -> ChannelsScreen("المباريات والرياضة", vm.sports, vm.loading, vm) { open(it) }
                        else -> LibraryScreen(vm) { open(it) }
                    }
                }
                FloatingNav(
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                )

                stack.forEachIndexed { i, route ->
                    key(i) {
                        Box(
                            Modifier.fillMaxSize().background(NovaBg).clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                        ) {
                            when (route) {
                                is RouteDetails -> DetailsScreen(
                                    vm = vm,
                                    media = route.media,
                                    onBack = { stack = stack.dropLast(1) },
                                    onPlay = { url, label, start, alts ->
                                        val m = route.media
                                        push(
                                            RoutePlayer(
                                                m,
                                                if (label.isBlank()) m.title else "${m.title} · $label",
                                                listOf(url) + alts, label, start
                                            )
                                        )
                                    }
                                )
                                is RoutePlayer -> PlayerScreen(
                                    title = route.title,
                                    urls = route.urls,
                                    startMs = route.startMs,
                                    isLive = route.media.kind == Kind.LIVE,
                                    onProgress = { pos, dur ->
                                        if (route.media.kind != Kind.LIVE) {
                                            vm.saveProgress(route.media, route.urls.first(), route.label, pos, dur)
                                        }
                                    },
                                    onBack = { stack = stack.dropLast(1) }
                                )
                                is RouteSearch -> SearchScreen(
                                    vm = vm,
                                    onBack = { stack = stack.dropLast(1) },
                                    onOpen = { open(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
