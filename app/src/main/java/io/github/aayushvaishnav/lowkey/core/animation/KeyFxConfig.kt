package io.github.aayushvaishnav.lowkey.core.animation

import kotlinx.serialization.Serializable

@Serializable
enum class KeyPressEffect(val displayName: String, val description: String) {
    NONE("None", "Clean instant key highlight without animations"),
    SCALE_BOUNCE("Scale Bounce", "Elastic spring squeeze and rebound on each tap"),
    RIPPLE_WAVE("Ripple Wave", "Expanding circular highlight radiating from the touch point"),
    NEON_GLOW("Neon Edge Glow", "Luminous neon halo around the pressed keycap"),
    PARTICLE_BURST("Particle Burst", "Crisp micro-sparks bursting outward on press"),
    COLOR_CASCADE("Color Wave Cascade", "Chromatic shockwave rippling across neighboring keys"),
    MATRIX_SPARK("Matrix Spark", "Vertical digital rain flashes rising from tapped keys"),
    POPUP_BUBBLE("Pop-Up Magnifier", "Bouncy magnified character bubble above pressed keys"),
}

@Serializable
enum class GestureTrailStyle(val displayName: String) {
    NONE("None"),
    NEON_RIBBON("Neon Ribbon"),
    SPARKLE_DUST("Sparkle Dust"),
    INK_STROKE("Ink Stroke"),
    RAINBOW_GLOW("Rainbow Glow"),
}

@Serializable
enum class PanelTransitionStyle(val displayName: String) {
    SLIDE_UP("Slide Up"),
    CROSSFADE("Crossfade"),
    SPRING_SCALE("Spring Scale"),
    INSTANT("Instant"),
}

@Serializable
enum class VoiceVisualizerStyle(val displayName: String) {
    PULSE_ORB("Pulse Orb"),
    LIQUID_WAVEFORM("Liquid Waveform"),
    EQUALIZER_BARS("Equalizer Bars"),
    PARTICLE_RING("Particle Ring"),
    MINIMAL_LINE("Minimal Line"),
}

@Serializable
data class KeyFxConfig(
    val pressEffect: KeyPressEffect = KeyPressEffect.RIPPLE_WAVE,
    val effectSpeed: Float = 1.0f,
    val effectIntensity: Float = 0.8f,
    val glowRadiusDp: Float = 16f,
    val useThemeAccent: Boolean = true,
    val customEffectColor: Long = 0xFF7AA7FF,
    val rainbowCycle: Boolean = false,
    val showKeyPopup: Boolean = true,
    val gestureTrail: GestureTrailStyle = GestureTrailStyle.NEON_RIBBON,
    val applyTrailToAllGestures: Boolean = true,
    val panelTransition: PanelTransitionStyle = PanelTransitionStyle.SLIDE_UP,
    val voiceVisualizer: VoiceVisualizerStyle = VoiceVisualizerStyle.LIQUID_WAVEFORM,
)
