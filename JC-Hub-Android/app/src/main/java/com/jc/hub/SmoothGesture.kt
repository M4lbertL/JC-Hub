package com.jc.hub

import android.accessibilityservice.GestureDescription
import android.graphics.Path
import com.jc.hub.model.SmoothMotion

internal data class SmoothPacket(val gesture:GestureDescription,val tail:GestureDescription.StrokeDescription,val x:Float,val y:Float)

/** A reset's old-finger UP and new-finger DOWN are timed by Android in one dispatch. */
internal fun smoothPacket(previous:GestureDescription.StrokeDescription?,x:Float,y:Float,
 startX:Float,startY:Float,endX:Float,endY:Float,speed:Double):SmoothPacket {
 val plan=SmoothMotion.plan(x,y,startX,startY,endX,endY,speed)
 fun path(x1:Float,y1:Float,x2:Float,y2:Float)=Path().apply{moveTo(x1,y1);lineTo(x2,y2)}
 val firstPath=path(x,y,plan.firstX,plan.firstY)
 val first=previous?.continueStroke(firstPath,0,plan.firstMs,!plan.reset)
  ?:GestureDescription.StrokeDescription(firstPath,0,plan.firstMs,!plan.reset)
 val builder=GestureDescription.Builder().addStroke(first)
 if(!plan.reset)return SmoothPacket(builder.build(),first,plan.firstX,plan.firstY)
 val next=GestureDescription.StrokeDescription(path(startX,startY,plan.nextX,plan.nextY),
  plan.firstMs+SmoothMotion.RESET_GAP_MS,plan.nextMs,true)
 builder.addStroke(next)
 return SmoothPacket(builder.build(),next,plan.nextX,plan.nextY)
}
