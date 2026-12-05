package com.leftovers.app.util

import com.leftovers.app.data.Debt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Money owed sent to a friend's Leftovers: the link carries the entries, and they arrive the other way round. */
class SharedOwedTest {
    private val lent = Debt(id = 4, person = "Asha", amountMinor = 25_000, note = "Dinner", epochDay = 20_760, createdAt = 1_700_000_000_000)
    private val paidBack = Debt(id = 5, person = "Asha", amountMinor = -5_000, note = "", epochDay = 20_762, createdAt = 1_700_000_500_000, repayment = true)

    @Test
    fun `a link carries the entries and reads back the same`() {
        val link = SharedOwed.link("pixel-8-abc234", "INR", listOf(lent, paidBack))!!
        assertTrue(link.startsWith(SharedOwed.PAGE + "#"))
        val shared = SharedOwed.parse(link)!!
        assertEquals("INR", shared.currency)
        assertEquals(2, shared.lines.size)
        assertEquals(20_000, shared.netMinor)
        assertEquals("Dinner", shared.lines[0].note)
        assertTrue(shared.lines[1].repayment)
    }

    @Test
    fun `a crafted link with an impossible amount leaves that line out`() {
        fun link(vararg amounts: Long): String {
            val e = org.json.JSONArray()
            amounts.forEachIndexed { i, a -> e.put(org.json.JSONArray().put("id$i").put(a).put(20_760).put("").put(0)) }
            return SharedOwed.PAGE + "#" + SharedOwed.encode(org.json.JSONObject().put("v", 1).put("c", "INR").put("e", e).toString())
        }
        // The largest the dial allows, either way, comes through exactly.
        assertEquals(listOf(999_999_999_00L, -999_999_999_00L), SharedOwed.parse(link(999_999_999_00L, -999_999_999_00L))!!.lines.map { it.amountMinor })
        // One past it, or a number that would overflow a total, is left out; the rest of the link still reads.
        assertEquals(listOf(25_000L), SharedOwed.parse(link(999_999_999_01L, Long.MAX_VALUE, Long.MIN_VALUE, 25_000))!!.lines.map { it.amountMinor })
        assertEquals(25_000L, SharedOwed.parse(link(Long.MAX_VALUE, 25_000))!!.netMinor)
        // Nothing sensible left: no link at all.
        assertNull(SharedOwed.parse(link(Long.MAX_VALUE)))
    }

    @Test
    fun `the app's own link reads the same as the page's`() {
        val code = SharedOwed.link("pixel-8-abc234", "INR", listOf(lent))!!.substringAfter('#')
        assertEquals(SharedOwed.parse("${SharedOwed.PAGE}#$code"), SharedOwed.parse("leftovers://owed?d=$code"))
    }

