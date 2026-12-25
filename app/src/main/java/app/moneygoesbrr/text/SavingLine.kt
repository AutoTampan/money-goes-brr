package app.moneygoesbrr.text

import app.moneygoesbrr.model.Goal
import java.time.LocalDate

/** What a typed part says about saving. */
sealed interface SavingRead {
    /**
     * [goal] is null when the part only says "saving". [amount] is null when it is missing or unclear.
     * [out] takes money out of the goal.
     */
    data class Move(val goal: Goal?, val amount: Long?, val out: Boolean, val day: LocalDate) : SavingRead

    /** It is about saving, but something in it needs the AI. */
    data object NeedsAi : SavingRead
}

private fun words(list: String) = list.split(' ', '\n').filter(String::isNotBlank).toSet()

/** These mean saving by themselves. */
private val SAVE = words("save saved nabung menabung tabung nabungin tabungin")
/** These only mean saving next to a goal or a word such as "tabungan". */
private val PUT = words("add added put tambah tambahin tambahkan simpan masukin masukkan masuk isi")
private val TAKE = words("take took withdraw withdrew remove ambil ngambil tarik keluarin")
private val POOL = words("saving savings tabungan celengan goal goals")
private val SMALL = words("""
    to into in for from of out my the me i some money please rp rupiah idr today yesterday
    ke buat untuk di dari uang duit aku saya gue gw hari ini kemarin kemaren dong ya""")
private val WORD = Regex("""[\p{L}\d]+""")
private val DIGITS = Regex("""\d+""")
private val YESTERDAY = words("yesterday kemarin kemaren")

/**
 * Reads a part such as "add 100k to laptop" or "nabung 50rb". Null means that it isn't about saving.
 * It only answers when every word is understood, so "add 100k to laptop bag" goes to the AI.
 */
fun readSaving(part: String, goals: List<Goal>, today: LocalDate): SavingRead? {
    val amounts = findAmounts(part)
    var rest = amounts.asReversed().fold(part) { text, match -> text.replaceRange(match.range, " ") }

    // The longest name first, so "Laptop bag" wins over "Laptop".
    val named = goals.sortedByDescending { it.name.length }.filter { goal ->
        val name = Regex("(?<![\\p{L}\\d])${Regex.escape(goal.name)}(?![\\p{L}\\d])", RegexOption.IGNORE_CASE)
        name.containsMatchIn(rest).also { if (it) rest = rest.replace(name, " ") }
    }
    val words = WORD.findAll(rest.lowercase()).map { it.value }.toList()
    val saves = words.any { it in SAVE }
    val puts = saves || words.any { it in PUT }
    val takes = words.any { it in TAKE }
    val aboutSaving = named.isNotEmpty() || words.any { it in POOL }
    if (!saves && !((puts || takes) && aboutSaving)) return null

    val unknown = words.filterNot { it in SAVE || it in PUT || it in TAKE || it in POOL || it in SMALL }
    // One bare number, as in "add 100 to saving", is an amount without its "k".
    val unclearAmount = amounts.isEmpty() && unknown.size == 1 && DIGITS.matches(unknown.single())
    if ((unknown.isNotEmpty() && !unclearAmount) || puts == takes || named.size > 1 || amounts.size > 1) {
        return SavingRead.NeedsAi
    }
    val day = if (words.any { it in YESTERDAY }) today.minusDays(1) else today
    return SavingRead.Move(named.singleOrNull(), amounts.singleOrNull()?.value, takes, day)
}
