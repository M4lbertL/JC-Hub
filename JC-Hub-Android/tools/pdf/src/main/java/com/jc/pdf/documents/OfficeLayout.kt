package com.jc.pdf.documents
object OfficeLayout{
 data class Cell(val row:Int,val column:Int)
 fun address(s:String):Cell?{val m=Regex("^([A-Z]{1,3})([1-9][0-9]{0,6})$").matchEntire(s.uppercase())?:return null;var c=0;m.groupValues[1].forEach{c=c*26+(it-'A')+1};val r=m.groupValues[2].toInt();return if(c in 1..16384&&r in 1..1048576)Cell(r,c)else null}
 fun column(n:Int):String{require(n in 1..16384);var x=n;val b=StringBuilder();while(x>0){x--;b.append(('A'.code+x%26).toChar());x/=26};return b.reverse().toString()}
 fun address(row:Int,col:Int):String{require(row in 1..1048576);return column(col)+row}
 data class Style(val bold:Boolean=false,val italic:Boolean=false,val underline:Boolean=false,val points:Int=11,val rgb:String?=null)
 data class Paragraph(val fields:List<OfficeDocument.Field>,val styles:List<Style>,val align:String,val table:Boolean=false)
 data class SlideBox(val fields:List<OfficeDocument.Field>,val styles:List<Style>,val left:Float,val top:Float,val width:Float,val height:Float,val fill:String?)
}
