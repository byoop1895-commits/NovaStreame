package com.novastream.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onOpen: (Media) -> Unit,
    onSearch: () -> Unit,
    onResume: (Watch) -> Unit,
    onGoto: (Int) -> Unit
) {
    val featured = remember(vm.movies, vm.series) {
        val a = vm.movies.filter { it.poster.isNotBlank() }.take(5)
        val b = vm.series.filter { it.poster.isNotBlank() }.take(5)
        buildList {
            for (i in 0 until maxOf(a.size, b.size)) {
                a.getOrNull(i)?.let { add(it) }
                b.getOrNull(i)?.let { add(it) }
            }
        }
    }
    val catRows = remember(vm.movies, vm.series) {
        fun top(list: List<Media>, prefix: String, n: Int) =
            list.filter { it.group.isNotBlank() }
                .groupBy { it.group }.entries
                .sortedByDescending { it.value.size }
                .take(n)
                .map { "$prefix · ${it.key}" to it.value.take(20) }
        top(vm.movies, "أفلام", 3) + top(vm.series, "مسلسلات", 3)
    }
    val err = vm.error

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp)) {
        item {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NovaLogo()
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onSearch) {
                        Icon(Icons.Filled.Search, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }

        if (featured.isNotEmpty()) {
            item { HeroCarousel(featured, vm, onOpen) }
        } else {
            item {
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    when {
                        vm.loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = NovaRed)
                            Spacer(Modifier.height(14.dp))
                            Text("جاري تحميل المحتوى…", color = NovaSoft)
                        }
                        err != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(err, color = NovaSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { vm.reload() }, colors = ButtonDefaults.buttonColors(containerColor = NovaRedDeep)) {
                                Text("إعادة المحاولة")
                            }
                        }
                        else -> Text("لا توجد أفلام أو مسلسلات متاحة حاليًا", color = NovaSoft)
                    }
                }
            }
        }

        item {
            val quick = listOf(
                Triple("أفلام", Icons.Filled.Movie, 1),
                Triple("مسلسلات", Icons.Filled.VideoLibrary, 2),
                Triple("مباشر", Icons.Filled.LiveTv, 3),
                Triple("رياضة", Icons.Filled.SportsSoccer, 4),
                Triple("المفضلة", Icons.Filled.Favorite, 5)
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                quick.forEach { (label, icon, tab) ->
                    Column(Modifier.clickable { onGoto(tab) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(62.dp).clip(CircleShape).background(NovaCard)
                                .border(2.dp, NovaRed.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(label, color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }

        if (vm.history.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تابع المشاهدة", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Row(Modifier.clickable { vm.clearHistory() }, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DeleteSweep, null, tint = NovaRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مسح السجل", color = NovaRed, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(vm.history) { w -> WatchCard(w) { onResume(w) } }
                }
                Spacer(Modifier.height(18.dp))
            }
        }

        item { MediaRow("أحدث الأفلام", vm.movies.take(20), onOpen, onMore = { onGoto(1) }) }
        item { MediaRow("أحدث المسلسلات", vm.series.take(20), onOpen, onMore = { onGoto(2) }) }
        item { MediaRow("بث رياضي مباشر", vm.sports.take(25), onOpen, cardWidth = 150.dp, onMore = { onGoto(4) }) }
        items(catRows) { (title, list) -> MediaRow(title, list, onOpen) }
    }
}

@Composable
private fun HeroCarousel(featured: List<Media>, vm: AppViewModel, onOpen: (Media) -> Unit) {
    val pager = rememberPagerState(pageCount = { featured.size })
    LaunchedEffect(featured.size) {
        if (featured.size > 1) {
            while (true) {
                delay(5000)
                pager.animateScrollToPage((pager.currentPage + 1) % featured.size)
            }
        }
    }
    HorizontalPager(
        state = pager,
        contentPadding = PaddingValues(horizontal = 52.dp),
        pageSpacing = 12.dp,
        modifier = Modifier.fillMaxWidth().height(430.dp)
    ) { page ->
        val m = featured[page]
        val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.08f * offset
                    scaleX = s; scaleY = s; alpha = 1f - 0.45f * offset
                }
                .clip(RoundedCornerShape(26.dp))
                .clickable { onOpen(m) }
        ) {
            RemoteImage(m.poster, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(gradientFade()))
            if (m.rating.isNotBlank()) MiniBadge(m.rating, Modifier.align(Alignment.TopStart).padding(14.dp), star = true)
            if (m.year.isNotBlank()) MiniBadge(m.year, Modifier.align(Alignment.TopEnd).padding(14.dp))
            Text(
                m.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp)
            )
        }
    }

    val cur = featured[pager.currentPage.coerceIn(0, featured.lastIndex)]
    val fav = vm.isFav(cur.key)
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.width(190.dp).height(54.dp)
                .clip(RoundedCornerShape(16.dp)).background(NovaRedDeep)
                .clickable { onOpen(cur) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.PlayArrow, null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("شاهد الآن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(16.dp))
                .border(1.5.dp, Color(0xFF8A8A8A), RoundedCornerShape(16.dp))
                .clickable { vm.toggleFav(cur) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                tint = if (fav) NovaRed else Color.White
            )
        }
    }
}

@Composable
private fun WatchCard(w: Watch, onClick: () -> Unit) {
    Column(Modifier.width(230.dp).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))) {
            RemoteImage(w.media.backdrop.ifBlank { w.media.poster }, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color(0x55000000)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(38.dp))
            }
            LinearProgressIndicator(
                progress = { (w.position.toFloat() / w.duration.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
                color = NovaRed,
                trackColor = Color(0x66FFFFFF)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(w.media.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (w.label.isNotBlank()) Text(w.label, color = NovaSoft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