    @Test
    fun `what was lent arrives as borrowed, under the sender's name`() {
        val line = SharedOwed.parse(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent))!!)!!.lines.single()
        val mine = SharedOwed.mirror(line, " Ravi ")
        assertEquals("Ravi", mine.person)
        assertEquals(-25_000, mine.amountMinor)
        assertEquals(20_760, mine.epochDay)
        assertNull(mine.accountId)
        assertNotNull(mine.sharedId)
    }

    @Test
    fun `an entry keeps one id however often it is sent, and the id it came with`() {
        val first = SharedOwed.parse(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent))!!)!!.lines.single().id
        val again = SharedOwed.parse(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent, paidBack))!!)!!.lines.first().id
        assertEquals(first, again)
        // Sent back by the one who received it: still the same id, so the first phone doesn't add its own entry.
        val received = SharedOwed.mirror(SharedOwed.Line(first, 25_000, 20_760, "Dinner", false), "Ravi")
        assertEquals(first, SharedOwed.idOf("other-phone-zzz999", received))
    }

    @Test
    fun `the link opens in the app, and so does the page's button, but nothing else`() {
        assertTrue(SharedOwed.isLink("https", "saisaharsh3.github.io", "/Leftovers/add"))
        assertTrue(SharedOwed.isLink("https", "saisaharsh3.github.io", "/Leftovers/add.html"))
        assertTrue(SharedOwed.isLink("leftovers", "owed", ""))
        assertTrue(!SharedOwed.isLink("https", "saisaharsh3.github.io", "/Leftovers/"))
        assertTrue(!SharedOwed.isLink("https", "example.com", "/Leftovers/add"))
        assertTrue(!SharedOwed.isLink("http", "saisaharsh3.github.io", "/Leftovers/add"))
    }

    @Test
    fun `nothing to send and anything that isn't a link give nothing`() {
        assertNull(SharedOwed.link("pixel-8-abc234", "INR", emptyList()))
        assertNull(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent.copy(amountMinor = 0))))
        assertNull(SharedOwed.parse("https://example.com/"))
        assertNull(SharedOwed.parse("leftovers://owed?d=not-a-link"))
        assertNull(SharedOwed.parse(""))
    }

    private val pay = SharedOwed.Pay(upi = "asha.k@okaxis", name = "Asha K", link = "paypal.me/ashak", bank = "IBAN DE89 3704 0044 0532 0130 00")

    /** The link's JSON, to see exactly what goes to the other person. */
    private fun json(link: String) = org.json.JSONObject(SharedOwed.decode(link.substringAfter('#')))

    @Test
    fun `how to pay you travels with the link, when they owe you`() {
        val shared = SharedOwed.parse(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent), pay)!!)!!
        assertEquals("asha.k@okaxis", shared.pay!!.upi)
        assertEquals("Asha K", shared.pay!!.name)
        assertEquals("https://paypal.me/ashak", shared.pay!!.link)
        assertEquals("paypal.me", shared.pay!!.linkHost)
        assertTrue(shared.pay!!.bank.startsWith("IBAN"))
    }

    @Test
    fun `the link carries only what the other person needs`() {
        val j = json(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent), SharedOwed.Pay(upi = "asha.k@okaxis"))!!)
        assertEquals(setOf("v", "c", "e", "p"), j.keys().asSequence().toSet())
        // Only the field that was filled in.
        assertEquals(setOf("u"), j.getJSONObject("p").keys().asSequence().toSet())
        // Not the phone's name: each entry's id has only the random tag.
        assertTrue(j.getJSONArray("e").getJSONArray(0).getString(0).startsWith("abc234."))
        assertTrue("pixel" !in j.toString())
    }

    @Test
    fun `no payment details when they don't owe you, or none are set`() {
        assertTrue(json(SharedOwed.link("pixel-8-abc234", "INR", listOf(paidBack), pay)!!).has("p").not())
        assertTrue(json(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent), SharedOwed.Pay())!!).has("p").not())
        assertTrue(json(SharedOwed.link("pixel-8-abc234", "INR", listOf(lent), null)!!).has("p").not())
    }

    @Test
    fun `only safe payment details are kept, sent or received`() {
        val bad = SharedOwed.clean(SharedOwed.Pay(upi = "not a upi", link = "javascript:alert(1)", name = "AshaK"))
        assertTrue(bad.upi.isEmpty())
        assertTrue(bad.link.isEmpty())
        assertEquals("AshaK", bad.name)
        assertNull(SharedOwed.payLink("http://paypal.me/x"))
        assertNull(SharedOwed.payLink("upi://pay?pa=x@y"))
        assertEquals("https://revolut.me/asha", SharedOwed.payLink("revolut.me/asha"))
        assertTrue(SharedOwed.isUpi("9876543210@ybl"))
    }

    @Test
    fun `the UPI address opens a UPI app with the amount, in rupees only`() {
        assertEquals(
            "upi://pay?pa=asha.k%40okaxis&pn=Asha%20K&am=250.00&cu=INR&tn=Leftovers",
            SharedOwed.upiUri(pay, 25_000, "INR"),
        )
        assertNull(SharedOwed.upiUri(pay, 25_000, "EUR"))
        assertNull(SharedOwed.upiUri(SharedOwed.Pay(link = "https://paypal.me/a"), 25_000, "INR"))
    }

    @Test
    fun `the reminder says how to pay, for anyone who doesn't open the link`() {
        val lines = DebtReminder.payLines(pay)
        assertTrue("Pay by UPI: asha.k@okaxis" in lines)
        assertTrue("Or pay here: https://paypal.me/ashak" in lines)
        assertTrue("Or to my bank: IBAN" in lines)
        assertEquals("", DebtReminder.payLines(SharedOwed.Pay()))
    }

    @Test
    fun `a group link carries each open share by name, and each person gets only theirs`() {
        val shares = listOf(
            Debt(id = 10, person = "Rahul", amountMinor = 75_000, note = "Dinner", epochDay = 20_768, createdAt = 1, splitOf = 9),
            Debt(id = 11, person = "Priya", amountMinor = 75_000, note = "Dinner", epochDay = 20_768, createdAt = 2, splitOf = 9),
            Debt(id = 12, person = "Nick", amountMinor = 75_000, note = "Dinner", epochDay = 20_768, createdAt = 3, splitOf = 9, settled = true),
        )
        val shared = SharedOwed.parse(SharedOwed.groupLink("pixel-8-abc234", "INR", shares, DebtReminder.Split(300_000, 4), SharedOwed.Pay(upi = "asha.k@okaxis"))!!)!!
        assertTrue(shared.group)
        // Nick has paid: left out.
        assertEquals(listOf("Rahul", "Priya"), shared.names)
        val mine = shared.forName("Priya")
        assertEquals(1, mine.lines.size)
        assertEquals(75_000, mine.netMinor)
        assertEquals(300_000, mine.lines[0].splitTotalMinor)
        assertEquals(4, mine.lines[0].splitPeople)
        assertEquals("asha.k@okaxis", mine.pay!!.upi)
    }

    @Test
    fun `the group message lists who still owes what`() {
        val shares = listOf(
            Debt(person = "Rahul", amountMinor = 75_000, note = "Dinner", splitOf = 9),
            Debt(person = "Nick", amountMinor = 75_000, note = "Dinner", splitOf = 9, settled = true),
        )
        val rupees: (Long) -> String = { "₹" + java.text.NumberFormat.getIntegerInstance(java.util.Locale("en", "IN")).format(it / 100) }
        assertEquals("Dinner: ₹3,000, split 4 ways.\n\nRahul: ₹750", DebtReminder.groupMessage("Dinner", DebtReminder.Split(300_000, 4), shares, rupees))
    }

    @Test
    fun `a reminder for one share of a group bill says it was split`() {
        val rupees: (Long) -> String = { "₹" + java.text.NumberFormat.getIntegerInstance(java.util.Locale("en", "IN")).format(it / 100) }
        val b = com.leftovers.app.data.PersonBalance("Rahul Verma", 75_000, listOf(Debt(person = "Rahul Verma", amountMinor = 75_000, note = "Dinner", splitOf = 9)))
        assertEquals(
            "Hi Rahul, a quick reminder: your share of Dinner is ₹750 (a ₹3,000 bill split 4 ways). Thanks!",
            DebtReminder.message(b, rupees, mapOf(9L to DebtReminder.Split(300_000, 4))),
        )
    }

    @Test
    fun `a group's link is compressed, much shorter, and reads back the same`() {
        val names = listOf("Rohit", "Anil", "Rahul", "Koushik")
        val shares = names.mapIndexed { i, n -> Debt(id = 20L + i, person = n, amountMinor = 20_000, note = "Food & Dining", epochDay = 20_768, createdAt = 1_794_000_000_000 + i * 997L, splitOf = 7) }
        val link = SharedOwed.groupLink("pixel-8-393t4e", "EUR", shares, DebtReminder.Split(100_000, 5), SharedOwed.Pay(upi = "asha.k@okaxis"))!!
        val code = link.substringAfter('#')
        assertTrue(code.startsWith("z"))
        val plain = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(SharedOwed.decode(code).toByteArray())
        assertTrue(code.length * 10 < plain.length * 6)
        assertEquals(names, SharedOwed.parse(link)!!.names)
    }

    @Test
    fun `a short link stays plain, and links from before still open`() {
        val code = SharedOwed.link("pixel-8-abc234", "INR", listOf(lent))!!.substringAfter('#')
        assertTrue(code.startsWith("ey"))
        // Written the way the app wrote links before compression.
        val old = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("""{"v":1,"c":"INR","e":[["abc234.x1",25000,20760,"Dinner",0]]}""".toByteArray())
        assertEquals(25_000, SharedOwed.parse("${SharedOwed.PAGE}#$old")!!.netMinor)
    }

    @Test
    fun `UPI is offered only for rupees`() {
        assertEquals("", DebtReminder.payLines(SharedOwed.Pay(upi = "asha.k@okaxis"), "EUR"))
        assertTrue("Pay here: https://paypal.me/a" in DebtReminder.payLines(SharedOwed.Pay(upi = "asha.k@okaxis", link = "paypal.me/a"), "EUR"))
    }

    @Test
    fun `your share of their bill can go in your spending, with no account`() {
        val lines = listOf(
            SharedOwed.Line("a1", 300_00, 20_770, "Dinner", repayment = false, splitTotalMinor = 1_200_00, splitPeople = 4),
            // Money they lent you, and a payback: neither is your spending.
            SharedOwed.Line("a2", -50_00, 20_771, "Paid back", repayment = true),
            SharedOwed.Line("a3", 500_00, 20_772, "", repayment = true),
        )
        val spent = SharedOwed.spending(lines, " Ravi ", categoryId = 1, format = { "₹" + it / 100 })
        val dinner = spent.single()
        assertEquals(300_00L, dinner.amountMinor)
        assertEquals(com.leftovers.app.data.TxType.EXPENSE, dinner.type)
        assertEquals(20_770L, dinner.epochDay)
        assertEquals("Dinner", dinner.note)
        assertEquals("Your share of ₹1200, split 4 ways · paid by Ravi", dinner.details)
        assertEquals(null, dinner.accountId)
    }

    @Test
    fun `the way you'd rather be paid comes first, the others after it`() {
        val pay = SharedOwed.Pay(upi = "asha.k@okaxis", link = "https://paypal.me/asha", bank = "IBAN DE00 1234", first = SharedOwed.Pay.LINK)
        assertEquals(listOf("link", "upi", "bank"), pay.ways("INR"))
        // UPI isn't offered outside rupees; without a choice, UPI leads where it works.
        assertEquals(listOf("link", "bank"), pay.ways("EUR"))
        assertEquals(listOf("upi", "link", "bank"), pay.copy(first = "").ways("INR"))
        val lines = DebtReminder.payLines(pay, "INR")
        assertTrue(lines.indexOf("Pay here: https://paypal.me/asha") < lines.indexOf("Or by UPI: asha.k@okaxis"))
        assertTrue("Or to my bank: IBAN DE00 1234" in lines)
    }

    @Test
    fun `the first way travels in the link`() {
        val debt = com.leftovers.app.data.Debt(id = 4, person = "Ravi", amountMinor = 500_00, note = "Tickets", epochDay = 20_770)
        val pay = SharedOwed.Pay(upi = "asha.k@okaxis", bank = "IBAN DE00 1234", first = SharedOwed.Pay.BANK)
        val link = SharedOwed.link("phone-1", "INR", listOf(debt), pay)!!
        assertEquals(SharedOwed.Pay.BANK, SharedOwed.parse(link)!!.pay!!.first)
        // Anything else in it is dropped, not trusted.
        assertEquals("", SharedOwed.clean(pay.copy(first = "card")).first)
    }

    @Test
    fun `PayPal and Monzo links open with the amount filled in`() {
        assertEquals("https://paypal.me/asha/71.42INR", SharedOwed.linkWithAmount("https://paypal.me/asha", 71_42, "INR"))
        assertEquals("https://paypal.me/asha/25EUR", SharedOwed.linkWithAmount("https://www.paypal.me/asha", 25_00, "eur"))
        assertEquals("https://monzo.me/asha/12.50", SharedOwed.linkWithAmount("https://monzo.me/asha", 12_50, "GBP"))
        // Monzo is pounds only; other services, and links that already say an amount, open as they are.
        assertEquals("https://monzo.me/asha", SharedOwed.linkWithAmount("https://monzo.me/asha", 12_50, "EUR"))
        assertEquals("https://revolut.me/asha", SharedOwed.linkWithAmount("https://revolut.me/asha", 12_50, "EUR"))
        assertEquals("https://paypal.me/asha/10", SharedOwed.linkWithAmount("https://paypal.me/asha/10", 12_50, "EUR"))
        assertTrue(SharedOwed.fillsAmount("https://paypal.me/asha", "USD"))
        assertFalse(SharedOwed.fillsAmount("https://cash.app/\$asha", "USD"))
    }

    @Test
    fun `Leftovers Dev sends links to its own page, so they open Leftovers Dev`() {
        val debt = com.leftovers.app.data.Debt(id = 9, person = "Ravi", amountMinor = 100_00, note = "Lunch", epochDay = 20_770)
        try {
            SharedOwed.devBuild = true
            val link = SharedOwed.link("phone-1", "INR", listOf(debt))!!
            assertTrue(link.startsWith(SharedOwed.DEV_PAGE + "#"))
            // Either kind of app still reads either kind of link.
            assertEquals(1, SharedOwed.parse(link)!!.lines.size)
            assertTrue(SharedOwed.isLink("leftovers-dev", "owed", ""))
        } finally {
            SharedOwed.devBuild = false
        }
        assertTrue(SharedOwed.link("phone-1", "INR", listOf(debt))!!.startsWith(SharedOwed.PAGE + "#"))
    }
}
