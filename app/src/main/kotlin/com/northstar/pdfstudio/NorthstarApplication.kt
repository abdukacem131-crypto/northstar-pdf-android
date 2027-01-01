package com.northstar.pdfstudio

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import com.northstar.pdfstudio.di.AppContainer

class NorthstarApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /**
     * ImageDecoder handles animated GIFs on API 28+, which is below our minSdk of 29.
     * Crossfade is off so inserted GIFs start animating without a fade delay.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(ImageDecoderDecoder.Factory()) }
        .crossfade(false)
        .build()
}
