// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4,
// lib-multisrc/madara/src/eu/kanade/tachiyomi/multisrc/madara/MadaraBase.kt: parsePages, its chapter protector, and
// decryptChapterData; Models.kt: ChapterProtectorData.
// Modified for Novel Realm: the decrypted chapter read as the HTML of a text chapter, which takes the place of the
// protector in the page, rather than as a list of images; java.util.Base64 in place of Android's; PKCS5Padding, the
// same padding under the name the JVM knows.
package com.novelrealm.mobile.core.data.source.wpmanga

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private const val PROTECTOR = "#chapter-protector-data"
private const val INLINE_SCRIPT = "data:text/javascript;base64,"
private const val KEY_BYTES = 32
private const val IV_BYTES = 16
private const val HEX_RADIX = 16

private val protectorJson = Json { ignoreUnknownKeys = true }

/** The encrypted chapter of the protector of WP Manga: CryptoJS's ciphertext and salt. */
@Serializable
private class ChapterProtectorData(@SerialName("ct") val ciphertext: String, @SerialName("s") val salt: String)

/**
 * [document] with the chapter its WP Manga protector encrypts decrypted in place of the protector, so that the body
 * selectors find it; [document] as is when it has no protector. A protector that does not decrypt is a page the
 * source no longer reads.
 */
fun unprotected(document: Document): Document {
    val protector = document.selectFirst(PROTECTOR) ?: return document
    val html = try {
        htmlOf(decrypted(protector))
    } catch (error: GeneralSecurityException) {
        throw PageChangedException(document.location(), "chapter protector", error)
    } catch (error: IllegalArgumentException) {
        throw PageChangedException(document.location(), "chapter protector", error)
    }

    protector.after(html)
    protector.remove()

    return document
}

private fun decrypted(protector: Element): String {
    val source = protector.attr("src")
    val script = if (source.startsWith(INLINE_SCRIPT)) {
        Base64.getDecoder().decode(source.substringAfter(',')).decodeToString()
    } else {
        protector.data()
    }

    val password = script.substringAfter("wpmangaprotectornonce='").substringBefore("';")
    val encrypted = script.substringAfter("chapter_data='").substringBefore("';").replace("\\/", "/")

    return decryptChapterData(protectorJson.decodeFromString(ChapterProtectorData.serializer(), encrypted), password)
}

// The protector stores a JSON string of the chapter; an older one may store the HTML bare.
private fun htmlOf(decrypted: String): String = try {
    protectorJson.decodeFromString(String.serializer(), decrypted)
} catch (_: IllegalArgumentException) {
    decrypted
}

// OpenSSL's EVP_BytesToKey with MD5, as CryptoJS derives its key and initialisation vector from a passphrase.
private fun decryptChapterData(data: ChapterProtectorData, password: String): String {
    val salt = data.salt.chunked(2).map { it.toInt(HEX_RADIX).toByte() }.toByteArray()
    val digest = MessageDigest.getInstance("MD5")
    val secret = password.toByteArray()
    val keyAndIv = generateSequence(ByteArray(0)) { previous -> digest.digest(previous + secret + salt) }
        .drop(1)
        .take((KEY_BYTES + IV_BYTES) / digest.digestLength)
        .reduce(ByteArray::plus)
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")

    cipher.init(
        Cipher.DECRYPT_MODE,
        SecretKeySpec(keyAndIv.copyOfRange(0, KEY_BYTES), "AES"),
        IvParameterSpec(keyAndIv.copyOfRange(KEY_BYTES, KEY_BYTES + IV_BYTES)),
    )

    return cipher.doFinal(Base64.getDecoder().decode(data.ciphertext)).decodeToString()
}
