package com.jc.hub

import android.content.Context

/** Local navigation counts only. No Android usage-access permission or external app monitoring. */
private object UsageChanges {val revision=androidx.compose.runtime.mutableIntStateOf(0)}
internal class ToolUsage(context:Context) {
 companion object {val tools=listOf("autoscroll","notes","tasks","budget","passwords","authenticator","pdf")}
 private val prefs=context.getSharedPreferences("tool-usage",Context.MODE_PRIVATE)
 fun count(tool:String)=if(tool in tools)prefs.getLong("count_$tool",0L) else 0L
 fun record(tool:String) {
  if(tool !in tools)return
  val nextCount=(count(tool).coerceAtMost(Long.MAX_VALUE-1)+1)
  val nextSequence=prefs.getLong("sequence",0L).coerceAtMost(Long.MAX_VALUE-1)+1
  prefs.edit().putLong("count_$tool",nextCount).putLong("last_$tool",nextSequence).putLong("sequence",nextSequence).apply();UsageChanges.revision.intValue++
 }
 fun reset(){prefs.edit().clear().apply();UsageChanges.revision.intValue++}
 fun ranked():List<String>{UsageChanges.revision.intValue;return tools.sortedWith(compareByDescending<String>{count(it)}.thenByDescending{prefs.getLong("last_$it",0L)})}
}
