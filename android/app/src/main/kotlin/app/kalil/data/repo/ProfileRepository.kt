package app.kalil.data.repo

import app.kalil.data.dao.ProfileDao
import app.kalil.data.entity.ProfileEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository
    @Inject
    constructor(
        private val dao: ProfileDao,
        private val clock: DayClock,
        /** B1: the one stamper (Hilt injects the app's singleton; tests may leave the unanchored default). */
        private val stamps: WriteClock = WriteClock.unanchored(clock),
    ) {
        fun observe(): Flow<ProfileEntity?> = dao.observe()

        suspend fun get(): ProfileEntity? = dao.get()

        suspend fun save(profile: ProfileEntity) {
            val existing = dao.get()
            val createdAt = existing?.createdAt ?: clock.nowMillis()
            val at = stamps.stamp(existing?.updatedAt ?: Long.MIN_VALUE)
            dao.upsert(profile.copy(id = ProfileEntity.SINGLETON_ID, createdAt = createdAt, updatedAt = at))
        }
    }
