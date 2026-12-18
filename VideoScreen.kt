package com.example.autoiptv.car

import android.graphics.Color
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.Speed
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.autoiptv.Channel
import com.example.autoiptv.PlayerHolder

/**
 * Muestra el vídeo sobre la superficie que Android Auto cede a las apps tipo "navegación".
 * No es una vía oficial para vídeo: solo funciona con "Orígenes desconocidos" activado.
 * Se bloquea (pantalla negra + pausa) si el coche informa de que se está moviendo.
 */
class VideoScreen(ctx: CarContext, private val channel: Channel) : Screen(ctx) {

    private var surface: Surface? = null
    private var moving = false
    private var speedListenerActive = false

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(container: SurfaceContainer) {
            surface = container.surface
            applyState()
        }

        override fun onSurfaceDestroyed(container: SurfaceContainer) {
            PlayerHolder.get(carContext).clearVideoSurface()
            surface = null
        }
    }

    private val speedListener = OnCarDataAvailableListener<Speed> { speed ->
        val v = speed.rawSpeedMetersPerSecond
        if (v.status == CarValue.STATUS_SUCCESS) {
            val nowMoving = (v.value ?: 0f) > 1.5f // ~5 km/h
            if (nowMoving != moving) {
                moving = nowMoving
                if (moving) {
                    CarToast.makeText(carContext, "Vehículo en movimiento: vídeo bloqueado", CarToast.LENGTH_LONG).show()
                }
                applyState()
            }
        }
    }

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)
                startSpeedMonitor()
                PlayerHolder.play(carContext, channel)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                stopSpeedMonitor()
                runCatching { carContext.getCarService(AppManager::class.java).setSurfaceCallback(null) }
                val p = PlayerHolder.get(carContext)
                p.clearVideoSurface()
                p.stop()
            }
        })
    }

    private fun startSpeedMonitor() {
        runCatching {
            carContext.requestPermissions(listOf("com.google.android.gms.permission.CAR_SPEED")) { granted, _ ->
                if (granted.isNotEmpty()) registerSpeed()
            }
        }
    }

    private fun registerSpeed() {
        runCatching {
            val info = carContext.getCarService(CarHardwareManager::class.java).carInfo
            info.addSpeedListener(ContextCompat.getMainExecutor(carContext), speedListener)
            speedListenerActive = true
        }
    }

    private fun stopSpeedMonitor() {
        if (!speedListenerActive) return
        runCatching {
            carContext.getCarService(CarHardwareManager::class.java).carInfo.removeSpeedListener(speedListener)
        }
        speedListenerActive = false
    }

    private fun applyState() {
        val player = PlayerHolder.get(carContext)
        val s = surface
        if (moving) {
            player.pause()
            player.clearVideoSurface()
            if (s != null) runCatching {
                val c = s.lockCanvas(null)
                c.drawColor(Color.BLACK)
                s.unlockCanvasAndPost(c)
            }
        } else if (s != null) {
            player.setVideoSurface(s)
            player.play()
        }
    }

    override fun onGetTemplate(): Template =
        NavigationTemplate.Builder()
            .setActionStrip(ActionStrip.Builder().addAction(Action.BACK).build())
            .build()
}
