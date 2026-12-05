package com.filipfrlic.alias

import android.app.Application
import com.filipfrlic.alias.di.AppContainer

class AliasApp : Application() {
    /** The single dependency graph for the process; see [AppContainer]. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
