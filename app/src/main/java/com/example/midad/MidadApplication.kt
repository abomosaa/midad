package com.example.midad

import android.app.Application
import androidx.room.Room
import com.example.midad.data.MidadDatabase
import com.example.midad.data.SettingsStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class MidadApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MidadApplication)
            modules(module {
                single { Room.databaseBuilder(get(), MidadDatabase::class.java, "midad.db").build() }
                single { get<MidadDatabase>().dao() }
                single { SettingsStore(get()) }
            })
        }
    }
}
