package com.alkaidlab.sunshine.ui.i18n

import android.content.Context
import androidx.activity.ComponentActivity

abstract class LanguageAwareActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }
}
