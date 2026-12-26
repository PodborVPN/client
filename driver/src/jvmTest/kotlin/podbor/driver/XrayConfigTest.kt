package podbor.driver

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.shuffle
import io.kotest.property.checkAll
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import podbor.core.Endpoint
import podbor.core.Entry
import podbor.core.Instagram
import podbor.core.ProbeSpec
import podbor.core.ServiceId
import podbor.core.service
import podbor.core.Server
import podbor.core.ServerId
import podbor.core.Telegram
import podbor.core.Transport

class XrayConfigTest : FunSpec({

    fun server(n: Int) = Server(ServerId("s%03d".format(n)), "name$n", Endpoint("10.0.0.$n", 443), Transport.Grpc, "chrome", Entry.Unknown, "k$n")
    val servers = (1..3).map(::server)
    val outbounds = servers.associate { it.id to buildJsonObject { put("protocol", "vless"); put("tag", it.id.tag) } }
    val opts = ConfigOpts(assetDir = "/assets")
    val cfg = buildConfig(servers, outbounds, opts)

    val rules = cfg.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
    fun JsonObject.strs(k: String): List<String> = this[k].let { v -> if (v is JsonArray) v.map { it.jsonPrimitive.content } else emptyList() }
    fun JsonObject.ruleTag(): String? = this["ruleTag"].let { if (it is JsonPrimitive) it.content else null }
    fun indexOf(pred: (JsonObject) -> Boolean) = rules.indexOfFirst(pred)

    test("inbound кандидата ведёт в свой outbound раньше geo-правил") {
        val candidate = indexOf { it.strs("inboundTag") == listOf("in.s002") }
        rules[candidate]["outboundTag"] shouldBe JsonPrimitive("s002")
        candidate shouldBeLessThan indexOf { "geoip:ru" in it.strs("ip") }
        candidate shouldBeLessThan indexOf { "geosite:category-ru" in it.strs("domain") }
    }

    test("российский домен и geoip:ru → direct, остальное → балансер exit") {
        rules[indexOf { "geosite:category-ru" in it.strs("domain") }]["outboundTag"] shouldBe JsonPrimitive("direct")
        rules[indexOf { "geoip:ru" in it.strs("ip") }]["outboundTag"] shouldBe JsonPrimitive("direct")
        rules.last()["balancerTag"] shouldBe JsonPrimitive("exit")
        val balancer = cfg.getValue("routing").jsonObject.getValue("balancers").jsonArray.single().jsonObject
        balancer.strs("selector") shouldBe listOf("s001", "s002", "s003")
        cfg.getValue("outbounds").jsonArray.map { it.jsonObject.getValue("tag").jsonPrimitive.content } shouldBe
            listOf("s001", "s002", "s003", "direct", "block")
    }

    test("DNS: российские домены — локальный резолвер, прочее — 1.1.1.1") {
        val dns = cfg.getValue("dns").jsonObject.getValue("servers").jsonArray
        dns[0].jsonObject.strs("domains") shouldBe listOf("geosite:category-ru")
        dns[0].jsonObject["address"] shouldBe JsonPrimitive("localhost")
        dns[1] shouldBe buildJsonObject { put("address", "1.1.1.1") }
    }

    test("конфиг совпадает с эталоном, который принимает Xray (`xray run -test`): анализ, сессия, без кандидатов") {
        fun golden(name: String) = Json.parseToJsonElement(
            checkNotNull(javaClass.getResource("/fixtures/xray-config/$name.json")).readText(),
        ).jsonObject
        buildConfig(emptyList(), emptyMap(), opts) shouldBe golden("empty")
        val both = setOf(Telegram, Instagram)
        buildConfig(servers, outbounds, opts.copy(services = both, socks = SocksIn.Locked(SocksAuth("u", "p")))) shouldBe golden("scan")
        buildConfig(
            servers, outbounds,
            opts.copy(
                api = ApiListen.Unix("/tmp/xray-api.sock"), tun = Tun.On(42), services = both, uids = mapOf("org.telegram.messenger" to 10304), logLevel = "info",
                socks = SocksIn.Locked(SocksAuth("u", "p")), accessLog = AccessLog.File("/tmp/access.log"), ruDns = RuDns.Yandex,
            ),
        ) shouldBe golden("session")
    }

    test("вход-прокси сессии: mixed на заданном адресе, пары как у TUN, без fd и DNS-выхода") {
        val proxy = opts.copy(tun = Tun.Proxy("0.0.0.0", 8888), services = setOf(Telegram))
        val conf = buildConfig(servers, outbounds, proxy)
        val inbound = conf.getValue("inbounds").jsonArray.map { it.jsonObject }.single { it["protocol"] == JsonPrimitive("mixed") }
        inbound["listen"] shouldBe JsonPrimitive("0.0.0.0")
        inbound["port"] shouldBe JsonPrimitive(8888)
        inbound.getValue("sniffing").jsonObject["enabled"] shouldBe JsonPrimitive(true)
        conf.getValue("env").jsonObject["xray.tun.fd"] shouldBe null
        conf.getValue("outbounds").jsonArray.map { it.jsonObject.getValue("tag").jsonPrimitive.content }.let { tags ->
            tags shouldContain pairTag(ServerId("s001"), Telegram.id)
            (DNS_OUT in tags) shouldBe false
        }
        exitTagOf(proxy)(ServerId("s001"), Telegram.id) shouldBe pairTag(ServerId("s001"), Telegram.id)
    }

    test("UDP входа-прокси: выключен — отказ, Local — адрес TCP-соединения, Advertised — заданный; входы кандидатов без UDP") {
        fun proxySettingsOf(udp: ProxyUdp): JsonObject =
            buildConfig(servers, outbounds, opts.copy(tun = Tun.Proxy("0.0.0.0", 8888, udp = udp), services = setOf(Telegram)))
                .getValue("inbounds").jsonArray.map { it.jsonObject }
                .single { it["protocol"] == JsonPrimitive("mixed") }.getValue("settings").jsonObject
        proxySettingsOf(ProxyUdp.Off) shouldBe buildJsonObject { put("udp", false) }
        proxySettingsOf(ProxyUdp.Local) shouldBe buildJsonObject { put("udp", true) }
        proxySettingsOf(ProxyUdp.Advertised("127.0.0.1")) shouldBe buildJsonObject { put("udp", true); put("ip", "127.0.0.1") }
        buildConfig(servers, outbounds, opts.copy(tun = Tun.Proxy("0.0.0.0", 8888, udp = ProxyUdp.Local)))
            .getValue("inbounds").jsonArray.map { it.jsonObject }.filter { it["protocol"] == JsonPrimitive("socks") }
            .forEach { it.getValue("settings").jsonObject["udp"] shouldBe JsonPrimitive(false) }
    }

    test("UDP к подсетям Телеги с входа-прокси — в балансер сервиса раньше прочего, правило без ограничения сети") {
        val conf = buildConfig(servers, outbounds, opts.copy(tun = Tun.Proxy("0.0.0.0", 8888, udp = ProxyUdp.Local), services = setOf(Telegram)))
        val proxyRules = conf.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        val tg = proxyRules.indexOfFirst { "geoip:telegram" in it.strs("ip") }
        proxyRules[tg]["balancerTag"] shouldBe JsonPrimitive(balancerOf(Telegram.id))
        proxyRules[tg]["network"] shouldBe null
        proxyRules[tg]["port"] shouldBe null
        tg shouldBeLessThan proxyRules.lastIndex
        proxyRules.take(tg).none { it["outboundTag"] == JsonPrimitive("block") } shouldBe true
    }

    test("прозрачные входы добавляются к прокси и используют его маршрутизацию") {
        val proxy = opts.copy(tun = Tun.Proxy("0.0.0.0", 8888), services = setOf(Telegram))
        val addresses = listOf("0.0.0.0", "::")
        val transparent = proxy.copy(tun = Tun.Proxy("0.0.0.0", 8888, addresses.map { TransparentListen(it, 12345) }))
        val base = buildConfig(servers, outbounds, proxy)
        val conf = buildConfig(servers, outbounds, transparent)
        conf["routing"] shouldBe base["routing"]
        val inbounds = conf.getValue("inbounds").jsonArray
        val ordinary = base.getValue("inbounds").jsonArray
        inbounds.take(ordinary.size) shouldBe ordinary.toList()
        val added = inbounds.drop(ordinary.size).map { it.jsonObject }
        added.map { it["listen"] } shouldBe addresses.map(::JsonPrimitive)
        added.forEach { inbound ->
            inbound["protocol"] shouldBe JsonPrimitive("dokodemo-door")
            inbound["port"] shouldBe JsonPrimitive(12345)
            inbound.getValue("settings").jsonObject["network"] shouldBe JsonPrimitive("tcp,udp")
            inbound.getValue("settings").jsonObject["followRedirect"] shouldBe JsonPrimitive(true)
            inbound.getValue("streamSettings").jsonObject.getValue("sockopt").jsonObject["tproxy"] shouldBe JsonPrimitive("tproxy")
            inbound.getValue("sniffing").jsonObject["routeOnly"] shouldBe JsonPrimitive(true)
        }
    }

    test("SOCKS-входы кандидатов — с паролем процесса, если он задан; без него — как было") {
        val auth = SocksAuth("u", "p")
        val socks = buildConfig(servers, outbounds, opts.copy(socks = SocksIn.Locked(auth))).getValue("inbounds").jsonArray.map { it.jsonObject }
            .filter { it.getValue("protocol").jsonPrimitive.content == "socks" }
        socks.size shouldBe 3
        socks.forEach { inb ->
            val st = inb.getValue("settings").jsonObject
            st.getValue("auth").jsonPrimitive.content shouldBe "password"
            val acc = st.getValue("accounts").jsonArray.single().jsonObject
            acc.getValue("user").jsonPrimitive.content shouldBe "u"
            acc.getValue("pass").jsonPrimitive.content shouldBe "p"
        }
        cfg.getValue("inbounds").jsonArray.map { it.jsonObject }.filter { it.getValue("protocol").jsonPrimitive.content == "socks" }
            .forEach { it.getValue("settings").jsonObject["auth"] shouldBe null }
    }

    test("api-inbound и RoutingService есть") {
        cfg.getValue("api").jsonObject.strs("services") shouldContain "RoutingService"
        val api = cfg.getValue("inbounds").jsonArray.map { it.jsonObject }.single { it["tag"] == JsonPrimitive("api") }
        api["port"] shouldBe JsonPrimitive(10085)
        api["listen"] shouldBe JsonPrimitive("127.0.0.1")
        rules.first().strs("inboundTag") shouldBe listOf("api")
    }

    test("api на Unix-сокете: listen — путь, порта нет; правило api то же") {
        val unix = buildConfig(servers, outbounds, opts.copy(api = ApiListen.Unix("/data/podbor/no_backup/xray-api.sock")))
        val api = unix.getValue("inbounds").jsonArray.map { it.jsonObject }.single { it["tag"] == JsonPrimitive("api") }
        api["listen"] shouldBe JsonPrimitive("/data/podbor/no_backup/xray-api.sock")
        api["port"] shouldBe null
        unix.getValue("routing").jsonObject.getValue("rules").jsonArray.first().jsonObject.strs("inboundTag") shouldBe listOf("api")
    }

    test("без tunFd: каталог geo-файлов в env; ни tun-inbound'а, ни dns-outbound'а, ни правила порта 53") {
        cfg.getValue("env").jsonObject["xray.location.asset"] shouldBe JsonPrimitive("/assets")
        cfg.getValue("inbounds").jsonArray.none { it.jsonObject["protocol"] == JsonPrimitive("tun") } shouldBe true
        cfg.getValue("outbounds").jsonArray.none { it.jsonObject["protocol"] == JsonPrimitive("dns") } shouldBe true
        rules.none { it["port"] != null } shouldBe true
    }

    test("tunFd → один tun-inbound: env xray.tun.fd, MTU = TUN_MTU (как у VpnService.Builder), имя и sniffing только для маршрута") {
        val tun = buildConfig(servers, outbounds, opts.copy(tun = Tun.On(42)))
        tun.getValue("env").jsonObject["xray.tun.fd"] shouldBe JsonPrimitive("42")
        val inbound = tun.getValue("inbounds").jsonArray.map { it.jsonObject }.filter { it["protocol"] == JsonPrimitive("tun") }.single()
        inbound["tag"] shouldBe JsonPrimitive("tun")
        inbound.getValue("settings").jsonObject["mtu"] shouldBe JsonPrimitive(TUN_MTU)
        // Без имени Xray перебирает интерфейсы (netlink), а Android приложению это запрещает.
        inbound.getValue("settings").jsonObject["name"] shouldBe JsonPrimitive("podbor0")
        // geosite:category-ru срабатывает и для трафика из TUN.
        val sniffing = inbound.getValue("sniffing").jsonObject
        sniffing["enabled"] shouldBe JsonPrimitive(true)
        sniffing.strs("destOverride") shouldBe listOf("http", "tls", "quic")
        sniffing["routeOnly"] shouldBe JsonPrimitive(true)
    }

    test("рекламные домены Google идут напрямую из Android TUN") {
        val tun = buildConfig(servers, outbounds, opts.copy(tun = Tun.On(42)))
        val tunRules = tun.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        for (domain in listOf("domain:doubleclick.net", "domain:googlesyndication.com", "domain:admob.com", "full:imasdk.googleapis.com")) {
            val adRule = tunRules.single { domain in it.strs("domain") }
            adRule["outboundTag"] shouldBe JsonPrimitive("direct")
            tunRules.indexOf(adRule) shouldBeLessThan tunRules.lastIndex
            rules.none { domain in it.strs("domain") } shouldBe true
        }
    }

    test("tunFd → DNS телефона (порт 53 из tun) уходит в dns-outbound раньше geo-правил и балансера") {
        val tun = buildConfig(servers, outbounds, opts.copy(tun = Tun.On(42)))
        val dnsOut = tun.getValue("outbounds").jsonArray.map { it.jsonObject }.single { it["tag"] == JsonPrimitive(DNS_OUT) }
        dnsOut["protocol"] shouldBe JsonPrimitive("dns")
        val tunRules = tun.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        val dnsRule = tunRules.indexOfFirst { it.strs("inboundTag") == listOf("tun") && it["port"] == JsonPrimitive(53) }
        tunRules[dnsRule]["outboundTag"] shouldBe JsonPrimitive(DNS_OUT)
        dnsRule shouldBeLessThan tunRules.indexOfFirst { "geoip:ru" in it.strs("ip") }
        dnsRule shouldBeLessThan tunRules.indexOfFirst { it["balancerTag"] != null }
    }

    val tgUids = mapOf("org.telegram.messenger" to 10304)
    fun rulesOf(o: ConfigOpts) = buildConfig(servers, outbounds, o).getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
    fun ruleTagged(rs: List<JsonObject>, tag: String) = rs.indexOfFirst { it["ruleTag"] == JsonPrimitive(tag) }

    test("сервисы → правила: все domain < все ip < все process, после geoip:ru, последнее — exit") {
        val rs = rulesOf(opts.copy(services = setOf(Telegram, Instagram), uids = tgUids))
        val svc = rs.indices.filter { rs[it].ruleTag().orEmpty().startsWith("svc.") }
        val kind = svc.map { rs[it].getValue("ruleTag").jsonPrimitive.content.substringAfterLast('.') }
        kind shouldBe listOf("domain", "domain", "ip", "ip", "app")
        rs.indexOfFirst { "geoip:ru" in it.strs("ip") } shouldBeLessThan svc.first()
        rs.last()["balancerTag"] shouldBe JsonPrimitive(EXIT_BALANCER)
        rs.last()["ruleTag"] shouldBe null
    }

    test("содержимое правил: Инста — домены и geoip:facebook без process; Телега — process по UID") {
        val rs = rulesOf(opts.copy(services = setOf(Telegram, Instagram), uids = tgUids))
        rs[ruleTagged(rs, "svc.insta.domain")].strs("domain") shouldBe listOf("geosite:facebook", "geosite:instagram")
        rs[ruleTagged(rs, "svc.insta.domain")]["balancerTag"] shouldBe JsonPrimitive("svc.insta")
        rs[ruleTagged(rs, "svc.insta.ip")].strs("ip") shouldBe listOf("geoip:facebook")
        rs[ruleTagged(rs, "svc.insta.ip")]["balancerTag"] shouldBe JsonPrimitive("svc.insta")
        ruleTagged(rs, "svc.insta.app") shouldBe -1
        rs[ruleTagged(rs, "svc.tg.app")].strs("process") shouldBe listOf("10304")
        rs[ruleTagged(rs, "svc.tg.app")]["balancerTag"] shouldBe JsonPrimitive("svc.tg")
        rs[ruleTagged(rs, "svc.tg.ip")].strs("ip") shouldBe listOf("geoip:telegram")
    }

    test("балансеры svc.insta, svc.tg и exit с одним selector") {
        val bs = buildConfig(servers, outbounds, opts.copy(services = setOf(Telegram, Instagram))).getValue("routing")
            .jsonObject.getValue("balancers").jsonArray.map { it.jsonObject }
        bs.map { it.getValue("tag").jsonPrimitive.content }.toSet() shouldBe setOf("svc.insta", "svc.tg", EXIT_BALANCER)
        bs.map { it.strs("selector") }.toSet() shouldBe setOf(servers.map { it.id.tag })
    }

    test("порядок набора и дубликаты не меняют конфиг") {
        checkAll(Arb.shuffle(listOf(Telegram, Instagram))) { order ->
            buildConfig(servers, outbounds, opts.copy(services = order.toCollection(LinkedHashSet()), uids = tgUids)) shouldBe
                buildConfig(servers, outbounds, opts.copy(services = setOf(Telegram, Instagram), uids = tgUids))
        }
        buildConfig(servers, outbounds, opts.copy(services = setOf(Telegram))) shouldBe
            buildConfig(servers, outbounds, opts.copy(services = setOf(Telegram, Telegram.copy())))
    }

    test("порядок доменов и IP внутри описания сервиса не меняет конфиг: значения отсортированы") {
        fun svc(vararg names: String) = service(ServiceId("x"), "X", "Икс", probe = ProbeSpec.Telegram) {
            match { domains(*names); ips(*names); app("b.app"); app("a.app") }
        }
        checkAll(Arb.shuffle(listOf("c", "a", "b"))) { order ->
            val rs = rulesOf(opts.copy(services = setOf(svc(*order.toTypedArray()))))
            rs[ruleTagged(rs, "svc.x.domain")].strs("domain") shouldBe listOf("geosite:a", "geosite:b", "geosite:c")
            rs[ruleTagged(rs, "svc.x.ip")].strs("ip") shouldBe listOf("geoip:a", "geoip:b", "geoip:c")
        }
    }

    test("без services правил и балансеров svc.* нет; уровень лога — warning, если не задан") {
        for (r in rules) r.ruleTag() shouldBe null
        val bs = cfg.getValue("routing").jsonObject.getValue("balancers").jsonArray.map { it.jsonObject.getValue("tag").jsonPrimitive.content }
        bs shouldBe listOf(EXIT_BALANCER)
        rules.none { it["process"] != null } shouldBe true
        cfg.getValue("log").jsonObject["loglevel"] shouldBe JsonPrimitive("warning")
        buildConfig(servers, outbounds, opts.copy(logLevel = "info")).getValue("log").jsonObject["loglevel"] shouldBe JsonPrimitive("info")
    }

    test("российские домены: по умолчанию — DNS сети (localhost); ремонт — Яндекс DNS по IP, остальное как было") {
        fun servers(o: ConfigOpts) = buildConfig(servers, outbounds, o).getValue("dns").jsonObject.getValue("servers").jsonArray
        servers(opts)[0].jsonObject["address"] shouldBe JsonPrimitive("localhost")
        val fixed = servers(opts.copy(ruDns = RuDns.Yandex))
        fixed[0].jsonObject["address"] shouldBe JsonPrimitive("77.88.8.8")
        fixed[0].jsonObject["domains"] shouldBe servers(opts)[0].jsonObject["domains"]
        fixed.drop(1) shouldBe servers(opts).drop(1)
    }

    test("журнал соединений: по умолчанию выключен; включён — access-лог Xray в файл") {
        ("access" in cfg.getValue("log").jsonObject) shouldBe false
        buildConfig(servers, outbounds, opts.copy(accessLog = AccessLog.File("/data/x/access.log"))).getValue("log").jsonObject["access"] shouldBe
            JsonPrimitive("/data/x/access.log")
    }

    test("socksPortOf: s001 → 20000, s003 → 20002; inbound на этом порту") {
        socksPortOf(ServerId("s001"), servers, opts) shouldBe 20000
        socksPortOf(ServerId("s003"), servers, opts) shouldBe 20002
        val socks = cfg.getValue("inbounds").jsonArray.map { it.jsonObject }.single { it["tag"] == JsonPrimitive("in.s003") }
        socks["port"] shouldBe JsonPrimitive(20002)
        socks["protocol"] shouldBe JsonPrimitive("socks")
    }

    test("ни одного кандидата → без балансера (Xray не принимает пустой selector), остальное — в block") {
        val empty = buildConfig(emptyList(), emptyMap(), opts)
        (empty.getValue("routing").jsonObject["balancers"] == null || empty.getValue("routing").jsonObject.getValue("balancers").jsonArray.isEmpty()) shouldBe true
        empty.getValue("routing").jsonObject.getValue("rules").jsonArray.last().jsonObject["outboundTag"] shouldBe JsonPrimitive("block")
    }

    val pairsOpts = opts.copy(tun = Tun.On(42), services = setOf(Telegram, Instagram))
    val withTun = buildConfig(servers, outbounds, pairsOpts)
    fun JsonObject.tags() = this.getValue("outbounds").jsonArray.map { it.jsonObject.getValue("tag").jsonPrimitive.content }
    fun JsonObject.balancer(tag: String) =
        this.getValue("routing").jsonObject.getValue("balancers").jsonArray.map { it.jsonObject }.single { it["tag"] == JsonPrimitive(tag) }

    test("withTunPairOutboundsAndStats: с TUN — клон выхода на пару, балансер сервиса из пар, счётчики Xray") {
        withTun.tags() shouldBe listOf(
            "s001", "s002", "s003",
            "pair.insta.s001", "pair.tg.s001", "pair.insta.s002", "pair.tg.s002", "pair.insta.s003", "pair.tg.s003",
            "direct", "block", "dns-out",
        )
        val clone = withTun.getValue("outbounds").jsonArray.map { it.jsonObject }.single { it["tag"] == JsonPrimitive("pair.tg.s002") }
        clone shouldBe buildJsonObject { put("protocol", "vless"); put("tag", "pair.tg.s002") }
        withTun.balancer("svc.tg").strs("selector") shouldBe listOf("pair.tg.s001", "pair.tg.s002", "pair.tg.s003")
        withTun.balancer("svc.insta").strs("selector") shouldBe listOf("pair.insta.s001", "pair.insta.s002", "pair.insta.s003")
        withTun.balancer("exit").strs("selector") shouldBe listOf("s001", "s002", "s003")
        withTun.getValue("api").jsonObject.strs("services") shouldBe listOf("RoutingService", "StatsService")
        withTun["stats"] shouldBe JsonObject(emptyMap())
        withTun.getValue("policy").jsonObject["system"] shouldBe buildJsonObject {
            put("statsInboundUplink", true); put("statsInboundDownlink", true)
            put("statsOutboundUplink", true); put("statsOutboundDownlink", true)
        }
    }

    test("анализ без TUN — без клонов пар, но со счётчиками: трафик проб анализа — тоже трафик") {
        val scan = buildConfig(servers, outbounds, opts.copy(services = setOf(Telegram, Instagram)))
        scan.tags() shouldBe listOf("s001", "s002", "s003", "direct", "block")
        scan.balancer("svc.tg").strs("selector") shouldBe listOf("s001", "s002", "s003")
        scan.getValue("api").jsonObject.strs("services") shouldBe listOf("RoutingService", "StatsService")
        scan["stats"] shouldBe JsonObject(emptyMap())
        scan["policy"] shouldBe withTun["policy"]
    }

    test("probesStayOnServerOutbound: проба кандидата — в выход сервера, не в выход пары: её байты не попадают в пульс") {
        val rs = withTun.getValue("routing").jsonObject.getValue("rules").jsonArray.map { it.jsonObject }
        rs.single { it.strs("inboundTag") == listOf("in.s002") }["outboundTag"] shouldBe JsonPrimitive("s002")
    }

    test("клоны пар не попадают в чужой балансер: Xray выбирает выходы по НАЧАЛУ тега (strings.HasPrefix)") {
        val balancers = withTun.getValue("routing").jsonObject.getValue("balancers").jsonArray.map { it.jsonObject }
        val pairs = withTun.tags().filter { tag -> servers.none { it.id.tag == tag } && tag !in setOf("direct", "block", "dns-out") }
        for (b in balancers) {
            val own = b.strs("selector")
            pairs.filter { tag -> own.any { tag.startsWith(it) } } shouldBe own.filter { it in pairs }
        }
    }

    test("тег, который выходы ставят балансеру сервиса, есть в его селекторе — с TUN и без") {
        for (o in listOf(pairsOpts, opts.copy(services = setOf(Telegram, Instagram)))) {
            val c = buildConfig(servers, outbounds, o)
            for (svc in listOf(Telegram, Instagram)) {
                c.balancer("svc.${svc.id.id}").strs("selector") shouldContain exitTagOf(o)(ServerId("s002"), svc.id)
            }
        }
    }
})
