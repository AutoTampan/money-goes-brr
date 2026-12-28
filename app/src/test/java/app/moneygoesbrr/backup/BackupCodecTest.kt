package app.moneygoesbrr.backup

import app.moneygoesbrr.model.Chat
import app.moneygoesbrr.model.ChatMessage
import app.moneygoesbrr.model.ChatNotes
import app.moneygoesbrr.model.Direction.IN
import app.moneygoesbrr.model.Direction.OUT
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.GoalMove
import app.moneygoesbrr.model.Repeat
import app.moneygoesbrr.model.PlanPart
import app.moneygoesbrr.model.SalaryPlan
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.model.Total
import app.moneygoesbrr.testCategories
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCodecTest {
    private val entry = Entry(1, 15_000, OUT, "coffee \"besar\"", 1, LocalDate.of(2026, 12, 25), 123)
    private val snapshot = Snapshot(testCategories, listOf(entry, Entry(2, 6_000_000, IN, "pay", 8, LocalDate.of(2026, 12, 1), 5)))
    private val good = BackupCodec.encode(snapshot)

    private fun refuses(text: String) {
        assertThrows(text.take(200), BadBackupException::class.java) { BackupCodec.decode(text) }
    }
    private fun refuses(snapshot: Snapshot) = refuses(BackupCodec.encode(snapshot))

    @Test fun roundTrip() = assertEquals(snapshot, BackupCodec.decode(good))

    @Test fun keepsTheTotal() {
        val withTotal = snapshot.copy(total = Total(2_100_000, LocalDate.of(2026, 12, 24), 99))
        assertEquals(withTotal, BackupCodec.decode(BackupCodec.encode(withTotal)))
        refuses(withTotal.copy(total = withTotal.total!!.copy(amount = -1)))
    }

    @Test fun readsBackupsFromVersionOne() {
        // Exactly what 1.0 wrote: version 1, and no total.
        val old = good.replace(Regex(""""version":\s*7"""), "\"version\": 1").replace(Regex(""",\s*"(total|fromGoal|goals|moves|repeats|chat|plans)":\s*(null|0|\[\])"""), "")
        assertEquals(false, Regex("total|oal|moves|repeats").containsMatchIn(old))
        assertEquals(snapshot, BackupCodec.decode(old))
    }

    private val goals = snapshot.copy(
        entries = snapshot.entries + entry.copy(id = 3, fromGoal = 10_000),
        goals = listOf(Goal(1, "Laptop", 5_000_000, YearMonth.of(2027, 4)), Goal(2, "Bag", 10_000, null, closed = true)),
        moves = listOf(
            GoalMove(1, 1, 100_000, entry.date, 5), GoalMove(2, 2, 10_000, entry.date, 6),
            GoalMove(3, 2, -10_000, entry.date, 7, bought = true)),
    )

    @Test fun keepsGoals() = assertEquals(goals, BackupCodec.decode(BackupCodec.encode(goals)))

    @Test fun refusesGoalsThatDoNotFit() {
        refuses(goals.copy(goals = goals.goals.take(1)))
        refuses(goals.copy(moves = goals.moves.take(2)))
        refuses(goals.copy(moves = goals.moves + GoalMove(4, 1, -100_001, entry.date, 8)))
        refuses(goals.copy(goals = goals.goals + Goal(3, "laptop", 1, null)))
        refuses(goals.copy(goals = goals.goals + Goal(3, "Car", 0, null)))
        refuses(snapshot.copy(entries = listOf(entry.copy(fromGoal = 15_001))))
    }

    @Test fun keepsTheChat() {
        val messages = listOf(ChatMessage(4, true, "hi", entry.date), ChatMessage(5, false, "Hello!", entry.date))
        for (notes in listOf(null, ChatNotes("Wants a laptop.", 4))) {
            val all = snapshot.copy(chat = Chat(messages, notes))
            assertEquals(all, BackupCodec.decode(BackupCodec.encode(all)))
        }
        refuses(snapshot.copy(chat = Chat(messages + messages)))
    }

    @Test fun keepsRepeats() {
        val repeat = Repeat(1, 5_000_000, IN, "gaji", 8, 31, LocalDate.of(2027, 1, 31))
        val repeating = snapshot.copy(repeats = listOf(repeat))
        assertEquals(repeating, BackupCodec.decode(BackupCodec.encode(repeating)))
        refuses(snapshot.copy(repeats = listOf(repeat.copy(categoryId = 1))))
        refuses(snapshot.copy(repeats = listOf(repeat.copy(amount = 0))))
        refuses(snapshot.copy(repeats = listOf(repeat.copy(day = 32))))
        refuses(snapshot.copy(repeats = listOf(repeat.copy(next = LocalDate.of(1, 1, 1)))))
    }

    @Test fun keepsTheSalaryPlans() {
        val from = LocalDate.of(2026, 12, 25)
        val plan = SalaryPlan(from, from.plusMonths(1), 5_000_000, listOf(
            PlanPart("Fun", 300_000, setOf(6), why = "Less."), PlanPart("Saving", 1_000_000, saving = true),
        ), startedAt = 7)
        val withPlan = snapshot.copy(plans = listOf(plan))
        assertEquals(withPlan, BackupCodec.decode(BackupCodec.encode(withPlan)))
        refuses(snapshot.copy(plans = listOf(plan, plan)))
        refuses(snapshot.copy(plans = listOf(plan.copy(salary = 1_000_000))))
        refuses(snapshot.copy(plans = listOf(plan.copy(until = from))))
        refuses(snapshot.copy(plans = listOf(plan.copy(parts = listOf(PlanPart("Laptop", 1, saving = true, goalId = 9))))))
    }

    /** Files like these would restore, and then the app couldn't open or save any more. */
    @Test fun refusesHarmfulFiles() {
        val last = Long.MAX_VALUE
        refuses(snapshot.copy(categories = testCategories + testCategories[0].copy(id = last, name = "New")))
        refuses(snapshot.copy(goals = listOf(Goal(last, "Laptop", 1, null))))
        refuses(snapshot.copy(chat = Chat(listOf(ChatMessage(last, true, "hi", entry.date)))))
        refuses(snapshot.copy(entries = listOf(entry.copy(description = "a".repeat(3_000_000)))))
        refuses(snapshot.copy(chat = Chat(listOf(ChatMessage(1, true, "a".repeat(3_000_000), entry.date)))))
        // Together these pass the largest number there is, and come out above zero again.
        val moves = (1L..9_300).map { GoalMove(it, 1, -999_999_999_999_000, entry.date, 1) }
        refuses(snapshot.copy(goals = listOf(Goal(1, "Laptop", 1, null)), moves = moves))
        refuses("[".repeat(1_000_000))
        // Something unknown is skipped, however deep it goes.
        val deep = good.replaceFirst("{", "{\"extra\": " + "[".repeat(200_000) + "]".repeat(200_000) + ",")
        assertEquals(snapshot, BackupCodec.decode(deep))
    }

    @Test fun refusesOtherFiles() {
        listOf("", "{}", "[]", "hello", good.take(good.length / 2),
            good.replace("money goes brr", "other app"),
            good.replace(Regex(""""version":\s*7"""), "\"version\": 8")).forEach(::refuses)
    }

    @Test fun refusesRecordsThatDoNotFit() {
        refuses(snapshot.copy(categories = testCategories.filter { it.id != 7L }))
        refuses(snapshot.copy(categories = testCategories.filter { it.id != 9L }))
        refuses(snapshot.copy(categories = testCategories + testCategories[0]))
        refuses(snapshot.copy(categories = testCategories + testCategories[0].copy(id = 50)))
        refuses(snapshot.copy(entries = listOf(entry, entry)))
        refuses(snapshot.copy(entries = listOf(entry.copy(categoryId = 99))))
        refuses(snapshot.copy(entries = listOf(entry.copy(categoryId = 8))))
        refuses(snapshot.copy(entries = listOf(entry.copy(amount = 0))))
        refuses(snapshot.copy(entries = listOf(entry.copy(amount = 1_000_000_000_000))))
        refuses(good.replace("2026-12-25", "2026-13-45"))
    }
}
