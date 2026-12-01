package co.xenastudios.zchat.filter

/**
 * Finds server addresses and IPs in a message: `play.example.net`, `1.2.3.4:25565`, and the
 * usual dodges, spaces around the dots (`example . net`), the dot written out (`example dot
 * net`, `example(dot)net`, `example[.]net`) and full-width dots. A domain counts only when it
 * ends in a known top-level domain (servers' usual ones and every country's), so "i.e." or
 * "lol.ok" pass; an IP when each of its four numbers is 0 to 255. Common Kotlin regular
 * expressions, so the same on the JVM and Wasm.
 *
 * [allowed] are the server's own: a domain allows its subdomains (`example.net` allows
 * `play.example.net`), an IP itself.
 */
public class Advertising(allowed: List<String>) {

    private val allowed: List<String> = allowed.map { it.trim().lowercase().removePrefix("*.").trimEnd('.') }.filter { it.isNotEmpty() }

    /** An address found: where it is in the message and what it names (`play.example.net`, `1.2.3.4`). */
    public class Found(public val start: Int, public val end: Int, public val host: String, public val written: String)

    /** Every address in [message] that isn't [allowed], in order; empty if there are none. */
    public fun find(message: String): List<Found> {
        if (message.length < SHORTEST) return emptyList()
        val found = ArrayList<Found>(1)
        for (match in IP.findAll(message)) {
            val numbers = NUMBER.findAll(match.groupValues[1]).map { it.value.toInt() }.toList()
            if (numbers.size != 4 || numbers.any { it > 255 }) continue
            val host = numbers.joinToString(".")
            if (!isAllowed(host)) found += Found(match.range.first, match.range.last + 1, host, match.value.trim())
        }
        for (match in DOMAIN.findAll(message)) {
            if (found.any { match.range.first < it.end && it.start <= match.range.last }) continue
            val host = SEPARATOR.replace(match.groupValues[1].lowercase(), ".").replace(" ", "")
            val tld = host.substringAfterLast('.')
            if (tld !in TLDS) continue
            if (!isAllowed(host)) found += Found(match.range.first, match.range.last + 1, host, match.value.trim())
        }
        found.sortBy { it.start }
        return found
    }

    private fun isAllowed(host: String): Boolean = allowed.any { host == it || host.endsWith(".$it") }

    public companion object {
        // "a.co" is the shortest an address can be.
        private const val SHORTEST = 4

        // A dot, or a dodge of one: " . ", "dot", "(dot)", "[.]", "{dot}", full-width and ideographic dots.
        private const val DOT = "(?:\\s*[.。．｡]\\s*|\\s*[(\\[{]\\s*(?:dot|[.])\\s*[)\\]}]\\s*|\\s+dot\\s+)"

        private val SEPARATOR = Regex(DOT, RegexOption.IGNORE_CASE)
        private val NUMBER = Regex("\\d{1,3}")

        private const val LABEL = "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"
        private const val PORT = "(?:\\s*:\\s*\\d{2,5})?"

        private val IP = Regex(
            "(?<![\\p{L}\\p{N}.])(\\d{1,3}$DOT\\d{1,3}$DOT\\d{1,3}$DOT\\d{1,3})$PORT(?![\\p{N}])",
            RegexOption.IGNORE_CASE,
        )

        private val DOMAIN = Regex(
            "(?<![\\p{L}\\p{N}_-])((?:$LABEL$DOT)+[a-z]{2,24})$PORT(?![\\p{L}\\p{N}_-])",
            RegexOption.IGNORE_CASE,
        )

        // Servers' usual top-level domains and every two-letter country one but those that are
        // everyday English words ("is", "in", "it", "to", "at", "be", "no", "so", "my", "go",
        // "am", "an", "as", "by", "do", "he", "hi", "me", "of", "on", "or", "up", "us", "we").
        private val TLDS: Set<String> = buildSet {
            addAll(
                listOf(
                    "com", "net", "org", "gg", "io", "co", "xyz", "club", "online", "site", "fun", "pro", "info", "biz",
                    "host", "world", "live", "games", "game", "network", "space", "top", "icu", "dev", "app", "one",
                    "store", "shop", "tech", "cloud", "server", "mc", "minecraft", "edu", "gov", "eu", "asia", "lol",
                    "rip", "wtf", "zone", "life", "today", "city", "land", "plus", "red", "blue", "pink", "best",
                ),
            )
            val words = setOf("is", "in", "it", "to", "at", "be", "no", "so", "my", "go", "am", "an", "as", "by", "do", "he", "hi", "me", "of", "on", "or", "up", "us", "we")
            for (code in COUNTRIES.split(' ')) if (code !in words) add(code)
        }

        private const val COUNTRIES =
            "ac ad ae af ag ai al am ao aq ar as at au aw ax az ba bb bd be bf bg bh bi bj bm bn bo br bs bt bw by bz " +
                "ca cc cd cf cg ch ci ck cl cm cn co cr cu cv cw cx cy cz de dj dk dm do dz ec ee eg er es et eu fi fj fk fm " +
                "fo fr ga gd ge gf gg gh gi gl gm gn gp gq gr gs gt gu gw gy hk hm hn hr ht hu id ie il im in io iq ir is it " +
                "je jm jo jp ke kg kh ki km kn kp kr kw ky kz la lb lc li lk lr ls lt lu lv ly ma mc md me mg mh mk ml mm mn " +
                "mo mp mq mr ms mt mu mv mw mx my mz na nc ne nf ng ni nl no np nr nu nz om pa pe pf pg ph pk pl pm pn pr ps " +
                "pt pw py qa re ro rs ru rw sa sb sc sd se sg sh si sk sl sm sn so sr ss st sv sx sy sz tc td tf tg th tj tk " +
                "tl tm tn to tr tt tv tw tz ua ug uk us uy uz va vc ve vg vi vn vu wf ws ye yt za zm zw"

        /** [message] with each of [found] hidden: every character but spaces becomes [censorChar]. */
        public fun censor(message: String, found: List<Found>, censorChar: String): String {
            if (found.isEmpty()) return message
            val out = StringBuilder(message.length)
            var at = 0
            for (f in found) {
                if (f.start < at) continue
                out.append(message, at, f.start)
                for (i in f.start until f.end) out.append(if (message[i].isWhitespace()) message[i] else censorChar)
                at = f.end
            }
            out.append(message, at, message.length)
            return out.toString()
        }
    }
}

/** Messages mostly in capitals. */
public object Caps {
    /** Whether more than [percent] of [message]'s letters are capitals, in a message of at least [minLetters] letters. */
    public fun shouting(message: String, percent: Int, minLetters: Int): Boolean {
        var letters = 0
        var upper = 0
        for (c in message) {
            if (!c.isLetter()) continue
            letters++
            if (c.isUpperCase()) upper++
        }
        return letters >= minLetters && upper * 100 > percent * letters
    }
}
