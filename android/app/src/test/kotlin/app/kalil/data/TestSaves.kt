package app.kalil.data

import app.kalil.data.entity.LibraryFoodEntity
import app.kalil.data.repo.EntryWithItems
import app.kalil.food.LibraryComponent
import app.kalil.food.LibraryRepository
import app.kalil.food.OwnerSave

/**
 * 007 T520 fixture: a logged entry saved to My foods and starred — what 1.5.0's `saveAsFavorite` gave the tests that
 * only need "a favorite" (starred, one use) (it is deleted, A-9; the one writer makes it now).
 */
suspend fun LibraryRepository.starredFrom(entry: EntryWithItems, name: String): LibraryFoodEntity =
    checkNotNull(saveOwner(OwnerSave(name, entry.items.map(LibraryComponent::of), star = true), used = true)).written
