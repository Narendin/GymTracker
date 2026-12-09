package com.gymtracker.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChangeDao {
    @Insert
    suspend fun insertGroup(group: ChangeGroup): Long

    @Insert
    suspend fun insertPhoto(photo: ChangePhoto): Long

    @Query("DELETE FROM change_photo WHERE id = :id")
    suspend fun deletePhoto(id: Long)

    @Query("SELECT * FROM change_photo WHERE id = :id")
    suspend fun photoById(id: Long): ChangePhoto?

    @Query("SELECT id, imagePath FROM change_photo")
    suspend fun photoRows(): List<PhotoPathRow>

    @Query("UPDATE change_photo SET imagePath = :path WHERE id = :id")
    suspend fun setPhotoPath(id: Long, path: String)

    @Query("SELECT * FROM change_photo WHERE groupId = :groupId ORDER BY takenAt DESC, id DESC")
    suspend fun photosForGroupOnce(groupId: Long): List<ChangePhoto>

    @Transaction
    @Query(
        "SELECT cg.*, " +
            "(SELECT COUNT(*) FROM change_photo cp WHERE cp.groupId = cg.id) AS photoCount, " +
            "(SELECT MAX(cp.takenAt) FROM change_photo cp WHERE cp.groupId = cg.id) AS lastPhotoAt " +
            "FROM change_group cg ORDER BY cg.id"
    )
    fun groups(): Flow<List<ChangeGroupRow>>

    @Query("SELECT * FROM change_photo WHERE groupId = :groupId ORDER BY takenAt DESC, id DESC")
    fun photosForGroup(groupId: Long): Flow<List<ChangePhoto>>

    /** Экспорт архива: полный снимок раздела «Изменения». */
    @Query("SELECT * FROM change_group ORDER BY id")
    suspend fun allGroupsOnce(): List<ChangeGroup>

    @Query("SELECT * FROM change_photo ORDER BY id")
    suspend fun allChangePhotosOnce(): List<ChangePhoto>

    /** Импорт архива: очистка «Изменений» перед вставкой данных архива. */
    @Query("DELETE FROM change_photo")
    suspend fun deleteAllPhotos()

    @Query("DELETE FROM change_group")
    suspend fun deleteAllGroups()
}

data class ChangeGroupRow(
    @Embedded val group: ChangeGroup,
    val photoCount: Int,
    val lastPhotoAt: Long?,
)
