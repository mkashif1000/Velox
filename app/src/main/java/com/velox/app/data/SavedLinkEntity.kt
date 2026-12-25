package com.velox.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "link_collections")
data class LinkCollectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val posterUri: String? = null,
    val overview: String = "",
    val cast: String = "",
    val year: String = "",
    val rating: String = "",
    val genres: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saved_links",
    foreignKeys = [
        ForeignKey(
            entity = LinkCollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("collectionId")]
)
data class SavedLinkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val collectionId: Long? = null,
    val name: String,
    val url: String,
    val posterUri: String? = null,
    val overview: String = "",
    val cast: String = "",
    val year: String = "",
    val rating: String = "",
    val genres: String = "",
    val headersJson: String = "{}",
    val episodeOrder: Int = 0,
    val lastDownloadId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val headersMap: Map<String, String>
        get() = DownloadEntity.parseHeadersJson(headersJson)
}
