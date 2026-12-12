package com.duskwall.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalWallpaperDao {

    @Query("SELECT * FROM local_wallpapers ORDER BY lastUsedAtEpochMs DESC")
    fun observeAll(): Flow<List<LocalWallpaperEntity>>

    @Query("SELECT * FROM local_wallpapers WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): LocalWallpaperEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalWallpaperEntity)

    @Query("UPDATE local_wallpapers SET isFavorite = :isFavorite WHERE uri = :uri")
    suspend fun setFavorite(uri: String, isFavorite: Boolean)

    @Query("DELETE FROM local_wallpapers WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}
