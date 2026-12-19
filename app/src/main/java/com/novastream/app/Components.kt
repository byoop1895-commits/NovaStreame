package com.novastream.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Composable
fun NovaLogo() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("NOVA", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(width = 36.dp, height = 25.dp).background(NovaRed, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text("STREAM", color = NovaRed, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun RemoteImage(url: String, modifier: Modifier = Modifier, fit: Boolean = false, pad: Dp = 0.dp) {
    Box(modifier.background(NovaCard2)) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(pad)
            )
        } else {
            Icon(Icons.Filled.Movie, null, tint = NovaLine, modifier = Modifier.align(Alignment.Center).size(28.dp))
        }
    }
}

@Composable
fun MiniBadge(
    text: String,
    modifier: Modifier = Modifier,
    bg: Color = Color(0xAA000000),
    star: Boolean = false
) {
    Row(
        modifier.background(bg, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (star) {
            Icon(Icons.Filled.Star, null, tint = NovaGold, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
        }
        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PosterCard(m: Media, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val live = m.kind == Kind.LIVE
    Column(modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(if (live) 1.5f else 0.68f)
                .clip(RoundedCornerShape(14.dp))
        ) {
            RemoteImage(m.poster, Modifier.fillMaxSize(), fit = live, pad = if (live) 14.dp else 0.dp)
            if (m.rating.isNotBlank()) {
                MiniBadge(m.rating, Modifier.align(Alignment.TopStart).padding(6.dp), star = true)
            }
            if (live) {
                MiniBadge("LIVE", Modifier.align(Alignment.TopEnd).padding(6.dp), bg = NovaRed)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            m.title, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MediaRow(
    title: String,
    items: List<Media>,
    onOpen: (Media) -> Unit,
    cardWidth: Dp = 122.dp,
    onMore: (() -> Unit)? = null
) {
    if (items.isEmpty()) return
    Column(Modifier.padding(top = 8.dp, bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (onMore != null) {
                Text("عرض الكل", color = NovaRed, fontSize = 13.sp, modifier = Modifier.clickable { onMore() })
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items) { m -> PosterCard(m, Modifier.width(cardWidth)) { onOpen(m) } }
        }
    }
}

@Composable
fun ScreenHeader(title: String, count: Int, loading: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        if (loading) {
            CircularProgressIndicator(color = NovaRed, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            Text("$count", color = NovaSoft, fontSize = 13.sp)
        }
    }
}

@Composable
fun NovaSearchField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    Row(
        modifier.fillMaxWidth()
            .background(NovaCard, RoundedCornerShape(16.dp))
            .border(1.dp, NovaLine, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, tint = NovaSoft)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            modifier = Modifier.weight(1f).then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
            cursorBrush = SolidColor(NovaRed),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(hint, color = NovaSoft, fontSize = 15.sp)
                    inner()
                }
            }
        )
        if (value.isNotEmpty()) {
            Icon(Icons.Filled.Close, null, tint = NovaSoft, modifier = Modifier.size(20.dp).clickable { onChange("") })
        }
    }
}

@Composable
fun GroupChips(groups: List<String>, selected: String, onSelect: (String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(groups) { g ->
            val sel = g == selected
            Text(
                g, color = if (sel) Color.White else NovaSoft, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1,
                modifier = Modifier
                    .background(if (sel) NovaRed else NovaCard, RoundedCornerShape(50))
                    .border(1.dp, if (sel) NovaRed else NovaLine, RoundedCornerShape(50))
                    .clickable { onSelect(g) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

/** القائمة السفلية العائمة (0 رئيسية، 1 أفلام، 2 مسلسلات، 3 مباشر، 4 مباريات، 5 مكتبتي). */
@Composable
fun FloatingNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val icons = listOf(
        Icons.Filled.Home, Icons.Filled.Movie, Icons.Filled.VideoLibrary,
        Icons.Filled.LiveTv, Icons.Filled.SportsSoccer, Icons.Filled.Person
    )
    Row(
        modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .background(Color(0xF2121212), RoundedCornerShape(36.dp))
            .border(1.dp, NovaLine, RoundedCornerShape(36.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        icons.forEachIndexed { i, icon ->
            val sel = i == selected
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(if (sel) Color(0xFF1F1F1F) else Color.Transparent)
                    .border(if (sel) 1.dp else 0.dp, if (sel) Color(0xFF3A3A3A) else Color.Transparent, CircleShape)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = if (sel) NovaRed else NovaSoft, modifier = Modifier.size(26.dp))
            }
        }
    }
}

fun gradientFade(): Brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xEE000000)))
