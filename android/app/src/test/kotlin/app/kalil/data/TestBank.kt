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

/**
 * 006: an Add food view model over [t] with the real bank and a fresh device store — what Hilt builds, by hand.
 * [bank] = the bank it serves ([TestBank.foods] by default; `emptyList()` = the 1.4 hub without bank rows).
 */
fun testAddFood(
    handle: androidx.lifecycle.SavedStateHandle,
    library: app.kalil.food.LibraryRepository,
    undo: app.kalil.food.UndoEvents,
    food: app.kalil.data.repo.FoodRepository,
    t: TestDb,
    bank: List<BankFood> = TestBank.foods,
    local: app.kalil.data.local.DeviceLocalStore = testLocal(),
) = app.kalil.ui.add.AddFoodViewModel(
    handle,
    library,
    undo,
    food,
    TestBank.bank(bank),
    testUsualNow(t, food, bank, local),
    local,
    app.kalil.data.journal.ChangeJournalRepository(t.db, food.changes),
)

fun testUsualNow(
    t: TestDb,
    food: app.kalil.data.repo.FoodRepository,
    bank: List<BankFood> = TestBank.foods,
    local: app.kalil.data.local.DeviceLocalStore = testLocal(),
) = app.kalil.food.UsualNowSource(
    food,
    app.kalil.food.LibraryRepository(t.db.libraryFoodDao(), food, t.dayClock),
    TestBank.bank(bank),
    app.kalil.lifemode.LifeModeRepository(t.db, t.dayClock),
    local,
    t.dayClock,
)
