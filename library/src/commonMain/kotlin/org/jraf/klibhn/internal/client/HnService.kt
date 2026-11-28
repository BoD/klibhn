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

package org.jraf.klibhn.internal.client

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import org.jraf.klibhn.internal.client.html.HnStoryListHtmlParser
import org.jraf.klibhn.internal.client.html.HnStoryWithCommentsHtmlParser
import org.jraf.klibhn.model.Story

internal class HnService(
  private val httpClient: HttpClient,
) : AutoCloseable {
  private companion object {
    const val BASE_URL = "https://news.ycombinator.com"
  }

  private val storyListParser by lazy { HnStoryListHtmlParser() }
  private val storyWithCommentsParser by lazy { HnStoryWithCommentsHtmlParser() }

  suspend fun getBestStories(page: Int): List<Story.Overview> {
    val htmlStr: String = httpClient.get("$BASE_URL/best?p=$page").body()
    return storyListParser.parseStoryList(htmlStr)
  }

  suspend fun getStoryWithComments(id: Long): Story.WithComments {
    val htmlStr: String = httpClient.get("$BASE_URL/item?id=$id").body()
    return storyWithCommentsParser.parseStoryWithComments(htmlStr)
  }

  override fun close() {
    httpClient.close()
  }
}
