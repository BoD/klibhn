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

package org.jraf.hntui.util

import com.jakewharton.mosaic.text.AnnotatedString
import com.jakewharton.mosaic.text.buildAnnotatedString

fun String.abbreviate(maxLength: Int): String {
  if (length <= maxLength) return this
  if (maxLength == 1) return "…"
  if (maxLength <= 0) return ""
  val abbreviated = take(maxLength - 1)
  val spacesSuffix = abbreviated.takeLastWhile { it.isWhitespace() }
  return abbreviated.trimEnd() + "…" + spacesSuffix
}

fun AnnotatedString.abbreviate(maxLength: Int): AnnotatedString {
  if (length <= maxLength) return this
  if (maxLength <= 0) return buildAnnotatedString {}

  var index = 0
  var visibleLength = 0
  var linkOpen = false
  var trimmedEnd = 0
  var linkOpenAtTrimmedEnd = false
  val spacesSuffix = StringBuilder()
  val osc8Sequences = osc8Regex.findAll(text).iterator()
  var osc8Sequence = if (osc8Sequences.hasNext()) osc8Sequences.next() else null
  while (index < length) {
    if (osc8Sequence != null && index == osc8Sequence.range.first) {
      linkOpen = osc8Sequence.groupValues[1].isNotEmpty()
      index = osc8Sequence.range.last + 1
      osc8Sequence = if (osc8Sequences.hasNext()) osc8Sequences.next() else null
      continue
    }

    val char = this[index++]
    if (char.isHighSurrogate() && index < length && this[index].isLowSurrogate()) index++
    visibleLength++
    if (visibleLength > maxLength) break
    if (visibleLength == maxLength) continue // Leave room for the ellipsis.
    if (char.isWhitespace()) {
      spacesSuffix.append(char)
    } else {
      trimmedEnd = index
      linkOpenAtTrimmedEnd = linkOpen
      spacesSuffix.clear()
    }
  }
  if (visibleLength <= maxLength) return this

  return buildAnnotatedString {
    val original = this@abbreviate
    append(original, 0, trimmedEnd)
    if (linkOpenAtTrimmedEnd) append(OSC_8_CLOSE)
    append("…")
    for (span in original.spanStyles) {
      if (trimmedEnd - 1 in span.start until span.end) {
        addStyle(span.item, trimmedEnd, length)
      }
    }
    append(spacesSuffix.toString())
  }
}

private fun String.split(maxWidth: Int, firstLineMaxWidth: Int): List<String> {
  val lines = mutableListOf<String>()
  var currentLine = ""
  var currentMaxWidth = firstLineMaxWidth
  for (c in this) {
    if (currentLine.length + 1 > currentMaxWidth) {
      lines += currentLine
      currentLine = c.toString()
      currentMaxWidth = maxWidth
    } else {
      currentLine += c
    }
  }
  lines += currentLine
  return lines
}

fun List<String>.wrapped(maxWidth: Int): List<String> = flatMap { it.wrapped(maxWidth) }.let {
  buildList {
    var isQuote = false
    for ([index, line] in it.withIndex()) {
      if (line.startsWith("│")) {
        if (!isQuote) {
          if (index != 0) {
            add("")
          }
          isQuote = true
        }
      } else {
        if (isQuote) {
          isQuote = false
          add("")
        }
      }
      add(line)
    }
  }
}

fun String.wrapped(maxWidth: Int): List<String> {
  val isQuote = startsWith(">")
  val isListItem = startsWith("- ")

  // Replace ">xyz" with "│ xyz"
  val text = if (isQuote) {
    "│ " + substring(1).trimStart()
  } else {
    this
  }

  if (text.length <= maxWidth) {
    return listOf(text)
  }
  val lines = mutableListOf<String>()
  val words = text.split(" ").toMutableList()
  var currentLine = ""
  while (words.isNotEmpty()) {
    val word = words.removeAt(0)
    val newLine = if (currentLine.isEmpty()) {
      word
    } else {
      "$currentLine $word"
    }
    if (newLine.length > maxWidth) {
      if (word.length > maxWidth) {
        words.addAll(0, word.split(maxWidth, maxWidth - currentLine.length - 1))
        continue
      } else {
        val syllables = word.syllabify().split("\u00AD")
        val candidates = (syllables.size - 1 downTo 1).map { idx ->
          buildString {
            append(syllables.take(idx).joinToString(""))
            append("-")
          } to syllables.drop(idx).joinToString("")
        }
        val [prefix, suffix] = candidates.firstOrNull { [prefix, _] ->
          val newLineWithPrefix = if (currentLine.isEmpty()) {
            prefix
          } else {
            "$currentLine $prefix"
          }
          prefix.length >= 5 && newLineWithPrefix.length <= maxWidth
        } ?: ("" to word)
        if (prefix.isNotEmpty()) {
          lines.add("$currentLine $prefix")
          currentLine = if (isQuote) "│ $suffix" else if (isListItem) "  $suffix" else suffix
        } else {
          lines.add(currentLine)
          currentLine = if (isQuote) "│ $word" else if (isListItem) "  $word" else word
        }
      }
    } else {
      currentLine = newLine
    }
  }
  if (currentLine.isNotEmpty()) {
    lines.add(currentLine)
  }
  return lines
}

fun String.htmlToText(): String {
  return replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&apos;", "'")
    .replace("&#x27;", "'")
    .replace("&#x2F;", "/")
    .replace("&#x60;", "`")
    .replace("&#x3C;", "<")
    .replace("&#x3E;", ">")
    .replace(Regex("<br\\s*/?>"), "\n")
    .replace(Regex("<p\\s*/?>"), "\n")
    .replace(Regex("<a\\s+href=\"([^\"]+)\"[^>]*>(.*?)</a>")) { matchResult ->
      matchResult.groupValues[1]
    }
    .replace(Regex("<[^>]+>"), "")
}

fun String.htmlWrapped(maxWidth: Int): List<String> {
  return htmlToText().split("\n").wrapped(maxWidth)
}

expect fun String.syllabify(): String
