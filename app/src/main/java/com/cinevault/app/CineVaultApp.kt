package com.cinevault.app

import android.app.Application
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import com.cinevault.app.data.repo.LibraryRepository

class CineVaultApp : Application() {
    lateinit var repository: LibraryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = LibraryRepository.get(this)
        // Coil: allow decoding a frame from local video files as poster fallback thumbnails
        val loader = ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
        coil.Coil.setImageLoader(loader)
    }
}
