package dev.namdev.charging.car

import android.os.Looper
import androidx.car.app.HandshakeInfo
import androidx.car.app.OnDoneCallback
import androidx.car.app.model.CarText
import androidx.car.app.model.Row
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** A car context as a host of [apiLevel] would set it up. */
fun carContext(apiLevel: Int = 8): TestCarContext {
    ChargingGraph.resetForTests()
    return TestCarContext.createCarContext(RuntimeEnvironment.getApplication()).apply {
        updateHandshakeInfo(HandshakeInfo("dev.namdev.test.host", apiLevel))
    }
}

val TestCarContext.screens: TestScreenManager get() = getCarService(TestScreenManager::class.java)

/** Runs the main looper until [done], giving work on other dispatchers (the snapshot read) time to finish. */
fun idleUntil(timeoutMs: Long = 5_000, done: () -> Boolean) {
    val end = System.currentTimeMillis() + timeoutMs
    while (true) {
        shadowOf(Looper.getMainLooper()).idle()
        if (done()) return
        check(System.currentTimeMillis() < end) { "Timed out" }
        Thread.sleep(10)
    }
}

val CarText?.text: String get() = this?.toCharSequence()?.toString().orEmpty()
val Row.lines: List<String> get() = texts.map { it.text.trim() }

private val ignore = object : OnDoneCallback {}

fun Row.click() {
    onClickDelegate!!.sendClick(ignore)
    shadowOf(Looper.getMainLooper()).idle()
}

fun Row.toggle(checked: Boolean) {
    toggle!!.onCheckedChangeDelegate.sendCheckedChange(checked, ignore)
    shadowOf(Looper.getMainLooper()).idle()
}

fun androidx.car.app.model.Action.click() {
    onClickDelegate!!.sendClick(ignore)
    shadowOf(Looper.getMainLooper()).idle()
}
