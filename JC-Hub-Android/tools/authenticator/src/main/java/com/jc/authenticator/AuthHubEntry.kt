package com.jc.authenticator

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager

/** Authenticator-specific adaptation of core-ui's protected Hub routing. This tool does not use Compose. */
private const val HUB="com.jc.hub.preview"

private fun hubIntent()=Intent().setComponent(ComponentName(HUB,"com.jc.hub.MainActivity"))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

internal fun ensureHubEntry(activity:Activity):Boolean {
    val trusted=try{
        @Suppress("DEPRECATION")
        activity.packageManager.getPackageInfo(HUB,0)
        activity.packageManager.checkSignatures(activity.packageName,HUB)==PackageManager.SIGNATURE_MATCH
    }catch(e:PackageManager.NameNotFoundException){false}
    if(!trusted){activity.finish();return false}
    if(activity.isTaskRoot){
        runCatching{activity.startActivity(hubIntent().putExtra("plugin_id","authenticator"))}
        activity.finish();return false
    }
    @Suppress("DEPRECATION")
    activity.setTaskDescription(ActivityManager.TaskDescription("JC Hub"))
    return true
}

internal fun returnToHub(activity:Activity){
    activity.startActivity(hubIntent().putExtra("hub_home",true))
    activity.finish()
}
