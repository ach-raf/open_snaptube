package com.open.snaptube.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.di.AppContainer

/** Use inside `viewModelFactory { initializer { ... } }` to reach the AppContainer. */
fun CreationExtras.container(): AppContainer = (this[APPLICATION_KEY] as OpensnaptubeApp).container
