package com.jc.pdf.documents
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

/** Scrollable native list with consistent action glyphs. */
internal object IconMenu {
 fun show(context:Context,title:String,items:List<String>,select:(Int)->Unit){
  fun dp(n:Int)=(n*context.resources.displayMetrics.density).toInt()
  val cyan=0xff65d9e9.toInt()
  val heading=TextView(context).apply{text=title;textSize=20f;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.WHITE);setPadding(dp(20),dp(18),dp(20),dp(10))}
  val adapter=object:BaseAdapter(){
   override fun getCount()=items.size
   override fun getItem(position:Int)=items[position]
   override fun getItemId(position:Int)=position.toLong()
   override fun getView(position:Int,convertView:View?,parent:ViewGroup):View {
    val label=items[position];val symbol=JcIcon.forLabel(label)?:when {label.startsWith("Page ")->"pages";label.startsWith("Text size")->"text";else->"adjust"}
    val row=LinearLayout(context).apply{gravity=Gravity.CENTER_VERTICAL;minimumHeight=dp(48);setPadding(dp(20),dp(8),dp(20),dp(8))}
    row.addView(ImageView(context).apply{setImageDrawable(JcIcon(symbol,cyan,dp(22)));importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO},LinearLayout.LayoutParams(dp(24),dp(24)))
    row.addView(TextView(context).apply{text=label;textSize=15f;setTextColor(Color.WHITE);setPadding(dp(14),0,0,0)},LinearLayout.LayoutParams(0,-2,1f))
    return row
   }
  }
  val dialog=AlertDialog.Builder(context).setCustomTitle(heading).setAdapter(adapter){_,i->select(i)}.setNegativeButton("Cancel",null).create()
  dialog.show()
  dialog.window?.setBackgroundDrawable(GradientDrawable().apply{setColor(0xff20313f.toInt());cornerRadius=dp(16).toFloat()})
  dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(cyan)
 }
}
