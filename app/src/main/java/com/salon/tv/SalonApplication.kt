package com.salon.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient

/**
 * Tüm görseller tek bir yükleyiciden geçer:
 * - Wikimedia kimliği belirtilmeyen isteklere görsel vermez (403); bu yüzden açıklayıcı User-Agent
 * - Bellek ve disk önbelleği: daha önce görülen kapak/fotoğraf anında açılır
 */
class SalonApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient {
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
                }
                .build()
        }
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.30).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("gorseller")).maxSizeBytes(200L * 1024 * 1024).build() }
        .respectCacheHeaders(false) // kapak ve fotoğraflar değişmez; her seferinde sunucuya sorma
        .build()

    companion object {
        const val USER_AGENT = "SalonTV/1.0 (open-source Android TV launcher)"
    }
}
