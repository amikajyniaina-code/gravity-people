package com.gravitypeople

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ActivityScenario
import com.gravitypeople.android.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Test instrumenté minimal : l'activité démarre, atteint RESUMED et peut se mettre en pause sans planter. */
@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @Test fun launchesAndSurvivesLifecycle() {
        ActivityScenario.launch(MainActivity::class.java).use { sc ->
            sc.onActivity { assertTrue(!it.isFinishing) }
            Thread.sleep(1500) // laisse tourner quelques images
            sc.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
            sc.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        }
    }
}
