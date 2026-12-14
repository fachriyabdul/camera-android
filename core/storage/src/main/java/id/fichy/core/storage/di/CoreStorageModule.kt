package id.fichy.core.storage.di

import id.fichy.core.storage.file.AndroidFileStorage
import id.fichy.core.storage.file.FileStorage
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val coreStorageModule = module {
    single<FileStorage> { AndroidFileStorage(androidContext()) }
}
