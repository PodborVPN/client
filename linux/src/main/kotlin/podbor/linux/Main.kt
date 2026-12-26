package podbor.linux

import arrow.core.Either
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.http.content.staticFiles
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import podbor.app.sub.current
import podbor.app.sub.inputOf
import podbor.app.sub.wordsOf
import podbor.core.Button
import podbor.driver.ProxyUdp
import podbor.driver.TransparentListen
import podbor.remote.BrainServer
import podbor.screen.Picked
import podbor.screen.Status
import podbor.screen.SubscriptionInput
import podbor.screen.trayOf
import java.io.File
import java.net.URI

/** Состояние для `GET /api/status`: слова экрана, без ключей и адресов подписки. [problem] — чем кончился последний приём подписки. */
@Serializable
data class StatusAnswer(val session: String, val line: String, val exit: String, val problem: String)

@Serializable
internal data class TransparentListener(val family: String, val address: String, val port: Int, val transports: List<String>)

@Serializable
internal data class TransparentAnswer(
    val schemaVersion: Int,
    val mode: String,
    val listeners: List<TransparentListener>,
    val requiredCapabilities: List<String>,
    val outboundMark: Int?,
    val state: String,
    val reason: String?,
    val dns: TransparentDns? = null,
)

@Serializable
internal data class TransparentDns(
    val clientQueries: String = "routed_as_traffic",
    val domainDetection: List<String> = listOf("http", "tls", "quic"),
    val encryptedName: String = "ip_then_default",
)

private fun answerOf(s: Status, problem: String) = StatusAnswer(s.session.toString(), trayOf(s).line, s.exit, problem)

private fun env(name: String, default: String): String = System.getenv().getOrDefault(name, default)

/** Настройки — из окружения контейнера. */
fun configFromEnv() = LinuxConfig(
    data = File(env("PODBOR_DATA", "/data")).also { it.mkdirs() },
    assets = File(env("PODBOR_ASSETS", "/opt/podbor/assets")),
    xray = env("PODBOR_XRAY", "xray"),
    xrayOwner = env("PODBOR_XRAY_OWNER", "podbor-xray-owner"),
    converter = env("PODBOR_CONVERTER", "libxray-cli"),
    // Без контейнера вход без пароля слушает только петлю; контейнер задаёт 0.0.0.0 в образе и публикует порт на петле хоста.
    proxyListen = env("PODBOR_PROXY_LISTEN", "127.0.0.1"),
    proxyPort = env("PODBOR_PROXY_PORT", "8898").toInt(),
    transparent = transparentFromEnv(),
    proxyUdp = proxyUdpFromEnv(),

)

/**
 * UDP входа-прокси: `PODBOR_PROXY_UDP=off` — вход отвергает UDP ASSOCIATE. `PODBOR_PROXY_UDP_IP` — адрес, который вход
 * называет клиенту (в контейнере — адрес, на котором порт опубликован на хосте); пусто — локальный адрес TCP-соединения.
 */
private fun proxyUdpFromEnv(): ProxyUdp = when (env("PODBOR_PROXY_UDP", "on")) {
    "off" -> ProxyUdp.Off
    "on" -> env("PODBOR_PROXY_UDP_IP", "").let { ip -> if (ip.isEmpty()) ProxyUdp.Local else ProxyUdp.Advertised(ip) }
    else -> error("Некорректный PODBOR_PROXY_UDP")
}

private fun transparentFromEnv(): List<TransparentListen> = when (env("PODBOR_TRANSPARENT_MODE", "off")) {
    "off" -> emptyList()
    "tproxy" -> {
        val port = env("PODBOR_TRANSPARENT_PORT", "").toIntOrNull()
        require(port != null && port in 1..65535) { "Некорректный PODBOR_TRANSPARENT_PORT" }
        val v4 = env("PODBOR_TRANSPARENT_LISTEN_V4", "")
        val v6 = env("PODBOR_TRANSPARENT_LISTEN_V6", "")
        require(v4.isEmpty() || v4.split('.').let { parts ->
            parts.size == 4 && parts.all { part -> (part.toIntOrNull() ?: -1) in 0..255 && part.all(Char::isDigit) }
        }) { "Некорректный PODBOR_TRANSPARENT_LISTEN_V4" }
        require(v6.isEmpty() || ':' in v6 && Either.catch {
            java.net.InetAddress.getByName(v6) is java.net.Inet6Address
        }.getOrNull() == true) { "Некорректный PODBOR_TRANSPARENT_LISTEN_V6" }
        require(v4.isNotEmpty() || v6.isNotEmpty()) { "Не задан адрес прозрачного входа" }
        listOf(v4, v6).filter(String::isNotEmpty).map { TransparentListen(it, port) }
    }
    else -> error("Некорректный PODBOR_TRANSPARENT_MODE")
}

