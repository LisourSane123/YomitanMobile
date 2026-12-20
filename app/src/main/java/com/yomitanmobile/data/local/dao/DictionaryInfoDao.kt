package com.yomitanmobile.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.yomitanmobile.data.local.entity.DictionaryInfo
import kotlinx.coroutines.flow.Flow

@Dao
interface DictionaryInfoDao {

    // EXISTS uses the dictionary_name index and excludes frequency, tag and kanji banks.
    @Query("""
        SELECT * FROM dictionaries d WHERE d.enabled = 1 AND d.language = 'ja'
        AND EXISTS (SELECT 1 FROM dictionary_entries e WHERE e.dictionary_name = d.name)
        ORDER BY d.priority DESC, d.name
    """)
    fun definitionDictionaries(): Flow<List<DictionaryInfo>>

    @Query("SELECT * FROM dictionaries ORDER BY priority DESC")
    fun getAllDictionaries(): Flow<List<DictionaryInfo>>

    @Query("SELECT * FROM dictionaries WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): DictionaryInfo?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(info: DictionaryInfo): Long

    @Update
    suspend fun update(info: DictionaryInfo)

    @Query("DELETE FROM dictionaries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM dictionaries WHERE name = :name")
    suspend fun deleteByName(name: String)

    /** Study languages that have anything installed — each gets its own frequency rollup. */
    @Query("SELECT DISTINCT language FROM dictionaries")
    suspend fun installedLanguages(): List<String>
}
