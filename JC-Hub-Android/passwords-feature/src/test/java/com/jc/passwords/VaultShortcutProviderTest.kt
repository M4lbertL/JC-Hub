package com.jc.passwords
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.net.Uri
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBinder
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class VaultShortcutProviderTest {
 private fun provider():VaultShortcutProvider {
  val c=RuntimeEnvironment.getApplication()
  return VaultShortcutProvider().apply{attachInfo(c,ProviderInfo().apply{authority="com.jc.tools.passwords.shortcuts";name=VaultShortcutProvider::class.java.name;packageName=c.packageName})}
 }
 @After fun resetCaller(){ShadowBinder.reset()}
 @Test fun projectionContainsOnlyIdsAndTitlesAndWritesAreRejected(){
  val c=RuntimeEnvironment.getApplication();VaultShortcuts.setEnabled(c,true)
  VaultShortcuts.publish(c,VaultContents(logins=listOf(Login(id="a",title="Synthetic title",username="private-user",password="private-secret"))))
  val p=provider();val uri=Uri.parse(VaultShortcuts.URI)
  p.query(uri,null,null,null,null).use{assertArrayEquals(arrayOf("id","title"),it.columnNames);assertTrue(it.moveToFirst());assertEquals("Synthetic title",it.getString(1))}
  assertThrows(UnsupportedOperationException::class.java){p.insert(uri,ContentValues())}
  assertThrows(IllegalArgumentException::class.java){p.query(Uri.parse("content://com.jc.tools.passwords.shortcuts/passwords"),null,null,null,null)}
 }
 @Test fun aDifferentCallingUidCannotReadTheTitleCache(){
  val p=provider();ShadowBinder.setCallingUid(android.os.Process.myUid()+1234)
  assertThrows(IllegalStateException::class.java){p.query(Uri.parse(VaultShortcuts.URI),null,null,null,null)}
 }
}
