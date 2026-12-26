package io.github.skrtk98.btkeyboard

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager

/** 画面とサービスが同じ接続を共有できるよう、[HidDevice] をプロセスに1つだけ持つ。 */
class App : Application() {
    val adapter: BluetoothAdapter by lazy { getSystemService(BluetoothManager::class.java).adapter }
    val preferences by lazy { Preferences(this) }
    val hid by lazy {
        HidDevice(this, adapter, { preferences.autoReconnect }) { preferences.selectPc(it.address, it.displayName()) }
    }
}
