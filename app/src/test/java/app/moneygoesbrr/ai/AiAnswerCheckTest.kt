package app.moneygoesbrr.ai

import app.moneygoesbrr.model.Ask
import app.moneygoesbrr.model.Direction.IN
import app.moneygoesbrr.model.Direction.OUT
import app.moneygoesbrr.model.Draft
import app.moneygoesbrr.model.Goal
import app.moneygoesbrr.model.MoveDraft
import app.moneygoesbrr.model.SavingAsk
import app.moneygoesbrr.testCategories
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class AiAnswerCheckTest {
    private val today = LocalDate.of(2026, 12, 25)
    private fun entry(what: String, amount: Long, direction: String = "OUT",
                      category: String = "Fun", date: String = "2026-12-25") =
        AiEntry(what, amount, direction, category, date)
    private fun check(line: String, vararg answer: AiEntry) =
        checkAnswer(line, answer.toList(), testCategories, listOf(Goal(4, "Laptop", 5_000_000, null)), today)
    private fun fun_(what: String, amount: Long) = Draft(amount, OUT, what, 6, today)

    @Test fun reportsNumbersNobodyUsed() = assertEquals(
        CheckedAnswer(listOf(Draft(50_000, OUT, "tax", 3, today)), emptyList(), listOf(5_000L)),
        check("tax 5000 50k", entry("tax", 50_000, category = "Bills")),
    )

    @Test fun refusesAnAmountThatWasNotTyped() = assertEquals(
        CheckedAnswer(emptyList(), listOf(Ask("zorp", OUT, 6, "2026-12-24")), listOf(10_000L)),
        check("zorp 10k", entry("zorp", 100_000, date = "2026-12-24")),
    )

    @Test fun usesEachAmountOnce() = assertEquals(
        CheckedAnswer(listOf(fun_("a", 10_000), fun_("b", 10_000)), listOf(Ask("c", OUT, 6, "2026-12-25")), emptyList()),
        check("a 10k b 10k", entry("a", 10_000), entry("b", 10_000), entry("c", 10_000)),
    )

    @Test fun unknownOrWrongCategoryBecomesOther() {
        assertEquals(7, check("x 10k", entry("x", 10_000, category = "Pets")).drafts.single().categoryId)
        assertEquals(7, check("x 10k", entry("x", 10_000, category = "Salary")).drafts.single().categoryId)
        assertEquals(6, check("x 10k", entry("x", 10_000, category = " fun ")).drafts.single().categoryId)
        assertEquals(Draft(10_000, IN, "x", 9, today),
            check("x 10k", entry("x", 10_000, "in", "Other")).drafts.single())
    }

    @Test fun asksWhenDateOrDirectionIsWrong() {
        listOf(entry("x", 10_000, date = "2026-12-26"), entry("x", 10_000, date = "soon"),
            entry("x", 10_000, direction = "SIDEWAYS")).forEach {
            assertEquals(CheckedAnswer(emptyList(), listOf(Ask("x")), listOf(10_000L)), check("x 10k", it))
        }
    }

    @Test fun emptyAnswerAsksAboutTheLine() = assertEquals(
        CheckedAnswer(emptyList(), listOf(Ask("zorp 10k")), emptyList()), check(" zorp 10k "),
    )

    @Test fun savingNeedsARealGoalAndATypedAmount() {
        fun saving(way: String, goal: String, amount: Long) = check("zorp 10k", entry("zorp", amount, way, goal))
        assertEquals(listOf(MoveDraft(4, 10_000, today)), saving("save", "laptop", 10_000).moves)
        assertEquals(listOf(MoveDraft(4, -10_000, today)), saving("TAKE", "Laptop", 10_000).moves)
        assertEquals(listOf(Ask("zorp", date = "2026-12-25", saving = SavingAsk(false, null, 10_000))),
            saving("SAVE", "", 10_000).asks)
        assertEquals(listOf(Ask("zorp", date = "2026-12-25", saving = SavingAsk(false, 4, null))),
            saving("SAVE", "Laptop", 99_000).asks)
    }

    @Test fun blankDescriptionUsesTheCategoryName() =
        assertEquals("Fun", check("x 10k", entry(" ", 10_000)).drafts.single().description)
}
