package com.nova.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nova.core.datastore.LaunchView
import com.nova.core.datastore.UserPreferences
import com.nova.core.datastore.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Holds the preferences the *whole* app is themed by, so `NovaTheme` reacts to the accent
 * palette, reduce-motion and density settings the moment they change (§8.2).
 *
 * `null` means "not loaded yet": the activity keeps the splash up rather than flashing the
 * default palette and then repainting.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences?> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val launchView: StateFlow<LaunchView?> = preferencesRepository.preferences
        .map { it.defaultLaunchView }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
