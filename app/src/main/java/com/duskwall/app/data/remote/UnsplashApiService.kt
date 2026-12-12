package com.duskwall.app.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.Url

interface UnsplashApiService {

    @GET("search/photos")
    suspend fun searchPhotos(
        @Header("Authorization") authorization: String?,
        @Header("Accept-Version") acceptVersion: String = "v1",
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 24,
        @Query("orientation") orientation: String = "portrait"
    ): UnsplashSearchResponse

    @GET
    suspend fun triggerDownloadLocation(
        @Url url: String,
        @Header("Authorization") authorization: String?,
        @Header("Accept-Version") acceptVersion: String = "v1"
    ): Response<Unit>
}
