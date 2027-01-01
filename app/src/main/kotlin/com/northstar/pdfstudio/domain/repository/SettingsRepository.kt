package com.northstar.pdfstudio.domain.repository

import com.northstar.pdfstudio.core.model.AppSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    /** Applies [transform] to the current settings and persists the result atomically. */
    suspend fun update(transform: (AppSettings) -> AppSettings)

    suspend fun reset()
}
