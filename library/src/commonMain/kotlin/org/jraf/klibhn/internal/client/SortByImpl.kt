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

import org.jraf.klibhn.client.HnClient

internal object SortByImpl {
  data class New(
    override val next: Int?,
  ) : HnClient.SortBy.New

  data class Best(
    override val page: Int,
    override val spanHours: Int,
  ) : HnClient.SortBy.Best {
    init {
      require(page > 0) { "page must be > 0" }
      require(spanHours > 0) { "spanHours must be > 0" }
    }
  }

  data class Pool(
    override val next: Int?,
  ) : HnClient.SortBy.Pool
}
