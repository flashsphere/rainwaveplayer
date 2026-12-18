package com.flashsphere.rainwaveplayer.ui.modifier.tv

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.flashsphere.rainwaveplayer.ui.composition.LastFocused
import com.flashsphere.rainwaveplayer.ui.composition.LocalLastFocused
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import timber.log.Timber

fun Modifier.saveLastFocused(
    tag: String,
    focusRequester: FocusRequester? = null,
): Modifier {
    val base = if (focusRequester != null) this.focusRequester(focusRequester) else this
    return base then SaveLastFocusedElement(tag)
}

private data class SaveLastFocusedElement(
    val tag: String,
) : ModifierNodeElement<SaveLastFocusedNode>() {

    override fun create() = SaveLastFocusedNode(tag)

    override fun update(node: SaveLastFocusedNode) {
        if (node.tag != tag) {
            node.tag = tag
            node.onTagChanged()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "saveLastFocused"
        properties["tag"] = tag
    }
}

private class SaveLastFocusedNode(
    var tag: String,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode,
    FocusRequesterModifierNode,
    FocusEventModifierNode {

    override val shouldAutoInvalidate: Boolean = false

    private var observationJob: Job? = null
    private var previousFocusState: FocusState? = null
    private var observedLifecycle: Lifecycle? = null
    private var observedLastFocused: MutableState<LastFocused>? = null

    override fun onAttach() {
        updateObservedLocals()
    }

    override fun onDetach() {
        observationJob?.cancel()
        observationJob = null
        observedLifecycle = null
        observedLastFocused = null
        previousFocusState = null
    }

    override fun onObservedReadsChanged() {
        if (isAttached) {
            updateObservedLocals()
        }
    }

    fun onTagChanged() {
        if (isAttached) {
            startObservation()
        }
    }

    private fun updateObservedLocals() {
        lateinit var lifecycle: Lifecycle
        lateinit var lastFocused: MutableState<LastFocused>
        observeReads {
            lifecycle = currentValueOf(LocalLifecycleOwner).lifecycle
            lastFocused = currentValueOf(LocalLastFocused)
        }
        if (lifecycle !== observedLifecycle || lastFocused !== observedLastFocused) {
            observedLifecycle = lifecycle
            observedLastFocused = lastFocused
            startObservation()
        }
    }

    private fun startObservation() {
        observationJob?.cancel()
        val lifecycle = observedLifecycle ?: return
        val lastFocused = observedLastFocused ?: return

        observationJob = coroutineScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                snapshotFlow { lastFocused.value }
                    .filter { it.tag == tag && it.shouldRequestFocus }
                    .collect {
                        if (isAttached) {
                            Timber.d("snapshotFlow -> requesting focus for %s", tag)
                            requestFocus()
                        }
                    }
            }
        }
    }

    override fun onFocusEvent(focusState: FocusState) {
        if (!isAttached || previousFocusState == focusState) return
        previousFocusState = focusState

        if (focusState.hasFocus) {
            Timber.d("onFocusChanged -> %s has focus", tag)
            currentValueOf(LocalLastFocused).value = LastFocused(
                tag = tag,
                shouldRequestFocus = false,
            )
        }
    }
}
