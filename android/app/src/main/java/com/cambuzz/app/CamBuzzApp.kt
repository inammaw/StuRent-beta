package com.cambuzz.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import com.cambuzz.app.data.NotifyCenter

class CamBuzzApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        NotifyCenter.ensureChannels(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(SvgDecoder.Factory()) }
        .crossfade(true)
        .build()
}
