package com.example.timxxaka

import android.view.View
import android.view.animation.DecelerateInterpolator

object NexusAnimations {

    private val interpolator = DecelerateInterpolator(1.6f)

    fun appear(
        view: View,
        delay: Long = 0L,
        distanceDp: Float = 12f,
        duration: Long = 260L
    ) {
        view.animate().cancel()

        val distance = distanceDp *
            view.resources.displayMetrics.density

        view.alpha = 0f
        view.translationY = distance

        view.post {
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(duration)
                .setInterpolator(interpolator)
                .withEndAction {
                    view.alpha = 1f
                    view.translationY = 0f
                }
                .start()
        }
    }

    fun press(view: View) {
        view.animate().cancel()

        view.scaleX = 1f
        view.scaleY = 1f

        view.animate()
            .scaleX(0.97f)
            .scaleY(0.97f)
            .setDuration(80L)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120L)
                    .setInterpolator(interpolator)
                    .start()
            }
            .start()
    }
}
