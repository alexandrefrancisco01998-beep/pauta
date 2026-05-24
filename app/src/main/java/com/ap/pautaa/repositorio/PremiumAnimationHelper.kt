// PremiumAnimationHelper.kt
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import kotlin.random.Random

object PremiumAnimationHelper {

    fun startStarBreathingAnimation(view: View) {
        val scaleX = ObjectAnimator.ofFloat(view, "scaleX", 1.0f, 1.1f)
        val scaleY = ObjectAnimator.ofFloat(view, "scaleY", 1.0f, 1.1f)
        val alpha = ObjectAnimator.ofFloat(view, "alpha", 0.7f, 1.0f)

        // Configurar repeat para cada animator individualmente
        listOf(scaleX, scaleY, alpha).forEach { animator ->
            animator.repeatMode = ValueAnimator.REVERSE
            animator.repeatCount = ValueAnimator.INFINITE
        }

        val animatorSet = AnimatorSet().apply {
            playTogether(scaleX, scaleY, alpha)
            duration = 2000
            interpolator = AccelerateDecelerateInterpolator()

            // Adiciona delay aleatório para cada estrela
            startDelay = Random.nextLong(0, 1000)
        }

        animatorSet.start()
    }

    fun startProBadgePulse(view: View) {
        val scaleX = ObjectAnimator.ofFloat(view, "scaleX", 1.0f, 1.05f)
        val scaleY = ObjectAnimator.ofFloat(view, "scaleY", 1.0f, 1.05f)

        // Configurar repeat para cada animator individualmente
        listOf(scaleX, scaleY).forEach { animator ->
            animator.repeatMode = ValueAnimator.REVERSE
            animator.repeatCount = ValueAnimator.INFINITE
        }

        val animatorSet = AnimatorSet().apply {
            playTogether(scaleX, scaleY)
            duration = 1500
            interpolator = AccelerateDecelerateInterpolator()
        }

        animatorSet.start()
    }

    fun startShimmerEffect(view: View) {
        val shimmer = ObjectAnimator.ofFloat(view, "alpha", 0.5f, 1.0f, 0.5f).apply {
            duration = 1800
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = AccelerateDecelerateInterpolator()
        }
        shimmer.start()
    }
}
