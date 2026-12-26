package com.mylife.efficiency

import android.app.Application
import com.mylife.efficiency.di.AppContainer

/**
 * 应用入口。持有 [AppContainer]，避免 Activity 重建时丢失应用级状态。
 */
class EfficiencyApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
