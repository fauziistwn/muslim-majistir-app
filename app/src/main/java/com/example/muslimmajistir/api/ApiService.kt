package com.example.muslimmajistir.api

import com.example.muslimmajistir.data.model.*
import com.example.muslimmajistir.model.*
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    @GET("calendar/{year}/{month}")
    fun getCalendarByCoordinates(
        @Path("year") year: Int,
        @Path("month") month: Int,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int = 20
    ): Call<AladhanCalendarResponse>

    @GET("timings/{date}")
    fun getTimingsByCoordinates(
        @Path("date") dateStr: String,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int = 20
    ): Call<AladhanTimingsResponse>
}