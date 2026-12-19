package com.novastream.app

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    val sources = DEFAULT_SOURCES.mapIndexed { i, s -> XSource(i, s.name, s.url) }

    var live by mutableStateOf<List<Media>>(emptyList()); private set
    var movies by mutableStateOf<List<Media>>(emptyList()); private set
    var series by mutableStateOf<List<Media>>(emptyList()); private set
    var loading by mutableStateOf(true); private set
    var error by mutableStateOf<String?>(null); private set

    val sports by derivedStateOf { live.filter { it.isSports() } }

    var favorites by mutableStateOf(store.favorites()); private set
    var history by mutableStateOf(store.history()); private set

    var details by mutableStateOf<Details?>(null); private set
    var detailsKey by mutableStateOf(""); private set
    var detailsLoading by mutableStateOf(false); private set

    init { reload() }

    fun reload() {
        viewModelScope.launch {
            loading = true
            error = null
            coroutineScope {
                launch { live = fetchLive(sources).ifEmpty { live } }
                launch { movies = fetchMovies(sources).ifEmpty { movies } }
                launch { series = fetchSeries(sources).ifEmpty { series } }
            }
            loading = false
            if (live.isEmpty() && movies.isEmpty() && series.isEmpty()) {
                error = "تعذّر تحميل المحتوى من الاشتراكات. تحقق من الاتصال وصلاحية الروابط."
            }
        }
    }

    fun loadDetails(m: Media) {
        detailsKey = m.key
        details = null
        detailsLoading = true
        viewModelScope.launch {
            val d = fetchDetails(sources, m)
            if (detailsKey == m.key) {
                details = d
                detailsLoading = false
            }
        }
    }

    fun isFav(key: String) = favorites.any { it.key == key }

    fun toggleFav(m: Media) {
        favorites = if (isFav(m.key)) favorites.filter { it.key != m.key } else listOf(m) + favorites
        store.saveFavorites(favorites)
    }

    fun saveProgress(m: Media, url: String, label: String, pos: Long, dur: Long) {
        if (pos < 5000 || dur <= 0) return
        val rest = history.filter { it.media.key != m.key }
        history = if (pos > dur * 0.95) rest
        else (listOf(Watch(m, url, label, pos, dur, System.currentTimeMillis())) + rest).take(30)
        store.saveHistory(history)
    }

    fun clearHistory() {
        history = emptyList()
        store.saveHistory(history)
    }
}
