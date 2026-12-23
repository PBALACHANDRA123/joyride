package inc.`fun`.joyride

import android.app.*
import android.content.*
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView

/** Only Android can dismiss a secure keyguard. Never render app data over it. */
class UnlockActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setContentView(TextView(this).apply {
            text = "Hey Bro · Unlock with Android"
            gravity = Gravity.CENTER
        })
        getSystemService(NotificationManager::class.java)!!.cancel(804)
        window.decorView.post {
            if (isFinishing || isDestroyed) return@post
            val keyguard = getSystemService(KeyguardManager::class.java)!!
            if (!keyguard.isKeyguardLocked) return@post finish()
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = finish()
                override fun onDismissCancelled() = finish()
                override fun onDismissError() = finish()
            })
        }
        window.decorView.postDelayed({ if (!isDestroyed) finish() }, 30000)
    }
}
