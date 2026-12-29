package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface OfficeContactDao {

    @Query("SELECT * FROM office_contacts WHERE category = :category ORDER BY isUserCreated DESC, name COLLATE NOCASE ASC")
    fun observeContactsByCategory(category: String): Flow<List<OfficeContactEntity>>

    @Query("SELECT * FROM office_contacts ORDER BY category ASC, name COLLATE NOCASE ASC")
    fun observeAllContacts(): Flow<List<OfficeContactEntity>>

    @RawQuery(observedEntities = [OfficeContactEntity::class])
    fun observeContactsRaw(query: SupportSQLiteQuery): Flow<List<OfficeContactEntity>>

    @Query("SELECT * FROM office_contacts WHERE id = :id LIMIT 1")
    suspend fun getContactById(id: Long): OfficeContactEntity?

    @Query("SELECT * FROM office_contacts")
    suspend fun getAllSnapshot(): List<OfficeContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: OfficeContactEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<OfficeContactEntity>)

    @Update
    suspend fun updateContact(contact: OfficeContactEntity)

    @Delete
    suspend fun deleteContact(contact: OfficeContactEntity)

    @Query("DELETE FROM office_contacts WHERE id = :id")
    suspend fun deleteContactById(id: Long)
}
