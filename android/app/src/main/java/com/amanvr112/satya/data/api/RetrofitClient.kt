package com.amanvr112.satya.data.api

import android.os.Build
import com.amanvr112.satya.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val baseUrl = BuildConfig.API_BASE_URL.ifEmpty {
        // Android Studio emulators expose the host at 10.0.2.2. Physical development
        // devices reach the same host with adb reverse tcp:3000 tcp:3000.
        if (Build.HARDWARE in setOf("ranchu", "goldfish") || Build.MODEL.startsWith("sdk_gphone")) {
            "http://10.0.2.2:3000/"
        } else {
            "http://127.0.0.1:3000/"
        }
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        // Allow the backend's 90-second research budget plus transport time.
        .readTimeout(2, TimeUnit.MINUTES)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(2, TimeUnit.MINUTES)
        .build()

    val api: SatyaApi by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SatyaApi::class.java)
    }
}
