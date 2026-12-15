package com.novelrealm.mobile.core.data.source.wpmanga

import com.novelrealm.mobile.core.data.source.catalogue.PageChangedException
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

private const val PASSWORD = "f00dcafe"
private const val SALT = "0123456789abcdef"
private const val CHAPTER = "<p>The keeper lit the first lantern.</p><p>The harbour answered.</p>"

/** [plain] encrypted as CryptoJS does with a passphrase: AES-256-CBC, its key and IV from MD5 over [PASSWORD]. */
private fun encrypted(plain: String): String {
    val salt = SALT.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    val md5 = MessageDigest.getInstance("MD5")
    var block = ByteArray(0)
    var derived = ByteArray(0)

    while (derived.size < 48) {
        block = md5.digest(block + PASSWORD.toByteArray() + salt)
        derived += block
    }

    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")

    cipher.init(
        Cipher.ENCRYPT_MODE,
        SecretKeySpec(derived.copyOfRange(0, 32), "AES"),
        IvParameterSpec(derived.copyOfRange(32, 48)),
    )

    return Base64.getEncoder().encodeToString(cipher.doFinal(plain.toByteArray()))
}

/** The script of the protector, as WP Manga writes it, its slashes escaped. */
private fun script(payload: String): String {
    val data = """{"ct":"${encrypted(payload)}","iv":"00","s":"$SALT"}""".replace("/", "\\/")

    return "var wpmangaprotectornonce='$PASSWORD';var chapter_data='$data';"
}

class WpMangaProtectorTest {

    @Test
    fun theChapterOfAnInlineProtectorTakesItsPlace() {
        val payload = Json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(CHAPTER))
        val protector = """<script id="chapter-protector-data">${script(payload)}</script>"""
        val page = Jsoup.parse("""<div class="reading-content">$protector</div>""")

        val text = unprotected(page).select(".reading-content p").eachText()

        assertEquals(listOf("The keeper lit the first lantern.", "The harbour answered."), text)
        assertNull(page.selectFirst("#chapter-protector-data"))
    }

    @Test
    fun theProtectorOfADataAddressIsDecodedFirst() {
        val source = "data:text/javascript;base64," + Base64.getEncoder().encodeToString(script(CHAPTER).toByteArray())
        val protector = """<script id="chapter-protector-data" src="$source"></script>"""
        val page = Jsoup.parse("""<div class="reading-content">$protector</div>""")

        val text = unprotected(page).select(".reading-content p").eachText()

        assertEquals(2, text.size)
    }

    @Test
    fun aPageWithoutProtectorIsLeftAsIs() {
        val page = Jsoup.parse("<div class=\"reading-content\"><p>Plain.</p></div>")

        assertSame(page, unprotected(page))
        assertEquals("Plain.", page.text())
    }

    @Test(expected = PageChangedException::class)
    fun aProtectorThatDoesNotDecryptIsAPageChanged() {
        val wrong = script(CHAPTER).replace("nonce='$PASSWORD'", "nonce='wrong'")

        unprotected(Jsoup.parse("""<script id="chapter-protector-data">$wrong</script>""", "https://madara.test/c/1/"))
    }
}
