package com.codeancy.androidlearn

import android.app.ComponentCaller
import android.content.Intent
import android.os.Bundle
import android.os.PersistableBundle
import android.util.Log
import androidx.activity.ComponentActivity

open class BaseActivity : ComponentActivity() {

    private fun log(message: String) {
        Log.d(
            "ACTIVITY_LIFECYCLE",
            "${this::class.simpleName}@${Integer.toHexString(hashCode())} [task=$taskId] $message"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?, persistentState: PersistableBundle?) {
        log("onCreate (savedInstanceState=$savedInstanceState, persistentState=$persistentState)")
        super.onCreate(savedInstanceState, persistentState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        log("onCreate (savedInstanceState=$savedInstanceState)")
        super.onCreate(savedInstanceState)
    }

    override fun onStart() {
        log("onStart")
        super.onStart()
    }

    override fun onResume() {
        log("onResume")
        super.onResume()
    }

    override fun onPause() {
        log("onPause")
        super.onPause()
    }

    override fun onStop() {
        log("onStop")
        super.onStop()
    }

    override fun onRestart() {
        log("onRestart")
        super.onRestart()
    }

    override fun onDestroy() {
        log("onDestroy")
        super.onDestroy()
    }

    override fun onDetachedFromWindow() {
        log("onDetachedFromWindow")
        super.onDetachedFromWindow()
    }

    override fun onPostCreate(savedInstanceState: Bundle?, persistentState: PersistableBundle?) {
        log("onPostCreate (savedInstanceState=$savedInstanceState, persistentState=$persistentState)")
        super.onPostCreate(savedInstanceState, persistentState)
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        log("onPostCreate (savedInstanceState=$savedInstanceState)")
        super.onPostCreate(savedInstanceState)
    }

    override fun onPostResume() {
        log("onPostResume")
        super.onPostResume()
    }

    override fun onSaveInstanceState(outState: Bundle, outPersistentState: PersistableBundle) {
        log("onSaveInstanceState (persistable)")
        super.onSaveInstanceState(outState, outPersistentState)
    }

    override fun onRestoreInstanceState(
        savedInstanceState: Bundle?,
        persistentState: PersistableBundle?
    ) {
        log("onRestoreInstanceState (persistable)")
        super.onRestoreInstanceState(savedInstanceState, persistentState)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        log("onRestoreInstanceState")
        super.onRestoreInstanceState(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        log("onSaveInstanceState")
        super.onSaveInstanceState(outState)
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        log("onTopResumedActivityChanged($isTopResumedActivity)")
        super.onTopResumedActivityChanged(isTopResumedActivity)
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
        caller: ComponentCaller
    ) {
        log("onActivityResult")
        super.onActivityResult(requestCode, resultCode, data, caller)
    }

    override fun onActivityReenter(resultCode: Int, data: Intent?) {
        log("onActivityReenter")
        super.onActivityReenter(resultCode, data)
    }

    override fun onNewIntent(intent: Intent) {
        log("onNewIntent(intent=$intent)")
        super.onNewIntent(intent)
    }

    override fun onNewIntent(intent: Intent, caller: ComponentCaller) {
        log("onNewIntent(intent=$intent,caller=$caller)")
        super.onNewIntent(intent, caller)
    }
}
