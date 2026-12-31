package com.leftovers.app.ai

import androidx.test.core.app.ApplicationProvider
import com.leftovers.app.AppContainer
import com.leftovers.app.data.Account
import com.leftovers.app.data.Category
import com.leftovers.app.data.Debt
import com.leftovers.app.data.TxType
import com.leftovers.app.data.openBalances
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The assistant's add, edit and delete for something a friend paid for the user: no account, and it comes off what
 * they owe. Made-up people and amounts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AssistantPaidForTest {
    private lateinit var c: AppContainer
    private lateinit var tools: AssistantTools
    private var bank = 0L
    private val today = LocalDate.now()

    @Before fun setUp() = runBlocking {
        c = AppContainer(ApplicationProvider.getApplicationContext())
        c.repository.saveCategory(Category(0, "Snacks", "utensils", 0, TxType.EXPENSE, null))
        c.repository.saveCategory(Category(0, "Gift", "gift", 0, TxType.INCOME, null))
        bank = c.accounts.saveAccount(Account(0, "Test Savings", "landmark", 0, 10_000_00, 0, null))
        // Arjun owes ₹500 for dinner.
        c.planning.saveDebt(Debt(person = "Arjun", amountMinor = 500_00, epochDay = today.toEpochDay(), note = "Dinner", accountId = bank))
        tools = AssistantTools(c, AssistantPrivacy(shareNotes = true, allowChanges = true))
    }

    private suspend fun run(name: String, args: JSONObject): ProposedChange {
        val p = tools.prepare(ToolCall("t", name, args))
        assertTrue("$name: $p", p is Prepared.Change)
        return (p as Prepared.Change).change.also { it.apply() }
    }

    private suspend fun debts() = c.planning.debts.first()
    private suspend fun arjun(expect: Long) = withTimeout(5_000) {
        c.planning.debts.first { d -> d.openBalances().firstOrNull { it.person == "Arjun" }?.netMinor == expect }
    }.openBalances().first { it.person == "Arjun" }.netMinor
    private suspend fun bankBalance() = c.accounts.accounts.first().first { it.id == bank }.balanceMinor
    private suspend fun snack() = c.repository.getAllTransactions().first { it.categoryName == "Snacks" }

    @Test fun addEditDeletePaidBy() = runBlocking {
        val before = bankBalance()
        val add = run("add_entry", JSONObject().put("amount", 200.5).put("category", "Snacks").put("paid_by", "arjun").put("account", "Test Savings"))
        assertEquals("Add \$200.50 expense · Snacks · Today · paid by Arjun, no account (Arjun owes you \$500 → Arjun owes you \$299.50)", add.summary)
        assertEquals(299_50L, arjun(299_50))
        val tx = snack()
        assertNull("no account", tx.accountId)
        assertEquals(before, bankBalance())
        val owed = debts().single { it.splitOf == tx.id }
        assertTrue(owed.paidFor && owed.unpaid && owed.person == "Arjun")

        // More than they owe: now the user owes Arjun.
        run("update_entry", JSONObject().put("id", tx.id).put("amount", 650))
        assertEquals(-150_00L, arjun(-150_00))
        assertTrue(debts().single { it.splitOf == tx.id }.paidFor)
        assertEquals(before, bankBalance())

        val del = run("delete_entry", JSONObject().put("id", tx.id))
        assertTrue(del.summary, del.summary.contains("paid by Arjun"))
        assertEquals(500_00L, arjun(500_00))
        assertTrue(debts().none { it.splitOf == tx.id })
        assertEquals(before, bankBalance())
    }

    @Test fun paidFromAnAccountAfterAll() = runBlocking {
        run("add_entry", JSONObject().put("amount", 100).put("category", "Snacks").put("paid_by", "Arjun"))
        assertEquals(400_00L, arjun(400_00))
        val before = bankBalance()
        val tx = snack()
        run("update_entry", JSONObject().put("id", tx.id).put("account", "Test Savings"))
        assertEquals(500_00L, arjun(500_00))
        assertEquals(bank, snack().accountId)
        assertEquals(before - 100_00, withTimeout(5_000) { c.accounts.accounts.first { l -> l.first { it.id == bank }.balanceMinor == before - 100_00 } }.first { it.id == bank }.balanceMinor)
    }

    @Test fun paidByIsOnlyForSpending() = runBlocking {
        val p = tools.prepare(ToolCall("t", "add_entry", JSONObject().put("amount", 100).put("category", "Gift").put("type", "income").put("paid_by", "Arjun")))
        assertTrue("$p", p is Prepared.Answer && p.isError && p.content.contains("only for expenses"))
    }

    @Test fun lastsDays() = runBlocking {
        run("add_entry", JSONObject().put("amount", 700).put("category", "Snacks").put("lasts_days", 99))
        assertEquals(31, snack().lastsDays)
    }
}
