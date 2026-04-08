package life.league.challenge.kotlin.data.remote.dto

import com.google.gson.annotations.SerializedName
import life.league.challenge.kotlin.util.Constants

data class AccountDto(@SerializedName("api_key") val apiKey: String? = null)

data class PostDto(val id: Int, val userId: Int, val title: String, val body: String)

data class UserDto(
    val id: Int,
    val name: String,
    val username: String,
    val email: String,
    val avatar: String = "",
)
