# Changelog

## [0.19.0](https://github.com/PodborVPN/client/compare/v0.18.0...v0.19.0) (2026-11-28)


### Новое

* **shared:** добавить SOCKS5 как выход ([5978bd0](https://github.com/PodborVPN/client/commit/5978bd0b1d64c0f40c1eedb7a64b7e60de92ad4a))

## [0.18.0](https://github.com/PodborVPN/client/compare/v0.17.0...v0.18.0) (2026-11-23)


### ⚠ BREAKING CHANGES

* **shared:** расширены варианты транспорта и исходов Ленты; старые читатели не поддерживают Hysteria2 и NoResponse.

### Новое

* **shared:** добавить поддержку Hysteria 2 ([3c14805](https://github.com/PodborVPN/client/commit/3c14805870d62aaf3515fdc8b20781667bba4834))

## [0.17.0](https://github.com/PodborVPN/client/compare/v0.16.0...v0.17.0) (2026-11-11)


### Новое

* **android:** пускать рекламные запросы Google напрямую ([f8da999](https://github.com/PodborVPN/client/commit/f8da99998debb6b88b3dd7c55db8b453bdcda908))


### Исправлено

* **android:** выровнять кнопку фильтра стран ([63445a4](https://github.com/PodborVPN/client/commit/63445a45b236f2c8788d4d89df630f4f73eb3a67))

## [0.16.0](https://github.com/PodborVPN/client/compare/v0.15.1...v0.16.0) (2026-11-09)


### Новое

* подобрать общий выход по пробе HTTPS ([54776cb](https://github.com/PodborVPN/client/commit/54776cbb7e6c797276279662a77790018d6ada95))
* фильтр стран выхода VPN ([2dd6ff9](https://github.com/PodborVPN/client/commit/2dd6ff9f94c61d9ab4bb44178d1065a13811745f))

## [0.15.1](https://github.com/PodborVPN/client/compare/v0.15.0...v0.15.1) (2026-10-25)


### Исправлено

* подписки — переанализ без сети по сохранённому тексту, выбор удалённой не трогает VPN, давность прерванного анализа ([7107d78](https://github.com/PodborVPN/client/commit/7107d78f46fe567f0db3245a02ae86e29d0f59bc))
* подписки — после выбора «через VPN» сразу её счёт, а не прежней ([828744b](https://github.com/PodborVPN/client/commit/828744b280fd789f45f68d3c6b2107a27f94a90d))
* подписки — формат файла закреплён, повторная вставка хранит отметку анализа, список — по последнему использованию ([956c9fd](https://github.com/PodborVPN/client/commit/956c9fd20a0ac9e99f1aa6f7e562d969e58786d9))
* уведомление о сроке снимается и по кнопкам «Продлить» и «Сменить» ([0b49c86](https://github.com/PodborVPN/client/commit/0b49c866dfbfb6aee339f0401ce06f12ae662507))
* экран — результат выбора подписки не всплывает над смахнутой шторкой ([38476e5](https://github.com/PodborVPN/client/commit/38476e52d06455095193047f3b6b142eeb98d5fb))


### Быстрее

* APK втрое меньше — R8 и сжатая библиотека Xray (52,7 → 21,5 МБ) ([af45bbb](https://github.com/PodborVPN/client/commit/af45bbbadb68ae7f010f3e511dce38c26f04559b))

## [0.15.0](https://github.com/PodborVPN/client/compare/v0.14.0...v0.15.0) (2026-10-25)


### Новое

* подписка — повторная вставка спрашивает «обновить?», а не анализирует молча ([6c66683](https://github.com/PodborVPN/client/commit/6c66683f773617982ac56010b15114fabc132c45))
* подписки — список на диске, срок и карточка, переезд со старого файла ([6b4ad3c](https://github.com/PodborVPN/client/commit/6b4ad3c933939bb389cd6d3ee8ab43dd39d8c5f8))
* пульс — счёт «через VPN» свой у каждой подписки ([7861e38](https://github.com/PodborVPN/client/commit/7861e389882d0442ad11370b5c640ae473edaeae))
* уведомление о сроке — продлить или сменить подписку ([2e0090e](https://github.com/PodborVPN/client/commit/2e0090e5e7f9b7a785f4e620ba91f3c68d74e2c7))
* шторка подписки — как она ведёт себя здесь: сервисы на этой сети, белые списки, ответили, трафик через Podbor ([b2994e2](https://github.com/PodborVPN/client/commit/b2994e2ab17b68a23cc4d1ea70441d3993c27baf))
* экран — выбор, удаление и переанализ подписки из списка ([3a14b45](https://github.com/PodborVPN/client/commit/3a14b452bbe6b736d911c5b39783b7f9e3b0b225))
* экран — подписки алгеброй: нет, не выбрана, выбрана ([eee2c93](https://github.com/PodborVPN/client/commit/eee2c936f6cd9680010c3acd88213fe923893f0d))
* экран подписок — список, карточки и шторки ([745bc9b](https://github.com/PodborVPN/client/commit/745bc9b53e9e5fc54c4ca0a832560e1e4abf3895))
* ядро — забвение серверов в паспорте и памяти ([1cee206](https://github.com/PodborVPN/client/commit/1cee2060e9fd1d918d1533faba604192978e42c6))


### Исправлено

* подбор — тот же сервер под другой ремаркой — один кандидат: экран анализа больше не падает на повторе ([43a7727](https://github.com/PodborVPN/client/commit/43a7727b77c024e9730171d5dedcf8704982aaef))
* подписка — повторы того же сервера не считаются битыми ссылками ([effa790](https://github.com/PodborVPN/client/commit/effa79028e3f3364d3a47d11d19885bfb124e4f1))
* подписки — переезд закрепляется сразу, удалённая уходит с диска до стопа VPN ([b5a3949](https://github.com/PodborVPN/client/commit/b5a3949f2f8cd8ee3d55d54333624834638d5338))
* шторка подписки — трафик через Podbor в тех же единицах, что на главном ([2dda10c](https://github.com/PodborVPN/client/commit/2dda10cd32d162820ac3d67ce7edcdc6b61a5a77))

## [0.14.0](https://github.com/PodborVPN/client/compare/v0.13.0...v0.14.0) (2026-10-24)


### Новое

* анализ — сервисы знаками: точка состояния и знак Телеги и Инсты на карточках и в итоге ([98fb501](https://github.com/PodborVPN/client/commit/98fb50183d7c783702debbd3fb7ed17e21a3b5e0))
* карточка — «долбит»: сервис переподключается к одному адресу по кругу ([72b1966](https://github.com/PodborVPN/client/commit/72b1966bdb24c1a42739155323ef13a33e7622fc))
* карточка — история сервиса в шторке ([d9964bb](https://github.com/PodborVPN/client/commit/d9964bbd4e9ec4593687d1c49e2ae3acfcdf0886))
* карточка — строки сервисов не прыгают, подробности — в шторке по тапу ([4a46ca4](https://github.com/PodborVPN/client/commit/4a46ca41fa599c102a7b7817c6ea65a91265b183))
* Лента — журнал соединений Телеги и Инсты из access-лога Xray ([6fc20b5](https://github.com/PodborVPN/client/commit/6fc20b5cf7493abb1b610dcd0ddcfa8bb8973fda))
* линия — DNS сети как улика: российский эталон по IP ([684c23f](https://github.com/PodborVPN/client/commit/684c23fcd7dd0b7ea6239df0a1f24dbdbdb263ae))
* линия — свежие имена: сломанный DNS видно сразу, а не после кеша ([76c7012](https://github.com/PodborVPN/client/commit/76c7012d5d967f61a71dc282d9b2b5fbed716c32))
* плашка «Сеть» — DNS сети сломан: слова и 🔧 ремонт по действию ([15e07cf](https://github.com/PodborVPN/client/commit/15e07cf56728aa42268e3d3fb3f9ba8dc63a5a4a))
* экран — кнопка меню крупнее, в стиле «поделиться Лентой» ([cde68c9](https://github.com/PodborVPN/client/commit/cde68c9027e1c534511f706b19e9690c76e540ff))
* экран — правила интерфейса: моно, углы 4dp, три вида кнопок, знак П-рупор ([d757afb](https://github.com/PodborVPN/client/commit/d757afb331e50b1d264b722502e30cabe371aa0c))


### Исправлено

* Лента — потолок 5 МБ на телефоне, старое удаляется со строкой о потере ([f4efc27](https://github.com/PodborVPN/client/commit/f4efc27135250d1aa40af165610f9a186ac0ba4f))


### Быстрее

* Лента — тяжёлые дела хешем, анализ подписки в ~5 раз легче ([a4e8b91](https://github.com/PodborVPN/client/commit/a4e8b913f37dd1a4be6600417fa2f28ee3229cbb))

## [0.13.0](https://github.com/PodborVPN/client/compare/v0.12.0...v0.13.0) (2026-10-24)


### Новое

* подбор — перемер после смены сети, карточка объясняет переезд ([71bbb0d](https://github.com/PodborVPN/client/commit/71bbb0daed39144f167a614d95203f7775b6bf81))
* подписка — «Написать в поддержку провайдера», когда ничего не работает ([123e5e3](https://github.com/PodborVPN/client/commit/123e5e324c3b9d75eb6e61718100111ee6d8ba6b))
* шторка — плитка вкл/выкл и кнопки «Подобрать», «Выключить» в уведомлении ([8910002](https://github.com/PodborVPN/client/commit/89100029dc112976315ef060de57cb1133b17e13))
* экран — подсказка включить постоянный VPN Android ([a6d3362](https://github.com/PodborVPN/client/commit/a6d3362a5b991acad48107675b10d1c0947f0d8e))


### Исправлено

* шторка — значок кнопки пункта управления во всё поле, а не мелкий слой иконки ([1d74353](https://github.com/PodborVPN/client/commit/1d743539018c18fe96ca92a3491811299adf9edb))
* шторка — уведомление не возвращается после «Выключить» ([695b0ec](https://github.com/PodborVPN/client/commit/695b0ecbe8c5481f672f038e4c92058d5b6affe2))
* экран — кнопка «Работает», когда выходы на открытии живы ([0a6140b](https://github.com/PodborVPN/client/commit/0a6140b2669fab27a7f680645cf182435793dd66))

## [0.12.0](https://github.com/PodborVPN/client/compare/v0.11.0...v0.12.0) (2026-10-23)


### Новое

* подписка — зашифрованная ссылка Happ объясняется словами ([cee96e3](https://github.com/PodborVPN/client/commit/cee96e313fc03cbc4e492a8bd335cf67b476ef87))
* подписка — напоминание уведомлением, что срок кончается ([5b482dc](https://github.com/PodborVPN/client/commit/5b482dc5b34897637797704d64a0c77e3aab36e5))
* подписка — номер устройства для панели провайдера и понятный отказ по лимиту устройств ([5c52d63](https://github.com/PodborVPN/client/commit/5c52d63ff54493c695603af8d15701ea0704ed43))
* подписка — переезд адреса и запасная ссылка провайдера, поддержка при лимите устройств ([e27f899](https://github.com/PodborVPN/client/commit/e27f899eaa4930dc83492a0a5d7580d0d5867c77))


### Исправлено

* обновлялка — последний релиз по веб-редиректу GitHub, проверка при каждом открытии ([095faa5](https://github.com/PodborVPN/client/commit/095faa54f0b55563e2fd823a762e03e21cb4245f))

## [0.11.0](https://github.com/PodborVPN/client/compare/v0.10.0...v0.11.0) (2026-10-23)


### Новое

* подписка — шторка о ссылках, которые не стали серверами ([b63011c](https://github.com/PodborVPN/client/commit/b63011c453c3b8dc21dfd64fe9d5fbdef606f202))


### Исправлено

* подписка через прокси Яндекса — страница перевода разбирается jsoup ([a4e481b](https://github.com/PodborVPN/client/commit/a4e481bae5f9c6f62f5c5ec104cac91de8f14a70))

## [0.10.0](https://github.com/PodborVPN/client/compare/v0.9.3...v0.10.0) (2026-10-23)


### Новое

* выход на пару сервис × сервер и счётчики Xray в сессии ([6b55b0c](https://github.com/PodborVPN/client/commit/6b55b0c4976f8ec0ef41f5038d3664e31a91006c))
* опрос счётчиков Xray — пульс в Ленте и на порт экрана ([f0029e0](https://github.com/PodborVPN/client/commit/f0029e0d92aa2db8a544279564dec436bb919523))
* пульс сессии на порт экрана ([97909ff](https://github.com/PodborVPN/client/commit/97909ff8724d6a97ea025d63e965b7456e62100e))
* трафик — общий на этой сети в «Сеть» и через VPN на этой подписке в «Текущий VPN», анализ тоже меряет ([a7cde6d](https://github.com/PodborVPN/client/commit/a7cde6dd824f056ae1635f35ae411547af8a1482))
* экран — пульс пары в карточке и трафик сессии в ярусе «Сеть» ([0e0bb38](https://github.com/PodborVPN/client/commit/0e0bb3896e9a3ed95716010ceab9c33f3e589751))
* ядро — итоги трафика на этой сети и через VPN на этой подписке ([0d468f0](https://github.com/PodborVPN/client/commit/0d468f01e8e3dfb499bb5da3eb8b3f3808216e14))
* ядро — пульс пары из накопленных счётчиков ([ac093d3](https://github.com/PodborVPN/client/commit/ac093d302c78c321be63bea267b11a44cfd51e99))


### Исправлено

* байты на экране округляются, как в Android, и на 1000 переходят в следующую единицу ([0f50dc3](https://github.com/PodborVPN/client/commit/0f50dc376f04a1cfc733491c2d32096b449cd25f))
* итог «Сеть» не стирается без сети, ключ сети — от ОС на момент отсчёта, а не с доски экрана ([63a3b7e](https://github.com/PodborVPN/client/commit/63a3b7e24e317ef5fab8ce97ee6ad63558fb4d1d))
* ключ подписки в итогах и Ленте — HMAC с солью установки, а не голый хеш ссылки ([1c908a6](https://github.com/PodborVPN/client/commit/1c908a6c95a4b5a1b68f3cf1587d3fb2d837153b))
* пульс — итоги на диск не чаще раза в минуту и отдельно от Ленты ([f1bc00d](https://github.com/PodborVPN/client/commit/f1bc00d6d66e74e20ed1269d43a55fb4acb759d5))
* пульс — каждый вход пробы своей меткой: пропавший из отсчёта вход не даёт второго счёта ([1ab5448](https://github.com/PodborVPN/client/commit/1ab54487d7f215273bc7ca887fcdd543815e149d))
* пульс — открыли экран: отсчёт сразу; итоги прошлых процессов читаются в фоне ([51b33a2](https://github.com/PodborVPN/client/commit/51b33a27beac762dd136b9a247c11c5795052ecf))
* пульс — пара без трафика видна как «сейчас не пользуется», нули не пишутся только в Ленту ([6df4ed3](https://github.com/PodborVPN/client/commit/6df4ed32a363eea3e565630815e2e1b74ac5a2c0))
* пульс — теги пар вне селектора общего выхода, ⊥ при сбое статистики, в Ленте только tun и пары ([890d33a](https://github.com/PodborVPN/client/commit/890d33a62d6c2afbbd11ee5a9a8b8840d60eb425))
* ярус «Сеть» — трафик сессии берёт всё место до версии и не обрезается ([d30552b](https://github.com/PodborVPN/client/commit/d30552b8d9f6fbf4338a3d4b9389b59494713b47))

## [0.9.3](https://github.com/PodborVPN/client/compare/v0.9.2...v0.9.3) (2026-10-22)


### Исправлено

* экран анализа — карточки ленты на въезде и уходе не налезают на вердикт и «ОК» ([a64cc11](https://github.com/PodborVPN/client/commit/a64cc11e3d38d8cf6f38da6474a41038ae5cdc06))

## [0.9.2](https://github.com/PodborVPN/client/compare/v0.9.1...v0.9.2) (2026-10-22)


### Исправлено

* обновлялка спрашивает о релизе при каждом открытии экрана, не только после нажатия ([e19b9a4](https://github.com/PodborVPN/client/commit/e19b9a4519962d97c618aeeca9108efbad2e7c83))

## [0.9.1](https://github.com/PodborVPN/client/compare/v0.9.0...v0.9.1) (2026-10-22)


### Исправлено

* секундомер при истёкшем сроке замирает на сроке, не откатывается назад ([042ce0b](https://github.com/PodborVPN/client/commit/042ce0beed110df15a5427121361fbea81a98293))
* шторка «Пропустить анализ?» — тоже один ответ ([da067b6](https://github.com/PodborVPN/client/commit/da067b6a9177cd3652c26fcc33d83a02d8d68791))
* шторка геолокации отвечает один раз ([cbc0432](https://github.com/PodborVPN/client/commit/cbc04321a030c817526fa7f3374e124bb5314c6b))

## [0.9.0](https://github.com/PodborVPN/client/compare/v0.8.0...v0.9.0) (2026-10-22)


### Новое

* «поделиться Лентой» — кнопка с жучком ([722797b](https://github.com/PodborVPN/client/commit/722797b107d0da1407a65d28c2d0ebb2b4ce773c))
* главная — один экран, нижняя линия у края ([5c992e4](https://github.com/PodborVPN/client/commit/5c992e4dfcf3469d8f386c897ec6d2995c0f4a77))
* обновлялка — чип «обновить до X» и кнопка «Поддержать» ([04bd073](https://github.com/PodborVPN/client/commit/04bd073477bfa4d1a02b2483e819a6217d60e42e))
* секундомер подбора — общий на кнопке, свой на карточке сервиса ([db65759](https://github.com/PodborVPN/client/commit/db6575927126b7c8c37f2384e42c4adc92d99ee3))
* шторка «Зачем Podbor геолокация» до системного запроса ([0059976](https://github.com/PodborVPN/client/commit/00599769520cd0ca2c225929017d278c08350de8))


### Исправлено

* API Xray на Unix-сокете в личной папке, а не на порту 127.0.0.1 ([c3dad6d](https://github.com/PodborVPN/client/commit/c3dad6dd3ce3634a5681ca8b2ae599df9c21bf24))
* плашка сети не меняет высоту, когда замер кончается ([e9a36aa](https://github.com/PodborVPN/client/commit/e9a36aaa3437f9f88e3032830e1e07af455e0ab0))
* полоска поиска не двигает экран, лента анализа без самописного затемнения ([42c9f29](https://github.com/PodborVPN/client/commit/42c9f2938831d2cc47a825fffb0980ba571a98c7))
* экран анализа не трясёт — фишки и отметки держат ширину ([a28d214](https://github.com/PodborVPN/client/commit/a28d21413444f33f2a853a9dbb165fffdc575506))

## [0.8.0](https://github.com/PodborVPN/client/compare/v0.7.5...v0.8.0) (2026-10-21)


### Новое

* версия приложения справа в строке «Сеть» ([7d21654](https://github.com/PodborVPN/client/commit/7d21654886b6c4e53d6fd8abc6ae912fdf8a1d56))
* иконка приложения — «П»-рупор с зелёными лучами ([ad4d62c](https://github.com/PodborVPN/client/commit/ad4d62c1437d2d6d6c4620a1fc524734e05be81e))

## [0.7.5](https://github.com/PodborVPN/client/compare/v0.7.4...v0.7.5) (2026-10-21)


### Исправлено

* скачивание подписки через прокси Яндекса падало на Android 8–12 ([a2280cc](https://github.com/PodborVPN/client/commit/a2280ccc569284ff7972264b87d500b2a307f6de))

## [0.7.4](https://github.com/PodborVPN/client/compare/v0.7.3...v0.7.4) (2026-10-21)


### Исправлено

* ядро Xray 26.10.21 без отозванных корневых сертификатов, полные geo-данные ([fd5d773](https://github.com/PodborVPN/client/commit/fd5d773d915e7b28b0177a71b6e2bea1c7d25a0f))
