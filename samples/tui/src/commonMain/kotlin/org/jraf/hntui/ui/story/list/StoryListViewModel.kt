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

@file:OptIn(ExperimentalCoroutinesApi::class)

package org.jraf.hntui.ui.story.list

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jraf.hntui.data.hnapi.HnApiRepository
import org.jraf.hntui.data.storage.db.StorageRepository
import org.jraf.hntui.util.Dimensions
import org.jraf.hntui.util.Signal
import org.jraf.hntui.util.TuiViewModel
import org.jraf.klibhn.client.HnClient
import org.jraf.klibhn.model.Story
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val SCROLL_ADDITIONAL_MARGIN_FACTOR = .15

class StoryListViewModel(
  private val hnApiRepository: HnApiRepository,
  private val storageRepository: StorageRepository,
) : TuiViewModel() {
  enum class SortBy(
    val hnClientSortBy: HnClient.SortBy,
  ) {
    Best120(
      HnClient.SortBy.Best(
        page = 1,
        spanHours = 120,
      ),
    ),
    Best48(
      HnClient.SortBy.Best(
        page = 1,
        spanHours = 48,
      ),
    ),
    Best24(
      HnClient.SortBy.Best(
        page = 1,
        spanHours = 24,
      ),
    ),
    New(
      HnClient.SortBy.New(
        next = null,
      ),
    ),
    Pool(
      HnClient.SortBy.Pool(
        next = null,
      ),
    )
  }

  sealed interface UiState {
    val sortBy: SortBy

    data class Loading(
      override val sortBy: SortBy,
    ) : UiState

    data class Error(
      override val sortBy: SortBy,
      val throwable: Throwable,
    ) : UiState

    data class Content(
      override val sortBy: SortBy,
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
    val url: String?,
    val urlAbbreviated: String?,
    val isViewed: Boolean,
  )

  private val screenDimensions = MutableStateFlow<Dimensions?>(null)
  private val storedSortBy: Flow<SortBy> =
    storageRepository.getPreference(StorageRepository.PREFERENCE_KEY_SORT_BY, SortBy.Best48.name)
      .map { SortBy.valueOf(it) }
  private val sortBy = storedSortBy
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5.seconds),
      initialValue = SortBy.Best48,
    )

  private val requestedStoryCount = MutableStateFlow(0)
  private val focusedIndex = MutableStateFlow(0)
  private val scroll = MutableStateFlow(0)
  private val storyOverviews = MutableStateFlow<Result<List<Story.Overview>>>(Result.success(emptyList()))

  private val viewedStoryIds: Flow<Set<Story.Id>> = storageRepository.getViewedStoryIds()

  private val reloadSignal = Signal()

  private var nextPage: HnClient.SortBy = sortBy.value.hnClientSortBy

  init {
    viewModelScope.launch {
      screenDimensions.filterNotNull()
        .collect { dimensions ->
          val newRequestedStoryCount = (dimensions.height * 1.5).toInt()
          if (requestedStoryCount.value < newRequestedStoryCount) {
            requestedStoryCount.value = newRequestedStoryCount
          }

          if (focusedIndex.value < scroll.value) {
            scroll.value = focusedIndex.value
          } else if (focusedIndex.value >= scroll.value + dimensions.height) {
            scroll.value = focusedIndex.value - dimensions.height + 1
          }
        }
    }

    viewModelScope.launch {
      // `sortBy` may still hold its initial value at this point, so wait for the stored one before the first load.
      nextPage = storedSortBy.first().hnClientSortBy
      reloadSignal.flatMapLatest { requestedStoryCount }.collect { requestedStoryCount ->
        while (true) {
          val currentStoryCount = storyOverviews.value.getOrElse { emptyList() }.size
          if (currentStoryCount < requestedStoryCount) {
            delay(1.seconds)
            val newStoriesResult = hnApiRepository.getStories(nextPage)
            storyOverviews.value = newStoriesResult.map { newStories ->
              nextPage = newStories.nextPage
              val combinedStories = storyOverviews.value.getOrElse { emptyList() } + newStories.stories
              combinedStories.distinctBy { it.id }
            }.onFailure { break }
          } else {
            break
          }
        }
      }
    }
  }

  val uiState: StateFlow<UiState> = combine(
    sortBy,
    storyOverviews,
    focusedIndex,
    scroll,
    viewedStoryIds,
  ) { sortBy, storyOverviews, focusedIndex, scroll, viewedStoryIds ->
    val stories = storyOverviews.getOrElse {
      return@combine UiState.Error(sortBy, it)
    }
    if (stories.isEmpty()) {
      return@combine UiState.Loading(sortBy)
    }
    val uiStories = stories.mapIndexed { index, overview ->
      UiStoryOverview(
        id = overview.id,
        index = index,
        creationDate = overview.creationDate,
        title = overview.title,
        url = overview.url,
        urlAbbreviated = overview.url?.shortenedUrl(),
        isViewed = overview.id in viewedStoryIds,
      )
    }
    UiState.Content(sortBy, uiStories, focusedIndex, scroll)
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5.seconds),
    initialValue = UiState.Loading(sortBy.value),
  )

  fun setScreenDimensions(dimensions: Dimensions) {
    screenDimensions.value = dimensions
  }

  fun onUpKeyPressed() {
    if (uiState.value !is UiState.Content) return
    val height = screenDimensions.value?.height ?: return
    val newFocusedIndex = focusedIndex.value - 1
    if (newFocusedIndex < 0) return
    focusedIndex.value = newFocusedIndex

    val additionalMargin = (height * SCROLL_ADDITIONAL_MARGIN_FACTOR).toInt()
    if (newFocusedIndex - scroll.value < additionalMargin) {
      scroll.value = (scroll.value - 1).coerceAtLeast(0)
    }
  }

  fun onDownKeyPressed() {
    val uiState = uiState.value
    if (uiState !is UiState.Content) return
    val height = screenDimensions.value?.height ?: return
    val storyCount = uiState.stories.size
    val newFocusIndex = focusedIndex.value + 1
    if (newFocusIndex > storyCount - 1) {
      return
    }

    val additionalMargin = (height * SCROLL_ADDITIONAL_MARGIN_FACTOR).toInt()

    if (newFocusIndex >= storyCount - additionalMargin) {
      requestedStoryCount.value = storyCount + height
    }
    focusedIndex.value = newFocusIndex

    if (newFocusIndex >= scroll.value + height - additionalMargin) {
      scroll.value = (scroll.value + 1).coerceAtMost(uiState.stories.size - height)
    }

  }

  fun markStoryAsViewed(storyId: Story.Id) {
    viewModelScope.launch {
      storageRepository.markStoryAsViewed(storyId)
    }
  }

  fun markStoryAsUnviewed(storyId: Story.Id) {
    viewModelScope.launch {
      storageRepository.markStoryAsUnviewed(storyId)
    }
  }

  fun cycleSortBy() {
    setSortBy(SortBy.entries[(sortBy.value.ordinal + 1) % SortBy.entries.size])
  }

  private fun setSortBy(sortBy: SortBy) {
    viewModelScope.launch {
      storageRepository.setPreference(StorageRepository.PREFERENCE_KEY_SORT_BY, sortBy.name)
      // Pass the new value explicitly, as `this.sortBy` may not have received it yet.
      reload(sortBy)
    }
  }

  fun reload() {
    reload(sortBy.value)
  }

  private fun reload(sortBy: SortBy) {
    nextPage = sortBy.hnClientSortBy
    scroll.value = 0
    focusedIndex.value = 0
    storyOverviews.value = Result.success(emptyList())
    requestedStoryCount.value = ((screenDimensions.value?.height ?: 0) * 1.5).toInt()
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
