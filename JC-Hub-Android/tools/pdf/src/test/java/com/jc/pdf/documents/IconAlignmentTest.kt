package com.jc.pdf.documents
import org.junit.Assert.*
import org.junit.Test
class IconAlignmentTest {
 @Test fun iconOnlyCentered(){val p=IconAlignment.place(48f,48f,20f,0f,0f,4f,false,true,false);assertEquals(14f,p.iconX,0f);assertEquals(14f,p.iconY,0f)}
 @Test fun verticalGroupCentered(){val p=IconAlignment.place(80f,56f,18f,30f,14f,4f,true,false,false);assertEquals(10f,p.iconY,0f);assertEquals(32f,p.textY,0f);assertEquals(31f,p.iconX,0f);assertEquals(p.iconY,56f-p.textY-14f,0f)}
 @Test fun horizontalGroupCentered(){val p=IconAlignment.place(88f,48f,18f,30f,15f,6f,false,false,false);assertEquals(17f,p.iconX,0f);assertEquals(41f,p.textX,0f);assertEquals(15f,p.iconY,0f)}
 @Test fun leadingFileRow(){val p=IconAlignment.place(300f,52f,22f,210f,28f,6f,false,false,true);assertEquals(0f,p.iconX,0f);assertEquals(28f,p.textX,0f);assertEquals(15f,p.iconY,0f)}
 @Test fun rtlLeadingFileRow(){val p=IconAlignment.place(300f,52f,22f,210f,28f,6f,false,false,true,true);assertEquals(278f,p.iconX,0f);assertEquals(62f,p.textX,0f)}
}
