package com.rootlocalghost.rook

import android.app.Application
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.rootlocalghost.rook.data.SettingsRepository
import com.rootlocalghost.rook.engine.DeviceCapabilities
import com.rootlocalghost.rook.engine.DeviceCapabilitiesProvider
import com.rootlocalghost.rook.engine.EngineBinaryLocator
import com.rootlocalghost.rook.engine.ThermalBatteryMonitor
import com.rootlocalghost.rook.engine.UciEngineRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RookApplication : Application() {
    companion object {
        private const val TAG = "RookApplication"
    }


    lateinit var deviceCapabilities: DeviceCapabilities
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var binaryLocator: EngineBinaryLocator
        private set

    lateinit var thermalBatteryMonitor: ThermalBatteryMonitor
        private set

    lateinit var engineRunner: UciEngineRunner
        private set

    private val appExceptionHandler = CoroutineExceptionHandler { _, error ->
        Log.e(TAG, "Uncaught background engine failure", error)
    }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + appExceptionHandler)

    override fun onCreate() {
        super.onCreate()
        deviceCapabilities = DeviceCapabilitiesProvider.inspect(this)
        settingsRepository = SettingsRepository(this, deviceCapabilities)
        binaryLocator = EngineBinaryLocator(this)
        thermalBatteryMonitor = ThermalBatteryMonitor(this)
        engineRunner = UciEngineRunner(this, binaryLocator)

        thermalBatteryMonitor.start()

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                // Stop engine search and release subprocess when app goes to background
                appScope.launch {
                    try {
                        engineRunner.shutdown()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.e(TAG, "Failed to shut down Stockfish in background", error)
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                thermalBatteryMonitor.stop()
                engineRunner.destroyAll()
            }
        })
    }
}
