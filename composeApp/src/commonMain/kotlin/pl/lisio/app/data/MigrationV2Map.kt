package pl.lisio.app.data

/**
 * Frozen position → ID map for migration 1→2 (ADR-0004), generated from `a1.json` as of 2026-11-22.
 * Never regenerate or edit it: it describes the content order that version 1 progress keys refer to.
 * Index = unit position in A1; inside: words, sentences and grammar questions in their file order.
 */
@Suppress("MaxLineLength")
internal object MigrationV2Map {
    class UnitIds(val unit: String, val words: List<String>, val sentences: List<String>, val grammar: List<String>)

    val A1: List<UnitIds> = listOf(
        UnitIds(
            "en.u01.powitania",
            listOf("en.w.hello", "en.w.goodbye", "en.w.yes", "en.w.no", "en.w.please", "en.w.thank-you", "en.w.good-morning", "en.w.good-night", "en.w.sorry", "en.w.friend"),
            listOf("en.s.u01.01", "en.s.u01.02", "en.s.u01.03", "en.s.u01.04", "en.s.u01.05", "en.s.u01.06", "en.s.u01.07", "en.s.u01.08", "en.s.u01.09", "en.s.u01.10"),
            listOf("en.g.u01.01", "en.g.u01.02", "en.g.u01.03", "en.g.u01.04", "en.g.u01.05", "en.g.u01.06"),
        ),
        UnitIds(
            "en.u02.o-mnie",
            listOf("en.w.name", "en.w.country", "en.w.city", "en.w.boy", "en.w.girl", "en.w.man", "en.w.woman", "en.w.student", "en.w.poland", "en.w.great-britain"),
            listOf("en.s.u02.01", "en.s.u02.02", "en.s.u02.03", "en.s.u02.04", "en.s.u02.05", "en.s.u02.06", "en.s.u02.07", "en.s.u02.08", "en.s.u02.09", "en.s.u02.10"),
            listOf("en.g.u02.01", "en.g.u02.02", "en.g.u02.03", "en.g.u02.04", "en.g.u02.05", "en.g.u02.06", "en.g.u02.07"),
        ),
        UnitIds(
            "en.u03.liczby",
            listOf("en.w.one", "en.w.two", "en.w.three", "en.w.four", "en.w.five", "en.w.six", "en.w.seven", "en.w.eight", "en.w.nine", "en.w.ten"),
            listOf("en.s.u03.01", "en.s.u03.02", "en.s.u03.03", "en.s.u03.04", "en.s.u03.05", "en.s.u03.06", "en.s.u03.07", "en.s.u03.08", "en.s.u03.09", "en.s.u03.10"),
            listOf("en.g.u03.01", "en.g.u03.02", "en.g.u03.03", "en.g.u03.04", "en.g.u03.05", "en.g.u03.06"),
        ),
        UnitIds(
            "en.u04.kolory",
            listOf("en.w.red", "en.w.blue", "en.w.green", "en.w.yellow", "en.w.black", "en.w.white", "en.w.orange", "en.w.purple", "en.w.brown", "en.w.pink"),
            listOf("en.s.u04.01", "en.s.u04.02", "en.s.u04.03", "en.s.u04.04", "en.s.u04.05", "en.s.u04.06", "en.s.u04.07", "en.s.u04.08", "en.s.u04.09", "en.s.u04.10"),
            listOf("en.g.u04.01", "en.g.u04.02", "en.g.u04.03", "en.g.u04.04", "en.g.u04.05", "en.g.u04.06"),
        ),
        UnitIds(
            "en.u05.rodzina",
            listOf("en.w.mother", "en.w.father", "en.w.sister", "en.w.brother", "en.w.grandmother", "en.w.grandfather", "en.w.baby", "en.w.family", "en.w.aunt", "en.w.uncle"),
            listOf("en.s.u05.01", "en.s.u05.02", "en.s.u05.03", "en.s.u05.04", "en.s.u05.05", "en.s.u05.06", "en.s.u05.07", "en.s.u05.08", "en.s.u05.09", "en.s.u05.10"),
            listOf("en.g.u05.01", "en.g.u05.02", "en.g.u05.03", "en.g.u05.04", "en.g.u05.05", "en.g.u05.06"),
        ),
        UnitIds(
            "en.u06.jedzenie",
            listOf("en.w.apple", "en.w.bread", "en.w.water", "en.w.milk", "en.w.cheese", "en.w.egg", "en.w.banana", "en.w.tea", "en.w.juice", "en.w.sandwich"),
            listOf("en.s.u06.01", "en.s.u06.02", "en.s.u06.03", "en.s.u06.04", "en.s.u06.05", "en.s.u06.06", "en.s.u06.07", "en.s.u06.08", "en.s.u06.09", "en.s.u06.10"),
            listOf("en.g.u06.01", "en.g.u06.02", "en.g.u06.03", "en.g.u06.04", "en.g.u06.05", "en.g.u06.06"),
        ),
        UnitIds(
            "en.u07.zwierzeta",
            listOf("en.w.cat", "en.w.dog", "en.w.bird", "en.w.fish", "en.w.horse", "en.w.cow", "en.w.mouse", "en.w.rabbit", "en.w.duck", "en.w.pig"),
            listOf("en.s.u07.01", "en.s.u07.02", "en.s.u07.03", "en.s.u07.04", "en.s.u07.05", "en.s.u07.06", "en.s.u07.07", "en.s.u07.08", "en.s.u07.09", "en.s.u07.10"),
            listOf("en.g.u07.01", "en.g.u07.02", "en.g.u07.03", "en.g.u07.04", "en.g.u07.05", "en.g.u07.06", "en.g.u07.07"),
        ),
        UnitIds(
            "en.u08.w-kawiarni",
            listOf("en.w.coffee", "en.w.cake", "en.w.ice-cream", "en.w.soup", "en.w.pizza", "en.w.chicken", "en.w.rice", "en.w.salad", "en.w.chips", "en.w.bill"),
            listOf("en.s.u08.01", "en.s.u08.02", "en.s.u08.03", "en.s.u08.04", "en.s.u08.05", "en.s.u08.06", "en.s.u08.07", "en.s.u08.08", "en.s.u08.09", "en.s.u08.10"),
            listOf("en.g.u08.01", "en.g.u08.02", "en.g.u08.03", "en.g.u08.04", "en.g.u08.05", "en.g.u08.06"),
        ),
        UnitIds(
            "en.u09.dom",
            listOf("en.w.kitchen", "en.w.bathroom", "en.w.bedroom", "en.w.living-room", "en.w.door", "en.w.window", "en.w.table", "en.w.chair", "en.w.garden", "en.w.lamp"),
            listOf("en.s.u09.01", "en.s.u09.02", "en.s.u09.03", "en.s.u09.04", "en.s.u09.05", "en.s.u09.06", "en.s.u09.07", "en.s.u09.08", "en.s.u09.09", "en.s.u09.10"),
            listOf("en.g.u09.01", "en.g.u09.02", "en.g.u09.03", "en.g.u09.04", "en.g.u09.05", "en.g.u09.06"),
        ),
        UnitIds(
            "en.u10.szkola",
            listOf("en.w.school", "en.w.book", "en.w.pen", "en.w.pencil", "en.w.teacher", "en.w.backpack", "en.w.ruler", "en.w.scissors", "en.w.computer", "en.w.notebook"),
            listOf("en.s.u10.01", "en.s.u10.02", "en.s.u10.03", "en.s.u10.04", "en.s.u10.05", "en.s.u10.06", "en.s.u10.07", "en.s.u10.08", "en.s.u10.09", "en.s.u10.10"),
            listOf("en.g.u10.01", "en.g.u10.02", "en.g.u10.03", "en.g.u10.04", "en.g.u10.05", "en.g.u10.06"),
        ),
        UnitIds(
            "en.u11.ubrania",
            listOf("en.w.shirt", "en.w.t-shirt", "en.w.dress", "en.w.trousers", "en.w.shoes", "en.w.hat", "en.w.socks", "en.w.jacket", "en.w.scarf", "en.w.gloves"),
            listOf("en.s.u11.01", "en.s.u11.02", "en.s.u11.03", "en.s.u11.04", "en.s.u11.05", "en.s.u11.06", "en.s.u11.07", "en.s.u11.08", "en.s.u11.09", "en.s.u11.10"),
            listOf("en.g.u11.01", "en.g.u11.02", "en.g.u11.03", "en.g.u11.04", "en.g.u11.05", "en.g.u11.06"),
        ),
        UnitIds(
            "en.u12.cialo",
            listOf("en.w.eye", "en.w.ear", "en.w.nose", "en.w.mouth", "en.w.hand", "en.w.foot", "en.w.leg", "en.w.arm", "en.w.hair", "en.w.tooth"),
            listOf("en.s.u12.01", "en.s.u12.02", "en.s.u12.03", "en.s.u12.04", "en.s.u12.05", "en.s.u12.06", "en.s.u12.07", "en.s.u12.08", "en.s.u12.09", "en.s.u12.10"),
            listOf("en.g.u12.01", "en.g.u12.02", "en.g.u12.03", "en.g.u12.04", "en.g.u12.05", "en.g.u12.06"),
        ),
        UnitIds(
            "en.u13.dni-i-miesiace",
            listOf("en.w.monday", "en.w.tuesday", "en.w.wednesday", "en.w.thursday", "en.w.friday", "en.w.saturday", "en.w.sunday", "en.w.week", "en.w.month", "en.w.weekend"),
            listOf("en.s.u13.01", "en.s.u13.02", "en.s.u13.03", "en.s.u13.04", "en.s.u13.05", "en.s.u13.06", "en.s.u13.07", "en.s.u13.08", "en.s.u13.09", "en.s.u13.10"),
            listOf("en.g.u13.01", "en.g.u13.02", "en.g.u13.03", "en.g.u13.04", "en.g.u13.05", "en.g.u13.06", "en.g.u13.07"),
        ),
        UnitIds(
            "en.u14.czas",
            listOf("en.w.morning", "en.w.afternoon", "en.w.evening", "en.w.night", "en.w.clock", "en.w.hour", "en.w.minute", "en.w.breakfast", "en.w.lunch", "en.w.dinner"),
            listOf("en.s.u14.01", "en.s.u14.02", "en.s.u14.03", "en.s.u14.04", "en.s.u14.05", "en.s.u14.06", "en.s.u14.07", "en.s.u14.08", "en.s.u14.09", "en.s.u14.10"),
            listOf("en.g.u14.01", "en.g.u14.02", "en.g.u14.03", "en.g.u14.04", "en.g.u14.05", "en.g.u14.06"),
        ),
        UnitIds(
            "en.u15.moj-dzien",
            listOf("en.w.wake-up", "en.w.get-up", "en.w.wash", "en.w.eat", "en.w.drink", "en.w.go", "en.w.work", "en.w.sleep", "en.w.read", "en.w.watch"),
            listOf("en.s.u15.01", "en.s.u15.02", "en.s.u15.03", "en.s.u15.04", "en.s.u15.05", "en.s.u15.06", "en.s.u15.07", "en.s.u15.08", "en.s.u15.09", "en.s.u15.10"),
            listOf("en.g.u15.01", "en.g.u15.02", "en.g.u15.03", "en.g.u15.04", "en.g.u15.05", "en.g.u15.06", "en.g.u15.07"),
        ),
        UnitIds(
            "en.u16.hobby-i-sport",
            listOf("en.w.football", "en.w.tennis", "en.w.swimming", "en.w.music", "en.w.dance", "en.w.sing", "en.w.draw", "en.w.play", "en.w.bike", "en.w.guitar"),
            listOf("en.s.u16.01", "en.s.u16.02", "en.s.u16.03", "en.s.u16.04", "en.s.u16.05", "en.s.u16.06", "en.s.u16.07", "en.s.u16.08", "en.s.u16.09", "en.s.u16.10"),
            listOf("en.g.u16.01", "en.g.u16.02", "en.g.u16.03", "en.g.u16.04", "en.g.u16.05", "en.g.u16.06", "en.g.u16.07"),
        ),
        UnitIds(
            "en.u17.pogoda",
            listOf("en.w.sun", "en.w.rain", "en.w.snow", "en.w.cloud", "en.w.hot", "en.w.cold", "en.w.spring", "en.w.summer", "en.w.autumn", "en.w.winter"),
            listOf("en.s.u17.01", "en.s.u17.02", "en.s.u17.03", "en.s.u17.04", "en.s.u17.05", "en.s.u17.06", "en.s.u17.07", "en.s.u17.08", "en.s.u17.09", "en.s.u17.10"),
            listOf("en.g.u17.01", "en.g.u17.02", "en.g.u17.03", "en.g.u17.04", "en.g.u17.05", "en.g.u17.06"),
        ),
        UnitIds(
            "en.u18.miasto",
            listOf("en.w.shop", "en.w.park", "en.w.bank", "en.w.hospital", "en.w.street", "en.w.cinema", "en.w.library", "en.w.station", "en.w.bridge", "en.w.restaurant"),
            listOf("en.s.u18.01", "en.s.u18.02", "en.s.u18.03", "en.s.u18.04", "en.s.u18.05", "en.s.u18.06", "en.s.u18.07", "en.s.u18.08", "en.s.u18.09", "en.s.u18.10"),
            listOf("en.g.u18.01", "en.g.u18.02", "en.g.u18.03", "en.g.u18.04", "en.g.u18.05", "en.g.u18.06"),
        ),
        UnitIds(
            "en.u19.zakupy",
            listOf("en.w.money", "en.w.price", "en.w.bag", "en.w.buy", "en.w.pay", "en.w.cash", "en.w.cheap", "en.w.expensive", "en.w.market", "en.w.receipt"),
            listOf("en.s.u19.01", "en.s.u19.02", "en.s.u19.03", "en.s.u19.04", "en.s.u19.05", "en.s.u19.06", "en.s.u19.07", "en.s.u19.08", "en.s.u19.09", "en.s.u19.10"),
            listOf("en.g.u19.01", "en.g.u19.02", "en.g.u19.03", "en.g.u19.04", "en.g.u19.05", "en.g.u19.06"),
        ),
        UnitIds(
            "en.u20.zawody",
            listOf("en.w.doctor", "en.w.nurse", "en.w.police-officer", "en.w.farmer", "en.w.cook", "en.w.driver", "en.w.pilot", "en.w.firefighter", "en.w.singer", "en.w.vet"),
            listOf("en.s.u20.01", "en.s.u20.02", "en.s.u20.03", "en.s.u20.04", "en.s.u20.05", "en.s.u20.06", "en.s.u20.07", "en.s.u20.08", "en.s.u20.09", "en.s.u20.10"),
            listOf("en.g.u20.01", "en.g.u20.02", "en.g.u20.03", "en.g.u20.04", "en.g.u20.05", "en.g.u20.06", "en.g.u20.07"),
        ),
        UnitIds(
            "en.u21.podroze",
            listOf("en.w.bus", "en.w.train", "en.w.plane", "en.w.ticket", "en.w.car", "en.w.taxi", "en.w.ship", "en.w.airport", "en.w.suitcase", "en.w.holiday"),
            listOf("en.s.u21.01", "en.s.u21.02", "en.s.u21.03", "en.s.u21.04", "en.s.u21.05", "en.s.u21.06", "en.s.u21.07", "en.s.u21.08", "en.s.u21.09", "en.s.u21.10"),
            listOf("en.g.u21.01", "en.g.u21.02", "en.g.u21.03", "en.g.u21.04", "en.g.u21.05", "en.g.u21.06"),
        ),
        UnitIds(
            "en.u22.uczucia",
            listOf("en.w.happy", "en.w.sad", "en.w.angry", "en.w.tired", "en.w.hungry", "en.w.thirsty", "en.w.scared", "en.w.bored", "en.w.excited", "en.w.ill"),
            listOf("en.s.u22.01", "en.s.u22.02", "en.s.u22.03", "en.s.u22.04", "en.s.u22.05", "en.s.u22.06", "en.s.u22.07", "en.s.u22.08", "en.s.u22.09", "en.s.u22.10"),
            listOf("en.g.u22.01", "en.g.u22.02", "en.g.u22.03", "en.g.u22.04", "en.g.u22.05", "en.g.u22.06"),
        ),
    )
}
