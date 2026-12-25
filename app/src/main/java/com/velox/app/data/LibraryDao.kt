package com.velox.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Query("SELECT * FROM link_collections ORDER BY createdAt DESC")
    fun observeCollections(): Flow<List<LinkCollectionEntity>>

    @Query("SELECT * FROM link_collections WHERE id = :id")
    fun observeCollection(id: Long): Flow<LinkCollectionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: LinkCollectionEntity): Long

    @Update
    suspend fun updateCollection(collection: LinkCollectionEntity)

    @Query("DELETE FROM link_collections WHERE id = :id")
    suspend fun deleteCollection(id: Long)

    @Query("SELECT * FROM saved_links ORDER BY createdAt DESC")
    fun observeAllLinks(): Flow<List<SavedLinkEntity>>

    @Query("SELECT * FROM saved_links WHERE collectionId IS NULL ORDER BY createdAt DESC")
    fun observeStandaloneLinks(): Flow<List<SavedLinkEntity>>

    @Query("SELECT * FROM saved_links WHERE collectionId = :collectionId ORDER BY episodeOrder ASC, createdAt ASC")
    fun observeLinksInCollection(collectionId: Long): Flow<List<SavedLinkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: SavedLinkEntity): Long

    @Update
    suspend fun updateLink(link: SavedLinkEntity)

    @Query("UPDATE saved_links SET lastDownloadId = :downloadId WHERE id = :linkId")
    suspend fun updateLastDownloadId(linkId: Long, downloadId: Long?)

    @Query("DELETE FROM saved_links WHERE id = :id")
    suspend fun deleteLink(id: Long)
}
