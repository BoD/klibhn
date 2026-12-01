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
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.URLBuilder
import org.jraf.klibhn.client.HnClient
import org.jraf.klibhn.client.HnClient.Configuration
import org.jraf.klibhn.client.HnClient.Configuration.Http.LoggingLevel
import org.jraf.klibhn.client.HnClient.SortBy
import org.jraf.klibhn.client.HnClient.StoriesResult
import org.jraf.klibhn.model.Story
import org.jraf.klibnanolog.logd

internal class HnClientImpl(
  private var configuration: Configuration,
) : HnClient {
  private val service: HnService by lazy {
    HnService(provideHttpClient())
  }

  private fun provideHttpClient(): HttpClient {
    return createHttpClient(configuration.http) {
      install(HttpTimeout) {
        requestTimeoutMillis = 60_000
        connectTimeoutMillis = 60_000
        socketTimeoutMillis = 60_000
      }
      engine {
        // Set up a proxy if requested
        configuration.http.proxy?.let { httpProxy ->
          proxy = ProxyBuilder.http(
            URLBuilder().apply {
              host = httpProxy.host
              port = httpProxy.port
            }.build(),
          )
        }
      }

      // Setup logging if requested
      if (configuration.http.loggingLevel != LoggingLevel.NONE) {
        install(Logging) {
          logger = object : Logger {
            override fun log(message: String) {
              // TODO: remove klibnanolog dependency
              logd(message)
            }
          }
          level = when (configuration.http.loggingLevel) {
            LoggingLevel.NONE -> LogLevel.NONE
            LoggingLevel.INFO -> LogLevel.INFO
            LoggingLevel.HEADERS -> LogLevel.HEADERS
            LoggingLevel.BODY -> LogLevel.BODY
            LoggingLevel.ALL -> LogLevel.ALL
          }
        }
      }
    }
  }

  override suspend fun <T : SortBy> getStories(sortBy: T): Result<StoriesResult<T>> {
    return runCatching {
      service.getStories(sortBy)
    }
  }

  override suspend fun getStoryWithComments(id: Story.Id): Result<Story.WithComments> = runCatching {
    service.getStoryWithComments(id.id)
  }

  override fun close() {
    service.close()
  }
}

internal expect fun createHttpClient(
  configuration: Configuration.Http,
  configure: HttpClientConfig<*>.() -> Unit,
): HttpClient
