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

package org.jraf.hntui.ui.story.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jakewharton.mosaic.layout.fillMaxSize
import com.jakewharton.mosaic.layout.fillMaxWidth
import com.jakewharton.mosaic.layout.onKeyEvent
import com.jakewharton.mosaic.modifier.Modifier
import com.jakewharton.mosaic.text.AnnotatedString
import com.jakewharton.mosaic.text.SpanStyle
import com.jakewharton.mosaic.text.buildAnnotatedString
import com.jakewharton.mosaic.text.withStyle
import com.jakewharton.mosaic.ui.Box
import com.jakewharton.mosaic.ui.Color
import com.jakewharton.mosaic.ui.Column
import com.jakewharton.mosaic.ui.Text
import com.jakewharton.mosaic.ui.TextStyle
import com.jakewharton.mosaic.ui.UnderlineStyle
import org.jraf.hntui.data.hnapi.HnApiRepository
import org.jraf.hntui.data.storage.db.StorageRepository
import org.jraf.hntui.ui.components.Error
import org.jraf.hntui.ui.components.Loading
import org.jraf.hntui.ui.components.StatusBar
import org.jraf.hntui.ui.story.details.StoryDetailsViewModel.Companion.INDENT_WIDTH
import org.jraf.hntui.ui.story.details.StoryDetailsViewModel.UiState
import org.jraf.hntui.ui.story.details.StoryDetailsViewModel.UiState.Content.UiComment
import org.jraf.hntui.ui.story.details.StoryDetailsViewModel.UiState.Content.UiStory
import org.jraf.hntui.ui.theme.LocalTheme
import org.jraf.hntui.util.Dimensions
import org.jraf.hntui.util.Keyboard
import org.jraf.hntui.util.WithConstraints
import org.jraf.hntui.util.abbreviate
import org.jraf.hntui.util.formattedRelative
import org.jraf.klibhn.model.Story

@Composable
fun StoryDetailsScreen(
  hnApiRepository: HnApiRepository,
  storageRepository: StorageRepository,
  storyId: Story.Id,
  onGoBackToStoryList: () -> Unit,
) {
  val viewModel = viewModel(key = "StoryDetailsViewModel:$storyId") {
    StoryDetailsViewModel(hnApiRepository = hnApiRepository, storageRepository = storageRepository, storyId = storyId)
  }
  Column(Modifier.fillMaxSize()) {
    WithConstraints(Modifier.fillMaxWidth().weight(1f)) { constraints ->
      val availableHeight = constraints.maxHeight
      val availableWidth = constraints.maxWidth
      LaunchedEffect(constraints) {
        viewModel.setScreenDimensions(Dimensions(availableWidth, availableHeight))
      }
      Box(
        modifier = Modifier
          .fillMaxSize()
          .onKeyEvent { keyEvent ->
            when (keyEvent) {
              Keyboard.Escape -> {
                onGoBackToStoryList()
              }

              Keyboard.ArrowUp -> {
                viewModel.onUpKeyPressed()
              }

              Keyboard.ArrowDown -> {
                viewModel.onDownKeyPressed()
              }

              Keyboard.ArrowLeft -> {
                viewModel.onLeftKeyPressed()
              }

              Keyboard.ArrowRight -> {
                viewModel.onRightKeyPressed()
              }

              Keyboard.F5, Keyboard.R -> {
                viewModel.reload()
              }

              else -> return@onKeyEvent false
            }
            true
          },
      ) {
        val uiState by viewModel.uiState.collectAsState()
        when (val uiState = uiState) {
          UiState.Loading -> {
            Loading()
          }

          is UiState.Error -> {
            Error(uiState.throwable)
          }

          is UiState.Content -> {
            Story(
              content = uiState,
              availableWidth = availableWidth,
              availableHeight = availableHeight,
            )
          }
        }
      }
    }

    StatusBar("[↑/↓] Navigate", "[←/→] Expand/Collapse", "[r/F5] Reload", "[Esc] Back", "[q] Quit")
  }
}

@Composable
private fun Story(
  content: UiState.Content,
  availableWidth: Int,
  availableHeight: Int,
) {
  val story = content.story
  Column(
    modifier = Modifier.fillMaxSize(),
  ) {
    val isFirstCommentFocused = content.focusedCommentId == content.comments.firstOrNull()?.id
    val headerLines = story.toHeaderAnnotatedString(
      availableWidth = availableWidth,
      commentCount = content.totalCommentCount,
      isFirstCommentFocused = isFirstCommentFocused,
    )
    val totalLineCount = headerLines.size + content.comments.sumOf { it.lineCount }
    val start = content.scroll
    val end = (content.scroll + availableHeight).coerceAtMost(totalLineCount)

    val lines = mutableListOf<AnnotatedString>()
    var lineIndex = 0
    for (headerLine in headerLines) {
      if (lineIndex in start..<end) lines += headerLine
      lineIndex++
    }
    for ([commentIdx, comment] in content.comments.withIndex()) {
      if (lineIndex >= end) break
      val commentLineCount = comment.lineCount
      // Only build the comments that overlap the visible range
      if (lineIndex + commentLineCount > start) {
        val isFocused = comment.id == content.focusedCommentId
        val nextCommentIsFocused = commentIdx + 1 < content.comments.size && content.comments[commentIdx + 1].id == content.focusedCommentId
        val commentLines = comment.toAnnotatedString(availableWidth, isFocused = isFocused, nextCommentIsFocused = nextCommentIsFocused)
        for ([commentLineIdx, commentLine] in commentLines.withIndex()) {
          if (lineIndex + commentLineIdx in start..<end) lines += commentLine
        }
      }
      lineIndex += commentLineCount
    }
    for (line in lines) {
      Text(line)
    }
  }
}

