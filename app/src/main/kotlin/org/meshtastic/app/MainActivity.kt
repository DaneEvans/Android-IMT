package org.meshtastic.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

// The core resolves its notification tap targets by this hard-coded class name; forward them to the real activity.
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, goneepic.imt.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}

class BubbleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, goneepic.imt.MainActivity::class.java))
        finish()
    }
}
