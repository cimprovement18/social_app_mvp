package life.league.challenge.kotlin.domain.model

data class Post(val id: Int, val userId: Int, val title: String, val body: String, val author: Author)

data class Author(val id: Int, val fullName: String, val username: String, val avatarUrl: String)
