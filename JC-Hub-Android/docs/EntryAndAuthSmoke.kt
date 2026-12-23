package com.jc.authenticator
import android.content.Intent
import android.net.Uri
import com.jc.pdf.externalPdfUri
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import org.junit.Assert.*
import org.junit.Test
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

class EntryAndAuthSmoke{
 @Test fun contentUriValidation(){
  val uri=Uri.parse("content://example.docs/demo.pdf")
  assertEquals(uri,externalPdfUri(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/pdf")))
  assertEquals(uri,externalPdfUri(Intent(Intent.ACTION_VIEW).setData(uri)){"application/pdf"})
  assertNull(externalPdfUri(Intent(Intent.ACTION_VIEW).setData(uri)){"image/png"})
  assertNull(externalPdfUri(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("file:///test.pdf"),"application/pdf")))
  assertNull(externalPdfUri(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("https://example.invalid/test.pdf"),"application/pdf")))
  assertNull(externalPdfUri(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"image/png")))
  assertNull(externalPdfUri(Intent(Intent.ACTION_SEND).setDataAndType(uri,"application/pdf")))
 }
 @Test fun qrAndAesWrap(){
  val token=parseTotpUri("otpauth://totp/Example:demo?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=Example")
  assertEquals("Example",token.issuer);assertEquals("demo",token.account)
  assertEquals("287082",token.code(59))
  assertThrows(IllegalArgumentException::class.java){parseTotpUri("https://example.invalid/")}
  assertThrows(IllegalArgumentException::class.java){parseTotpUri("otpauth://hotp/Example?secret=GEZDGNBVGY3TQOJQ")}
  val dir=Files.createTempDirectory("auth-wrap-test").toFile()
  try{
   val wrapping=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey()
   val bio=AuthBiometrics(dir){wrapping};val salt=ByteArray(16){it.toByte()};val key=ByteArray(32){(it+11).toByte()}
   bio.storeAuthenticated(bio.enrollmentCipher(salt),key,salt)
   assertArrayEquals(key,bio.authenticatedKey(bio.unlockCipher(salt),salt))
   assertThrows(IllegalArgumentException::class.java){bio.unlockCipher(ByteArray(16))}
   val f=File(dir,"biometric.wrap");val blob=f.readBytes();blob[blob.lastIndex]=(blob.last().toInt() xor 1).toByte();f.writeBytes(blob)
   assertThrows(javax.crypto.AEADBadTagException::class.java){bio.authenticatedKey(bio.unlockCipher(salt),salt)}
  }finally{dir.deleteRecursively()}
 }
 @Test fun syntheticQrDecoder(){
  val value="otpauth://totp/Example:demo?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=Example"
  val matrix=QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,240,240)
  val pixels=IntArray(240*240){i->if(matrix[i%240,i/240])0xff000000.toInt() else 0xffffffff.toInt()}
  val decoded=MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(240,240,pixels)))).text
  assertEquals("demo",parseTotpUri(decoded).account)
 }
 @Test fun encryptedStoreCompatible(){
  val dir=Files.createTempDirectory("auth-store-test").toFile()
  try{
   val store=AuthStore(File(dir,"authenticator.jca"));val pass="synthetic-master"
   val token=Token("synthetic","Example","demo","GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")
   store.unlock(pass.toCharArray());store.save(listOf(token))
   val backup=store.backup();val key=store.keyForBiometrics();val salt=store.saltForUnlock();store.lock()
   assertThrows(IllegalArgumentException::class.java){store.unlockWithKey(ByteArray(32),salt)}
   assertEquals(listOf(token),store.unlockWithKey(key,salt));key.fill(0);store.lock()
   assertArrayEquals(backup,store.backup())
   assertEquals(listOf(token),store.unlock(pass.toCharArray()))
   store.lock()
  }finally{dir.deleteRecursively()}
 }
}
