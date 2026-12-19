package com.novastream.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun epLabel(ep: Episode) = "الموسم ${ep.season} · الحلقة ${ep.number}"

@Composable
fun DetailsScreen(
    vm: AppViewModel,
    media: Media,
    onBack: () -> Unit,
    /** (الرابط، وصف الحلقة، نقطة البداية بالميلي ثانية، روابط بديلة) */
    onPlay: (String, String, Long, List<String>) -> Unit
) {
    LaunchedEffect(media.key) { vm.loadDetails(media) }

    val d = if (vm.detailsKey == media.key) vm.details else null
    val busy = vm.detailsKey == media.key && vm.detailsLoading
    val fav = vm.isFav(media.key)
    val watch = vm.history.firstOrNull { it.media.key == media.key }
    val isSeries = media.kind == Kind.SERIES

    val seasons = remember(d) { d?.episodes?.map { it.season }?.distinct()?.sorted() ?: emptyList() }
    var picked by rememberSaveable(media.key) { mutableIntStateOf(-1) }
    val active = if (picked in seasons) picked else (seasons.firstOrNull() ?: 1)
    val episodes = remember(d, active) { d?.episodes?.filter { it.season == active } ?: emptyList() }

    val year = media.year.ifBlank { d?.year.orEmpty() }
    val rating = media.rating.ifBlank { d?.rating.orEmpty() }
    val plot = d?.plot.orEmpty().ifBlank { media.plot }
    val heroUrl = d?.backdrop.orEmpty().ifBlank { media.backdrop }.ifBlank { media.poster }
    val meta = listOf(
        year,
        if (rating.isNotBlank()) "★ $rating" else "",
        d?.duration.orEmpty(),
        d?.genre.orEmpty()
    ).filter { it.isNotBlank() }.joinToString("  •  ")

    val playMain: () -> Unit = {
        if (!isSeries) {
            val start = watch?.takeIf { it.playUrl == media.url }?.position ?: 0L
            onPlay(media.url, "", start, media.alts)
        } else if (watch != null) {
            onPlay(watch.playUrl, watch.label, watch.position, emptyList())
        } else {
            d?.episodes?.firstOrNull()?.let { ep -> onPlay(ep.url, epLabel(ep), 0L, emptyList()) }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(360.dp)) {
                RemoteImage(heroUrl, Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent, NovaBg))
                    )
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)
                        .background(Color(0x88000000), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
                }
                Text(
                    media.title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black,
                    maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        item {
            Column(Modifier.padding(horizontal = 18.dp)) {
                if (meta.isNotBlank()) Text(meta, color = NovaSoft, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).height(54.dp)
                            .clip(RoundedCornerShape(16.dp)).background(NovaRedDeep)
                            .clickable(onClick = playMain),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSeries && busy) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Filled.PlayArrow, null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (watch != null) "تابع المشاهدة" else "شاهد الآن",
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier.size(54.dp).clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, Color(0xFF8A8A8A), RoundedCornerShape(16.dp))
                            .clickable { vm.toggleFav(media) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                            tint = if (fav) NovaRed else Color.White
                        )
                    }
                }
                if (plot.isNotBlank()) {
                    Spacer(Modifier.height(18.dp))
                    Text(plot, color = Color(0xFFD0D0D0), fontSize = 14.sp, lineHeight = 22.sp)
                }
                val cast = d?.cast.orEmpty()
                val director = d?.director.orEmpty()
                if (director.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text("الإخراج: $director", color = NovaSoft, fontSize = 13.sp)
                }
                if (cast.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("البطولة: $cast", color = NovaSoft, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (isSeries && !busy && d == null) {
                    Spacer(Modifier.height(18.dp))
                    Text("تعذّر تحميل الحلقات من الاشتراكات المتاحة.", color = NovaSoft, fontSize = 13.sp)
                }
            }
        }

        if (isSeries && seasons.isNotEmpty()) {
            item {
                Spacer(Modifier.height(22.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasons) { s ->
                        val sel = s == active
                        Text(
                            "الموسم $s", color = if (sel) Color.White else NovaSoft, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .background(if (sel) NovaRed else NovaCard, RoundedCornerShape(50))
                                .border(1.dp, if (sel) NovaRed else NovaLine, RoundedCornerShape(50))
                                .clickable { picked = s }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            items(episodes) { ep ->
                val start = watch?.takeIf { it.playUrl == ep.url }?.position ?: 0L
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(14.dp)).background(NovaCard)
                        .clickable { onPlay(ep.url, epLabel(ep), start, emptyList()) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(width = 118.dp, height = 68.dp).clip(RoundedCornerShape(10.dp))) {
                        RemoteImage(ep.image.ifBlank { media.backdrop.ifBlank { media.poster } }, Modifier.fillMaxSize())
                        Box(Modifier.fillMaxSize().background(Color(0x44000000)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.PlayArrow, null, tint = Color.White)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${ep.number}. ${ep.title}", color = Color.White, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        if (ep.duration.isNotBlank()) Text(ep.duration, color = NovaSoft, fontSize = 11.sp)
                        if (ep.plot.isNotBlank()) {
                            Text(ep.plot, color = NovaSoft, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
