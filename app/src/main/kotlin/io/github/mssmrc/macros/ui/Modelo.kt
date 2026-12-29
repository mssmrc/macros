package io.github.mssmrc.macros.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.MacrosApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Cria o ViewModel de uma tela com acesso as dependencias: `modelo { HojeModelo(it) }`. */
@Composable
inline fun <reified M : ViewModel> modelo(crossinline criar: (Dependencias, SavedStateHandle) -> M): M = viewModel(
    factory = viewModelFactory {
        initializer { criar((this[APPLICATION_KEY] as MacrosApp).dependencias, createSavedStateHandle()) }
    },
)

/** Transforma um fluxo de dados em estado de tela; para de observar 5 s depois de sair dela. */
fun <T> Flow<T>.comoEstado(dono: ViewModel, inicial: T): StateFlow<T> =
    stateIn(dono.viewModelScope, SharingStarted.WhileSubscribed(5_000), inicial)
