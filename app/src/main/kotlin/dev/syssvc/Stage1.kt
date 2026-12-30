// Kotlin | dev.syssvc | framework entry — kept so the runtime still registers the module.
// When the framework hands us the game's process we are already in-uid, so the only
// job here is to load the payload. The uid-transition path lives in core.SvcBoot.
package dev.syssvc

import android.util.Log
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage

class Stage1 : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.dts.freefireth") return
        dev.syssvc.core.SvcBoot.loadPayload()
    }
}