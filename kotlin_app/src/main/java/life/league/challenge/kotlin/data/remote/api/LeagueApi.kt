package life.league.challenge.kotlin.data.remote.api

import android.util.Base64
import life.league.challenge.kotlin.data.remote.dto.AccountDto
import life.league.challenge.kotlin.data.remote.dto.PostDto
import life.league.challenge.kotlin.data.remote.dto.UserDto
import retrofit2.http.GET
import retrofit2.http.Header

interface LeagueApi {

    @GET("login")
    suspend fun login(@Header("Authorization") credentials: String): AccountDto

    @GET("posts")
    suspend fun getPosts(@Header("x-access-token") apiKey: String): List<PostDto>

    @GET("users")
    suspend fun getUsers(@Header("x-access-token") apiKey: String): List<UserDto>
}

fun buildBasicAuthHeader(username: String, password: String): String =
    "Basic " + Base64.encodeToString("$username:$password".toByteArray(), Base64.NO_WRAP)
