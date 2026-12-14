package id.fichy.core.storage.preferences

import kotlinx.coroutines.flow.Flow

interface PreferencesStorage {
    fun observeBoolean(
        key: String,
        defaultValue: Boolean = false,
    ): Flow<Boolean>

    suspend fun putBoolean(
        key: String,
        value: Boolean,
    )

    fun observeString(
        key: String,
        defaultValue: String? = null,
    ): Flow<String?>

    suspend fun putString(
        key: String,
        value: String,
    )

    fun observeLong(
        key: String,
        defaultValue: Long = 0L,
    ): Flow<Long>

    suspend fun putLong(
        key: String,
        value: Long,
    )

    suspend fun remove(key: String)

    suspend fun clear()
}