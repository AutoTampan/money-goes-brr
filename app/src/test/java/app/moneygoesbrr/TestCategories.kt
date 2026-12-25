package app.moneygoesbrr

import app.moneygoesbrr.model.Category
import app.moneygoesbrr.model.Direction.IN
import app.moneygoesbrr.model.Direction.OUT

val testCategories = listOf(
    Category(1, "Food & drink", OUT, false, "food"),
    Category(2, "Transport", OUT, false, "transport"),
    Category(3, "Bills", OUT, false, "bills"),
    Category(4, "Shopping", OUT, false, "shopping"),
    Category(5, "Health", OUT, false, "health"),
    Category(6, "Fun", OUT, false, "fun"),
    Category(7, "Other", OUT, true, "other_out"),
    Category(8, "Salary", IN, false, "salary"),
    Category(9, "Other", IN, true, "other_in"),
)
