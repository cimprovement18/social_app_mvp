package life.league.challenge.kotlin.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import life.league.challenge.kotlin.data.local.entity.PostEntity

@Dao
interface PostDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(posts: List<PostEntity>)

    @Query("SELECT * FROM posts ORDER BY sortIndex ASC")
    fun observeAll(): Flow<List<PostEntity>>

    @Query("DELETE FROM posts")
    suspend fun clearAll()

    /**
     * Atomically clears old posts and inserts the new batch in a single transaction.
     * Prevents the UI from briefly observing an empty list between clear and insert.
     */
    @Transaction
    suspend fun replaceAll(posts: List<PostEntity>) {
        clearAll()
        insertAll(posts)
    }
}
