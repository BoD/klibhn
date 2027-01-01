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

/**
 * A client for reading stories and discussions from Hacker News.
 *
 * Create a client with the `HnClient()` factory and close it when finished to release its HTTP resources.
 */
@SubclassOptInRequired(InternalKLibHnApi::class)
interface HnClient : AutoCloseable {
  /** Settings for a Hacker News client. */
  @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
  interface Configuration {
    /** Settings for the underlying HTTP client. */
    val http: Http

    /** Logging, proxy, and TLS settings for the underlying HTTP client. */
    @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
    interface Http {
      /** The amount of HTTP traffic to log. */
      val loggingLevel: LoggingLevel

      /** Receives each HTTP log message when logging is enabled. */
      val logger: (message: String) -> Unit

      /** The HTTP proxy to use, or `null` to leave the proxy unconfigured. */
      val proxy: Proxy?

      /** Whether to bypass TLS certificate verification. */
      val bypassSslChecks: Boolean

      /** The address of an HTTP proxy. */
      @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
      interface Proxy {
        /** The hostname or IP address of the proxy. */
        val host: String

        /** The port on which the proxy listens. */
        val port: Int
      }

      /** Controls which details of HTTP requests and responses are logged. */
      @IntentionallyExhaustive(reason = ExemptionReason.API_DESIGN)
      enum class LoggingLevel {
        /** Disables HTTP logging. */
        NONE,

        /** Logs basic request and response information. */
        INFO,

        /** Logs request and response headers. */
        HEADERS,

        /** Logs request and response bodies. */
        BODY,

        /** Logs all available request and response details. */
        ALL,
      }

      /** Factories for HTTP proxy settings. */
      companion object {
        /**
         * Creates settings for an HTTP proxy.
         *
         * @param host The hostname or IP address of the proxy.
         * @param port The port on which the proxy listens.
         */
        fun Proxy(host: String, port: Int): Proxy = ProxyImpl(host = host, port = port)
      }
    }

    /** Factories for HTTP settings. */
    companion object {
      /**
       * Creates settings for the underlying HTTP client.
       *
       * @param loggingLevel The amount of HTTP traffic to log. Defaults to [Http.LoggingLevel.NONE].
       * @param logger Receives HTTP log messages. The default writes them to standard output.
       * @param proxy The HTTP proxy to use, or `null` to leave the proxy unconfigured.
       * @param bypassSslChecks Whether to bypass TLS certificate verification. Defaults to `false`.
       */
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

  /** Selects a story feed and the page to fetch from it. */
  @IntentionallyExhaustive(reason = ExemptionReason.EXTERNAL_CONTRACT, description = "Per HackerNews API")
  sealed interface SortBy {
    /** Selects stories in reverse chronological order. */
    @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
    interface New : SortBy {
      /** The story ID supplied by Hacker News to fetch the next page, or `null` for the first page. */
      val next: Int?
    }

    /** Selects the best stories within a time window. */
    @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
    interface Best : SortBy {
      /** The page number, starting at 1. */
      val page: Int

      /** The number of hours to look back for stories. */
      val spanHours: Int
    }

    /** Selects stories from the second-chance pool: older stories picked to get another chance at the front page. */
    @IntentionallyOpen(reason = ExemptionReason.API_DESIGN)
    interface Pool : SortBy {
      /** The story ID supplied by Hacker News to fetch the next page, or `null` for the first page. */
      val next: Int?
    }

    /** Factories for story feed and pagination parameters. */
    companion object {
      /**
       * Selects a page of the newest stories.
       *
       * @param next The story ID from the previous page's [StoriesResult.nextPage], or `null` for the first page.
       */
      fun New(next: Int?): New = SortByImpl.New(next = next)

      /**
       * Selects a page of the best stories within the given time window.
       *
       * @param page The page number, starting at 1.
       * @param spanHours The number of hours to look back for stories.
       */
      fun Best(page: Int, spanHours: Int): Best = SortByImpl.Best(page = page, spanHours = spanHours)

      /**
       * Selects a page of stories from the second-chance pool.
       *
       * @param next The story ID from the previous page's [StoriesResult.nextPage], or `null` for the first page.
       */
      fun Pool(next: Int?): Pool = SortByImpl.Pool(next = next)
    }
  }

  /**
   * A page of stories and the parameters needed to fetch the following page.
   *
   * @param T The feed type used for both pages.
   */
  @SubclassOptInRequired(InternalKLibHnApi::class)
  interface StoriesResult<T : SortBy> {
    /** Story summaries in the order returned by Hacker News. */
    val stories: List<Story.Overview>

    /** Pass these parameters to [HnClient.getStories] to fetch the next page of the same feed. */
    val nextPage: T
  }

  /**
   * Fetches one page of story summaries.
   *
   * @param sortBy The feed and page to fetch.
   * @return The page and its pagination parameters, or a failed [Result] if the request or parsing fails.
   */
  suspend fun <T : SortBy> getStories(sortBy: T): Result<StoriesResult<T>>

  /**
   * Fetches a story and its comment tree.
   *
   * @param id The Hacker News ID of the story.
   * @return The story and its comments, or a failed [Result] if the request or parsing fails.
   */
  suspend fun getStoryWithComments(id: Story.Id): Result<Story.WithComments>

  /** Factories for client settings and story pages. */
  companion object {
    /**
     * Creates client settings.
     *
     * @param http The settings for the underlying HTTP client.
     */
    fun Configuration(http: Configuration.Http = Configuration.Http()): Configuration = ConfigurationImpl(http = http)

    /**
     * Creates a page of stories with its pagination parameters.
     *
     * @param stories The story summaries for this page.
     * @param nextPage The parameters for fetching the next page of the same feed.
     */
    fun <T : SortBy> StoriesResult(stories: List<Story.Overview>, nextPage: T): StoriesResult<T> =
      StoriesResultImpl(stories = stories, nextPage = nextPage)
  }
}

/**
 * Creates a Hacker News client. Close the returned client when it is no longer needed.
 *
 * @param configuration The settings for the client and its HTTP transport.
 */
fun HnClient(
  configuration: HnClient.Configuration = HnClient.Configuration(),
): HnClient = HnClientImpl(configuration)

/**
 * Fetches the first page of best stories from the past 48 hours.
 *
 * @return The page and its pagination parameters, or a failed [Result] if the request or parsing fails.
 */
suspend fun HnClient.getStories(): Result<StoriesResult<SortBy.Best>> = getStories(
  sortBy = SortBy.Best(
    page = 1,
    spanHours = 48,
  ),
)
