package com.pico.theelectricfactory.vibelab.content

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What the user is looking at: which system is open, which part is up close, what has been explored.
 *
 * One process-wide instance, shared by the panels and by [PartMotionSystem], which moves the parts
 * every frame. The panels write it; the ECS system only reads it, so no 3D update ever goes through
 * recomposition.
 *
 * Main thread only, like the ECS APIs that read it.
 */
internal object BreakdownState {
    /** True once the intro has exploded the whole bike; every part then rests in its layer. */
    var isExploded: Boolean by mutableStateOf(false)
        private set

    /** The system whose parts are lifted into layers; at most one at a time. */
    var openSystem: MotorcycleSystem? by mutableStateOf(null)
        private set

    /** The part floating in front of the user, or null when every part is in the bike. */
    var focusedPart: MotorcyclePart? by mutableStateOf(null)
        private set

    /** The latest quiz answer by part node name. */
    val quizAnswers = mutableStateMapOf<String, Int>()

    /** Node names of the parts the user has brought up close. */
    private val explored = mutableStateMapOf<String, Unit>()

    val exploredCount: Int
        get() = explored.size

    fun isExplored(part: MotorcyclePart): Boolean = part.nodeName in explored

    /**
     * True once every part has been brought up close and none is out any more: the exploration is
     * over. Picking a part again shows its info again; putting it back shows the ending again. The
     * instructions, if reopened, take its place while they show.
     */
    val isComplete: Boolean
        get() = explored.size == MOTORCYCLE_PARTS.size && focusedPart == null && onboardingStep == null

    /**
     * The instructions' step on screen, or null when they are not showing. They open on their own the
     * first time the app runs, and again from the settings; while they show, the bike waits assembled.
     */
    var onboardingStep: Int? by mutableStateOf(if (AppSettings.onboardingSeen) null else 0)
        private set

    val isOnboarding: Boolean
        get() = onboardingStep != null

    /** Opens the instructions from the start, over the whole bike put together. */
    fun startOnboarding() {
        assemble()
        onboardingStep = 0
    }

    /** Moves to the next of [steps] steps, or closes the instructions after the last. */
    fun nextOnboardingStep(steps: Int) {
        val step = onboardingStep ?: return
        if (step + 1 < steps) onboardingStep = step + 1 else finishOnboarding()
    }

    /** Closes the instructions, whether finished or skipped; they no longer open on their own. */
    fun finishOnboarding() {
        onboardingStep = null
        AppSettings.markOnboardingSeen()
    }

    fun explode() {
        if (isExploded) return
        isExploded = true
        SoundPlayer.play(Sfx.EXPLODE)
    }

    /** The whole bike, put together: every part goes back in, the part up close too. */
    fun assemble() {
        isExploded = false
        openSystem = null
        focusedPart = null
    }

    /** Opening a system closes the previous one, and sends back a part that is not in it. */
    fun toggleSystem(system: MotorcycleSystem) {
        openSystem = if (openSystem == system) null else system
        if (focusedPart?.system != openSystem) focusedPart = null
    }

    /**
     * Brings a part up close. Any part already there goes back on its own. Only the exploded bike gives
     * up its parts one by one; assembled, it is a single whole (see [pick]).
     */
    fun focus(part: MotorcyclePart) {
        if (!isExploded) return
        openSystem = part.system
        focusedPart = part
        explored[part.nodeName] = Unit
        SoundPlayer.play(Sfx.SELECT)
    }

    /** A part chosen from the list: the bike explodes first if it was assembled, then the part comes up. */
    fun pick(part: MotorcyclePart) {
        explode()
        focus(part)
    }

    /** The user let go of the part in its snap zone; it flies back into the bike. */
    fun sendBack() {
        focusedPart = null
        SoundPlayer.play(Sfx.SNAP)
    }

    /**
     * Counts the runs of the experience; it goes up on every [restart], so the intro, which is keyed
     * on it, plays again.
     */
    var run: Int by mutableStateOf(0)
        private set

    /**
     * Starts the experience over: every part goes back into the assembled bike, which turns back to
     * face the user at its starting size, progress and quiz answers are cleared, and the intro plays
     * again — the bike holds assembled, then explodes.
     */
    fun restart() {
        assemble()
        BikeView.reset()
        explored.clear()
        quizAnswers.clear()
        run++
    }

    /** A wrong answer can be replaced by another try; the right one locks the quiz. */
    fun answerQuiz(part: MotorcyclePart, option: Int) {
        val correct = part.content?.quizAnswer ?: return
        if (quizAnswers[part.nodeName] == correct) return
        quizAnswers[part.nodeName] = option
        SoundPlayer.play(if (option == correct) Sfx.CORRECT else Sfx.INCORRECT)
    }
}
