package io.github.aayushvaishnav.lowkey.core.gesture

import kotlinx.serialization.Serializable

@Serializable
enum class GestureDirection(val label: String) {
    UP("Up"),
    DOWN("Down"),
    LEFT("Left"),
    RIGHT("Right"),
}

@Serializable
enum class GestureAction(val displayName: String) {
    NONE("None"),
    UNDO("Undo"),
    REDO("Redo"),
    SELECT_ALL("Select All"),
    COPY("Copy"),
    CUT("Cut"),
    PASTE("Paste"),
    START_VOICE("Start Voice Input"),
    OPEN_CLIPBOARD("Open Clipboard"),
    DELETE_WORD("Delete Word"),
    CURSOR_START("Cursor to Start"),
    CURSOR_END("Cursor to End"),
    SWITCH_LAYOUT("Switch Layout"),
    TOGGLE_INCOGNITO("Toggle Incognito"),
}

@Serializable
data class DirectionalGestureMap(
    val up: GestureAction = GestureAction.NONE,
    val down: GestureAction = GestureAction.NONE,
    val left: GestureAction = GestureAction.NONE,
    val right: GestureAction = GestureAction.NONE,
) {
    fun actionFor(direction: GestureDirection): GestureAction = when (direction) {
        GestureDirection.UP -> up
        GestureDirection.DOWN -> down
        GestureDirection.LEFT -> left
        GestureDirection.RIGHT -> right
    }

    fun withDirection(direction: GestureDirection, action: GestureAction): DirectionalGestureMap =
        when (direction) {
            GestureDirection.UP -> copy(up = action)
            GestureDirection.DOWN -> copy(down = action)
            GestureDirection.LEFT -> copy(left = action)
            GestureDirection.RIGHT -> copy(right = action)
        }
}

@Serializable
data class GestureConfig(
    val twoFingerEnabled: Boolean = true,
    val twoFinger: DirectionalGestureMap = DirectionalGestureMap(
        up = GestureAction.NONE,
        down = GestureAction.NONE,
        left = GestureAction.UNDO,
        right = GestureAction.REDO,
    ),
    val threeFingerEnabled: Boolean = false,
    val threeFinger: DirectionalGestureMap = DirectionalGestureMap(
        up = GestureAction.START_VOICE,
        down = GestureAction.OPEN_CLIPBOARD,
        left = GestureAction.CUT,
        right = GestureAction.PASTE,
    ),
) {
    fun resolveAction(fingerCount: Int, direction: GestureDirection): GestureAction = when (fingerCount) {
        2 -> if (twoFingerEnabled) twoFinger.actionFor(direction) else GestureAction.NONE
        3 -> if (threeFingerEnabled) threeFinger.actionFor(direction) else GestureAction.NONE
        else -> GestureAction.NONE
    }
}
