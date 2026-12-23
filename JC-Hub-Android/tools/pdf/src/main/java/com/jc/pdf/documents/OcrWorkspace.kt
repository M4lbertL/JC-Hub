package com.jc.pdf.documents

import android.app.AlertDialog
import android.graphics.Bitmap
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.EditText
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** The bundled Latin recognizer runs on the device; images are not sent to an app server. */
object OcrWorkspace {
 fun recognize(a:DocumentActivity, bitmap:Bitmap, complete:(String)->Unit){
  val source=bitmap.copy(Bitmap.Config.ARGB_8888,false)?:error("Cannot prepare image")
  val client=try{TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)}catch(e:Exception){source.recycle();throw e}
  val busy=android.app.ProgressDialog(a).apply{setMessage("Recognizing text…");setCancelable(false);show()}
  try{
   client.process(InputImage.fromBitmap(source,0))
    .addOnSuccessListener{result->if(!a.isFinishing&&!a.isDestroyed)complete(result.text)}
    .addOnFailureListener{e->if(!a.isFinishing&&!a.isDestroyed)a.notice("Text recognition failed: "+(e.message?:"Try a sharper photo"))}
    .addOnCompleteListener{client.close();source.recycle();if(!a.isDestroyed)busy.dismiss()}
  }catch(e:Exception){client.close();source.recycle();busy.dismiss();throw e}
 }
 fun review(a:DocumentActivity,text:String,filename:String){
  val editor=EditText(a).apply{setText(text);gravity=android.view.Gravity.TOP;minLines=6;maxLines=12;setSingleLine(false);inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE}
  val d=AlertDialog.Builder(a).setTitle(if(text.isBlank())"No text detected" else "Recognized text").setView(editor)
   .setNeutralButton("Copy",null).setNegativeButton("Close",null).setPositiveButton("Save TXT",null).create()
  d.show()
  d.getButton(-3).setOnClickListener{val clipboard=a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;clipboard.setPrimaryClip(ClipData.newPlainText("Recognized text",editor.text.toString()));android.widget.Toast.makeText(a,"Copied",android.widget.Toast.LENGTH_SHORT).show()}
  d.getButton(-1).setOnClickListener{a.safe{a.saveBytes(editor.text.toString().toByteArray(Charsets.UTF_8),filename,"text/plain",false);d.dismiss()}}
 }
}
