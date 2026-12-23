package com.jc.pdf.documents
import kotlin.math.hypot
import kotlin.math.abs
object ScanGeometry{
 data class Point(val x:Float,val y:Float)
 fun valid(points:List<Point>):Boolean{
  if(points.size!=4||points.any{!it.x.isFinite()||!it.y.isFinite()||it.x !in 0f..1f||it.y !in 0f..1f})return false
  val cross=(0..3).map{i->val a=points[i];val b=points[(i+1)%4];val c=points[(i+2)%4];(b.x-a.x)*(c.y-b.y)-(b.y-a.y)*(c.x-b.x)}
  return cross.all{it>0.0005f} && abs((0..3).sumOf{i->val a=points[i];val b=points[(i+1)%4];(a.x*b.y-a.y*b.x).toDouble()})>0.02
 }
 fun outputSize(p:List<Point>,w:Int,h:Int,limit:Int=2400):Pair<Int,Int>{
  require(valid(p));require(w>0&&h>0&&limit>0)
  fun dist(a:Point,b:Point)=hypot((a.x-b.x)*w,(a.y-b.y)*h)
  val width=maxOf(dist(p[0],p[1]),dist(p[3],p[2]));val height=maxOf(dist(p[0],p[3]),dist(p[1],p[2]));val scale=minOf(1f,limit/maxOf(width,height))
  return (width*scale).toInt().coerceAtLeast(1) to (height*scale).toInt().coerceAtLeast(1)
 }
}
