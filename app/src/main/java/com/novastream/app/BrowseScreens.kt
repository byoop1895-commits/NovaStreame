package com.novastream.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val ALL = "الكل"

/** شبكة ملصقات للأفلام أو المسلسلات مع بحث وتصنيفات. */
@Composable
fun BrowseScreen(title: String, items: List<Media>, loading: Boolean, onOpen: (Media) -> Unit) {
    var query by rememberSaveable(title) { mutableStateOf("") }
    var group by rememberSaveable(title) { mutableStateOf(ALL) }
    val groups = remember(items) { listOf(ALL) + items.map { it.group }.filter { it.isNotBlank() }.distinct().sorted() }
    val shown = remember(items, query, group) {
        items.filter {
            (group == ALL || it.group == group) && (query.isBlank() || it.title.contains(query, ignoreCase = true))
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title, shown.size, loading && items.isEmpty())
        NovaSearchField(query, { query = it }, "ابحث في $title…", Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(12.dp))
        if (groups.size > 1) {
            GroupChips(groups, group) { group = it }
            Spacer(Modifier.height(8.dp))
        }
        if (!loading && shown.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Text("لا توجد نتائج", color = NovaSoft)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(108.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(shown) { m -> PosterCard(m) { onOpen(m) } }
        }
    }
}

/** قائمة القنوات (البث المباشر أو الرياضة). */
@Composable
fun ChannelsScreen(
    title: String,
    items: List<Media>,
    loading: Boolean,
    vm: AppViewModel,
    onOpen: (Media) -> Unit
) {
    var query by rememberSaveable(title) { mutableStateOf("") }
    var group by rememberSaveable(title) { mutableStateOf(ALL) }
    val groups = remember(items) { listOf(ALL) + items.map { it.group }.filter { it.isNotBlank() }.distinct().sorted() }
    val shown = remember(items, query, group) {
        items.filter {
            (group == ALL || it.group == group) && (query.isBlank() || it.title.contains(query, ignoreCase = true))
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title, shown.size, loading && items.isEmpty())
        NovaSearchField(query, { query = it }, "ابحث عن قناة…", Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(12.dp))
        if (groups.size > 1) {
            GroupChips(groups, group) { group = it }
            Spacer(Modifier.height(8.dp))
        }
        if (!loading && shown.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Text("لا توجد قنوات مطابقة", color = NovaSoft)
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(shown) { m ->
                val fav = vm.isFav(m.key)
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NovaCard)
                        .clickable { onOpen(m) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RemoteImage(
                        m.poster,
                        Modifier.size(width = 68.dp, height = 48.dp).clip(RoundedCornerShape(10.dp)),
                        fit = true, pad = 6.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (m.group.isNotBlank()) Text(m.group, color = NovaSoft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    MiniBadge("LIVE", bg = NovaRed)
                    IconButton(onClick = { vm.toggleFav(m) }) {
                        Icon(
                            if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                            tint = if (fav) NovaRed else NovaSoft
                        )
                    }
                }
            }
        }
    }
}

/** مكتبتي: المفضلة + معلومات التطبيق. */
@Composable
fun LibraryScreen(vm: AppViewModel, onOpen: (Media) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(108.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                ScreenHeader("مكتبتي", vm.favorites.size, false)
                Text("المفضلة", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (vm.favorites.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(vertical = 30.dp), contentAlignment = Alignment.Center) {
                    Text("لم تضف شيئًا إلى المفضلة بعد", color = NovaSoft)
                }
            }
        }
        items(vm.favorites) { m -> PosterCard(m) { onOpen(m) } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                Modifier.padding(top = 26.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp)).background(NovaCard).padding(18.dp)
            ) {
                NovaLogo()
                Spacer(Modifier.height(14.dp))
                Text("الإصدار 1.0.0", color = NovaSoft, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "${vm.live.size} قناة  •  ${vm.movies.size} فيلم  •  ${vm.series.size} مسلسل",
                    color = Color.White, fontSize = 14.sp
                )
                Spacer(Modifier.height(14.dp))
                Text("معلومات المالك", color = NovaRed, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("الاسم: YOUCEF", color = Color.White)
                Text("Telegram: @Y_fvv", color = Color.White)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { vm.reload() },
                    colors = ButtonDefaults.buttonColors(containerColor = NovaRedDeep),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Refresh, null)
                    Spacer(Modifier.width(8.dp))
                    Text("تحديث المحتوى")
                }
            }
        }
    }
}

/** بحث شامل في الأفلام والمسلسلات والقنوات. */
@Composable
fun SearchScreen(vm: AppViewModel, onBack: () -> Unit, onOpen: (Media) -> Unit) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val q = query.trim()
    val movies = remember(q, vm.movies) { if (q.length < 2) emptyList() else vm.movies.filter { it.title.contains(q, true) }.take(30) }
    val series = remember(q, vm.series) { if (q.length < 2) emptyList() else vm.series.filter { it.title.contains(q, true) }.take(30) }
    val live = remember(q, vm.live) { if (q.length < 2) emptyList() else vm.live.filter { it.title.contains(q, true) }.take(30) }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
                NovaSearchField(query, { query = it }, "ابحث عن فيلم أو مسلسل أو قناة…", Modifier.weight(1f).padding(end = 8.dp), focus)
            }
        }
        if (q.length >= 2 && movies.isEmpty() && series.isEmpty() && live.isEmpty()) {
            item {
                Text("لا توجد نتائج", color = NovaSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(40.dp))
            }
        }
        item { MediaRow("أفلام", movies, onOpen) }
        item { MediaRow("مسلسلات", series, onOpen) }
        item { MediaRow("قنوات", live, onOpen, cardWidth = 150.dp) }
    }
}
