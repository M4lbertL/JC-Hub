package com.jc.hub
internal object HelperButtons {
 val ids=listOf("play","up","down","jump","minus","plus","behavior","settings","home","collapse","close")
 fun group(id:String)=when(id){"up","down"->"arrows";"minus","plus"->"speed";else->id}
 fun icon(id:String)=when(id){"play"->0;"up"->2;"down"->3;"minus"->4;"plus"->5;"behavior"->6;"settings"->7;"home"->8;"collapse"->9;"close"->10;else->12}
 fun label(id:String)=when(id){"play"->"Play and tuck helper";"up"->"Scroll up";"down"->"Scroll down";"jump"->"Page step";"minus"->"Decrease speed";"plus"->"Increase speed";"behavior"->"Switch scrolling behavior";"settings"->"Helper settings";"home"->"Return to JC Hub";"collapse"->"Collapse while paused";else->"Close helper"}
}
