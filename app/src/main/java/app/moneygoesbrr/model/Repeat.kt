package app.moneygoesbrr.model

import java.time.LocalDate
import java.time.YearMonth

/** Money that comes in or goes out every month. [next] is the day it is recorded next. */
data class Repeat(
    val id: Long,
    val amount: Long,
    val direction: Direction,
    val description: String,
    val categoryId: Long,
    /** 1 to 31. A shorter month uses its last day. */
    val day: Int,
    val next: LocalDate,
)

/** A repeat that is ready to save. */
data class RepeatDraft(
    val amount: Long, val direction: Direction, val description: String, val categoryId: Long, val day: Int,
)

private fun YearMonth.on(day: Int): LocalDate = atDay(minOf(day, lengthOfMonth()))

fun Repeat.following(): LocalDate = YearMonth.from(next).plusMonths(1).on(day)

/**
 * When a repeat on [day] is recorded next. It is never today or earlier, so saving one doesn't record
 * anything by itself. An [old] one keeps its month, so a changed day can't record the same month twice.
 */
fun nextTime(day: Int, today: LocalDate, old: Repeat? = null): LocalDate {
    if (old?.day == day) return old.next
    val now = YearMonth.from(today)
    val month = old?.let { YearMonth.from(it.next) } ?: now
    return listOf(month, now).map { it.on(day) }.firstOrNull { it > today } ?: now.plusMonths(1).on(day)
}
