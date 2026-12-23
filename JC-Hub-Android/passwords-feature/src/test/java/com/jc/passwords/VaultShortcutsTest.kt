package com.jc.passwords
import android.content.Context
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class VaultShortcutsTest {
 private val c:Context get()=RuntimeEnvironment.getApplication()
 @Before fun reset(){c.getSharedPreferences("hub-shortcuts",0).edit().clear().commit()}
 @Test fun usageRanksTitlesAndNeverCachesCredentials(){
  val contents=VaultContents(logins=listOf(Login(id="a",title="Alpha",username="private-user",password="private-secret",notes="private-note"),Login(id="b",title="Beta",password="another-secret")))
  VaultShortcuts.used(c,"b");VaultShortcuts.publish(c,contents)
  assertEquals("b",VaultShortcuts.rows(c).first().first)
  val cache=c.getSharedPreferences("hub-shortcuts",0).all.toString()
  assertFalse(cache.contains("private-user"));assertFalse(cache.contains("private-secret"));assertFalse(cache.contains("private-note"));assertFalse(cache.contains("another-secret"))
 }
 @Test fun disablingClearsTitlesAndDeletedEntriesDisappear(){
  val contents=VaultContents(logins=listOf(Login(id="a",title="Alpha",password="secret")))
  VaultShortcuts.publish(c,contents);assertEquals(1,VaultShortcuts.rows(c).size)
  VaultShortcuts.setEnabled(c,false);assertTrue(VaultShortcuts.rows(c).isEmpty())
  assertNull(c.getSharedPreferences("hub-shortcuts",0).getString("rows",null))
  VaultShortcuts.setEnabled(c,true);VaultShortcuts.publish(c,contents.copy(logins=emptyList()));assertTrue(VaultShortcuts.rows(c).isEmpty())
 }
 @Test fun oldEncryptedVaultFormatRoundTripsWithoutAnyShortcutMetadata(){
  val old=VaultContents(logins=listOf(Login(id="a",title="Alpha",password="secret")))
  VaultShortcuts.used(c,"a");VaultShortcuts.publish(c,old)
  assertEquals(old,VaultContents.decode(old.encode()))
 }
}
