package com.jc.hub
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class WidgetRoutingTest{
 @Test fun selectedAccountSurvivesEncoding(){for(id in listOf("card-two","card:with / separators","","Wealthsimple ✓")){assertEquals("scan" to id,budgetWidgetAction(budgetActionRoute("scan",id)))}}
 @Test fun managementRoutesNeverBecomeInlineWrites(){listOf("budget:action:delete","budget:action:update","budget:action:calendar","passwords:delete").forEach{assertNull(budgetWidgetAction(it))}}
 @Test fun savedWidgetsKeepChosenAccountAndSizes(){val repo=HomeLayouts(RuntimeEnvironment.getApplication());val layout=HomeLayout(name="Synthetic",widgets=listOf(Panel(type="budget_quick",size="half",account="second"),Panel(type="vault_actions",size="compact")));repo.save(layout);repo.apply(layout.id);assertEquals(layout,HomeLayouts(RuntimeEnvironment.getApplication()).active())}
}
