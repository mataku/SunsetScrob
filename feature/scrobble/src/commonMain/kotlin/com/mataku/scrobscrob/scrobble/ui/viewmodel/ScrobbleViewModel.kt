package com.mataku.scrobscrob.scrobble.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mataku.scrobscrob.core.entity.RecentTrack
import com.mataku.scrobscrob.data.repository.ScrobbleRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ScrobbleViewModel(
  private val scrobbleRepository: ScrobbleRepository
) : ViewModel() {

  val uiState: StateFlow<ScrobbleUiState>
    field = MutableStateFlow(ScrobbleUiState.initialize())

  private var page = 1

  init {
    fetchRecentTracks()
  }

  fun refresh() {
    if (uiState.value.isLoading || uiState.value.isRefreshing) return

    viewModelScope.launch {
      uiState.update {
        it.copy(
          isRefreshing = true
        )
      }
      scrobbleRepository.recentTracks(
        page = 1
      ).catch { e ->
        uiState.update { state ->
          state.copy(
            isLoading = false,
            hasNext = false,
            uiEvents = (state.uiEvents.toMutableList() + ScrobbleUiEvent.Error(e)).toImmutableList(),
          )
        }
      }.onStart {
        uiState.update {
          it.copy(
            isRefreshing = true
          )
        }
      }.onCompletion {
        uiState.update {
          it.copy(
            isRefreshing = false
          )
        }
      }.collect { result ->
        val tracks = result.tracks
        val totalPages = result.pagingAttr.totalPages.toIntOrNull() ?: 0
        val hasNext = tracks.isNotEmpty() && 1 < totalPages
        val currentList = uiState.value.recentTracks
        if (currentList.isEmpty() || tracks.isEmpty()) {
          uiState.update { state ->
            state.copy(
              isRefreshing = false,
              recentTracks = tracks,
              hasNext = hasNext
            )
          }
          page = if (hasNext) 2 else 1
        } else {
          val currentFirst = currentList.first()
          val recentFirst = tracks.first()
          if (currentFirst.date != recentFirst.date) {
            uiState.update { state ->
              state.copy(
                isRefreshing = false,
                recentTracks = tracks,
                hasNext = hasNext
              )
            }
            page = if (hasNext) 2 else 1
          }
        }
      }
    }
  }

  fun fetchRecentTracks() {
    if (!uiState.value.hasNext || uiState.value.isLoading || uiState.value.isRefreshing) return
    viewModelScope.launch {
      scrobbleRepository.recentTracks(
        page = page
      ).catch { e ->
        uiState.update { state ->
          state.copy(
            isLoading = false,
            uiEvents = (state.uiEvents.toMutableList() + ScrobbleUiEvent.Error(e)).toImmutableList(),
            hasNext = false
          )
        }
      }.onStart {
        uiState.update {
          it.copy(
            isLoading = true
          )
        }
      }.onCompletion {
        uiState.update {
          it.copy(
            isLoading = false
          )
        }
      }.collect { result ->
        val totalPages = result.pagingAttr.totalPages.toIntOrNull() ?: 0
        val hasNext = result.tracks.isNotEmpty() && page < totalPages
        val recentTracks = uiState.value.recentTracks.toMutableList()
        recentTracks.addAll(result.tracks)
        uiState.update { state ->
          state.copy(
            isLoading = false,
            recentTracks = recentTracks.toImmutableList(),
            hasNext = hasNext
          )
        }
        if (hasNext) page++
      }
    }
  }

  @Immutable
  data class ScrobbleUiState(
    val isLoading: Boolean,
    val isRefreshing: Boolean,
    val uiEvents: ImmutableList<ScrobbleUiEvent>,
    val recentTracks: ImmutableList<RecentTrack>,
    val hasNext: Boolean = true
  ) {
    companion object {
      fun initialize(): ScrobbleUiState {
        return ScrobbleUiState(
          isLoading = false,
          isRefreshing = false,
          recentTracks = persistentListOf(),
          uiEvents = persistentListOf()
        )
      }
    }
  }

  @Immutable
  sealed class ScrobbleUiEvent {
    data class Error(val throwable: Throwable) : ScrobbleUiEvent()
  }
}
