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

@file:OptIn(ExperimentalTime::class)

package org.jraf.klibhn.internal.client.html

import io.ktor.http.parseQueryString
import org.jraf.klibhn.client.HnClient
import org.jraf.klibhn.client.HnClient.SortBy
import org.jraf.klibhn.client.HnClient.StoriesResult
import org.jraf.klibhn.internal.model.StoryImpl
import org.jraf.klibhn.model.Story
import org.jraf.klibregexdsl.Characters
import org.jraf.klibregexdsl.Digit
import org.jraf.klibregexdsl.Group
import org.jraf.klibregexdsl.Sequence
import org.jraf.klibregexdsl.WhitespaceCharacter
import org.jraf.klibregexdsl.characterClass
import org.jraf.klibregexdsl.negation
import org.jraf.klibregexdsl.oneOrMoreTimes
import org.jraf.klibregexdsl.zeroOrMoreTimes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

internal class HnStoryListHtmlParser {
  private val attributeValue = negation(characterClass('"')).oneOrMoreTimes()

  private val storyIdRegex = Sequence(
    Characters("""<tr class="athing submission" id=""""),
    Group(Digit.oneOrMoreTimes()),
    Characters("""">"""),
  ).toRegex()

  private val titleRegex = Sequence(
    Characters("""<span class="titleline"><a href=""""),
    Group(attributeValue), // URL
    Characters("\""),
    negation(characterClass('>')).zeroOrMoreTimes(),
    Characters(">"),
    Group(negation(characterClass('<')).oneOrMoreTimes()), // Title
    Characters("</a>"),
  ).toRegex()

  private val subtextStartRegex = Sequence(
    WhitespaceCharacter.zeroOrMoreTimes(),
    Characters("""<tr><td colspan="2"></td><td class="subtext">"""),
  ).toRegex()

  private val authorRegex = Sequence(
    Characters("""<a href="user?id="""),
    Group(attributeValue),
    Characters("\""),
  ).toRegex()

  private val creationDateRegex = Sequence(
    Characters("""<span class="age" title=""""),
    Group(attributeValue),
    Characters("\""),
  ).toRegex()

  private val scoreRegex = Sequence(
    Characters("""<span class="score" id="score_"""),
    Digit.oneOrMoreTimes(),
    Characters("""">"""),
    Group(Digit.oneOrMoreTimes()),
    Characters(" point"),
  ).toRegex()

  private val commentCountRegex = Sequence(
    Characters("""<a href="item?id="""),
    Digit.oneOrMoreTimes(),
    Characters("""">"""),
    Group(Digit.oneOrMoreTimes()),
    Characters("&nbsp;comment"),
  ).toRegex()

  private val moreLinkRegex = Regex("""<a\s+href=['"]([^'"]+)['"]\s+class=['"]morelink['"]""")

  fun <T : SortBy> parseStoryList(htmlStr: String, sortBy: T): StoriesResult<T> {
    val stories = storyIdRegex.findAll(htmlStr).mapNotNull { storyMatch ->
      val rowStart = storyMatch.range.last + 1
      val rowEnd = htmlStr.indexOf("</tr>", rowStart)
      if (rowEnd == -1) return@mapNotNull null
      val titleMatch = titleRegex.find(htmlStr.substring(rowStart, rowEnd)) ?: return@mapNotNull null
      val (url, title) = titleMatch.destructured

      // The metadata is in the next row. Match it here so a missing row cannot borrow another story's metadata.
      val subtextMatch = subtextStartRegex.matchAt(htmlStr, rowEnd + "</tr>".length) ?: return@mapNotNull null
      val subtextStart = subtextMatch.range.last + 1
      val subtextEnd = htmlStr.indexOf("</td>", subtextStart)
      if (subtextEnd == -1) return@mapNotNull null
      val subtext = htmlStr.substring(subtextStart, subtextEnd)
      val author = authorRegex.find(subtext)?.groupValues?.get(1) ?: return@mapNotNull null
      val creationDate = creationDateRegex.find(subtext)?.groupValues?.get(1) ?: return@mapNotNull null

      StoryImpl.Overview(
        id = Story.Id(storyMatch.groupValues[1].toLong()),
        creationDate = Instant.parse(creationDate + "Z"),
        title = title,
        author = author,
        score = scoreRegex.find(subtext)?.groupValues?.get(1)?.toInt() ?: 0,
        url = url.takeIf { it.startsWith("http") },
        commentCount = commentCountRegex.find(subtext)?.groupValues?.get(1)?.toInt() ?: 0,
      )
    }.toList()
    return HnClient.StoriesResult(stories, parseNextPage(htmlStr, sortBy))
  }

  private fun <T : SortBy> parseNextPage(htmlStr: String, sortBy: T): T {
    val href = checkNotNull(moreLinkRegex.find(htmlStr)?.groupValues?.get(1)) { "Missing story pagination link" }
    val path = href.substringBefore('?').removePrefix("/")
    val parameters = parseQueryString(href.substringAfter('?', "").replace("&amp;", "&"))
    val nextPage = when (sortBy) {
      is SortBy.Best -> {
        check(path == "best") { "Expected a best stories pagination link" }
        val page = checkNotNull(parameters["p"]?.toIntOrNull()) { "Invalid next best stories page" }
        SortBy.Best(page = page, spanHours = sortBy.spanHours)
      }

      is SortBy.New -> {
        check(path == "newest") { "Expected a newest stories pagination link" }
        val next = checkNotNull(parameters["next"]?.toIntOrNull()) { "Invalid next story ID" }
        SortBy.New(next = next)
      }

      is SortBy.Pool -> {
        check(path == "pool") { "Expected a pool stories pagination link" }
        val next = checkNotNull(parameters["next"]?.toIntOrNull()) { "Invalid next story ID" }
        SortBy.Pool(next = next)
      }
    }
    @Suppress("UNCHECKED_CAST")
    return nextPage as T
  }
}
