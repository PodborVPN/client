package podbor.driver

import arrow.core.Either
import kotlin.io.encoding.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private const val API_VERSION = 3

/** Конверт Invoke libXray: неизвестные поля ответа не мешают, `null` там — как отсутствующее поле. */
internal val libXrayJson = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
    coerceInputValues = true
}

@Serializable
internal data class RunEnvelope(val method: String, val payload: RunPayload, val apiVersion: Int = API_VERSION)

@Serializable
internal data class RunPayload(val xrayJson: String)

@Serializable
internal data class BareEnvelope(val method: String, val apiVersion: Int = API_VERSION)

@Serializable
internal data class ConvertEnvelope(val method: String, val payload: ConvertPayload, val apiVersion: Int = API_VERSION)

@Serializable
internal data class ConvertPayload(val text: String)

/** Ответ без данных: runXray и stopXray. */
@Serializable
internal data class RunReply(val success: Boolean = false)

/** Ответ конвертера; outbound — чужой JSON, его поля разбирает [podbor.core.draftOf]. */
@Serializable
internal data class ConvertReply(val success: Boolean = false, val data: ConvertData = ConvertData())

@Serializable
internal data class ConvertData(val outbounds: List<JsonObject> = emptyList())

/** runXray: конфиг Xray строкой в `xrayJson` (не путь к файлу). */
fun runRequest(configJson: String): String =
    libXrayJson.encodeToString(RunEnvelope.serializer(), RunEnvelope("runXray", RunPayload(configJson)))

fun stopRequest(): String = libXrayJson.encodeToString(BareEnvelope.serializer(), BareEnvelope("stopXray"))

/** Подписка целиком в `text`; сам текст секретен — в логи не уходит ни запрос, ни ответ. */
fun convertRequest(text: String): String = libXrayJson.encodeToString(
    ConvertEnvelope.serializer(),
    ConvertEnvelope("convertShareLinksToXrayJson", ConvertPayload(withSocksScheme(text))),
)

private val SOCKS5_SCHEME = Regex("""^([^\S\r\n]*)socks5://""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))

/** Закреплённая версия libXray читает socks://. Меняем только схему, включая ссылки в подписке base64. */
private fun withSocksScheme(text: String): String {
    if ("://" in text) return SOCKS5_SCHEME.replace(text, "$1socks://")
    val packed = text.filterNot(Char::isWhitespace)
    val opened = sequenceOf(Base64.Default, Base64.UrlSafe)
        .mapNotNull { base64 ->
            Either.catch {
                base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(packed).decodeToString(throwOnInvalidSequence = true)
            }.getOrNull()
        }
        .firstOrNull()
    return when {
        opened != null && SOCKS5_SCHEME.containsMatchIn(opened) -> SOCKS5_SCHEME.replace(opened, "$1socks://")
        else -> text
    }
}
