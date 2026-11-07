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
    ) {
        fun observe(): Flow<ProfileEntity?> = dao.observe()

        suspend fun get(): ProfileEntity? = dao.get()

        suspend fun save(profile: ProfileEntity) {
            val now = clock.nowMillis()
            val createdAt = dao.get()?.createdAt ?: now
            dao.upsert(profile.copy(id = ProfileEntity.SINGLETON_ID, createdAt = createdAt, updatedAt = now))
        }
    }
