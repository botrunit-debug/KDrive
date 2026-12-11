package com.khcloudfile.kdrive.ui.activities

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.ActivityOptionsCompat
import com.khcloudfile.kdrive.R

object ActivityTransitionHelper {
    fun startWithSlideTransition(context: Context, intent: Intent) {
        val options = ActivityOptionsCompat.makeCustomAnimation(
            context,
            R.anim.slide_in_right,
            R.anim.slide_out_left
        )
        context.startActivity(intent, options.toBundle())
    }

    @Suppress("DEPRECATION")
    fun applyCloseTransition(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                R.anim.slide_in_left,
                R.anim.slide_out_right
            )
        } else {
            activity.overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
        }
    }
}
