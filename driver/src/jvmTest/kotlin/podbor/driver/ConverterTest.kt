package podbor.driver

import arrow.core.Either.Left
import arrow.core.getOrElse
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.io.encoding.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import podbor.core.Entry
import podbor.core.Telegram
import podbor.core.Web
import podbor.core.ServerId
import podbor.core.Transport
import podbor.core.classify

class ConverterTest : FunSpec({

    val sample = requireNotNull(javaClass.getResource("/converter-sample.txt")).readText()
    val outbounds = outboundsOfResponse(sample).getOrElse { error("фикстура не разобралась: $it") }

    test("ответ Invoke: предупреждения Xray перед JSON отбрасываются, outbound'ы читаются") {
        outbounds shouldHaveSize 6
    }

    test("outbounds пуст → Left(Failed(\"конвертер: нет outbounds\"))") {
        outboundsOfResponse("""{"success":true,"data":{"outbounds":[]}}""") shouldBe Left(EngineError.Failed("конвертер: нет outbounds"))
    }

    test("ответ с success=false → Left") {
        outboundsOfResponse("""{"success":false,"data":null,"error":"unsupported share format"}""").isLeft() shouldBe true
        outboundsOfResponse("").isLeft() shouldBe true
    }

    test("запрос конвертеру меняет только схему socks5, в том числе внутри подписки base64") {
        fun payload(text: String) = Json.parseToJsonElement(convertRequest(text)).jsonObject
            .getValue("payload").jsonObject.getValue("text").jsonPrimitive.content
        val local = "socks://127.0.0.1:21080"
        val alias = "socks5://Zml4dHVyZS11c2VyOmZpeHR1cmUtcGFzcw@example.org:1080#name"
        val canonical = alias.replaceFirst("socks5://", "socks://")
        payload(local) shouldBe local
        payload(alias) shouldBe canonical
        val mixed = "  ${alias.replaceFirst("socks5://", "SOCKS5://")}\r\n$local\r\nvless://example.org:443#socks5://label"
        val expected = "  $canonical\r\n$local\r\nvless://example.org:443#socks5://label"
        payload(mixed) shouldBe expected
        payload(Base64.encode(mixed.encodeToByteArray()).chunked(40).joinToString("\n")) shouldBe expected
        payload(Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(mixed.encodeToByteArray())) shouldBe expected
        val encoded = Base64.encode(local.encodeToByteArray())
        payload(encoded) shouldBe encoded
    }

    test("отказ libXray не передаёт параметры SOCKS в диагностику") {
        val failure = """{"success":false,"data":null,"error":"bad socks5://fixture-user:fixture-pass@example.org:1080"}"""
        outboundsOfResponse(failure) shouldBe Left(EngineError.Failed("конвертер не принял подписку"))
        runReplyOf(failure) shouldBe Left(EngineError.Failed("libXray вернул отказ"))
    }

    test("SOCKS outbound целиком идёт в пробу и выход сервиса") {
        val reply = """{"success":true,"data":{"outbounds":[{"protocol":"socks","tag":"SOCKS","settings":{"servers":[{"address":"example.org","port":1080,"users":[{"user":"fixture-user","pass":"fixture-pass"}]}]}}]}}"""
        val converted = outboundsOfResponse(reply).getOrElse { error("фикстура не разобралась: $it") }
        val servers = classify(draftsOf(converted)) { Entry.Unknown }
        val server = servers.single()
        server.transport shouldBe Transport.Socks5
        val tagged = retag(servers, converted)
        val analysis = buildConfig(servers, tagged, ConfigOpts(assetDir = "/assets"))
        val probe = analysis.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
            .single { it["inboundTag"]?.jsonArray == listOf(JsonPrimitive("in.${server.id.tag}")) }
        probe["outboundTag"] shouldBe JsonPrimitive(server.id.tag)

        val opts = ConfigOpts(assetDir = "/assets", tun = Tun.Proxy("127.0.0.1", 8898), services = setOf(Telegram, Web))
        val session = buildConfig(servers, tagged, opts)
        val serviceTag = exitTagOf(opts)(server.id, Telegram.id)
        for ((config, tag) in listOf(analysis to server.id.tag, session to serviceTag)) {
            val proxy = config.getValue("outbounds").jsonArray.map { it.jsonObject }.single { it["tag"] == JsonPrimitive(tag) }
            (proxy - "tag") shouldBe (converted.single() - "tag")
        }

        val routing = session.getValue("routing").jsonObject
        val serviceBalancer = routing.getValue("balancers").jsonArray.map { it.jsonObject }
            .single { it["tag"] == JsonPrimitive(balancerOf(Telegram.id)) }
        serviceBalancer["selector"] shouldBe JsonArray(listOf(JsonPrimitive(serviceTag)))
        serviceBalancer.containsKey("fallbackTag") shouldBe false
        val controls = routing.getValue("rules").jsonArray.map { it.jsonObject }
        controls.single { it["domain"] == JsonArray(listOf(JsonPrimitive("geosite:category-ru"))) }["outboundTag"] shouldBe JsonPrimitive(DIRECT)
        controls.last()["balancerTag"] shouldBe JsonPrimitive(EXIT_BALANCER)
    }

    test("имя = исходный tag конвертера, транспорт — из streamSettings") {
        val drafts = draftsOf(outbounds)
        drafts.map { it.name }[4] shouldBe "🇷🇺 RU-1 -> 🇳🇱 NL-3(gRPC)"
        drafts.map { it.transport }.take(3) shouldBe listOf(Transport.RealityVision, Transport.Xhttp, Transport.Grpc)
    }

    test("две одинаковые ремарки → два кандидата s001, s002") {
        fun ob(port: Int) = buildJsonObject {
            put("protocol", "vless"); put("tag", "Germany")
            putJsonObject("settings") { put("address", "10.0.0.1"); put("port", port) }
        }
        val servers = classify(draftsOf(listOf(ob(443), ob(8443)))) { Entry.Unknown }
        servers.map { it.id } shouldBe listOf(ServerId("s001"), ServerId("s002"))
        servers.map { it.name } shouldBe listOf("Germany", "Germany")
    }

    test("тот же конфиг под двумя ремарками — один кандидат (первый): ключ сервера один, Xray у них один outbound") {
        fun ob(tag: String) = buildJsonObject {
            put("protocol", "vless"); put("tag", tag)
            putJsonObject("settings") { put("address", "10.0.0.1"); put("port", 443) }
        }
        val drafts = draftsOf(listOf(ob("Germany"), ob("Germany 2"), ob("Germany")))
        drafts.map { it.name } shouldBe listOf("Germany")
        classify(drafts) { Entry.Unknown }.map { it.key }.toSet().size shouldBe 1
        draftKeysOf(listOf(ob("Germany"), ob("Germany 2"))).size shouldBe 2
    }

    test("retag: outbound получает tag = ServerId, остальное без изменений") {
        val servers = classify(draftsOf(outbounds)) { Entry.Unknown }
        val byId = retag(servers, outbounds)
        byId.keys shouldBe servers.map { it.id }.toSet()
        byId.getValue(ServerId("s005"))["tag"] shouldBe JsonPrimitive("s005")
        (byId.getValue(ServerId("s005")) - "tag") shouldBe (outbounds[4] - "tag")
    }

    test("непригодный outbound (freedom) не становится кандидатом") {
        draftsOf(listOf(buildJsonObject { put("protocol", "freedom"); put("tag", "direct") })).shouldBeInstanceOf<List<*>>().size shouldBe 0
    }
})
