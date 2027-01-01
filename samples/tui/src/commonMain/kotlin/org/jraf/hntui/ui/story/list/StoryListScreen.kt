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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jakewharton.mosaic.layout.fillMaxSize
import com.jakewharton.mosaic.layout.fillMaxWidth
import com.jakewharton.mosaic.layout.onKeyEvent
import com.jakewharton.mosaic.modifier.Modifier
import com.jakewharton.mosaic.text.SpanStyle
import com.jakewharton.mosaic.text.buildAnnotatedString
import com.jakewharton.mosaic.text.withStyle
import com.jakewharton.mosaic.ui.Box
import com.jakewharton.mosaic.ui.Color
import com.jakewharton.mosaic.ui.Column
import com.jakewharton.mosaic.ui.Text
import com.jakewharton.mosaic.ui.TextStyle
import org.jraf.hntui.data.hnapi.HnApiRepository
import org.jraf.hntui.data.storage.db.StorageRepository
import org.jraf.hntui.ui.components.Error
import org.jraf.hntui.ui.components.Loading
import org.jraf.hntui.ui.components.StatusBar
import org.jraf.hntui.ui.story.list.StoryListViewModel.UiState
import org.jraf.hntui.ui.theme.LocalTheme
import org.jraf.hntui.util.Dimensions
import org.jraf.hntui.util.Keyboard
import org.jraf.hntui.util.WithConstraints
import org.jraf.hntui.util.abbreviate
import org.jraf.hntui.util.formattedRelative
import org.jraf.hntui.util.htmlToText
import org.jraf.hntui.util.withLink
import org.jraf.klibhn.model.Story

@Composable
fun StoryListScreen(
  hnApiRepository: HnApiRepository,
  storageRepository: StorageRepository,
  onSelectStory: (Story.Id) -> Unit,
) {
  val viewModel = viewModel {
    StoryListViewModel(
      hnApiRepository = hnApiRepository,
      storageRepository = storageRepository,
    )
  }
  Column(Modifier.fillMaxSize()) {
    val uiState by viewModel.uiState.collectAsState()
    WithConstraints(Modifier.fillMaxWidth().weight(1f)) { constraints ->
      val availableHeight = constraints.maxHeight
      val availableWidth = constraints.maxWidth
      LaunchedEffect(availableHeight) {
        viewModel.setScreenDimensions(Dimensions(availableWidth, availableHeight))
      }

      when (val uiState = uiState) {
        is UiState.Loading -> {
          Loading()
        }

        is UiState.Error -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .onKeyEvent { keyEvent ->
                when (keyEvent) {
                  Keyboard.F5, Keyboard.R -> {
                    viewModel.reload()
                  }

                  else -> return@onKeyEvent false
                }
                true
              },
          ) {
            Error(uiState.throwable)
          }
        }

        is UiState.Content -> {
          StoryList(
            content = uiState,
            onUpKeyPressed = viewModel::onUpKeyPressed,
            onDownKeyPressed = viewModel::onDownKeyPressed,
            onSelectStory = { storyId ->
              viewModel.markStoryAsViewed(storyId)
              onSelectStory(storyId)
            },
            onReload = viewModel::reload,
            onCycleSortBy = viewModel::cycleSortBy,
            onToggleViewed = { storyId, isViewed ->
              if (isViewed) viewModel.markStoryAsUnviewed(storyId) else viewModel.markStoryAsViewed(
                storyId,
              )
            },
            availableHeight = availableHeight,
            availableWidth = availableWidth,
          )
        }
      }
    }
    val sort = when (uiState.sortBy) {
      StoryListViewModel.SortBy.Best120 -> "Best 5d"
      StoryListViewModel.SortBy.Best48 -> "Best 2d"
      StoryListViewModel.SortBy.Best24 -> "Best 1d"
      StoryListViewModel.SortBy.New -> "New"
      StoryListViewModel.SortBy.Pool -> "Pool"
    }
    StatusBar("[↑/↓] Navigate", "[Enter] Open", "[r/F5] Reload", "[v] Toggle Viewed", "[s/F6] Sort: $sort", "[q/Esc] Quit")
  }
}

@Composable
private fun StoryList(
  content: UiState.Content,
  onUpKeyPressed: () -> Unit,
  onDownKeyPressed: () -> Unit,
  onSelectStory: (Story.Id) -> Unit,
  onReload: () -> Unit,
  onCycleSortBy: () -> Unit,
  onToggleViewed: (Story.Id, Boolean) -> Unit,
  availableHeight: Int,
  availableWidth: Int,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .onKeyEvent { keyEvent ->
        when (keyEvent) {
          Keyboard.ArrowUp -> {
            onUpKeyPressed()
          }

          Keyboard.ArrowDown -> {
            onDownKeyPressed()
          }

          Keyboard.Enter -> {
            onSelectStory(content.stories[content.focusedIndex].id)
          }

          Keyboard.F5, Keyboard.R -> {
            onReload()
          }

          Keyboard.V -> {
            val story = content.stories[content.focusedIndex]
            onToggleViewed(story.id, story.isViewed)
          }

          Keyboard.F6, Keyboard.S -> {
            onCycleSortBy()
          }

          else -> return@onKeyEvent false
        }
        true
      },
  ) {
    for (story in content.stories.drop(content.scroll).take(availableHeight)) {
      val urlAbbreviated = story.urlAbbreviated
      val urlAbbreviatedLength = urlAbbreviated?.length ?: 0
      val creationDate = story.creationDate.formattedRelative()
      val title = story.title.htmlToText().abbreviate(availableWidth - 1 - creationDate.length - 1 - urlAbbreviatedLength)
      val isFocused = content.focusedIndex == story.index
      val isUnread = !story.isViewed
      Text(
        buildAnnotatedString {
          withStyle(
            SpanStyle(
              textStyle = if (isUnread) {
                TextStyle.Unspecified
              } else {
                TextStyle.Dim
              },
              background = if (isFocused) {
                LocalTheme.current.focusedBackgroundColor
              } else {
                Color.Unspecified
              },
            ),
          ) {
            append(title)
            append(" ")
            withStyle(
              SpanStyle(
                color = Color.Cyan,
              ),
            ) {
              append(creationDate)
            }
            if (urlAbbreviated != null) {
              append(" ")
              withStyle(
                SpanStyle(
                  color = Color.Green,
                  textStyle = TextStyle.Dim,
                ),
              ) {
                append(urlAbbreviated.withLink(story.url!!))
              }
            }
            if (isFocused) {
              val padding = availableWidth -
                creationDate.length -
                1 - title.length -
                1 - urlAbbreviatedLength
              if (padding > 0) {
                append(" ".repeat(padding))
              }
            }
          }
        }.abbreviate(availableWidth),
      )
    }
  }
}
