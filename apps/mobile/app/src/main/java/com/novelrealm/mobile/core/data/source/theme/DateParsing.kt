// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4, core/src/main/kotlin/keiyoushi/utils/Date.kt.
// Modified for Novel Realm: java.time's Instant in place of Kotlin's, the errors of java.time caught by type, and
// without the deprecated SimpleDateFormat helper.
package com.novelrealm.mobile.core.data.source.theme

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * [date], a date without a time such as `yyyy-MM-dd`, as the epoch milliseconds of the start of that day in [zone],
 * else in the zone of this formatter, else in that of the device; 0 when null or unreadable.
 */
fun DateTimeFormatter.tryParseDate(date: String?, zone: ZoneId? = null): Long = epochMillisOrZero {
    date?.let { LocalDate.parse(it, this).atStartOfDay(zone ?: this.zone ?: ZoneId.systemDefault()).toInstant() }
}

/**
 * [date], a date and a time such as `yyyy-MM-dd HH:mm:ss`, as epoch milliseconds in [zone], else in the zone of this
 * formatter, else in that of the device; an offset written in [date] is ignored. 0 when null or unreadable.
 */
fun DateTimeFormatter.tryParseDateTime(date: String?, zone: ZoneId? = null): Long = epochMillisOrZero {
    date?.let { LocalDateTime.parse(it, this).atZone(zone ?: this.zone ?: ZoneId.systemDefault()).toInstant() }
}

/** [date], whose own offset or zone decides the instant, as with `yyyy-MM-dd'T'HH:mm:ssXXX`; 0 when unreadable. */
fun DateTimeFormatter.tryParseZonedDateTime(date: String?): Long = epochMillisOrZero {
    date?.let { ZonedDateTime.parse(it, this).toInstant() }
}

/** [date], an ISO 8601 instant such as `1999-03-22T05:06:07Z` or `1999-03-22T05:06:07+01:00`; 0 when unreadable. */
fun tryParseInstant(date: String?): Long = epochMillisOrZero {
    date?.let { DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(it, Instant::from) }
}

private fun epochMillisOrZero(parse: () -> Instant?): Long = try {
    parse()?.toEpochMilli() ?: 0L
} catch (_: DateTimeException) {
    0L
}
