/*
 * This source is part of the
 *      _____  ___   ____
 *  __ / / _ \/ _ | / __/___  _______ _
 * / // / , _/ __ |/ _/_/ _ \/ __/ _ `/
 * \___/_/|_/_/ |_/_/ (_)___/_/  \_, /
 *                              /___/
 * repository.
 *
 * Copyright (C) 2026-present Benoit 'BoD' Lubek (BoD@JRAF.org)
 * and contributors (https://github.com/BoD/klibhn/graphs/contributors)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.jraf.hntui.ui.story.list

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jraf.hntui.data.hnapi.HnApiRepository
import org.jraf.hntui.data.storage.db.StorageRepository
import org.jraf.hntui.util.Signal
import org.jraf.hntui.util.TuiViewModel
import org.jraf.klibhn.model.Story
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val SCROLL_ADDITIONAL_MARGIN_FACTOR = .15

class StoryListViewModel(
  private val hnApiRepository: HnApiRepository,
  private val storageRepository: StorageRepository,
) : TuiViewModel() {
  sealed interface UiState {
    object Loading : UiState
    data class Error(val throwable: Throwable) : UiState
    data class Content(
      val stories: List<UiStoryOverview>,
      val focusedIndex: Int,
      val scroll: Int,
    ) : UiState
  }

  data class UiStoryOverview(
    val id: Story.Id,
    val index: Int,
    val creationDate: Instant,
    val title: String,
    val urlAbbreviated: String?,
    val isViewed: Boolean,
  )

  private var screenHeight = 0
  private val requestedStoryCount = MutableStateFlow<Int?>(null)
  private val focusedIndex = MutableStateFlow(0)
  private val scroll = MutableStateFlow(0)

  private val reloadSignal = Signal()

  private val storyIds: Flow<Result<List<Story.Id>>> = reloadSignal.map {
    hnApiRepository.getBestStoryIds()
  }

  private var storyOverViews = emptyList<Story>()

  private val viewedStoryIds: Flow<Set<Story.Id>> = storageRepository.getViewedStoryIds()

  val uiState: StateFlow<UiState> = combine(
    storyIds,
    requestedStoryCount,
    focusedIndex,
    scroll,
    viewedStoryIds,
  ) { storyIds, requestedStoryCount, focusedIndex, scroll, viewedStoryIds ->
    if (requestedStoryCount == null) {
      return@combine UiState.Loading
    }
    val storyIds = storyIds.getOrElse {
      return@combine UiState.Error(it)
    }
    val storyIdsToLoad = storyIds.take(requestedStoryCount).drop(storyOverViews.size)
    if (storyIdsToLoad.isNotEmpty()) {
      val storyOverviewsPage = hnApiRepository.getStoryOverviews(storyIdsToLoad).getOrElse {
        return@combine UiState.Error(it)
      }
      this.storyOverViews += storyOverviewsPage
    }

    val uiStories = this.storyOverViews.mapIndexed { index, overview ->
      UiStoryOverview(
        id = overview.id,
        index = index,
        creationDate = overview.creationDate,
        title = overview.title,
        urlAbbreviated = overview.url?.shortenedUrl(),
        isViewed = overview.id in viewedStoryIds,
      )
    }
    UiState.Content(uiStories, focusedIndex, scroll)
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5.seconds),
    initialValue = UiState.Loading,
  )

  fun setScreenHeight(screenHeight: Int) {
    if (screenHeight == this.screenHeight) return
    this.screenHeight = screenHeight
    requestStoryCount(screenHeight)
    if (focusedIndex.value < scroll.value) {
      scroll.value = focusedIndex.value
    } else if (focusedIndex.value >= scroll.value + screenHeight) {
      scroll.value = focusedIndex.value - screenHeight + 1
    }
  }

  private fun requestStoryCount(requestedStoryCount: Int) {
    // No need to reload stories if the requested count gets smaller than what we currently have
    // TODO: we could be smarter and only fetch/append the stories needed due to the new count
    if (requestedStoryCount > (this.requestedStoryCount.value ?: 0)) {
      // Actually request 1.5x more than hinted
      this.requestedStoryCount.value = (requestedStoryCount * 1.5).toInt()
    }
  }

  fun onUpKeyPressed() {
    if (uiState.value !is UiState.Content) return
    val newFocusedIndex = focusedIndex.value - 1
    if (newFocusedIndex < 0) return
    focusedIndex.value = newFocusedIndex

    val additionalMargin = (screenHeight * SCROLL_ADDITIONAL_MARGIN_FACTOR).toInt()
    if (newFocusedIndex - scroll.value < additionalMargin) {
      scroll.value = (scroll.value - 1).coerceAtLeast(0)
    }
  }

  fun onDownKeyPressed() {
    val uiState = uiState.value
    if (uiState !is UiState.Content) return
    val newFocusIndex = focusedIndex.value + 1
    if (newFocusIndex > uiState.stories.size - 1) return

    val additionalMargin = (screenHeight * SCROLL_ADDITIONAL_MARGIN_FACTOR).toInt()
    if (newFocusIndex >= (requestedStoryCount.value ?: 0) - additionalMargin) {
      requestStoryCount((requestedStoryCount.value ?: 0) + screenHeight)
    }
    focusedIndex.value = newFocusIndex

    if (newFocusIndex >= scroll.value + screenHeight - additionalMargin) {
      scroll.value = (scroll.value + 1).coerceAtMost(uiState.stories.size - screenHeight)
    }
  }

  fun markStoryAsViewed(storyId: Story.Id) {
    viewModelScope.launch {
      storageRepository.markStoryAsViewed(storyId)
    }
  }

  fun reload() {
    scroll.value = 0
    reloadSignal()
  }
}

private fun String.shortenedUrl(): String {
  return removePrefix("https://")
    .removePrefix("http://")
    .removePrefix("www.")
    .substringBefore('/')
    // xyz.com -> xyz, but xxx.xyz.com -> xxx.xyz.com
    .replace(Regex("^([^/.]+)\\.com($|/.*)"), "$1$2")
}