private val UiComment.lineCount: Int get() = 1 + textLines.size + 1

@Composable
private fun UiStory.toHeaderAnnotatedString(
  availableWidth: Int,
  commentCount: Int,
  isFirstCommentFocused: Boolean,
): List<AnnotatedString> {
  return buildList {
    for (titleLine in titleLines) {
      add(AnnotatedString(titleLine, SpanStyle(textStyle = TextStyle.Bold)))
    }
    add(
      buildAnnotatedString {
        withStyle(SpanStyle(color = Color.Magenta)) {
          append(author)
        }
        append(' ')
        withStyle(SpanStyle(color = Color.Cyan)) {
          append(
            creationDate.formattedRelative(),
          )
        }
        append(' ')
        withStyle(SpanStyle(color = Color.Red)) {
          append("$score points")
        }
        append(' ')
        withStyle(SpanStyle(color = Color.Green)) {
          append("$commentCount comment${if (commentCount == 1) "" else "s"}")
        }
      }.abbreviate(availableWidth),
    )
    for (urlLine in urlLines) {
      add(AnnotatedString(urlLine, SpanStyle(underlineStyle = UnderlineStyle.Straight)))
    }
    for (textLine in textLines) {
      val isQuote = textLine.startsWith("│")
      add(
        AnnotatedString(
          textLine,
          SpanStyle(
            textStyle = if (isQuote) TextStyle.Italic else TextStyle.Unspecified,
            color = if (isQuote) LocalTheme.current.quoteForegroundColor else Color.Unspecified,
          ),
        ),
      )
    }
    // Empty line
    val backgroundColor = LocalTheme.current.backgroundColor
    add(
      if (isFirstCommentFocused && backgroundColor != null) {
        buildAnnotatedString {
          withStyle(
            SpanStyle(
              color = LocalTheme.current.focusedBackgroundColor,
              background = backgroundColor,
            ),
          ) {
            append("▂".repeat(availableWidth))
          }
        }
      } else {
        AnnotatedString.Builder("").toAnnotatedString()
      },
    )
  }
}

@Composable
private fun UiComment.toAnnotatedString(
  availableWidth: Int,
  isFocused: Boolean,
  nextCommentIsFocused: Boolean,
): List<AnnotatedString> {
  val indent = " ".repeat(indent * INDENT_WIDTH)
  return buildList {
    val creationDate = creationDate.formattedRelative()
    // Header line
    add(
      buildAnnotatedString {
        withStyle(
          SpanStyle(
            background = if (isFocused) {
              LocalTheme.current.focusedBackgroundColor
            } else {
              Color.Unspecified
            },
          ),
        ) {
          append(indent)
          withStyle(SpanStyle(color = Color.Magenta)) {
            append(author)
          }
          append(' ')
          withStyle(SpanStyle(color = Color.Cyan)) {
            append(creationDate)
          }
          val collapsed = "[$childCount]"
          if (isCollapsed) {
            append(' ')
            withStyle(SpanStyle(color = Color.Green)) {
              append(collapsed)
            }
          }
          val unread = "*"
          if (!isViewed) {
            append(' ')
            withStyle(SpanStyle(color = Color.Yellow, textStyle = TextStyle.Bold)) {
              append(unread)
            }
          } else if (!isAllDescendantsViewed && isCollapsed) {
            append(' ')
            withStyle(SpanStyle(color = Color.Yellow, textStyle = TextStyle.Dim)) {
              append(unread)
            }
          }

          if (isFocused) {
            val padding = availableWidth - indent.length -
              author.length -
              1 - creationDate.length -
              (if (isCollapsed) 1 + collapsed.length else 0) -
              (if (!isViewed || (!isAllDescendantsViewed && isCollapsed)) 1 + unread.length else 0)
            if (padding > 0) {
              append(" ".repeat(padding))
            }
          }
        }
      }.abbreviate(maxLength = availableWidth),
    )

    // Text lines
    for (textLine in textLines) {
      val isQuote = textLine.startsWith("│")
      add(
        buildAnnotatedString {
          withStyle(
            SpanStyle(
              textStyle = if (isQuote) TextStyle.Italic else TextStyle.Unspecified,
              color = if (isQuote) LocalTheme.current.quoteForegroundColor else Color.Unspecified,
              background = if (isFocused) {
                LocalTheme.current.focusedBackgroundColor
              } else {
                Color.Unspecified
              },
            ),
          ) {
            append(indent)
            append(textLine)
            if (isFocused) {
              val padding = availableWidth - textLine.length - indent.length
              if (padding > 0) {
                append(" ".repeat(padding))
              }
            }
          }
        },
      )
    }

    // Separator line
    val backgroundColor = LocalTheme.current.backgroundColor
    add(
      if (isFocused && backgroundColor != null) {
        buildAnnotatedString {
          withStyle(
            SpanStyle(
              color = backgroundColor,
              background = LocalTheme.current.focusedBackgroundColor,
            ),
          ) {
            append("▅".repeat(availableWidth))
          }
        }
      } else if (nextCommentIsFocused && backgroundColor != null) {
        buildAnnotatedString {
          withStyle(
            SpanStyle(
              color = LocalTheme.current.focusedBackgroundColor,
              background = backgroundColor,
            ),
          ) {
            append("▂".repeat(availableWidth))
          }
        }
      } else {
        AnnotatedString.Builder("").toAnnotatedString()
      },
    )
  }
}
