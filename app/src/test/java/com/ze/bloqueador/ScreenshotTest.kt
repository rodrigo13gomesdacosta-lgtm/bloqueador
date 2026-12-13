package com.ze.bloqueador

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Gera imagens das telas (docs/screenshots). Só roda se passarem -Dscreenshots.dir=...
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w390dp-h844dp-xhdpi")
class ScreenshotTest {
    private val dir = System.getProperty("screenshots.dir")?.let { File(it) }
    private val app get() = RuntimeEnvironment.getApplication()

    private fun protect() {
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_CALL_SCREENING)
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
    }

    private fun shot(a: Activity, name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val v: View = a.window.decorView
        a.window.decorView.findViewWithTag<View>("tab_0")?.rootView // garante a árvore
        v.measure(View.MeasureSpec.makeMeasureSpec(v.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(v.height, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, v.width, v.height)
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        dir!!.mkdirs()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun telas() {
        assumeTrue(dir != null)
        // 1. primeira vez
        Robolectric.buildActivity(MainActivity::class.java).setup().get().also { shot(it, "1-primeira-vez") }

        // 2. protegido, com histórico e liberação ativa
        protect()
        val store = Store(app)
        seedLog(store, System.currentTimeMillis())
        store.addWhitelist("11 98765-4321"); store.addPrefix("4003")
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shot(a, "2-inicio")
        a.window.decorView.findViewWithTag<View>("release_60").performClick()
        shot(a, "3-liberado")
        a.window.decorView.findViewWithTag<View>("tab_1").performClick()
        shot(a, "4-historico")
        a.window.decorView.findViewWithTag<View>("tab_2").performClick()
        shot(a, "5-regras")
    }

    @Test @Config(qualifiers = "w390dp-h844dp-night-xhdpi") fun telasEscuro() {
        assumeTrue(dir != null)
        protect()
        seedLog(Store(app), System.currentTimeMillis())
        Robolectric.buildActivity(MainActivity::class.java).setup().get().also { shot(it, "6-inicio-escuro") }
    }
}