/**
 * Запрос со своей страницы или не из браузера (нет Origin). Чужой сайт, открытый в том же браузере, достучался бы до
 * 127.0.0.1 сам: WebSocket и простой POST браузер не останавливает.
 */
private fun sameOrigin(call: ApplicationCall): Boolean {
    val origin = call.request.headers[HttpHeaders.Origin]
    if (origin == null) return true
    return Either.catch { URI(origin).authority }.getOrNull() == call.request.headers[HttpHeaders.Host]
}

/** Поднять сессию и подобрать выходы: подбор нужен, только если память сети не дала рабочего. */
private suspend fun connect(brain: Brain) {
    brain.start()
    brain.open()
    when (brain.status.value.board.button) {
        Button.Green, Button.Searching -> Unit
        Button.Idle, Button.Ready, Button.Red -> brain.press()
    }
}

/** Приём подписки: анализ, выбор, подъём прокси. Возвращает, чем кончилось, словами; пусто — всё получилось. */
private suspend fun accept(brain: Brain, input: SubscriptionInput): String =
    when (val out = brain.analyze(input, {}, {})) {
        is Either.Left -> wordsOf(out.value)
        is Either.Right -> when (val current = brain.subscriptions.current()) {
            null -> "подписка не сохранилась"
            else -> when (brain.select(current.id)) {
                is Picked.Expired -> "подписка кончилась"
                Picked.Ready -> "".also { connect(brain) }
            }
        }
    }

fun main() {
    val cfg = configFromEnv()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val brain = Brain(cfg, scope)
    val problem = MutableStateFlow("")
    val intake = Mutex()
    var running: Job? = null
    // Контейнер перезапустился — прокси поднимается сам, экран для этого не нужен.
    scope.launch { if (brain.hasSubscription()) connect(brain) }

    embeddedServer(CIO, port = env("PODBOR_WEB_PORT", "8899").toInt()) {
        install(ContentNegotiation) { json() }
        install(WebSockets)
        routing {
            get("/api/transparent") { call.respond(brain.transparentStatus()) }
            get("/api/status") { call.respond(answerOf(brain.status.value, problem.value)) }
            // Экран живёт, пока открыт сокет: закрылся — его вопросы к мозгу отменяются вместе с сессией.
            webSocket("/ws") {
                if (!sameOrigin(call)) return@webSocket close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "origin"))
                val server = BrainServer(brain, this) { send(Frame.Text(it)) }
                server.start()
                for (frame in incoming) if (frame is Frame.Text) server.receive(frame.readText())
            }
            // Текст подписки или ссылка — телом запроса. Анализ идёт минуты: ответ сразу, ход — в /api/status.
            post("/api/subscription") {
                if (!sameOrigin(call)) return@post call.respond(HttpStatusCode.Forbidden)
                val input = when (val parsed = inputOf(call.receiveText())) {
                    is Either.Left -> return@post call.respondText(
                        wordsOf(parsed.value),
                        status = HttpStatusCode.BadRequest
                    )

                    is Either.Right -> parsed.value
                }
                intake.withLock {
                    listOfNotNull(running).forEach { it.cancelAndJoin() }
                    problem.value = ""
                    running = scope.launch { problem.value = accept(brain, input) }
                }
                call.respond(HttpStatusCode.Accepted, answerOf(brain.status.value, problem.value))
            }
            staticFiles("/", File(env("PODBOR_WEB", "/opt/podbor/web")))
        }
    }.start(wait = true)
}
