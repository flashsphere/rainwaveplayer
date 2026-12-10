package com.flashsphere.rainwaveplayer.internal.di

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ProcessLifecycleOwner
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.cachecontrol.CacheControlCacheStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.svg.SvgDecoder
import com.flashsphere.rainwaveplayer.BuildConfig
import com.flashsphere.rainwaveplayer.coroutine.coroutineExceptionHandler
import com.flashsphere.rainwaveplayer.model.stationInfo.InfoErrorResponse
import com.flashsphere.rainwaveplayer.network.AnyNetworkManager
import com.flashsphere.rainwaveplayer.network.NetworkManager
import com.flashsphere.rainwaveplayer.network.NoOpNetworkManager
import com.flashsphere.rainwaveplayer.okhttp.AuthenticatedUserInterceptor
import com.flashsphere.rainwaveplayer.okhttp.CustomHttpLoggingInterceptor
import com.flashsphere.rainwaveplayer.okhttp.RequestHeadersInterceptor
import com.flashsphere.rainwaveplayer.repository.RainwaveService
import com.flashsphere.rainwaveplayer.ui.UiEventDelegate
import com.flashsphere.rainwaveplayer.util.CoroutineDispatchers
import com.flashsphere.rainwaveplayer.util.PreferencesKeys
import com.flashsphere.rainwaveplayer.util.getBlocking
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import jakarta.inject.Named
import jakarta.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

@Module
@InstallIn(SingletonComponent::class)
object ApplicationModule {

    @Provides
    @Singleton
    fun provideApplicationContext(application: Application): Context {
        return application
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit {
        val builder = Retrofit.Builder()
            .baseUrl(RainwaveService.API_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideJson() = Json {
        coerceInputValues = true
        ignoreUnknownKeys = true
        @OptIn(ExperimentalSerializationApi::class)
        exceptionsWithDebugInfo = true
    }

    @Provides
    @Singleton
    fun provideRainwaveService(retrofit: Retrofit): RainwaveService {
        return retrofit.create(RainwaveService::class.java)
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        connectionPool: ConnectionPool,
        authenticatedUserInterceptor: AuthenticatedUserInterceptor,
        requestHeadersInterceptor: RequestHeadersInterceptor,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .retryOnConnectionFailure(true)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(authenticatedUserInterceptor)
            .addInterceptor(requestHeadersInterceptor)
            .connectionPool(connectionPool)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(CustomHttpLoggingInterceptor())
                }
            }

        return builder.build()
    }

    @Provides
    @Singleton
    fun provideConnectionPool(): ConnectionPool {
        return ConnectionPool()
    }

    @Provides
    @Singleton
    @Named("info_error_response_converter")
    fun provideInfoErrorResponseConverter(retrofit: Retrofit): Converter<ResponseBody, InfoErrorResponse> {
        return retrofit.responseBodyConverter(InfoErrorResponse::class.java, emptyArray())
    }

    @Provides
    @Singleton
    fun provideAppCoroutineDispatchers(): CoroutineDispatchers {
        return CoroutineDispatchers(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + coroutineExceptionHandler),
            compute = Dispatchers.Default,
            io = Dispatchers.IO,
            main = Dispatchers.Main.immediate,
        )
    }

    @Provides
    @Singleton
    fun provideUiEventDelegate(dispatchers: CoroutineDispatchers): UiEventDelegate {
        return UiEventDelegate(dispatchers.scope)
    }

    @Provides
    @Singleton
    fun provideNetworkManager(
        context: Context,
        coroutineDispatchers: CoroutineDispatchers,
        dataStore: DataStore<Preferences>,
        connectionPool: ConnectionPool,
    ): NetworkManager {
        val useAnyNetwork = dataStore.getBlocking(PreferencesKeys.USE_ANY_NETWORK)
        return when {
            (useAnyNetwork) -> AnyNetworkManager(context, connectionPool)
            else -> NoOpNetworkManager(context, coroutineDispatchers, connectionPool)
        }.apply {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    @Provides
    @Singleton
    fun provideImageLoader(
        context: Context,
        okHttpClient: OkHttpClient,
    ): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(
                    callFactory = { okHttpClient },
                    cacheStrategy = { CacheControlCacheStrategy() })
                )
                add(SvgDecoder.Factory())
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maximumMaxSizeBytes(52428800).build()
            }
            .build()
    }
}
