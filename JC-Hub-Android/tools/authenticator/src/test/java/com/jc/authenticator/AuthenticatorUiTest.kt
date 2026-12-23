package com.jc.authenticator
import android.app.AlertDialog
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w320dp-h740dp-xhdpi")
class AuthenticatorUiTest{
 private fun views(v:View):List<View> = listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap{views(v.getChildAt(it))}else emptyList()
 @Test fun narrowCreateAddLockAndUnlock(){
  val context=RuntimeEnvironment.getApplication();val pm=Shadows.shadowOf(context.packageManager)
  val signature=arrayOf(Signature("3030"))
  @Suppress("DEPRECATION") val own=context.packageManager.getPackageInfo(context.packageName,PackageManager.GET_SIGNATURES).apply{signatures=signature}
  pm.installPackage(own)
  pm.installPackage(PackageInfo().apply{packageName="com.jc.hub.preview";signatures=signature})
  java.io.File(context.filesDir,"authenticator.jca").delete();context.getSharedPreferences("auth_layout",0).edit().clear().commit()
  val controller=Robolectric.buildActivity(AuthenticatorActivity::class.java)
  val a=controller.get();Shadows.shadowOf(a).setIsTaskRoot(false);controller.create().start().resume().visible()
  fun all()=views(a.window.decorView)
  fun click(label:String)=all().filterIsInstance<Button>().first{it.text.toString()==label}.performClick()
  val pass=all().filterIsInstance<EditText>()
  assertEquals(2,pass.size);pass.forEach{it.setText("synthetic-password")}
  click("Create");all().filterIsInstance<Button>().first{it.contentDescription=="Settings"}.performClick()
  val menu=ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
  menu.listView.performItemClick(menu.listView.getChildAt(2),2,2)
  val dialog=ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
  val fields=views(dialog.window!!.decorView).filterIsInstance<EditText>()
  fields[0].setText("Example service");fields[1].setText("Synthetic account");fields[2].setText("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
  assertTrue(all().filterIsInstance<TextView>().any{it.text.toString()=="Example service"})
  val view=a.window.decorView
  val w=640;val h=1480
  view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));view.layout(0,0,w,h)
  val image=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888)
  view.draw(android.graphics.Canvas(image))
  val folder=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()}
  java.io.File(folder,"authenticator-scanner-settings-320.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
  image.recycle()
  click("Grid");assertTrue(all().filterIsInstance<Button>().any{it.text.toString()=="Grid"&&it.isSelected})
  assertTrue(all().filterIsInstance<TextView>().any{it.text.toString()=="Example service"})
  assertTrue(context.getSharedPreferences("auth_layout",0).getBoolean("grid",false))
  click("Lock");assertFalse(all().filterIsInstance<TextView>().any{it.text.toString()=="Example service"})
  all().filterIsInstance<EditText>().single().setText("synthetic-password");click("Unlock")
  assertTrue(all().filterIsInstance<TextView>().any{it.text.toString()=="Example service"})
  controller.pause().stop().destroy()
 }
}
