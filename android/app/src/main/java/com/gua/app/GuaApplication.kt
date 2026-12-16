package com.gua.app

import android.app.Application
import com.gua.app.config.CloudConfig
import com.gua.app.core.media.OssUploader
import com.gua.app.core.storage.GuaDatabase
import com.gua.app.core.storage.UserPrefsRepository

class GuaApplication : Application() {
    val cloudConfig: CloudConfig by lazy { CloudConfig() }
    val database: GuaDatabase by lazy { GuaDatabase.create(this) }
    val userPrefs: UserPrefsRepository by lazy { UserPrefsRepository(this) }
    val ossUploader: OssUploader by lazy { OssUploader(cloudConfig) }
}
