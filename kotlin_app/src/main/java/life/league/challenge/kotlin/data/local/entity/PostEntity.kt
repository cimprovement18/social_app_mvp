package life.league.challenge.kotlin.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "posts")
data class PostEntity(
    @PrimaryKey val id: Int,
    val userId: Int,
    val title: String,
    val body: String,
    val userName: String,
    val userFullName: String,
    val avatarUrl: String,
    /** Zero-based position from the original API response — preserved for display order. */
    val sortIndex: Int = 0,
)
