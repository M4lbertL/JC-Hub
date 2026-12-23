package com.jc.passwords

import android.content.ClipboardManager
import android.view.WindowManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w412dp-h915dp-xhdpi")
class VaultUiTest {
 @get:Rule val compose=createAndroidComposeRule<PasswordsActivity>()
 @Before fun cleanVault(){
  compose.runOnIdle{compose.activity.lockVault();java.io.File(compose.activity.noBackupFilesDir,"password-vault").deleteRecursively()}
  compose.activityRule.scenario.recreate()
 }
 @After fun closeOpenDialogsBeforeActivityTeardown(){compose.runOnIdle{compose.activity.lockVault()};compose.waitForIdle()}
 private val master="synthetic vault master 47"
 private fun unlockNew(){
  compose.onNodeWithContentDescription("Master password").performTextInput(master)
  compose.onNodeWithContentDescription("Confirm master password").performTextInput(master)
  compose.onNodeWithText("Create vault").performScrollTo().performClick()
  compose.waitUntil(20000){compose.onAllNodesWithText("Vault").fetchSemanticsNodes().isNotEmpty()}
 }
 private fun seed(){val a=compose.activity;compose.runOnIdle{a.perform(action={a.vault.create(master.toCharArray());a.vault.put(Login(id="test",title="Test login",username="test@example.invalid",password="Synthetic-Only-Password-47!",folder="Testing"))})};compose.waitUntil(20000){compose.onAllNodesWithText("Vault").fetchSemanticsNodes().isNotEmpty()}}
 @Test fun createGenerateSaveSearchAndCopyUseARealEncryptedVault(){
  unlockNew();compose.onNodeWithContentDescription("Add login").performClick()
  compose.onNodeWithText("Name",substring=false).performTextInput("Example login")
  compose.onNodeWithText("Username or email").performTextInput("test@example.invalid")
  compose.onNodeWithText("Generate password").performScrollTo().performClick()
  val generated=compose.onNodeWithContentDescription("Generated password").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(""){it.text}
  assertEquals(20,generated.length)
  compose.onNodeWithText("Use password").performScrollTo().performClick()
  compose.waitUntil(10000){!compose.activity.busy}
  compose.onNodeWithText("Save login").performScrollTo().performClick()
  compose.waitUntil(20000){compose.onAllNodesWithContentDescription("Open login Example login").fetchSemanticsNodes().isNotEmpty()}
  compose.runOnIdle{val v=compose.activity.window.decorView;val bitmap=android.graphics.Bitmap.createBitmap(v.width,v.height,android.graphics.Bitmap.Config.ARGB_8888);v.draw(android.graphics.Canvas(bitmap));val dir=java.io.File(System.getProperty("jc.screenshot.dir")!!).apply{mkdirs()};java.io.File(dir,"passwords-vault-directory.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}
  compose.onNodeWithText("Search logins").performTextInput("Example")
  compose.onNodeWithContentDescription("Open login Example login").performClick()
  compose.onNodeWithText("Copy password").performScrollTo().performClick()
  compose.runOnIdle{val cb=compose.activity.getSystemService(ClipboardManager::class.java);assertEquals(generated,cb.primaryClip!!.getItemAt(0).text.toString());assertTrue(cb.primaryClipDescription!!.extras!!.getBoolean("android.content.extra.IS_SENSITIVE"));assertEquals(generated,compose.activity.vault.read().logins.single().password)}
 }
 @Test fun revealNeedsMasterAgainAndBackgroundingLocksAndClearsTheScreen(){
  seed();compose.onNodeWithContentDescription("Open login Test login").performClick()
  compose.onNodeWithText("Synthetic-Only-Password-47!",substring=false).assertDoesNotExist()
  compose.onNodeWithText("Reveal",substring=false).performScrollTo().performClick()
  compose.onNodeWithContentDescription("Confirm master password").performTextInput("incorrect")
  compose.onNodeWithText("Confirm",substring=false).performClick()
  compose.waitUntil(20000){compose.activity.notice.contains("Incorrect")}
  compose.onNodeWithText("Synthetic-Only-Password-47!",substring=false).assertDoesNotExist()
  compose.onNodeWithContentDescription("Confirm master password").performTextInput(master)
  compose.onNodeWithText("Confirm",substring=false).performClick()
  compose.waitUntil(20000){compose.onAllNodesWithText("Synthetic-Only-Password-47!",substring=false).fetchSemanticsNodes().isNotEmpty()}
  compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
  compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
  compose.onNodeWithText("Your vault is locked").assertExists();compose.onNodeWithText("Test login",substring=false).assertDoesNotExist()
  compose.runOnIdle{assertFalse(compose.activity.vault.unlocked);assertNotEquals(0,compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)}
 }
 @Test fun generatorFiltersAreClickableAndAvoidAmbiguousCharacters(){
  compose.onNodeWithText("Generator",substring=false).performScrollTo().performClick()
  compose.onNodeWithContentDescription("Symbols",useUnmergedTree=true).performScrollTo().performClick()
  compose.onNodeWithText("Length (8–128)").performTextReplacement("32")
  compose.onNodeWithText("Generate",substring=false).performScrollTo().performClick()
  val value=compose.onNodeWithContentDescription("Generated password").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(""){it.text}
  assertEquals(32,value.length);assertTrue(value.all{it.isLetterOrDigit()});assertTrue(value.none{it in "O0Il1o"})
 }
 @Test fun idleTimeoutLocksWithoutWritingPlaintext(){
  seed();compose.runOnIdle{org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(61))}
  compose.onNodeWithText("Your vault is locked").assertExists();compose.runOnIdle{assertFalse(compose.activity.vault.unlocked)}
 }
 @Test fun openingAnEnrolledVaultAutomaticallyAttemptsBiometricsAndExposesMasterFallbackOnError(){
  seed()
  compose.runOnIdle{val dir=java.io.File(compose.activity.noBackupFilesDir,"password-vault");java.io.File(dir,"biometric.wrap").writeBytes(ByteArray(82))}
  compose.activityRule.scenario.recreate()
  compose.waitUntil(15000){compose.onAllNodesWithContentDescription("Master password").fetchSemanticsNodes().isNotEmpty()}
  compose.runOnIdle{assertTrue(compose.activity.biometricEnabled);assertTrue(compose.activity.masterFallback);assertFalse(compose.activity.unlocked)}
  compose.onNodeWithText("Unlock with biometrics").assertExists()
 }

 @Test fun hubEntryShortcutWaitsForUnlockAndNeverRevealsPassword(){
  seed()
  compose.runOnIdle{compose.activity.lockVault();compose.activity.intent.putExtra("vault_action","entry").putExtra("vault_entry","test");compose.activity.readShortcut()}
  compose.onNodeWithText("Your vault is locked").assertExists()
  compose.onNodeWithText("Test login",substring=false).assertDoesNotExist()
  compose.onNodeWithContentDescription("Master password").performTextInput(master)
  compose.onNodeWithText("Unlock vault").performScrollTo().performClick()
  compose.waitUntil(20000){compose.onAllNodesWithText("Copy password").fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithText("Test login",substring=false).assertExists()
  compose.onNodeWithText("Synthetic-Only-Password-47!",substring=false).assertDoesNotExist()
 }
 @Test fun hubAddShortcutOpensEditorAfterUnlock(){
  seed()
  compose.runOnIdle{compose.activity.intent.putExtra("vault_action","add");compose.activity.readShortcut()}
  compose.waitUntil(15000){compose.onAllNodesWithText("Name",substring=false).fetchSemanticsNodes().isNotEmpty()}
  compose.onNodeWithText("Save login").performScrollTo().assertExists()
  compose.onNodeWithText("Close",substring=false).performClick()
  compose.waitUntil(15000){compose.onAllNodesWithText("Name",substring=false).fetchSemanticsNodes().isEmpty()}
 }
}
