package dev.marzahn.money_cat.walk

import android.content.Intent
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val APP = "dev.marzahn.money_cat"
private const val STEP_TIMEOUT_MILLIS = 20_000L

@RunWith(AndroidJUnit4::class)
class MoneyCatWalk {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val device = UiDevice.getInstance(instrumentation)

  @Test
  fun usesTheAppOnDemoData() {
    openApp()
    find(text("£1,840.25"))
    scrollForecast()

    openTab("Transactions", showing = "TESCO STORES")
    openTab("Contracts", showing = "Out each month")
    openTab("Budgets", showing = "No budgets yet")
    addBudget(category = "Groceries", pounds = "250")
    find(text("£250.00 budget"))

    find(text("Forecast")).click()
    openSettings()
    reconnectWithoutBank()
  }

  private fun openApp() {
    val context = instrumentation.context
    val launch = checkNotNull(context.packageManager.getLaunchIntentForPackage(APP))
    context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  private fun scrollForecast() {
    find(By.pkg(APP).scrollable(true)).scroll(Direction.DOWN, 1f)
    assertTrue("The forecast did not scroll", device.wait(Until.gone(text("Balance now")), STEP_TIMEOUT_MILLIS))
  }

  private fun openTab(name: String, showing: String) {
    find(text(name)).click()
    find(text(showing))
  }

  private fun addBudget(category: String, pounds: String) {
    find(text("Add a budget")).click()
    find(text("Category")).click()
    find(text(category)).click()
    find(By.pkg(APP).clazz("android.widget.EditText").hasChild(By.text("Per month"))).text = pounds
    find(By.pkg(APP).enabled(true).clickable(true).hasChild(By.text("Save"))).click()
  }

  private fun openSettings() {
    find(By.pkg(APP).desc("Settings")).click()
    find(text("Classic Account (demo)"))
  }

  private fun reconnectWithoutBank() {
    find(text("Reconnect")).click()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) allowNotifications()
    find(By.pkg(APP).textStartsWith("Connection failed"))
  }

  private fun allowNotifications() {
    find(By.res("com.android.permissioncontroller", "permission_allow_button")).click()
  }

  private fun text(value: String): BySelector = By.pkg(APP).text(value)

  private fun find(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), STEP_TIMEOUT_MILLIS)) { "Never showed: $selector" }
}
