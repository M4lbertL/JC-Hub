package com.jc.budget

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jc.hub.data.OcrLine
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun recognizeBankImage(bitmap:Bitmap):List<OcrLine> = suspendCancellableCoroutine{continuation->
 val recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
 recognizer.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener{text->
  if(continuation.isActive)continuation.resume(text.textBlocks.flatMap{it.lines}.mapNotNull{line->line.boundingBox?.let{OcrLine(line.text,it.left,it.top,it.right,it.bottom)}})
 }.addOnFailureListener{if(continuation.isActive)continuation.resumeWithException(it)}.addOnCompleteListener{recognizer.close()}
 continuation.invokeOnCancellation{recognizer.close()}
}
