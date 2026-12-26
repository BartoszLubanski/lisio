package pl.lisio.app.data

/**
 * The counters of [AppState] split by device (#210). The state keeps the totals, because that is what the app shows and
 * counts up, and [AppState.others] with the parts of other devices. The rest of a total belongs to [AppState.device].
 */
object Shares {
    /** What [AppState.device] added itself. */
    fun own(st: AppState): Share = Share(
        xp = st.xp - total(st.others.values) { it.xp },
        lessons = st.lessons - total(st.others.values) { it.lessons },
        sessions = st.sessions - total(st.others.values) { it.sessions },
        perfectLessons = st.perfectLessons - total(st.others.values) { it.perfectLessons },
        days = st.days.mapValuesTo(mutableMapOf()) { (day, sum) ->
            combine(sum, sum(st.others.values.mapNotNull { it.days[day] })) { a, b -> (a - b).coerceAtLeast(0) }
        }.apply { values.removeAll { it == DayStat() } }, // days learned only on other devices
    ).atLeastZero()

    /** Parts of all devices that added something, this one included. */
    fun all(st: AppState): Map<String, Share> = (st.others + (st.device to own(st))).filterValues { it != Share() }

    /** The larger of both values everywhere: the counters of one device only grow, so the larger one is the newer one. */
    fun newer(a: Share, b: Share): Share = Share(
        maxOf(a.xp, b.xp), maxOf(a.lessons, b.lessons), maxOf(a.sessions, b.sessions), maxOf(a.perfectLessons, b.perfectLessons),
        (a.days.keys + b.days.keys).associateWithTo(mutableMapOf()) { combine(a.days[it] ?: DayStat(), b.days[it] ?: DayStat(), ::maxOf) },
    )

    /** Writes the parts of all devices and their totals into [st]. */
    fun put(st: AppState, shares: Map<String, Share>) {
        st.xp = total(shares.values) { it.xp }
        st.lessons = total(shares.values) { it.lessons }
        st.sessions = total(shares.values) { it.sessions }
        st.perfectLessons = total(shares.values) { it.perfectLessons }
        st.days.clear()
        shares.values.flatMap { it.days.keys }.toSet().forEach { day -> st.days[day] = sum(shares.values.mapNotNull { it.days[day] }) }
        st.others.clear()
        (shares - st.device).forEach { (id, share) -> st.others[id] = share }
    }

    /**
     * From now on [device] adds to the counters. A state of another device (a restored backup) keeps the part of that
     * device apart: the old phone may still be in use, and both would count up the same number.
     */
    fun moveTo(st: AppState, device: String) {
        if (st.device == device) return
        val shares = if (st.device.isEmpty()) emptyMap() else all(st)
        st.device = device
        if (shares.isNotEmpty()) put(st, shares)
    }

    private fun Share.atLeastZero() = apply {
        xp = xp.coerceAtLeast(0); lessons = lessons.coerceAtLeast(0); sessions = sessions.coerceAtLeast(0); perfectLessons = perfectLessons.coerceAtLeast(0)
    }

    private fun total(shares: Collection<Share>, value: (Share) -> Int): Int = shares.sumOf { value(it).toLong() }.toCount()
    private fun sum(days: List<DayStat>): DayStat = days.fold(DayStat()) { a, b -> combine(a, b) { x, y -> (x.toLong() + y).toCount() } }
    private fun Long.toCount(): Int = coerceIn(0, Int.MAX_VALUE.toLong()).toInt()

    private fun combine(a: DayStat, b: DayStat, f: (Int, Int) -> Int) = DayStat(
        f(a.answers, b.answers), f(a.good, b.good), f(a.reviews, b.reviews), f(a.reviewsOk, b.reviewsOk),
        f(a.newItems, b.newItems), f(a.xp, b.xp), f(a.seconds, b.seconds),
    )
}
