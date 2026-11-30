package app.kalil.data

import app.kalil.core.food.bank.BankCsv
import app.kalil.core.food.bank.BankFood
import app.kalil.food.FoodBank
import java.io.File

/** 006: the real bank for app tests (`data/food-bank/bank.csv` via `kalil.bankCsv`, :core's parser). */
object TestBank {
    private val file = File(System.getProperty("kalil.bankCsv") ?: "../../data/food-bank/bank.csv")
    val foods: List<BankFood> by lazy { BankCsv.foods(file.readText()) }

    fun food(id: String): BankFood = foods.first { it.id == id }

    /** A [FoodBank] that serves [foods] (the app's asset holds the same, see T503AssetTest). */
    fun bank(list: List<BankFood> = foods): FoodBank = FoodBank { app.kalil.core.food.bank.FoodBankAsset.encode(list) }
}
