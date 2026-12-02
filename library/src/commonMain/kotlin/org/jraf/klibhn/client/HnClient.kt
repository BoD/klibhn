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

package org.jraf.klibhn.client

import kotlinx.library.watchdog.ExemptionReason
import kotlinx.library.watchdog.IntentionallyExhaustive
import kotlinx.library.watchdog.IntentionallyOpen
import org.jraf.klibhn.InternalKLibHnApi
import org.jraf.klibhn.client.HnClient.SortBy
import org.jraf.klibhn.client.HnClient.StoriesResult
import org.jraf.klibhn.internal.client.ConfigurationImpl
import org.jraf.klibhn.internal.client.ConfigurationImpl.HttpImpl
import org.jraf.klibhn.internal.client.ConfigurationImpl.HttpImpl.ProxyImpl
import org.jraf.klibhn.internal.client.HnClientImpl
import org.jraf.klibhn.internal.client.SortByImpl
import org.jraf.klibhn.internal.client.StoriesResultImpl
import org.jraf.klibhn.model.Story

@SubclassOptInRequired(InternalKLibHnApi::class)
interface HnClient : AutoCloseable {
  @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
  interface Configuration {
    val http: Http

    @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
    interface Http {
      val loggingLevel: LoggingLevel
      val logger: (message: String) -> Unit
      val proxy: Proxy?
      val bypassSslChecks: Boolean

      @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
      interface Proxy {
        val host: String
        val port: Int
      }

      @IntentionallyExhaustive(reason = ExemptionReason.API_DESIGN)
      enum class LoggingLevel {
        /**
         * No logs.
         */
        NONE,
        INFO,
        HEADERS,
        BODY,
        ALL,
      }

      companion object {
        fun Proxy(host: String, port: Int): Proxy = ProxyImpl(host = host, port = port)
      }
    }

    companion object {
      fun Http(
        loggingLevel: Http.LoggingLevel = Http.LoggingLevel.NONE,
        logger: (message: String) -> Unit = { message -> println(message) },
        proxy: Http.Proxy? = null,
        bypassSslChecks: Boolean = false,
      ): Http = HttpImpl(
        loggingLevel = loggingLevel,
        logger = logger,
        proxy = proxy,
        bypassSslChecks = bypassSslChecks,
      )
    }
  }

  @IntentionallyExhaustive(reason = ExemptionReason.EXTERNAL_CONTRACT, description = "Per HackerNews API")
  sealed interface SortBy {
    @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
    interface New : SortBy {
      val next: Int?
    }

    @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
    interface Best : SortBy {
      val page: Int
      val spanHours: Int
    }

    companion object {
      fun New(next: Int?): New = SortByImpl.New(next = next)

      fun Best(page: Int, spanHours: Int): Best = SortByImpl.Best(page = page, spanHours = spanHours)
    }
  }

  @SubclassOptInRequired(InternalKLibHnApi::class)
  interface StoriesResult<T : SortBy> {
    val stories: List<Story.Overview>
    val nextPage: T
  }

  suspend fun <T : SortBy> getStories(sortBy: T): Result<StoriesResult<T>>

  suspend fun getStoryWithComments(id: Story.Id): Result<Story.WithComments>

  companion object {
    fun Configuration(http: Configuration.Http = Configuration.Http()): Configuration = ConfigurationImpl(http = http)

    fun <T : SortBy> StoriesResult(stories: List<Story.Overview>, nextPage: T): StoriesResult<T> =
      StoriesResultImpl(stories = stories, nextPage = nextPage)
  }
}

fun HnClient(
  configuration: HnClient.Configuration = HnClient.Configuration(),
): HnClient = HnClientImpl(configuration)

suspend fun HnClient.getStories(): Result<StoriesResult<SortBy.Best>> = getStories(
  sortBy = SortBy.Best(
    page = 1,
    spanHours = 48,
  ),
)
