package com.mobyle.abbay.presentation.standby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

class PlayerStandby {
    private data class Interaction(val count: Int = 0, val isPressed: Boolean = false)

    private val interaction = MutableStateFlow(Interaction())
    private val mutableIsActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = mutableIsActive.asStateFlow()

    var isPlayerShown by mutableStateOf(false)

    fun press(): Boolean {
        interaction.update { Interaction(it.count + 1, isPressed = true) }
        return mutableIsActive.getAndUpdate { false }
    }

    fun release() = interaction.update { Interaction(it.count + 1, isPressed = false) }

    fun restartCountdown() = interaction.update { it.copy(count = it.count + 1) }

    fun leave() {
        mutableIsActive.value = false
        restartCountdown()
    }

    suspend fun enterWhenIdle(idleMs: Long) {
        try {
            interaction.collectLatest { current ->
                if (current.isPressed) return@collectLatest
                delay(idleMs)
                mutableIsActive.value = true
            }
        } finally {
            mutableIsActive.value = false
        }
    }
}
