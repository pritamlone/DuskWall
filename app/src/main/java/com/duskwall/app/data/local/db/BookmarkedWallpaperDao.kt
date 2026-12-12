package com.duskwall.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkedWallpaperDao {

    @Query("SELECT * FROM bookmarked_wallpapers ORDER BY savedAtEpochMs DESC")
    fun observeAll(): Flow<List<BookmarkedWallpaperEntity>>

    @Query("SELECT photoId FROM bookmarked_wallpapers")
    fun observeBookmarkedIds(): Flow<List<String>>

    @Query("SELECT * FROM bookmarked_wallpapers WHERE photoId = :photoId LIMIT 1")
    suspend fun getById(photoId: String): BookmarkedWallpaperEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BookmarkedWallpaperEntity)

    @Query("UPDATE bookmarked_wallpapers SET isFavorite = :isFavorite WHERE photoId = :photoId")
    suspend fun setFavorite(photoId: String, isFavorite: Boolean)

    @Query("DELETE FROM bookmarked_wallpapers WHERE photoId = :photoId")
    suspend fun deleteById(photoId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarked_wallpapers WHERE photoId = :photoId)")
    suspend fun isBookmarked(photoId: String): Boolean
}
