package app.kalil.core.food.bank

import java.io.File

/** 006 A-17: the real bank, read from `data/food-bank/bank.csv` (system property set by core/build.gradle.kts). */
object BankFixture {
    val file: File = File(System.getProperty("kalil.bankCsv") ?: "../../data/food-bank/bank.csv")
    val foods: List<BankFood> by lazy { BankCsv.foods(file.readText()) }

    fun byId(id: String): BankFood = foods.first { it.id == id }
}
